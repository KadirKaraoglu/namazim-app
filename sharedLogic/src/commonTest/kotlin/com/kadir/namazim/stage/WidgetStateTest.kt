package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import com.kadir.namazim.time.DailyPrayerTimes
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class WidgetStateTest {
    private val t = times()
    private val config = StageConfig()

    private fun state(
        now: Instant,
        marks: Map<Prayer, Instant> = emptyMap(),
        paused: Boolean = false,
        times: DailyPrayerTimes = t,
        config: StageConfig = this.config,
    ) = widgetState(now, times, marks, paused, config, tz)

    /** Akşamın bitişine (20:00) [left] kala. */
    private fun aksamLeft(left: Duration) = t.at("20:00") - left

    @Test
    fun t121_yatsidaKalanSureYalnizcaImsakaYaklasinca() {
        val gece = state(t.at("23:20"))
        assertEquals(3, gece.visualStage)
        assertEquals(WidgetText.Name(PrayerTitle.YATSI), gece.text)
        val sabaha = state(t.at("05:10", nextDay = true))
        assertEquals(4, sabaha.visualStage)
        assertEquals(WidgetText.NameWithRemaining(PrayerTitle.YATSI, 40), sabaha.text)
    }

    @Test
    fun t130_kalanSureYukariYuvarlanir() {
        assertEquals(43, remaining(aksamLeft(42.minutes + 10.seconds)))
    }

    @Test
    fun t131_sonDakikadaBirDk() {
        assertEquals(1, remaining(aksamLeft(30.seconds)))
        assertEquals(1, remaining(aksamLeft(1.seconds)))
    }

    @Test
    fun t132_tamDakika() {
        assertEquals(40, remaining(aksamLeft(40.minutes)))
    }

    @Test
    fun t133_kalanSureAsamayaBagliDegil() {
        // 80 dk'lık akşamda 44 dk kala hâlâ aşama 1.
        val s = state(aksamLeft(44.minutes))
        assertEquals(1, s.visualStage)
        assertEquals(WidgetText.NameWithRemaining(PrayerTitle.AKSAM, 44), s.text)
    }

    @Test
    fun t137_kalanSureEsigi() {
        assertEquals(WidgetText.Name(PrayerTitle.AKSAM), state(aksamLeft(46.minutes)).text)
        assertEquals(WidgetText.Name(PrayerTitle.AKSAM), state(aksamLeft(45.minutes + 1.seconds)).text)
        assertEquals(45, remaining(aksamLeft(45.minutes)))
    }

    @Test
    fun kalanSureEsigiVakteOzel() {
        val c = StageConfig(remainingVisibleBeforePerPrayer = mapOf(Prayer.AKSAM to 20), remainingStepMinutes = 5)
        assertEquals(WidgetText.Name(PrayerTitle.AKSAM), state(aksamLeft(21.minutes), config = c).text)
        // Yenileme adımı gösterilen değeri değiştirmez: hâlâ dakikaya yukarı yuvarlanır.
        assertEquals(
            WidgetText.NameWithRemaining(PrayerTitle.AKSAM, 13),
            state(aksamLeft(12.minutes + 10.seconds), config = c).text,
        )
        assertEquals(1, (state(aksamLeft(30.seconds), config = c).text as WidgetText.NameWithRemaining).minutes)
        // Öğlede genel eşik (45) geçerli.
        assertEquals(
            WidgetText.NameWithRemaining(PrayerTitle.OGLE, 41),
            state(t.at("15:40") - 41.minutes, config = c).text,
        )
    }

    @Test
    fun t134_kilindiBeklemeVeAraVerdeKalanSureYok() {
        val now = aksamLeft(10.minutes)
        val texts =
            listOf(
                state(now, marks = mapOf(Prayer.AKSAM to now - 1.minutes)).text,
                state(now, paused = true).text,
                state(t.at("12:30")).text,
                state(t.at("12:30"), marks = mapOf(Prayer.SABAH to t.at("06:00"))).text,
            )
        assertTrue(texts.none { it is WidgetText.NameWithRemaining }, "$texts")
    }

    @Test
    fun t135_cumaGunuOgleCumaYazar() {
        val friday = LocalDate(2027, 4, 9)
        assertEquals(DayOfWeek.FRIDAY, friday.dayOfWeek)
        val f = times(date = friday)
        assertEquals(WidgetText.Name(PrayerTitle.CUMA), state(f.at("13:30"), times = f).text)
        assertEquals(WidgetText.Name(PrayerTitle.IKINDI), state(f.at("16:00"), times = f).text)
        assertEquals(WidgetText.Name(PrayerTitle.OGLE), state(t.at("13:30")).text)
    }

    @Test
    fun t136_sabahVakti() {
        val s = state(t.at("06:00"))
        assertEquals(WidgetText.Name(PrayerTitle.SABAH), s.text)
        assertEquals(Prayer.SABAH, s.scenePrayer)
        assertEquals(TapAction.MARK_PRAYED, s.tapAction)
    }

    @Test
    fun t140_kilindiSonrakiVakteKadarAsama5() {
        val marks = mapOf(Prayer.AKSAM to t.at("19:45"))
        for (now in listOf(t.at("19:45"), t.at("19:59"))) {
            val s = state(now, marks)
            assertEquals(WidgetMode.PRAYED, s.mode)
            assertEquals(PRAYED_STAGE, s.visualStage)
            assertEquals(WidgetText.Accepted, s.text)
        }
        // Yatsı girince yeni davet.
        val yatsi = state(t.at("20:00"), marks)
        assertEquals(WidgetMode.ACTIVE, yatsi.mode)
        assertEquals(1, yatsi.visualStage)
    }

    @Test
    fun t141_geriAlmaOAnkiAsamayaDoner() {
        val s = state(t.at("19:55"), marks = emptyMap())
        assertEquals(WidgetMode.ACTIVE, s.mode)
        assertEquals(4, s.visualStage)
    }

    @Test
    fun t142_vakitBittiktenSonraIsaretWidgetiEtkilemez() {
        // Sabah, güneşten sonra (kaza) işaretlendi: bekleme hâli yine yazısız.
        val kaza = state(t.at("08:30"), marks = mapOf(Prayer.SABAH to t.at("08:00")))
        assertEquals(state(t.at("08:30")), kaza)
    }

    @Test
    fun vakitGirmedenOnceYapilanIsaretSayilmaz() {
        val s = state(t.at("15:50"), marks = mapOf(Prayer.IKINDI to t.at("15:30")))
        assertEquals(WidgetMode.ACTIVE, s.mode)
        assertEquals(1, s.visualStage)
    }

    @Test
    fun t143_beklemeSabahKilindi() {
        val s = state(t.at("09:00"), marks = mapOf(Prayer.SABAH to t.at("06:10")))
        assertEquals(
            WidgetState(WidgetMode.WAITING, Prayer.SABAH, PRAYED_STAGE, WidgetText.Accepted, TapAction.OPEN_APP),
            s,
        )
    }

    @Test
    fun t144_t145_beklemeSabahKilinmadi() {
        for (now in listOf(t.at("07:10"), t.at("12:59"))) {
            assertEquals(
                WidgetState(WidgetMode.WAITING, Prayer.SABAH, 1, WidgetText.None, TapAction.OPEN_APP),
                state(now),
            )
        }
    }

    @Test
    fun t146_araVerModu() {
        val s = state(t.at("19:55"), paused = true)
        assertEquals(
            WidgetState(WidgetMode.PAUSED, Prayer.AKSAM, 1, WidgetText.Name(PrayerTitle.AKSAM), TapAction.OPEN_APP),
            s,
        )
        // Ara verde bekleme hâli: sabah işaretli olsa da sakin görünüm, mod yine PAUSED.
        val waiting = state(t.at("09:00"), marks = mapOf(Prayer.SABAH to t.at("06:10")), paused = true)
        assertEquals(WidgetState(WidgetMode.PAUSED, Prayer.SABAH, 1, WidgetText.None, TapAction.OPEN_APP), waiting)
    }

    @Test
    fun t147_kilinmisVakitteDokunusUygulamayiAcar() {
        assertEquals(TapAction.OPEN_APP, state(t.at("14:00"), marks = mapOf(Prayer.OGLE to t.at("13:30"))).tapAction)
        assertEquals(TapAction.MARK_PRAYED, state(t.at("14:00")).tapAction)
    }

    @Test
    fun t148_oncekiVakitKilinmadanYeniVakitAsama1() {
        val s = state(t.at("18:40"))
        assertEquals(Prayer.AKSAM, s.scenePrayer)
        assertEquals(1, s.visualStage)
        assertEquals(WidgetMode.ACTIVE, s.mode)
    }

    @Test
    fun namazGunuDisindakiAnReddedilir() {
        assertFailsWith<IllegalArgumentException> { state(t.at("05:49")) }
        assertFailsWith<IllegalArgumentException> { state(t.at("05:50", nextDay = true)) }
    }

    private fun remaining(now: Instant): Int? = (state(now).text as? WidgetText.NameWithRemaining)?.minutes
}
