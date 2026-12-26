package com.kadir.namazim.time

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Instant

class DiyanetEngineTest {
    private val engine = DiyanetEngine()
    private val istanbulTz = TimeZone.of("Europe/Istanbul")
    private val berlinTz = TimeZone.of("Europe/Berlin")

    /**
     * Diyanet bölge noktaları. Diyanet koordinat yayımlamaz; bu değerler Diyanet'in 2026-27
     * tablolarına en iyi uyan noktalardır (docs/adr/ADR-001-vakit-hesaplama.md).
     */
    private val regions =
        mapOf(
            "istanbul" to Coordinates(41.010, 28.970),
            "ankara" to Coordinates(39.935, 32.840),
            "van" to Coordinates(38.495, 43.379),
            "edirne" to Coordinates(41.675, 26.536),
            "trabzon" to Coordinates(41.001, 39.685),
            "antalya" to Coordinates(36.879, 30.671),
        )
    private val berlin = Coordinates(52.520, 13.405)

    private fun Instant.localMinutes(tz: TimeZone): Int = toLocalDateTime(tz).let { it.hour * 60 + it.minute }

    private fun DailyPrayerTimes.sixLocal(tz: TimeZone) =
        listOf(imsak, gunes, ogle, ikindi, aksam, yatsi).map {
            it.localMinutes(tz)
        }

    /**
     * Regresyon: beklenen saatler motorun kendi çıktısıdır, Diyanet tablosu değildir. Diyanet'le karşılaştırma
     * (6 şehir × 396 gün) ayrıca yapıldı; tablolar bu depoda dağıtılmaz (ADR-001, "Doğrulama sonucu").
     */
    @Test
    fun t001_turkiyeRegresyon() {
        val computed =
            regions.flatMap { (name, point) ->
                listOf(1, 4, 7, 10).map { month ->
                    val six = engine.timesFor(LocalDate(2027, month, 15), point, istanbulTz).sixLocal(istanbulTz)
                    "$name $month " + six.joinToString(" ") { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }
                }
            }
        assertEquals(EXPECTED.trimIndent(), computed.joinToString("\n"))
    }

    @Test
    fun t003_yuvarlamaEnYakinDakika() {
        val point = regions.getValue("istanbul")
        val date = LocalDate(2027, 3, 1)
        val raw = engine.rawUtMinutes(date, point)
        val times = engine.timesFor(date, point, TimeZone.UTC)
        val six = listOf(times.imsak, times.gunes, times.ogle, times.ikindi, times.aksam, times.yatsi)
        raw.zip(six).forEach { (r, t) -> assertEquals(floor(r + 0.5).toInt(), t.localMinutes(TimeZone.UTC)) }
    }

    @Test
    fun t004_duzeltmeYalnizcaOVakti() {
        val point = regions.getValue("ankara")
        val date = LocalDate(2027, 5, 10)
        val base = engine.timesFor(date, point, istanbulTz).sixLocal(istanbulTz)
        val adjusted =
            engine
                .timesFor(date, point, istanbulTz, CalculationSettings(adjustments = MinuteAdjustments(ogle = 3)))
                .sixLocal(istanbulTz)
        assertEquals(base.mapIndexed { i, m -> if (i == 2) m + 3 else m }, adjusted)
    }

    @Test
    fun t005_duzeltmeSinirlari() {
        MinuteAdjustments(imsak = -30, yatsi = 30)
        assertFailsWith<IllegalArgumentException> { MinuteAdjustments(ogle = 31) }
        assertFailsWith<IllegalArgumentException> { MinuteAdjustments(aksam = -31) }
    }

    @Test
    fun t006_yatsininBitisiErtesiImsak() {
        val point = regions.getValue("van")
        val date = LocalDate(2027, 1, 31)
        val today = engine.timesFor(date, point, istanbulTz)
        val tomorrow = engine.timesFor(LocalDate(2027, 2, 1), point, istanbulTz)
        assertEquals(tomorrow.imsak, today.ertesiImsak)
    }

