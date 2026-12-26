package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import com.kadir.namazim.time.DailyPrayerTimes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Bir vaktin girişi ve bitişi. Bitiş, sonraki vaktin girişidir; yatsıda ertesi imsak. */
data class PrayerWindow(
    val prayer: Prayer,
    val start: Instant,
    val end: Instant,
) {
    operator fun contains(instant: Instant): Boolean = instant >= start && instant < end
}

/** Bir vaktin bir aşaması: başlangıç dahil, bitiş hariç (T-103). [stage] 1..4. */
data class StageSegment(
    val prayer: Prayer,
    val stage: Int,
    val start: Instant,
    val end: Instant,
)

/**
 * Bir namaz gününün (imsak → ertesi imsak) aşama planı. Uzunluğu sıfır olan aşamalar yer almaz.
 * Güneş → öğle arası bekleme hâlidir, hiçbir aşamaya ait değildir.
 */
data class DayPlan(
    val times: DailyPrayerTimes,
    val segments: List<StageSegment>,
) {
    val windows: List<PrayerWindow> = prayerWindows(times)

    /**
     * Aşama geçiş anları: her aşamanın başı ve bekleme hâlinin başı (güneş). Kalan sürenin görünmeye
     * başladığı an ve dakika güncellemeleri burada değildir; alarm planlayıcı onları ayrıca kurar.
     */
    val transitions: List<Instant>
        get() = (segments.map { it.start } + times.gunes).distinct().sorted()

    /** [instant] anındaki aşama; bekleme hâlinde ya da gün dışında `null`. */
    fun segmentAt(instant: Instant): StageSegment? = segments.lastOrNull { it.start <= instant && instant < it.end }
}

fun prayerWindows(times: DailyPrayerTimes): List<PrayerWindow> =
    listOf(
        PrayerWindow(Prayer.SABAH, times.imsak, times.gunes),
        PrayerWindow(Prayer.OGLE, times.ogle, times.ikindi),
        PrayerWindow(Prayer.IKINDI, times.ikindi, times.aksam),
        PrayerWindow(Prayer.AKSAM, times.aksam, times.yatsi),
        PrayerWindow(Prayer.YATSI, times.yatsi, times.ertesiImsak),
    )

/**
 * Günün aşama planı (G-068, G-082, G-083). Saf fonksiyon: aynı girdiye her zaman aynı plan.
 * [timeZone] yalnızca yatsıdaki saat olarak gece yarısını ([Midnight.Clock]) bulmak için kullanılır.
 */
fun planDay(
    times: DailyPrayerTimes,
    config: StageConfig,
    timeZone: TimeZone,
): DayPlan {
    val segments =
        prayerWindows(times).flatMap { window ->
            val midnight = if (window.prayer == Prayer.YATSI) yatsiMidnight(times, config, timeZone) else null
            segmentsFor(window, config.thresholdsFor(window.prayer), midnight)
        }
    return DayPlan(times, segments)
}

/**
 * Yatsıda kullanılacak gece yarısı; kural uygulanamıyorsa (gece yarısı yatsıdan önce, yatsıya çok yakın
 * ya da imsaktan sonra) `null` ve normal yarılama kullanılır (G-064, T-122, T-123).
 */
internal fun yatsiMidnight(
    times: DailyPrayerTimes,
    config: StageConfig,
    timeZone: TimeZone,
): Instant? {
    val midnight =
        when (val m = config.yatsiMidnight) {
            is Midnight.Islamic -> times.aksam + (times.ertesiImsak - times.aksam) / 2
            is Midnight.Clock -> {
                // Öğleden önceki saat (00:00, 00:30…) ertesi takvim gününe, sonrakiler (23:30…) aynı güne düşer.
                val date = if (m.time.hour < NOON_HOUR) times.date.plus(1, DateTimeUnit.DAY) else times.date
                LocalDateTime(date, m.time).toInstant(timeZone)
            }
        }
    val tooEarly = midnight < times.yatsi + config.yatsiMidnightMinGapMinutes.minutes
    return if (tooEarly || midnight >= times.ertesiImsak) null else midnight
}

/**
 * Bir vaktin 1–4. aşamaları. Her aşama, kendi başlangıcı ile sonraki aşamaların en erkeni arasında sürer:
 * eşikler sırasız düşerse geride kalan aşama atlanır, sıfır uzunlukta aşama üretilmez (T-110, T-111).
 */
private fun segmentsFor(
    window: PrayerWindow,
    thresholds: StageThresholds,
    midnight: Instant?,
): List<StageSegment> {
    // Yatsıda aşama 1–3 gece yarısına kadarki süreye yayılır, aşama 4 gece yarısında başlar (G-083).
    val earlyEnd = midnight ?: window.end
    val starts =
        listOf(
            window.start,
            thresholds.stage2Start.instantIn(window.start, earlyEnd),
            thresholds.stage3Start.instantIn(window.start, earlyEnd),
            midnight ?: thresholds.stage4Start.instantIn(window.start, window.end),
        )
    val effective = starts.indices.map { i -> starts.subList(i, starts.size).min() }
    return effective.indices.mapNotNull { i ->
        val start = effective[i]
        val end = effective.getOrElse(i + 1) { window.end }
        if (start < end) StageSegment(window.prayer, i + 1, start, end) else null
    }
}

/** Eşiğin [start, end] aralığındaki anı; tam saniyeye aşağı yuvarlanır ki plan ile anlık hesap aynı olsun (T-105). */
internal fun Threshold.instantIn(
    start: Instant,
    end: Instant,
): Instant {
    val raw =
        when (this) {
            is Threshold.Fraction -> start + (end - start) * value
            is Threshold.MinutesBeforeEnd -> end - value.minutes
        }
    return Instant.fromEpochSeconds(raw.epochSeconds).coerceIn(start, end)
}

private const val NOON_HOUR = 12
