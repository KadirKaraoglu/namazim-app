package com.kadir.namazim.streak

import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.PauseRepository
import com.kadir.namazim.data.PrayerRecordRepository
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.stage.TapAction
import com.kadir.namazim.stage.WidgetState
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** Depodan seri özeti: kurulum gününden bugüne her namaz günü (CLAUDE.md, "Seri"). */
class StreakCalculator(
    private val located: LocatedTimes,
    private val settings: SettingsRepository,
    private val records: PrayerRecordRepository,
    private val pauses: PauseRepository,
) {
    /** Konum seçilmemişse `null`. */
    suspend fun summary(now: Instant): StreakSummary? {
        val here = located.current() ?: return null
        val userSettings = settings.current()
        val today = here.namazDay(now)
        // Takvim ve seri kurulum gününden başlar (G-115); kurulum günü yoksa bugünden.
        val first = minOf(userSettings.setupDate ?: today.date, today.date)
        val byDate = records.recordsBetween(first, today.date).groupBy { it.date }
        val pausePeriods = pauses.pauses()
        val days =
            (first.toEpochDays()..today.date.toEpochDays()).map { epochDay ->
                val date = LocalDate.fromEpochDays(epochDay)
                val times = if (date == today.date) today else here.timesFor(date)
                StreakDay(
                    date = date,
                    end = times.ertesiImsak,
                    records = byDate[date].orEmpty(),
                    paused = pausePeriods.any { it.start < times.ertesiImsak && it.end > times.imsak },
                )
            }
        return streakSummary(days, now, StreakConfig(userSettings.minPrayersPerDay))
    }
}

/**
 * Bu widget dokunuşu bir dönüm noktası mı (G-217): dokunuş işaretleme yapacak, bugün henüz sınır tutmamış,
 * bu işaretle tutacak ve seri böylece bir dönüm noktasına ulaşacaksa.
 */
fun celebratesOnTap(
    state: WidgetState,
    streak: StreakSummary,
    config: StreakConfig,
): Boolean =
    state.tapAction == TapAction.MARK_PRAYED &&
        !streak.todayMet &&
        streak.todayCount + 1 >= config.minPrayersPerDay &&
        isMilestone(streak.ifTodayMet)
