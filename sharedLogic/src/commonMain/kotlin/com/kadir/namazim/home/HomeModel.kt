package com.kadir.namazim.home

import com.kadir.namazim.Prayer
import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.PausePeriod
import com.kadir.namazim.data.PauseRepository
import com.kadir.namazim.data.PrayerRecord
import com.kadir.namazim.data.PrayerRecordRepository
import com.kadir.namazim.data.PrayerStatus
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.stage.StatusLine
import com.kadir.namazim.stage.WidgetText
import com.kadir.namazim.stage.prayerWindows
import com.kadir.namazim.streak.StreakSummary
import com.kadir.namazim.time.DailyPrayerTimes
import com.kadir.namazim.widget.WidgetModel
import com.kadir.namazim.widget.WidgetModelLoader
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Bugünün kartındaki satır (CLAUDE.md, "Uygulama ekranları"): İmsak, Güneş, Öğle, İkindi, Akşam, Yatsı. */
enum class TimeRowKind(
    /** Satırın işaretlediği vakit; Güneş'te yok (çember yok). İmsak satırı sabah vaktidir. */
    val prayer: Prayer?,
) {
    IMSAK(Prayer.SABAH),
    GUNES(null),
    OGLE(Prayer.OGLE),
    IKINDI(Prayer.IKINDI),
    AKSAM(Prayer.AKSAM),
    YATSI(Prayer.YATSI),
}

/** Bir vaktin işareti. */
enum class Mark {
    /** Boş çember. */
    EMPTY,

    /** Yaprak: vaktinde. */
    ON_TIME,

    /** Su damlası: kaza. */
    KAZA,

    /** Özel hâl vakti, işaret yok: soluk, kesikli çember (nötr). */
    PAUSED,
}

/** Satıra dokununca ne olur. */
enum class RowAction {
    /** Boş çember: vakit içindeyse yaprak, geçmişse damla (`PrayerMarking.markInApp`). */
    MARK,

    /** Yaprak ya da damla: onaysız geri alma. */
    UNMARK,

    /** Güneş, gelecek gün, henüz girmemiş vakit, özel hâl vakti: dokunuş bir şey yapmaz. */
    NONE,
}

data class TimeRow(
    val kind: TimeRowKind,
    val time: Instant,
    /** Güneş'te `null`. */
    val mark: Mark?,
    /** O anki vakit (hafif yeşil zemin). */
    val current: Boolean,
    val action: RowAction,
)

/** Bugünün kartı ya da ‹ › ile bakılan başka bir gün. */
data class DayCard(
    val date: LocalDate,
    val isToday: Boolean,
    val isFuture: Boolean,
    /** ‹: kurulum gününden geriye gidilmez. */
    val canGoBack: Boolean,
    /** ›: en fazla [HomeLoader.FUTURE_DAYS] gün ileri. */
    val canGoForward: Boolean,
    /** Cuma: öğle satırı "Cuma" yazar. */
    val friday: Boolean,
    val rows: List<TimeRow>,
)

/** Takvim satırı: kısa tarih + beş vaktin işareti; özel hâl günleri soluk ve kesikli. */
data class HistoryDay(
    val date: LocalDate,
    val marks: List<Mark>,
    val paused: Boolean,
)

/** Ana ekranın tamamı (tek akış). */
data class HomeModel(
    val location: SavedLocation,
    val timeZone: TimeZone,
    /** Sahne görseli: widget'ın o anki görüntüsü. */
    val widget: WidgetModel.Live,
    /**
     * Sahne yazısı: widget'ınki, ama kalan süre vaktin tamamında görünür (G-231; widget'ta yalnızca son 45 dk).
     */
    val sceneText: WidgetText,
    val today: LocalDate,
    val streak: StreakSummary,
    val card: DayCard,
    /** Dünden kurulum gününe, yeniden eskiye. */
    val history: List<HistoryDay>,
    /** Bugünün beş vakti (seçili gün ne olursa olsun): kaydırınca üstte kalan şeritteki seri noktaları. */
    val todayMarks: List<Mark>,
    /** Açık özel hâl (ara ver) dönemi; kartın üstünde "Fidan seni bekliyor · Döndüm". */
    val activePause: PausePeriod?,
)

/**
 * Ana ekranın verisini kurar. Kurallar (CLAUDE.md, "Uygulama ekranları"): o anki vakit vurgulu; boş çembere dokunuş
 * vakit içindeyse yaprak, geçmişse damla; yaprak/damla onaysız geri alınır; gelecek günler salt okunur; takvim
 * kurulum gününe kadar uzanır; özel hâl vakitleri nötr.
 */
