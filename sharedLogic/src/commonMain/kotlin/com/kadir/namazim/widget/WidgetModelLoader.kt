package com.kadir.namazim.widget

import com.kadir.namazim.Prayer
import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.PauseRepository
import com.kadir.namazim.data.PrayerRecordRepository
import com.kadir.namazim.data.PrayerStatus
import com.kadir.namazim.data.ScenePlanRepository
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.scene.SceneSelector
import com.kadir.namazim.stage.MarkedDay
import com.kadir.namazim.stage.StageConfig
import com.kadir.namazim.stage.StatusLine
import com.kadir.namazim.stage.UpdateTimes
import com.kadir.namazim.stage.WidgetState
import com.kadir.namazim.stage.nextStatusTick
import com.kadir.namazim.stage.nextUpdateTimes
import com.kadir.namazim.stage.statusLine
import com.kadir.namazim.stage.statusReturnAt
import com.kadir.namazim.stage.widgetState
import com.kadir.namazim.streak.StreakCalculator
import com.kadir.namazim.streak.StreakConfig
import com.kadir.namazim.streak.StreakSummary
import com.kadir.namazim.streak.celebratesOnTap
import com.kadir.namazim.time.DailyPrayerTimes
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlin.random.Random
import kotlin.time.Instant

/** Widget'ın çizeceği şey. Platform yalnızca bunu çizer. */
sealed interface WidgetModel {
    /** Konum seçilmemiş: sakin görünüm + "Kurulum için dokun"; dokunuş uygulamayı açar (G-089). */
    data object NeedsSetup : WidgetModel

    /** Normal durum: [sceneId] sahnesinin [WidgetState.visualStage] görseli ve yazısı. */
    data class Live(
        val sceneId: String,
        val state: WidgetState,
        val times: DailyPrayerTimes,
        val timeZone: TimeZone,
        val streak: StreakSummary,
        /** Sahne widget'ının köşesinde seri sayısı gösterilsin mi (G-216: ayar açık ve seri > 0). */
        val showStreak: Boolean = false,
        /** Bu dokunuş bir dönüm noktası mı: işaretleme kutlama ekranında yapılır (G-217). */
        val celebrateOnTap: Boolean = false,
        /** Ek erişilebilirlik (G-092): büyük yazı ve yazının arkasında koyu zemin. */
        val largeText: Boolean = false,
        val textBackground: Boolean = false,
    ) : WidgetModel {
        /**
         * Sahne ve seri widget'ı (G-230): vakit kılındıysa (5. aşama görseli; bekleme hâlinde sabah kılındıysa da)
         * sahne yerine seri kartı gösterilir. Diğer her durumda (aşama 1–4, bekleme, özel hâl) sahne.
         */
        val showsStreakCard: Boolean get() = state.visualStage == PRAYED_VISUAL_STAGE
    }
}

private const val PRAYED_VISUAL_STAGE = 5

/** Seri widget'ının çizeceği şey. */
sealed interface StreakWidgetModel {
    data object NeedsSetup : StreakWidgetModel

    data class Live(
        val current: Int,
        /** Bugünün (namaz günü) işaretli vakitleri: vaktinde ya da kaza. */
        val today: Map<Prayer, PrayerStatus>,
    ) : StreakWidgetModel
}

/**
 * Depodan ve vakit motorundan widget modelini kurar (CLAUDE.md, "Sahne seçimi", "Aşama kuralları").
 * Günün sahneleri ilk çağrıda seçilip kaydedilir; sonraki çağrılar aynı sahneleri kullanır (T-305).
 * Hata fırlatabilir; çağıran yakalar ve sakin hata görünümünü çizer (G-090).
 */
