package com.kadir.namazim.timing

import com.kadir.namazim.data.TimingEntry
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class TimingHealthTest {
    private val tz = TimeZone.of("Europe/Istanbul")
    private val now = LocalDateTime(2027, 4, 9, 20, 0).toInstant(tz)

    private fun entry(
        day: Int,
        hour: Int,
        delaySeconds: Int,
    ): TimingEntry {
        val planned = LocalDateTime(2027, 4, day, hour, 0).toInstant(tz)
        return TimingEntry(planned, planned + delaySeconds.seconds)
    }

    @Test
    fun yediGunYenidenEskiyeKayitsizGunlerDeVar() {
        val health = TimingHealthLoader.summarize(listOf(entry(9, 12, 5), entry(7, 13, 3)), now, tz, exactAlarms = true)
        assertEquals(7, health.days.size)
        assertEquals(LocalDate(2027, 4, 9), health.days.first().date)
        assertEquals(LocalDate(2027, 4, 3), health.days.last().date)
        assertEquals(listOf(1, 0, 1, 0, 0, 0, 0), health.days.map { it.count })
        assertEquals(TimingStatus.GOOD, health.status)
    }

    @Test
    fun gecSiniriAlarmIznineGore() {
        val entries = listOf(entry(9, 12, 5 * 60), entry(9, 13, 30))
        val exact = TimingHealthLoader.summarize(entries, now, tz, exactAlarms = true)
        assertEquals(1, exact.days.first().late, "İzin varken 2 dk'yı geçen geç")
        assertEquals(5, exact.days.first().maxDelayMinutes)
        val flexible = TimingHealthLoader.summarize(entries, now, tz, exactAlarms = false)
        assertEquals(0, flexible.days.first().late, "İzin yokken 10 dk'ya kadar zamanında")
    }

    @Test
    fun durum() {
        assertEquals(TimingStatus.NO_DATA, TimingHealthLoader.summarize(emptyList(), now, tz, true).status)
        // 20 geçişten 1'i geç: %95 → iyi; 2'si geç: bazen geç.
        val oneLate = (0 until 19).map { entry(9, 1 + it % 18, 10) } + entry(8, 12, 12 * 60)
        assertEquals(TimingStatus.GOOD, TimingHealthLoader.summarize(oneLate, now, tz, true).status)
        val twoLate = oneLate.drop(1) + entry(8, 13, 12 * 60)
        assertEquals(TimingStatus.SOMETIMES_LATE, TimingHealthLoader.summarize(twoLate, now, tz, true).status)
        assertEquals(19, TimingHealthLoader.summarize(oneLate, now, tz, true).onTime)
    }
}
