package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import com.kadir.namazim.time.DailyPrayerTimes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class StageScheduleTest {
    private val config = StageConfig()

    /** Bir vaktin aşamaları "aşama başlangıç–bitiş" biçiminde, okunaklı karşılaştırma için. */
    private fun DailyPrayerTimes.describe(
        prayer: Prayer,
        config: StageConfig = this@StageScheduleTest.config,
    ): List<String> =
        planDay(this, config, tz).segments.filter { it.prayer == prayer }.map {
            "${it.stage} ${hhmmss(it.start)}–${hhmmss(it.end)}"
        }

    private fun DailyPrayerTimes.hhmmss(instant: kotlin.time.Instant): String {
        val base = at("00:00")
        val total = (instant - base).inWholeSeconds
        val h = (total / 3600) % 24
        val m = (total / 60) % 60
        val s = total % 60
        val hm = "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
        return if (s == 0L) hm else "$hm:${s.toString().padStart(2, '0')}"
    }

    @Test
    fun t101_ogle160dkYarilama() {
        assertEquals(
            listOf("1 13:00–14:20", "2 14:20–15:00", "3 15:00–15:20", "4 15:20–15:40"),
            times().describe(Prayer.OGLE),
        )
    }

    @Test
    fun t102_aksam80dkYarilama() {
        assertEquals(
            listOf("1 18:40–19:20", "2 19:20–19:40", "3 19:40–19:50", "4 19:50–20:00"),
            times().describe(Prayer.AKSAM),
        )
    }

    @Test
    fun t103_sinirAniYeniAsamayaAittir() {
        val t = times()
        val plan = planDay(t, config, tz)
        assertEquals(2, plan.segmentAt(t.at("14:20"))?.stage)
        assertEquals(1, plan.segmentAt(t.at("14:20") - 1.seconds)?.stage)
        assertEquals(1, plan.segmentAt(t.at("13:00"))?.stage)
        // Vaktin bitişi sonraki vakte aittir.
        assertEquals(Prayer.IKINDI, plan.segmentAt(t.at("15:40"))?.prayer)
        // Güneş → öğle arası hiçbir aşamaya ait değildir.
        assertNull(plan.segmentAt(t.at("07:10")))
        assertNull(plan.segmentAt(t.at("12:59")))
    }

    @Test
    fun t104_gununGecisAnlariSiraliVeTekrarsiz() {
        val transitions = planDay(times(), config, tz).transitions
        assertEquals(transitions.sorted().distinct(), transitions)
        // 5 vakit × 4 aşama + bekleme hâlinin başı (güneş).
        assertEquals(21, transitions.size)
    }

    @Test
    fun t105_saniyeliOranlarTamSaniyeyeYuvarlanir() {
        // 185 dk: 92,5 dk → 14:32:30; 138,75 dk → 15:18:45; 161,875 dk → 15:41:52,5 → 15:41:52.
        val t = times(ikindi = "16:05")
        assertEquals(
            listOf("1 13:00–14:32:30", "2 14:32:30–15:18:45", "3 15:18:45–15:41:52", "4 15:41:52–16:05"),
            t.describe(Prayer.OGLE),
        )
        val plan = planDay(t, config, tz)
        assertTrue(plan.segments.all { it.start.nanosecondsOfSecond == 0 })
        // Plan ile anlık hesap aynı sonucu verir.
        val before = widgetState(t.at("15:41:51"), t, emptyMap(), false, config, tz)
        val after = widgetState(t.at("15:41:52"), t, emptyMap(), false, config, tz)
        assertEquals(3, before.visualStage)
        assertEquals(4, after.visualStage)
    }

    @Test
    fun t110_sirasizEsiklerdeAsamaAtlanir() {
        val aksam =
            StageThresholds(
                stage3Start = Threshold.MinutesBeforeEnd(10),
                stage4Start = Threshold.MinutesBeforeEnd(20),
            )
        val c = StageConfig(perPrayer = mapOf(Prayer.AKSAM to aksam))
        assertEquals(
            listOf("1 18:40–19:20", "2 19:20–19:40", "4 19:40–20:00"),
            times().describe(Prayer.AKSAM, c),
        )
    }

    @Test
    fun t110_vakittenUzunDakikaEsigiOncekiAsamalariAtlar() {
        val all30 =
            StageThresholds(
                stage3Start = Threshold.MinutesBeforeEnd(30),
                stage4Start = Threshold.MinutesBeforeEnd(30),
            )
        val c = StageConfig(perPrayer = mapOf(Prayer.SABAH to all30))
        // 8 dk'lık vakit: 30 dk eşiği girişe kırpılır; yalnızca aşama 4 kalır.
        assertEquals(listOf("4 05:50–05:58"), times(gunes = "05:58").describe(Prayer.SABAH, c))
    }

    @Test
    fun t111_cokKisaVakit() {
        assertEquals(
            listOf("1 05:50–05:54", "2 05:54–05:56", "3 05:56–05:57", "4 05:57–05:58"),
            times(gunes = "05:58").describe(Prayer.SABAH),
        )
        // 1 dk: 30 sn / 15 sn / 7,5 → 7 sn.
        assertEquals(
            listOf("1 05:50–05:50:30", "2 05:50:30–05:50:45", "3 05:50:45–05:50:52", "4 05:50:52–05:51"),
            times(gunes = "05:51").describe(Prayer.SABAH),
        )
    }

    @Test
    fun t113_t114_vakteOzelGecersizKilmaYalnizcaOVakti() {
        val c =
            StageConfig(
                perPrayer = mapOf(Prayer.AKSAM to StageThresholds(stage4Start = Threshold.MinutesBeforeEnd(15))),
            )
        assertEquals(
            listOf("1 18:40–19:20", "2 19:20–19:40", "3 19:40–19:45", "4 19:45–20:00"),
            times().describe(Prayer.AKSAM, c),
        )
        assertEquals(times().describe(Prayer.OGLE), times().describe(Prayer.OGLE, c))
    }

    @Test
    fun t115_yapilandirmaDegisinceYeniEsikler() {
        val c =
            StageConfig(
                default =
                    StageThresholds(
                        Threshold.Fraction(0.25),
                        Threshold.Fraction(0.5),
                        Threshold.MinutesBeforeEnd(5),
                    ),
            )
        assertEquals(
            listOf("1 18:40–19:00", "2 19:00–19:20", "3 19:20–19:55", "4 19:55–20:00"),
            times().describe(Prayer.AKSAM, c),
        )
    }

    @Test
    fun t120_yatsiGeceYarisinaGoreYarilama() {
        assertEquals(
            listOf("1 20:00–22:00", "2 22:00–23:00", "3 23:00–00:00", "4 00:00–05:50"),
            times().describe(Prayer.YATSI),
        )
    }

    @Test
    fun t122_geceYarisiYatsidanOnceyseNormalYarilama() {
        // Yatsı 00:40, imsak 03:00 (140 dk): 70 / 35 / 17,5 / 17,5.
        val t = times(yatsi = "00:40", yatsiNextDay = true, ertesiImsak = "03:00")
        assertNull(yatsiMidnight(t, config, tz))
        assertEquals(
            listOf("1 00:40–01:50", "2 01:50–02:25", "3 02:25–02:42:30", "4 02:42:30–03:00"),
            t.describe(Prayer.YATSI),
        )
    }

    @Test
    fun t123_geceYarisiYatsiyaCokYakinsaNormalYarilama() {
        // Yatsı 23:30, gece yarısı 30 dk sonra; varsayılan sınır 60 dk.
        val t = times(yatsi = "23:30")
        assertNull(yatsiMidnight(t, config, tz))
        // 380 dk: 190 / 95 / 47,5 / 47,5.
        assertEquals("4 05:02:30–05:50", t.describe(Prayer.YATSI).last())
        // Sınır 20 dk'ya indirilince gece yarısı kuralı uygulanır.
        val c = StageConfig(yatsiMidnightMinGapMinutes = 20)
        assertEquals(
            listOf("1 23:30–23:45", "2 23:45–23:52:30", "3 23:52:30–00:00", "4 00:00–05:50"),
            t.describe(Prayer.YATSI, c),
        )
    }

    @Test
    fun t124_seriGeceYarisiAksamIleImsakinOrtasi() {
        // Akşam 18:40, ertesi imsak 05:50 → 11 sa 10 dk; ortası 00:15.
        val c = StageConfig(yatsiMidnight = Midnight.Islamic)
        assertEquals(
            listOf("1 20:00–22:07:30", "2 22:07:30–23:11:15", "3 23:11:15–00:15", "4 00:15–05:50"),
            times().describe(Prayer.YATSI, c),
        )
    }

    @Test
    fun geceYarisiSaatiOgledenSonraysaAyniGun() {
        val c = StageConfig(yatsiMidnight = Midnight.Clock(LocalTime(23, 30)))
        assertEquals(times().at("23:30"), yatsiMidnight(times(), c, tz))
    }

    @Test
    fun geceYarisiImsaktanSonraysaNormalYarilama() {
        val c = StageConfig(yatsiMidnight = Midnight.Clock(LocalTime(6, 0)))
        assertNull(yatsiMidnight(times(), c, tz))
    }

    @Test
    fun t125_geceYarisiniAsanPlanErtesiGunleCakismaz() {
        val today = times()
        val tomorrow = times(date = day.plus(1, DateTimeUnit.DAY))
        val a = planDay(today, config, tz).segments
        val b = planDay(tomorrow, config, tz).segments
        assertEquals(a.last().end, b.first().start)
        assertTrue(a.zipWithNext().all { (x, y) -> x.end <= y.start })
        assertTrue(a.all { it.end <= b.first().start })
    }

    @Test
    fun gecersizDegerlerReddedilir() {
        assertFailsWith<IllegalArgumentException> { Threshold.Fraction(1.5) }
        assertFailsWith<IllegalArgumentException> { Threshold.MinutesBeforeEnd(-1) }
        assertFailsWith<IllegalArgumentException> { StageConfig(remainingStepMinutes = 0) }
        assertFailsWith<IllegalArgumentException> { StageConfig(remainingVisibleBefore = -1) }
        assertFailsWith<IllegalArgumentException> {
            StageConfig(remainingVisibleBeforePerPrayer = mapOf(Prayer.OGLE to -5))
        }
        assertFailsWith<IllegalArgumentException> { StageConfig(yatsiMidnightMinGapMinutes = -1) }
    }
}
