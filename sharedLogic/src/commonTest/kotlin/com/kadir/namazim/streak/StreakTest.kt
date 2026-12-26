package com.kadir.namazim.streak

import com.kadir.namazim.Prayer
import com.kadir.namazim.data.PrayerRecord
import com.kadir.namazim.data.PrayerStatus
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class StreakTest {
    private val start = LocalDate(2027, 4, 1)

    /** Gün i'nin bitişi: başlangıçtan i+1 gün sonra (sade bir zaman çizgisi). */
    private val t0 = Instant.parse("2027-04-01T02:00:00Z")

    private fun end(i: Int) = t0 + (i + 1).days

    /** [counts] her gün için o gün içinde işaretlenen vakit sayısı; [paused] ara ver günleri. */
    private fun days(
        counts: List<Int>,
        paused: Set<Int> = emptySet(),
        lateMarks: Map<Int, Int> = emptyMap(),
    ): List<StreakDay> =
        counts.mapIndexed { i, n ->
            val date = LocalDate.fromEpochDays(start.toEpochDays() + i)
            val inDay = Prayer.entries.take(n).map { PrayerRecord(date, it, PrayerStatus.ON_TIME, end(i) - 2.hours) }
            // Sonradan (gün bittikten sonra) yapılan kaza işaretleri.
            val late =
                Prayer.entries.drop(n).take(lateMarks[i] ?: 0).map {
                    PrayerRecord(date, it, PrayerStatus.KAZA, end(i) + 3.days)
                }
            StreakDay(date, end(i), inDay + late, i in paused)
        }

    private fun summary(
        days: List<StreakDay>,
        now: Instant = end(days.size - 1) - 1.hours,
        min: Int = 3,
    ) = streakSummary(days, now, StreakConfig(min))

    @Test
    fun t201_ucGunArtArda() {
        val s = summary(days(listOf(3, 4, 5)))
        assertEquals(3, s.current)
        assertTrue(s.todayMet)
    }

    @Test
    fun t202_sinirTutmayanGunSeriyiSifirlar() {
        // Gün 2 bitti ve 2/5; bugün (gün 3) 3/5.
        assertEquals(1, summary(days(listOf(3, 3, 2, 3))).current)
        assertEquals(DayStatus.BROKEN, dayStatus(days(listOf(2))[0], end(0), StreakConfig()))
    }

    @Test
    fun t203_esik1den5e() {
        val data = listOf(1, 2, 3, 4, 5)
        assertEquals(listOf(5, 4, 3, 2, 1), (1..5).map { summary(days(data), min = it).current })
    }

    @Test
    fun t205_ayniGunKazaSayilir() {
        val date = start
        val records =
            listOf(
                PrayerRecord(date, Prayer.SABAH, PrayerStatus.KAZA, end(0) - 1.hours),
                PrayerRecord(date, Prayer.OGLE, PrayerStatus.ON_TIME, end(0) - 5.hours),
                PrayerRecord(date, Prayer.IKINDI, PrayerStatus.KAZA, end(0) - 1.hours),
            )
        assertEquals(DayStatus.MET, dayStatus(StreakDay(date, end(0), records, false), end(0), StreakConfig()))
    }

    @Test
    fun t206_gecmiseSonradanKazaKirikSeriyiGetirmez() {
        // Gün 1: gün içinde 2, sonradan 3 kaza daha (toplam 5) → yine kırık.
        val s = summary(days(listOf(3, 2, 3), lateMarks = mapOf(1 to 3)))
        assertEquals(1, s.current)
    }

    @Test
    fun t207_araVerGunlerindeSeriDonar() {
        // 3 MET, 2 ara ver günü (işaretsiz), 2 MET → 5; ara ver kırmaz, artırmaz.
        val s = summary(days(listOf(3, 3, 3, 0, 0, 3, 3), paused = setOf(3, 4)))
        assertEquals(5, s.current)
        // Ara ver günü işaret olsa da donar (ne artar ne kırılır).
        assertEquals(2, summary(days(listOf(3, 3, 3), paused = setOf(1))).current)
    }

    @Test
    fun t208_bugunBitmedenKirilmaz() {
        // Bugün 1/5 ve gün sürüyor: seri dünkü değerde, bugün bekliyor.
        val s = summary(days(listOf(3, 3, 1)))
        assertEquals(2, s.current)
        assertFalse(s.todayMet)
        assertEquals(1, s.todayCount)
        assertEquals(3, s.ifTodayMet)
        // Bugün bitince kırılır.
        assertEquals(0, summary(days(listOf(3, 3, 1)), now = end(2)).current)
    }

    @Test
    fun t209_enUzunSeriKorunur() {
        val s = summary(days(listOf(3, 3, 3, 3, 0, 3, 3)))
        assertEquals(2, s.current)
        assertEquals(4, s.longest)
    }

    @Test
    fun bosGecmis() {
        val s = streakSummary(emptyList(), t0, StreakConfig())
        assertEquals(StreakSummary(0, 0, 0, false, 1), s)
    }

    @Test
    fun donumNoktalari() {
        assertEquals(
            listOf(10, 20, 30, 50, 100, 150, 200, 250),
            (1..260).filter(::isMilestone),
        )
    }

    @Test
    fun gecersizHosgoruReddedilir() {
        assertFailsWith<IllegalArgumentException> { StreakConfig(0) }
        assertFailsWith<IllegalArgumentException> { StreakConfig(6) }
    }
}
