package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import com.kadir.namazim.time.DailyPrayerTimes
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Widget'ın bir sonraki güncellemeleri (CLAUDE.md, "Android widget davranışı"; G-061, G-098, G-099).
 *
 * @property transition Bir sonraki görünüm değişimi: aşama geçişi, bekleme hâlinin başı, ara verin bitişi.
 *   Cihazı uyandıran tam zamanlı alarmla kurulur.
 * @property minuteTick Kalan sürenin görünmeye başladığı ya da değiştiği bir sonraki an. Cihazı uyandırmayan
 *   alarmla kurulur; ekran kapalıyken beklenir. Kalan süre görünmüyorsa ve görünmeyecekse `null`.
 */
data class UpdateTimes(
    val transition: Instant?,
    val minuteTick: Instant?,
)

/**
 * Saf fonksiyon: [now] anından sonraki güncelleme anları.
 *
 * @param today [now] anını içeren namaz günü.
 * @param tomorrow Ertesi namaz günü (plan her zaman bugün + yarın için hazır, G-099).
 * @param marks Bugünün kılındı işaretleri.
 * @param pauseEnd Açık ara ver döneminin bitişi; o anda widget normale döner.
 */
@Suppress("LongParameterList")
fun nextUpdateTimes(
    now: Instant,
    today: DailyPrayerTimes,
    tomorrow: DailyPrayerTimes,
    marks: Map<Prayer, Instant>,
    pauseEnd: Instant?,
    config: StageConfig,
    timeZone: TimeZone,
): UpdateTimes {
    val paused = pauseEnd != null && pauseEnd > now
    val days = listOf(today, tomorrow)
    // Vakit girişleri ve bekleme hâlinin başı her zaman görünümü değiştirir (sahne ve vakit adı).
    val windowStarts = days.flatMap { day -> prayerWindows(day).map { it.start } + day.gunes }
    // Aşama 2–4 sınırları yalnızca görünüm gerçekten değişecekse: ara verde ve kılınmış vakitte widget sabittir;
    // o sınırlarda cihazı uyandırmak gereksiz pil harcar.
    val pausedUntil = pauseEnd?.takeIf { paused }
    val prayedWindow =
        prayerWindows(today).firstOrNull { now in it }?.takeIf { w ->
            marks[w.prayer]?.let { it >= w.start && it < w.end } == true
        }
    val stageStarts =
        days
            .flatMap { planDay(it, config, timeZone).segments }
            .filterNot { seg -> pausedUntil != null && seg.start < pausedUntil }
            .filterNot { seg ->
                prayedWindow != null &&
                    seg.prayer == prayedWindow.prayer &&
                    seg.start < prayedWindow.end
            }.map { it.start }
    val transition = (windowStarts + stageStarts + listOfNotNull(pauseEnd)).filter { it > now }.minOrNull()
    return UpdateTimes(transition, nextMinuteTick(now, today, marks, paused, config, timeZone))
}

/** Kalan sürenin bir sonraki değişim anı; G-060: dakikaya yukarı yuvarlanmış değer bir azalınca. */
private fun nextMinuteTick(
    now: Instant,
    today: DailyPrayerTimes,
    marks: Map<Prayer, Instant>,
    paused: Boolean,
    config: StageConfig,
    timeZone: TimeZone,
): Instant? {
    val state = widgetState(now, today, marks, paused, config, timeZone)
    if (state.mode != WidgetMode.ACTIVE) return null
    val window = prayerWindows(today).first { now in it }
    val step = config.remainingStepMinutes.minutes
    val text = state.text
    val tick =
        if (text is WidgetText.NameWithRemaining) {
            // Gösterilen değer m iken, değer (m - adım)'a [bitiş - (m - adım) dk] anında düşer. Adım son
            // dakikayı aşarsa son dakikaya ("1 dk") kırpılır.
            minOf(window.end - (text.minutes.minutes - step), window.end - 1.minutes)
        } else {
            window.end - config.remainingVisibleBeforeFor(window.prayer).minutes
        }
    // Bitişin kendisi bir aşama geçişidir; orada uyanan alarm zaten günceller.
    return tick.takeIf { it > now && it < window.end }
}
