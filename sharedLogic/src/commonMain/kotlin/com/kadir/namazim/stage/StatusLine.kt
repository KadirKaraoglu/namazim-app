package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import com.kadir.namazim.time.DailyPrayerTimes
import kotlin.math.ceil
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Bildirim çubuğundaki vakit satırı (G-231). Widget'tan farklı olarak kalan süre vaktin tamamında görünür;
 * yine dakikadır, yukarı yuvarlanır, saniye yoktur. Metni platform kaynak dosyasından alır.
 */
sealed interface StatusLine {
    /** Vakit içinde, kılınmamış: "Öğle · 1 sa 20 dk". */
    data class Remaining(
        val title: PrayerTitle,
        val minutes: Int,
    ) : StatusLine

    /** Vakit içinde kılındı: "Allah kabul etsin" ve sıradaki vaktin girişi. */
    data class Prayed(
        val next: PrayerTitle,
        val nextAt: Instant,
    ) : StatusLine

    /** Güneş → öğle arası (G-062): sıradaki vaktin girişi. */
    data class Waiting(
        val next: PrayerTitle,
        val nextAt: Instant,
    ) : StatusLine
}

/**
 * Saf fonksiyon: [now] anındaki satır. Özel hâlde `null` (satır gösterilmez, G-231).
 *
 * @param times [now] anını içeren namaz günü.
 * @param marks O namaz gününün kılındı işaretleri; vakit bittikten sonraki işaret (kaza) satırı etkilemez.
 */
fun statusLine(
    now: Instant,
    times: DailyPrayerTimes,
    marks: Map<Prayer, Instant>,
    paused: Boolean,
): StatusLine? {
    require(now >= times.imsak && now < times.ertesiImsak) { "$now, ${times.date} namaz gününde değil" }
    val windows = prayerWindows(times)
    val index = windows.indexOfFirst { now in it }
    val window = windows.getOrNull(index)
    val prayed = window != null && marks[window.prayer]?.let { it >= window.start && it < window.end } == true
    return when {
        paused -> null
        window == null -> StatusLine.Waiting(titleOf(Prayer.OGLE, times), times.ogle)
        !prayed -> StatusLine.Remaining(titleOf(window.prayer, times), remainingWholeMinutes(now, window))
        // Yatsıdan sonra sıradaki vakit ertesi günün sabahıdır; girişi bu günün bitişi (ertesi imsak).
        else ->
            windows.getOrNull(index + 1)?.let { StatusLine.Prayed(titleOf(it.prayer, times), it.start) }
                ?: StatusLine.Prayed(PrayerTitle.SABAH, times.ertesiImsak)
    }
}

/**
 * Satırın kendi kendine değişeceği bir sonraki an: yalnızca kalan süre bir dakika azalınca. Vakit girişi,
 * bitişi ve özel hâlin sonu zaten geçiş alarmlarıdır; `null` ise satır bir sonraki geçişe kadar sabittir.
 */
fun nextStatusTick(
    now: Instant,
    times: DailyPrayerTimes,
    marks: Map<Prayer, Instant>,
    paused: Boolean,
): Instant? {
    val line = statusLine(now, times, marks, paused) as? StatusLine.Remaining ?: return null
    val window = prayerWindows(times).first { now in it }
    // Gösterilen değer m iken (m - 1)'e [bitiş - (m - 1) dk] anında düşer; son dakikanın sonu bitiştir.
    return (window.end - (line.minutes - 1).minutes).takeIf { it > now && it < window.end }
}

/** Bir namaz günü ve o günün kılındı işaretleri. */
data class MarkedDay(
    val times: DailyPrayerTimes,
    val marks: Map<Prayer, Instant>,
)

/**
 * "Kaydırınca gitsin" (G-232): [dismissedAt] anında kaydırılan satırın geri geleceği an. Bu, kaydırmadan sonraki
 * ilk vaktin kalan süresinin widget'ta görünmeye başladığı andır (bitişe `remainingVisibleBefore` kala; vakit
 * daha kısaysa girişi). O ana kadar kılınmış vakit atlanır, satır bir sonraki vakti bekler. Geri gelen satır
 * kılınsa da vakit çıksa da yeniden kaydırılana kadar durur.
 *
 * @param days Sıralı namaz günleri (önceki gün, bugün, yarın); hiçbirinde uygun an yoksa `null`.
 */
fun statusReturnAt(
    dismissedAt: Instant,
    days: List<MarkedDay>,
    config: StageConfig,
): Instant? =
    days.firstNotNullOfOrNull { day ->
        prayerWindows(day.times).firstNotNullOfOrNull { window ->
            val at = maxOf(window.start, window.end - config.remainingVisibleBeforeFor(window.prayer).minutes)
            val prayedBefore = day.marks[window.prayer]?.let { it >= window.start && it < at } == true
            at.takeIf { it > dismissedAt && !prayedBefore }
        }
    }

/** Kalan süre (G-060 kuralı, eşiksiz): dakikaya yukarı yuvarlanır, hiçbir zaman 0 olmaz. */
internal fun remainingWholeMinutes(
    now: Instant,
    window: PrayerWindow,
): Int {
    val left = window.end - now
    return ceil(left.inWholeMilliseconds / 1.minutes.inWholeMilliseconds.toDouble()).toInt().coerceAtLeast(1)
}
