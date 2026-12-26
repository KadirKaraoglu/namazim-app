package com.kadir.namazim.location

import com.kadir.namazim.time.Coordinates
import com.kadir.namazim.time.DiyanetEngine
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * T-602 (G-222): ilçe merkeziyle hesaplanan vakitler, Diyanet'in hesap noktasıyla (DiyanetEngineTest)
 * hesaplananlardan en fazla 1 dk ayrılır. Her nokta kendisine en yakın ilçeyle karşılaştırılır.
 */
class DistrictTimesTest {
    private val engine = DiyanetEngine()
    private val tz = TimeZone.of(TURKIYE_TIME_ZONE)

    private val diyanetPoints =
        mapOf(
            "istanbul" to Coordinates(41.010, 28.970),
            "ankara" to Coordinates(39.935, 32.840),
            "van" to Coordinates(38.495, 43.379),
            "edirne" to Coordinates(41.675, 26.536),
            "trabzon" to Coordinates(41.001, 39.685),
            "antalya" to Coordinates(36.879, 30.671),
        )

    private fun minutes(
        date: LocalDate,
        point: Coordinates,
    ) = engine.timesFor(date, point, tz).let { t ->
        listOf(t.imsak, t.gunes, t.ogle, t.ikindi, t.aksam, t.yatsi).map {
            it.toLocalDateTime(tz).let { local -> local.hour * 60 + local.minute }
        }
    }

    @Test
    fun t602_ilceMerkeziHesapNoktasindanEnFazlaBirDakikaAyrilir() {
        val first = LocalDate(2027, 1, 1)
        for ((name, point) in diyanetPoints) {
            val district = assertNotNull(Districts.nearest(point)).district
            for (day in 0 until 365) {
                val date = first.plus(day, DateTimeUnit.DAY)
                minutes(date, district.coordinates).zip(minutes(date, point)).forEach { (a, b) ->
                    assertTrue(abs(a - b) <= 1, "$name (${district.displayName}) $date: ${abs(a - b)} dk fark")
                }
            }
        }
    }
}
