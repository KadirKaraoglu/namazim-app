package com.kadir.namazim.time

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class NamazDayTest {
    private val tz = TimeZone.of("Europe/Istanbul")
    private val istanbul = Coordinates(41.010, 28.970)
    private val engine = DiyanetEngine()

    private fun timesFor(date: LocalDate) = engine.timesFor(date, istanbul, tz)

    private fun local(
        date: LocalDate,
        hhmm: String,
    ) = LocalDateTime(date, LocalTime.parse(hhmm)).toInstant(tz)

    @Test
    fun imsaktanOnceOncekiNamazGunu() {
        // 10 Nisan 2027 İstanbul imsakı 05:00 civarı; 02:00 hâlâ 9 Nisan'ın yatsısı.
        val now = local(LocalDate(2027, 4, 10), "02:00")
        assertEquals(LocalDate(2027, 4, 9), namazDayFor(now, tz, ::timesFor).date)
    }

    @Test
    fun imsaktanSonraAyniGun() {
        val date = LocalDate(2027, 4, 10)
        val imsak = timesFor(date).imsak
        assertEquals(date, namazDayFor(imsak, tz, ::timesFor).date)
        assertEquals(date, namazDayFor(local(date, "23:59"), tz, ::timesFor).date)
    }
}
