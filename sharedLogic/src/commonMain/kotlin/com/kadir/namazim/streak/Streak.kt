package com.kadir.namazim.streak

import com.kadir.namazim.data.PrayerRecord
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** Seri ayarları (CLAUDE.md, "Seri"). Varsayılanlar kesin değil. */
data class StreakConfig(
    /** Hoşgörü sınırı (G-020, G-021): günün seriyi sürdürmesi için gereken vakit sayısı, 1..5. Hedef değildir. */
    val minPrayersPerDay: Int = DEFAULT_MIN,
) {
    init {
        require(minPrayersPerDay in RANGE) { "minPrayersPerDay 1..5 olmalı: $minPrayersPerDay" }
    }

    companion object {
        const val DEFAULT_MIN = 3
        val RANGE = 1..5
    }
}

/** Bir namaz gününün seri hesabındaki girdisi. */
data class StreakDay(
    val date: LocalDate,
    /** Namaz gününün bitişi (ertesi imsak). Bu andan sonra yapılan işaretler o günün serisine sayılmaz (G-023). */
    val end: Instant,
    val records: List<PrayerRecord>,
    /** Gün, bir ara ver (özel hâl) dönemiyle kesişiyor mu (G-024). */
    val paused: Boolean,
)

enum class DayStatus {
    /** Hoşgörü sınırı tuttu: seri sürer. */
    MET,

    /** Ara ver (özel hâl) günü: seri donar, ne artar ne kırılır (G-024); o gün işaret olsa da. */
    FROZEN,

    /** Sınır tutmadı: seri sessizce sıfırlanır (mesaj, olay yok). */
    BROKEN,

    /** Bugün, henüz bitmedi ve sınır henüz tutmadı: seriyi kırmaz (T-208). */
    PENDING,
}

/** Seri özeti: widget'lar, uygulama ve dönüm noktası için. */
data class StreakSummary(
    /** Şu anki seri (bugün sınır tuttuysa bugün dahil). */
    val current: Int,
    val longest: Int,
    /** Bugün (namaz günü) seriye sayılan işaret sayısı. */
    val todayCount: Int,
    val todayMet: Boolean,
    /** Bugün sınır tutarsa serinin olacağı değer (dönüm noktası için). */
    val ifTodayMet: Int,
)

/** Günün durumu. Sayılan işaret: o namaz günü bitmeden yapılmış (vaktinde ya da aynı gün kaza). */
fun dayStatus(
    day: StreakDay,
    now: Instant,
    config: StreakConfig,
): DayStatus =
    when {
        day.paused -> DayStatus.FROZEN
        countedMarks(day) >= config.minPrayersPerDay -> DayStatus.MET
        now < day.end -> DayStatus.PENDING
        else -> DayStatus.BROKEN
    }

/**
 * Saf fonksiyon: kurulum gününden bugüne kronolojik [days] (sonuncusu bugün) için seri özeti
 * (G-020..G-024, T-201..T-210).
 */
fun streakSummary(
    days: List<StreakDay>,
    now: Instant,
    config: StreakConfig,
): StreakSummary {
    val statuses = days.map { dayStatus(it, now, config) }
    var run = 0
    var longest = 0
    for (status in statuses) {
        when (status) {
            DayStatus.MET -> run++
            DayStatus.BROKEN -> run = 0
            DayStatus.FROZEN, DayStatus.PENDING -> Unit
        }
        longest = maxOf(longest, run)
    }
    val today = days.lastOrNull()
    val todayMet = statuses.lastOrNull() == DayStatus.MET
    return StreakSummary(
        current = run,
        longest = longest,
        todayCount = today?.let(::countedMarks) ?: 0,
        todayMet = todayMet,
        ifTodayMet = if (todayMet) run else run + 1,
    )
}

/**
 * Dönüm noktası (G-217): 10, 20, 30, 50, 100 ve sonra her 50 gün.
 */
fun isMilestone(streak: Int): Boolean = streak in EARLY_MILESTONES || (streak >= HUNDRED && streak % FIFTY == 0)

private fun countedMarks(day: StreakDay): Int = day.records.count { it.markedAt < day.end }

private val EARLY_MILESTONES = setOf(10, 20, 30, 50)
private const val HUNDRED = 100
private const val FIFTY = 50