class WidgetModelLoader(
    private val located: LocatedTimes,
    private val settings: SettingsRepository,
    private val streaks: StreakCalculator,
    private val records: PrayerRecordRepository,
    private val scenePlans: ScenePlanRepository,
    private val pauses: PauseRepository,
    private val selector: SceneSelector,
    /** Etkin aşama eşikleri; geliştirici ekranı da aynı değerleri kullanır. */
    val stageConfig: () -> StageConfig = { StageConfig() },
    private val random: Random = Random.Default,
) {
    suspend fun load(now: Instant): WidgetModel {
        val ctx = context(now) ?: return WidgetModel.NeedsSetup
        val scenes = scenesFor(ctx.today)
        val state = widgetState(now, ctx.today, ctx.marks, ctx.pauseEnd != null, stageConfig(), ctx.timeZone)
        val userSettings = settings.current()
        val streak = streaks.summary(now) ?: StreakSummary(0, 0, 0, false, 1)
        return WidgetModel.Live(
            sceneId = scenes.getValue(state.scenePrayer),
            state = state,
            times = ctx.today,
            timeZone = ctx.timeZone,
            streak = streak,
            showStreak = userSettings.showStreakOnWidget && streak.current > 0,
            celebrateOnTap = celebratesOnTap(state, streak, StreakConfig(userSettings.minPrayersPerDay)),
            largeText = userSettings.widgetLargeText,
            textBackground = userSettings.widgetTextBackground,
        )
    }

    /** Seri widget'ı (G-026): seri ve bugünün beş vaktinin durumu; konum yoksa kurulum. */
    suspend fun loadStreak(now: Instant): StreakWidgetModel {
        val ctx = context(now)
        val streak = ctx?.let { streaks.summary(now) }
        if (ctx == null || streak == null) return StreakWidgetModel.NeedsSetup
        return StreakWidgetModel.Live(streak.current, records.recordsFor(ctx.today.date).mapValues { it.value.status })
    }

    /** Bildirim çubuğundaki vakit satırı (G-231); konum yoksa ya da özel hâlde `null` (satır yok). */
    suspend fun loadStatus(now: Instant): StatusLine? {
        val ctx = context(now) ?: return null
        return statusLine(now, ctx.today, ctx.marks, ctx.pauseEnd != null)
    }

    /**
     * "Kaydırınca gitsin"de kaydırılmış satırın geri geleceği an (G-232); satır görünecekse (seçim "Hep dursun",
     * kaydırılmamış ya da geri gelme anı geçmiş) `null`.
     */
    suspend fun statusHiddenUntil(now: Instant): Instant? {
        val userSettings = settings.current()
        val dismissedAt = userSettings.statusDismissedAt?.takeIf { userSettings.statusDismissible }
        val ctx = dismissedAt?.let { context(now) } ?: return null
        // Önceki gün, bugün, yarın: kaydırma dünden kalmış ya da geri gelme anı yarın olabilir.
        val days =
            listOf(-1, 0, 1).map { offset ->
                val date = ctx.today.date.plus(offset, DateTimeUnit.DAY)
                MarkedDay(ctx.timesFor(date), records.recordsFor(date).mapValues { it.value.markedAt })
            }
        return statusReturnAt(dismissedAt, days, stageConfig())?.takeIf { it > now }
    }

    /**
     * Alarm planlayıcı için bir sonraki güncelleme anları; konum yoksa `null` (widget sabit kurulum görünümünde).
     * [withStatusLine]: bildirim satırı açık; kalan süre vaktin tamamında dakika dakika değişir (G-231). Satır
     * kaydırılmışsa dakika güncellemesi yerine geri geleceği an beklenir (G-232).
     */
    suspend fun nextUpdates(
        now: Instant,
        withStatusLine: Boolean = false,
    ): UpdateTimes? {
        val ctx = context(now) ?: return null
        val tomorrow = ctx.timesFor(ctx.today.date.plus(1, DateTimeUnit.DAY))
        val widget = nextUpdateTimes(now, ctx.today, tomorrow, ctx.marks, ctx.pauseEnd, stageConfig(), ctx.timeZone)
        val status =
            if (withStatusLine) {
                statusHiddenUntil(now) ?: nextStatusTick(now, ctx.today, ctx.marks, ctx.pauseEnd != null)
            } else {
                null
            }
        return widget.copy(minuteTick = listOfNotNull(widget.minuteTick, status).minOrNull())
    }

    private class Context(
        val timeZone: TimeZone,
        val today: DailyPrayerTimes,
        val marks: Map<Prayer, Instant>,
        /** Açık ara ver döneminin bitişi; ara ver yoksa `null`. */
        val pauseEnd: Instant?,
        val timesFor: (LocalDate) -> DailyPrayerTimes,
    )

    private suspend fun context(now: Instant): Context? {
        val here = located.current() ?: return null
        val today = here.namazDay(now)
        val marks = records.recordsFor(today.date).mapValues { it.value.markedAt }
        return Context(here.timeZone, today, marks, pauses.activePause(now)?.end, here.timesFor)
    }

    /**
     * Günün beş vaktinin sahneleri; eksikse seçilir ve kaydedilir (ara verde de, G-081). Kilit, aynı anda
     * yüklenen widget'ların farklı rastgele sahneler kaydetmesini önler: ikinci gelen kaydı okur.
     */
    private suspend fun scenesFor(times: DailyPrayerTimes): Map<Prayer, String> =
        planLock.withLock {
            val saved = scenePlans.scenesFor(times.date)
            if (saved.keys == Prayer.entries.toSet() && saved.values.all(selector::knows)) return@withLock saved
            val history = scenePlans.sceneHistoryBefore(times.date, HISTORY_LIMIT)
            val assigned = selector.assign(Prayer.entries, saved, history, random).mapValues { it.value.id }
            if (assigned != saved) scenePlans.saveScenes(times.date, assigned)
            assigned
        }

    private val planLock = Mutex()

    private companion object {
        /** Seçicinin "son N vakit" kuralından fazlası; geçmiş penceresi hiç daralmasın. */
        const val HISTORY_LIMIT = 20
    }
}