    @Test
    fun t007_yuksekEnlemHataYok() {
        val oslo = Coordinates(59.91, 10.75)
        val times = engine.timesFor(LocalDate(2027, 6, 21), oslo, TimeZone.of("Europe/Oslo"))
        assertSorted(times)
    }

    @Test
    fun t008_vakitlerHerGunSirali() {
        val first = LocalDate(2027, 1, 1)
        for (day in 0 until 365) {
            val date = first.plus(day, DateTimeUnit.DAY)
            for ((name, point) in regions) assertSorted(engine.timesFor(date, point, istanbulTz), "$name $date")
            assertSorted(engine.timesFor(date, berlin, berlinTz), "berlin $date")
        }
    }

    @Test
    fun t009_yazSaatiGecisGunu() {
        // Yaz saatine geçiş (28 Mart) ve kış saatine dönüş (31 Ekim): öğle yerel saatte bir saat kayar.
        fun noon(date: LocalDate) = engine.timesFor(date, berlin, berlinTz).sixLocal(berlinTz)[2]
        val spring = noon(LocalDate(2027, 3, 28)) - noon(LocalDate(2027, 3, 27))
        val autumn = noon(LocalDate(2027, 10, 31)) - noon(LocalDate(2027, 10, 30))
        assertTrue(abs(spring - 60) <= 1, "bahar: $spring dk")
        assertTrue(abs(autumn + 60) <= 1, "güz: $autumn dk")
    }

    @Test
    fun yalnizcaDiyanetYontemi() {
        assertFailsWith<IllegalArgumentException> {
            engine.timesFor(
                LocalDate(2027, 1, 1),
                regions.getValue("istanbul"),
                istanbulTz,
                CalculationSettings(method = CalculationMethod.ISNA),
            )
        }
    }

    private fun assertSorted(
        t: DailyPrayerTimes,
        label: String = "",
    ) {
        assertTrue(t.all.zipWithNext().all { (a, b) -> a < b }, "Vakitler sıralı değil $label: ${t.all}")
    }

    private companion object {
        const val EXPECTED = """
            istanbul 1 6:50 8:20 13:18 15:44 18:06 19:31
            istanbul 4 4:47 6:19 13:09 16:52 19:50 21:15
            istanbul 7 3:43 5:37 13:15 17:13 20:43 22:28
            istanbul 10 5:44 7:08 12:55 16:00 18:32 19:51
            ankara 1 6:33 8:02 13:03 15:32 17:54 19:17
            ankara 4 4:35 6:05 12:54 16:35 19:33 20:56
            ankara 7 3:35 5:25 13:00 16:56 20:24 22:06
            ankara 10 5:28 6:51 12:40 15:46 18:18 19:35
            van 1 5:49 7:16 12:21 14:54 17:16 18:37
            van 4 3:57 5:24 12:12 15:52 18:49 20:10
            van 7 3:02 4:47 12:17 16:11 19:38 21:15
            van 10 4:47 6:08 11:57 15:05 17:37 18:53
            edirne 1 7:00 8:32 13:28 15:52 18:14 19:40
            edirne 4 4:55 6:28 13:19 17:02 20:00 21:27
            edirne 7 3:48 5:45 13:25 17:24 20:54 22:42
            edirne 10 5:53 7:18 13:05 16:09 18:41 20:01
            trabzon 1 6:07 7:37 12:35 15:02 17:24 18:48
            trabzon 4 4:05 5:36 12:26 16:09 19:07 20:32
            trabzon 7 3:01 4:55 12:32 16:30 20:00 21:45
            trabzon 10 5:01 6:25 12:12 15:17 17:49 19:08
            antalya 1 6:38 8:02 13:11 15:48 18:10 19:30
            antalya 4 4:53 6:17 13:03 16:42 19:38 20:57
            antalya 7 4:02 5:42 13:08 16:58 20:24 21:58
            antalya 10 5:38 6:57 12:48 15:58 18:29 19:43
        """
    }
}