class HomeLoader(
    private val located: LocatedTimes,
    private val settings: SettingsRepository,
    private val records: PrayerRecordRepository,
    private val pauses: PauseRepository,
    private val widgetLoader: WidgetModelLoader,
) {
    /** [selected] `null` ise bugün. Konum seçilmemişse `null`. */
    suspend fun load(
        now: Instant,
        selected: LocalDate? = null,
    ): HomeModel? {
        val userSettings = settings.current()
        val here = located.current()
        val widget = widgetLoader.load(now) as? WidgetModel.Live
        val location = userSettings.location
        if (here == null || widget == null || location == null) return null
        val todayTimes = here.namazDay(now)
        val today = todayTimes.date
        val setup = minOf(userSettings.setupDate ?: today, today)
        val day = (selected ?: today).coerceIn(setup, today.plus(FUTURE_DAYS, DateTimeUnit.DAY))
        val pauseCheck = PauseCheck(pauses.pauses(), here)
        val byDate = records.recordsBetween(setup, today).groupBy { it.date }
        val dayTimes = if (day == today) todayTimes else here.timesFor(day)
        val card =
            dayCard(
                times = dayTimes,
                records = byDate[day].orEmpty().associateBy { it.prayer },
                now = now,
                today = today,
                setup = setup,
                paused = pauseCheck.pausedPrayers(day, dayTimes),
            )
        val history =
            generateSequence(today.minus(1, DateTimeUnit.DAY)) { it.minus(1, DateTimeUnit.DAY) }
                .takeWhile { it >= setup }
                .map { date ->
                    val marks = byDate[date].orEmpty().associateBy { it.prayer }
                    val paused = pauseCheck.pausedPrayers(date)
                    HistoryDay(
                        date = date,
                        marks = Prayer.entries.map { markOf(marks[it], it in paused) },
                        paused = paused.size == Prayer.entries.size,
                    )
                }.toList()
        return HomeModel(
            location = location,
            timeZone = here.timeZone,
            widget = widget,
            sceneText =
                (widgetLoader.loadStatus(now) as? StatusLine.Remaining)
                    ?.let { WidgetText.NameWithRemaining(it.title, it.minutes) }
                    ?: widget.state.text,
            today = today,
            // Seri widget modelinde zaten hesaplı; ikinci kez hesaplanmaz, iki değer ayrışamaz.
            streak = widget.streak,
            card = card,
            history = history,
            todayMarks =
                byDate[today].orEmpty().associateBy { it.prayer }.let { marks ->
                    val paused = pauseCheck.pausedPrayers(today, todayTimes)
                    Prayer.entries.map { markOf(marks[it], it in paused) }
                },
            activePause = pauseCheck.periods.firstOrNull { now in it },
        )
    }

    companion object {
        /** ‹ › ile bakılabilecek en uzak gelecek gün (salt okunur). */
        const val FUTURE_DAYS = 30
    }
}

/**
 * Hangi vakitler özel hâl dönemine denk geliyor: vakit penceresi bir dönemle kesişiyorsa o vakit nötrdür. Vakitler
 * yalnızca bir dönemin yakınındaki günlerde hesaplanır (takvim uzadıkça her gün için güneş hesabı yapılmasın).
 */
private class PauseCheck(
    val periods: List<PausePeriod>,
    private val here: LocatedTimes.Located,
) {
    private val ranges =
        periods.map { p ->
            p.start
                .toLocalDateTime(
                    here.timeZone,
                ).date
                .minus(1, DateTimeUnit.DAY)..p.end.toLocalDateTime(here.timeZone).date
        }

    fun pausedPrayers(
        date: LocalDate,
        known: DailyPrayerTimes? = null,
    ): Set<Prayer> {
        if (ranges.none { date in it }) return emptySet()
        val times = known ?: here.timesFor(date)
        return prayerWindows(times)
            .filter { w -> periods.any { it.start < w.end && it.end > w.start } }
            .map { it.prayer }
            .toSet()
    }
}

/** Saf fonksiyon: bir günün kartı. [paused] özel hâle denk gelen vakitler. */
internal fun dayCard(
    times: DailyPrayerTimes,
    records: Map<Prayer, PrayerRecord>,
    now: Instant,
    today: LocalDate,
    setup: LocalDate,
    paused: Set<Prayer>,
): DayCard {
    val windows = prayerWindows(times).associateBy { it.prayer }
    val isFuture = times.date > today
    val instants = listOf(times.imsak, times.gunes, times.ogle, times.ikindi, times.aksam, times.yatsi)
    val rows =
        TimeRowKind.entries.zip(instants).map { (kind, time) ->
            val prayer = kind.prayer
            val window = prayer?.let { windows.getValue(it) }
            val record = prayer?.let { records[it] }
            val pausedHere = prayer in paused
            TimeRow(
                kind = kind,
                time = time,
                mark = prayer?.let { markOf(record, pausedHere) },
                current = times.date == today && window != null && now in window,
                action =
                    when {
                        record != null -> RowAction.UNMARK
                        window == null || isFuture || pausedHere || now < window.start -> RowAction.NONE
                        else -> RowAction.MARK
                    },
            )
        }
    return DayCard(
        date = times.date,
        isToday = times.date == today,
        isFuture = isFuture,
        canGoBack = times.date > setup,
        canGoForward = times.date < today.plus(HomeLoader.FUTURE_DAYS, DateTimeUnit.DAY),
        friday = times.date.dayOfWeek == DayOfWeek.FRIDAY,
        rows = rows,
    )
}

private fun markOf(
    record: PrayerRecord?,
    paused: Boolean,
): Mark =
    when (record?.status) {
        PrayerStatus.ON_TIME -> Mark.ON_TIME
        PrayerStatus.KAZA -> Mark.KAZA
        null -> if (paused) Mark.PAUSED else Mark.EMPTY
    }
