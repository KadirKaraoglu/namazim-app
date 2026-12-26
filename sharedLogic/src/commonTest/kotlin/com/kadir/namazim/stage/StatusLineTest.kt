package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Bildirim çubuğunda vakit (G-231). */
class StatusLineTest {
    private val t = times()

    @Test
    fun kalanSureVaktinTamamindaGorunur() {
        // Öğle 13:00–15:40: girişte 160 dk; widget'ta bu anda kalan süre yok (45 dk kuralı).
        assertEquals(StatusLine.Remaining(PrayerTitle.OGLE, 160), statusLine(t.at("13:00"), t, emptyMap(), false))
        assertEquals(
            WidgetText.Name(PrayerTitle.OGLE),
            widgetState(t.at("13:00"), t, emptyMap(), false, StageConfig(), tz).text,
        )
    }

    @Test
    fun kalanSureYukariYuvarlanirVeSifirOlmaz() {
        assertEquals(
            StatusLine.Remaining(PrayerTitle.AKSAM, 43),
            statusLine(t.at("20:00") - 42.5.minutes, t, emptyMap(), false),
        )
        assertEquals(
            StatusLine.Remaining(PrayerTitle.AKSAM, 1),
            statusLine(t.at("20:00") - 1.seconds, t, emptyMap(), false),
        )
    }

    @Test
    fun cumaOglesi() {
        val cuma = times(date = LocalDate(2027, 4, 9))
        assertEquals(StatusLine.Remaining(PrayerTitle.CUMA, 100), statusLine(cuma.at("14:00"), cuma, emptyMap(), false))
    }

    @Test
    fun kilinincaSiradakiVakit() {
        val marks = mapOf(Prayer.OGLE to t.at("13:10"))
        assertEquals(StatusLine.Prayed(PrayerTitle.IKINDI, t.at("15:40")), statusLine(t.at("14:00"), t, marks, false))
    }

    @Test
    fun sabahKilinincaSiradakiOgle() {
        val marks = mapOf(Prayer.SABAH to t.at("06:00"))
        assertEquals(StatusLine.Prayed(PrayerTitle.OGLE, t.at("13:00")), statusLine(t.at("06:30"), t, marks, false))
    }

    @Test
    fun yatsiKilinincaErtesiSabah() {
        val marks = mapOf(Prayer.YATSI to t.at("21:00"))
        assertEquals(
            StatusLine.Prayed(PrayerTitle.SABAH, t.ertesiImsak),
            statusLine(t.at("02:00", nextDay = true), t, marks, false),
        )
    }

    @Test
    fun kazaIsaretiSatiriEtkilemez() {
        // Sabah işareti öğle vaktinde yapıldı (kaza): öğle hâlâ kılınmamış görünür.
        val marks = mapOf(Prayer.SABAH to t.at("13:30"))
        assertEquals(StatusLine.Remaining(PrayerTitle.OGLE, 130), statusLine(t.at("13:30"), t, marks, false))
    }

    @Test
    fun beklemeHalindeSiradakiOgle() {
        assertEquals(
            StatusLine.Waiting(PrayerTitle.OGLE, t.at("13:00")),
            statusLine(t.at("09:00"), t, emptyMap(), false),
        )
    }

    @Test
    fun ozelHaldeSatirYok() {
        assertNull(statusLine(t.at("14:00"), t, emptyMap(), paused = true))
        assertNull(statusLine(t.at("09:00"), t, emptyMap(), paused = true))
    }

    @Test
    fun namazGunuDisindaHata() {
        assertFailsWith<IllegalArgumentException> { statusLine(t.at("05:00"), t, emptyMap(), false) }
    }

    @Test
    fun birSonrakiDakika() {
        // 14:00'te 100 dk; 99'a 14:01'de düşer.
        assertEquals(t.at("14:01"), nextStatusTick(t.at("14:00"), t, emptyMap(), false))
        assertEquals(t.at("14:01"), nextStatusTick(t.at("14:00") + 30.seconds, t, emptyMap(), false))
    }

