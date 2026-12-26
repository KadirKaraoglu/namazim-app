package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import com.kadir.namazim.time.DailyPrayerTimes
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Widget'ın o anki durumu. Android ve iOS yalnızca bunu çizer (G-068). */
data class WidgetState(
    val mode: WidgetMode,
    /** Sahnesi çizilecek vakit; bekleme hâlinde sabah (sabahın sahnesi öğleye kadar sürer). */
    val scenePrayer: Prayer,
    /** Çizilecek görsel: `hazir_asama<visualStage>` (1..5). */
    val visualStage: Int,
    val text: WidgetText,
    val tapAction: TapAction,
)

enum class WidgetMode {
    /** Vakit içinde, henüz kılınmadı: aşama 1–4. */
    ACTIVE,

    /** Vakit içinde kılındı: aşama 5. */
    PRAYED,

    /** Güneş → öğle arası (G-062). */
    WAITING,

    /** Ara ver modu / özel hâl (G-063); bekleme hâlinde de bu mod döner. */
    PAUSED,
}

/** Widget yazısı. Metnin kendisi kaynak dosyasından gelir; burada yalnızca ne yazılacağı belirlenir. */
sealed interface WidgetText {
    data object None : WidgetText

    data class Name(
        val title: PrayerTitle,
    ) : WidgetText

    /** "Öğle · 40 dk". */
    data class NameWithRemaining(
        val title: PrayerTitle,
        val minutes: Int,
    ) : WidgetText

    /** "Allah kabul etsin". */
    data object Accepted : WidgetText
}

/** Görünen vakit adı (G-003, G-004): sabah "Sabah", cuma günü öğle "Cuma". */
enum class PrayerTitle {
    SABAH,
    OGLE,
    CUMA,
    IKINDI,
    AKSAM,
    YATSI,
}

enum class TapAction {
    MARK_PRAYED,
    OPEN_APP,
}

/**
 * Widget durumunu hesaplayan saf fonksiyon (G-068).
 *
 * @param times [now] anını içeren namaz gününün vakitleri (imsak ≤ now < ertesi imsak).
 * @param marks O namaz gününde kılındı işaretlenen vakitler ve işaret anları. Vakit bittikten sonraki
 *   işaret (kaza) widget'ı etkilemez (T-142).
 * @param paused Ara ver modu açık mı.
 */
fun widgetState(
    now: Instant,
    times: DailyPrayerTimes,
    marks: Map<Prayer, Instant>,
    paused: Boolean,
    config: StageConfig,
    timeZone: TimeZone,
): WidgetState {
    require(now >= times.imsak && now < times.ertesiImsak) { "$now, ${times.date} namaz gününde değil" }
    val plan = planDay(times, config, timeZone)
    val window = plan.windows.firstOrNull { now in it } ?: return waitingState(times, marks, paused)
    val title = titleOf(window.prayer, times)
    val prayedInTime = marks[window.prayer]?.let { it >= window.start && it < window.end } == true
    return when {
        paused -> WidgetState(WidgetMode.PAUSED, window.prayer, 1, WidgetText.Name(title), TapAction.OPEN_APP)
        prayedInTime ->
            WidgetState(
                WidgetMode.PRAYED,
                window.prayer,
                PRAYED_STAGE,
                WidgetText.Accepted,
                TapAction.OPEN_APP,
            )
        else -> {
            val stage = plan.segmentAt(now)?.stage ?: 1
            val minutes = remainingMinutes(now, window, config)
            val text = if (minutes == null) WidgetText.Name(title) else WidgetText.NameWithRemaining(title, minutes)
            WidgetState(WidgetMode.ACTIVE, window.prayer, stage, text, TapAction.MARK_PRAYED)
        }
    }
}

/** Bekleme hâli (G-062, G-066): yazı yalnızca sabah vaktinde kılındıysa; dokunuş her zaman uygulamayı açar. */
private fun waitingState(
    times: DailyPrayerTimes,
    marks: Map<Prayer, Instant>,
    paused: Boolean,
): WidgetState {
    val sabahPrayed = marks[Prayer.SABAH]?.let { it >= times.imsak && it < times.gunes } == true
    return when {
        paused -> WidgetState(WidgetMode.PAUSED, Prayer.SABAH, 1, WidgetText.None, TapAction.OPEN_APP)
        sabahPrayed ->
            WidgetState(WidgetMode.WAITING, Prayer.SABAH, PRAYED_STAGE, WidgetText.Accepted, TapAction.OPEN_APP)
        else -> WidgetState(WidgetMode.WAITING, Prayer.SABAH, 1, WidgetText.None, TapAction.OPEN_APP)
    }
}

/**
 * Kalan süre (G-060, G-084): vaktin gerçek bitişine eşik kadar kala görünür, dakikaya yukarı yuvarlanır,
 * hiçbir zaman 0 olmaz. Görünmüyorsa `null`. [StageConfig.remainingStepMinutes] gösterilen değeri değil,
 * yalnızca widget'ın ne sıklıkla yenileneceğini belirler (alarm planlayıcı).
 */
internal fun remainingMinutes(
    now: Instant,
    window: PrayerWindow,
    config: StageConfig,
): Int? {
    if (window.end - now > config.remainingVisibleBeforeFor(window.prayer).minutes) return null
    return remainingWholeMinutes(now, window)
}

internal fun titleOf(
    prayer: Prayer,
    times: DailyPrayerTimes,
): PrayerTitle =
    when (prayer) {
        Prayer.SABAH -> PrayerTitle.SABAH
        Prayer.OGLE -> if (times.date.dayOfWeek == DayOfWeek.FRIDAY) PrayerTitle.CUMA else PrayerTitle.OGLE
        Prayer.IKINDI -> PrayerTitle.IKINDI
        Prayer.AKSAM -> PrayerTitle.AKSAM
        Prayer.YATSI -> PrayerTitle.YATSI
    }

/** Kıldım sonrası görünüm: `hazir_asama5`. */
const val PRAYED_STAGE = 5
