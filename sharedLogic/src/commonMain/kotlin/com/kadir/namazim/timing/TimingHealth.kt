package com.kadir.namazim.timing

import com.kadir.namazim.data.TimingEntry
import com.kadir.namazim.data.TimingLogRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Bir günün geçişleri: kaç tane, kaçı geç, en geç olanı kaç dakika. */
data class TimingDay(
    val date: LocalDate,
    val count: Int,
    val late: Int,
    val maxDelayMinutes: Int,
)

/** "Zamanlama sağlığı" (html/Ayar-Zamanlama): son 7 gün, yeniden eskiye; kayıt olmayan günler de listede. */
data class TimingHealth(
    val days: List<TimingDay>,
) {
    val total: Int get() = days.sumOf { it.count }
    val onTime: Int get() = total - days.sumOf { it.late }

    val status: TimingStatus
        get() =
            when {
                total == 0 -> TimingStatus.NO_DATA
                onTime * GOOD_PERCENT >= total * PERCENT -> TimingStatus.GOOD
                else -> TimingStatus.SOMETIMES_LATE
            }

    private companion object {
        /** Geçişlerin en az %95'i zamanındaysa iyi (ölçüm sapmaları ve yeniden başlatmalar için pay). */
        const val GOOD_PERCENT = 100
        const val PERCENT = 95
    }
}

enum class TimingStatus { GOOD, SOMETIMES_LATE, NO_DATA }

/**
 * Zamanlama günlüğünü özetler. "Geç" sınırı kabul kriterinden (CLAUDE.md): tam zamanlı alarm izni varken 2 dk,
 * yokken (esnek alarm penceresi) 10 dk. Gün, telefonun saat dilimine göre (günlük yereldir).
 */
class TimingHealthLoader(
    private val log: TimingLogRepository,
) {
    suspend fun load(
        now: Instant,
        timeZone: TimeZone,
        exactAlarms: Boolean,
    ): TimingHealth = summarize(recent(now), now, timeZone, exactAlarms)

    /** Son 7 günün kayıtları, yeniden eskiye (geri bildirime isteğe bağlı ek, G-131). */
    suspend fun recent(now: Instant): List<TimingEntry> = log.since(now - TimingLogRepository.RETENTION_DAYS.days)

    companion object {
        val EXACT_LIMIT: Duration = 2.minutes
        val FLEXIBLE_LIMIT: Duration = 10.minutes

        fun summarize(
            entries: List<TimingEntry>,
            now: Instant,
            timeZone: TimeZone,
            exactAlarms: Boolean,
        ): TimingHealth {
            val limit = if (exactAlarms) EXACT_LIMIT else FLEXIBLE_LIMIT
            val byDate = entries.groupBy { it.planned.toLocalDateTime(timeZone).date }
            val today = now.toLocalDateTime(timeZone).date
            val days =
                (0 until TimingLogRepository.RETENTION_DAYS).map { back ->
                    val date = today.minus(back, DateTimeUnit.DAY)
                    val list = byDate[date].orEmpty()
                    val late = list.filter { it.delay > limit }
                    TimingDay(
                        date = date,
                        count = list.size,
                        late = late.size,
                        maxDelayMinutes = late.maxOfOrNull { it.delay.inWholeMinutes.toInt() } ?: 0,
                    )
                }
            return TimingHealth(days)
        }
    }
}