    @Test
    fun sonDakikadaTikYokBitisGecistir() {
        assertNull(nextStatusTick(t.at("15:39") + 10.seconds, t, emptyMap(), false))
    }

    @Test
    fun kilinmisBeklemeVeOzelHaldeTikYok() {
        assertNull(nextStatusTick(t.at("14:00"), t, mapOf(Prayer.OGLE to t.at("13:10")), false))
        assertNull(nextStatusTick(t.at("09:00"), t, emptyMap(), false))
        assertNull(nextStatusTick(t.at("14:00"), t, emptyMap(), true))
    }

    // "Kaydırınca gitsin" (G-232). Geri gelme anları: sabah 06:25, öğle 14:55, ikindi 17:55, akşam 19:15,
    // yatsı ertesi gün 05:05 (bitişe 45 dk kala).
    private val tomorrow = times(date = LocalDate(2027, 4, 9))

    private fun returnAt(
        dismissedAt: Instant,
        marks: Map<Prayer, Instant> = emptyMap(),
        config: StageConfig = StageConfig(),
    ) = statusReturnAt(dismissedAt, listOf(MarkedDay(t, marks), MarkedDay(tomorrow, emptyMap())), config)

    @Test
    fun kaydirilanSatirVaktinSon45DakikasindaGeriGelir() {
        assertEquals(t.at("14:55"), returnAt(t.at("13:30")))
    }

    @Test
    fun son45DakikadaKaydirilirsaSonrakiVakit() {
        assertEquals(t.at("17:55"), returnAt(t.at("15:00")))
        // Tam geri gelme anında kaydırılırsa da (satır yeni geldi) sonraki vakit.
        assertEquals(t.at("17:55"), returnAt(t.at("14:55")))
    }

    @Test
    fun kilinmisVakitteGeriGelmez() {
        // Kılıp kaydırdı ya da kaydırıp sonra kıldı: öğle atlanır, ikindiyi bekler.
        assertEquals(t.at("17:55"), returnAt(t.at("13:30"), mapOf(Prayer.OGLE to t.at("13:10"))))
        assertEquals(t.at("17:55"), returnAt(t.at("13:30"), mapOf(Prayer.OGLE to t.at("14:00"))))
    }

    @Test
    fun geriGeldiktenSonraKilinmasiSatiriGizlemez() {
        // Satır 14:55'te geldi, 15:00'te kılındı: geri gelme anı yine 14:55 (satır kaydırılana kadar durur).
        assertEquals(t.at("14:55"), returnAt(t.at("13:30"), mapOf(Prayer.OGLE to t.at("15:00"))))
    }

    @Test
    fun beklemeHalindeKaydirilirsaOgle() {
        assertEquals(t.at("14:55"), returnAt(t.at("09:00")))
    }

    @Test
    fun yatsidaImsakaGoreVeSonrasindaErtesiSabah() {
        assertEquals(t.at("05:05", nextDay = true), returnAt(t.at("21:00")))
        assertEquals(tomorrow.at("06:25"), returnAt(t.at("05:20", nextDay = true)))
    }

    @Test
    fun kazaIsaretiGeriGelmeyiEngellemez() {
        // Sabah öğlede kaza olarak işaretlendi: 06:25'te kılınmış değildi.
        assertEquals(t.at("06:25"), returnAt(t.at("06:00"), mapOf(Prayer.SABAH to t.at("13:30"))))
    }

    @Test
    fun geriGelmeAniKalanSureEsiginiIzler() {
        val ogle30 = StageConfig(remainingVisibleBeforePerPrayer = mapOf(Prayer.OGLE to 30))
        assertEquals(t.at("15:10"), returnAt(t.at("13:30"), config = ogle30))
        // Eşik vaktin uzunluğunu aşarsa vaktin girişi.
        assertEquals(t.at("13:00"), returnAt(t.at("09:00"), config = StageConfig(remainingVisibleBefore = 200)))
    }

    @Test
    fun uygunAnYoksaNull() {
        assertNull(statusReturnAt(t.at("06:00", nextDay = true), listOf(MarkedDay(t, emptyMap())), StageConfig()))
    }
}
