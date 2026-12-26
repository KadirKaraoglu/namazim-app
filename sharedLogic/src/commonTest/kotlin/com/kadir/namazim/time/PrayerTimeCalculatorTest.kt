package com.kadir.namazim.time

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class PrayerTimeCalculatorTest {
    private val calculator = PrayerTimeCalculator()
    private val istanbul = Coordinates(41.010, 28.970)
    private val tz = TimeZone.of("Europe/Istanbul")
    private val date = LocalDate(2027, 4, 10)

    @Test
    fun diyanetVarsayilanYontem() {
        assertEquals(DiyanetEngine().timesFor(date, istanbul, tz), calculator.timesFor(date, istanbul, tz))
    }

    @Test
    fun digerYontemlerHerYontemSiraliVeTanimli() {
        val others = CalculationMethod.entries - CalculationMethod.DIYANET
        for (method in others) {
            for (point in listOf(
                istanbul,
                Coordinates(52.52, 13.405),
                Coordinates(59.91, 10.75),
                Coordinates(21.42, 39.83),
            )) {
                for (d in listOf(LocalDate(2027, 1, 15), LocalDate(2027, 6, 21))) {
                    val t = calculator.timesFor(d, point, tz, CalculationSettings(method = method))
                    assertTrue(t.all.zipWithNext().all { (a, b) -> a < b }, "$method $point $d: ${t.all}")
                }
            }
        }
    }

    @Test
    fun digerYontemlerdeDuzeltmeUygulanir() {
        val base = calculator.timesFor(date, istanbul, tz, CalculationSettings(CalculationMethod.MUSLIM_WORLD_LEAGUE))
        val adjusted =
            calculator.timesFor(
                date,
                istanbul,
                tz,
                CalculationSettings(CalculationMethod.MUSLIM_WORLD_LEAGUE, MinuteAdjustments(aksam = -2)),
            )
        assertEquals(base.aksam - 2.minutes, adjusted.aksam)
        assertEquals(base.ogle, adjusted.ogle)
    }

    @Test
    fun yatsininBitisiErtesiImsakDigerYontemlerde() {
        val s = CalculationSettings(CalculationMethod.ISNA)
        val today = calculator.timesFor(date, istanbul, tz, s)
        val tomorrow = calculator.timesFor(LocalDate(2027, 4, 11), istanbul, tz, s)
        assertEquals(tomorrow.imsak, today.ertesiImsak)
        assertEquals(LocalDate(2027, 4, 11), today.ertesiImsak.toLocalDateTime(tz).date)
    }
}
