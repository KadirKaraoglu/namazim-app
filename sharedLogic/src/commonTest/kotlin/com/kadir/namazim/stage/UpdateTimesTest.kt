package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class UpdateTimesTest {
    private val t = times()
    private val tomorrow = times(date = day.plus(1, DateTimeUnit.DAY))
    private val config = StageConfig()

    private fun next(
        now: Instant,
        marks: Map<Prayer, Instant> = emptyMap(),
        pauseEnd: Instant? = null,
        config: StageConfig = this.config,
    ) = nextUpdateTimes(now, t, tomorrow, marks, pauseEnd, config, tz)

    @Test
    fun siradakiGecisAsamaBasi() {
        // Akşam 18:40–20:00: aşama 2 19:20'de.
        assertEquals(t.at("19:20"), next(t.at("19:00")).transition)
        // Sınırın tam üstünde bir sonraki geçiş seçilir.
        assertEquals(t.at("19:40"), next(t.at("19:20")).transition)
    }

    @Test
    fun beklemeHaliBasiDaGecis() {
        // Sabah aşama 4'ten sonra güneş (bekleme hâli), ardından öğle.
        assertEquals(t.gunes, next(t.gunes - 1.minutes).transition)
        assertEquals(t.at("13:00"), next(t.at("09:00")).transition)
    }

    @Test
    fun yatsidanSonraYarininIlkGecisi() {
        // 00:00'dan sonra yatsı aşama 4; sıradaki geçiş yarının imsakı (aşama 1).
        assertEquals(tomorrow.imsak, next(t.at("01:00", nextDay = true)).transition)
    }

    @Test
    fun araVerBitisiDeGecis() {
        val end = t.at("19:05")
        assertEquals(end, next(t.at("19:00"), pauseEnd = end).transition)
    }

    @Test
    fun kalanSureGorunmedenOnceIlkTikGorunmeAni() {
        // Akşam bitişi 20:00, kalan süre 45 dk kala (19:15) görünür.
        assertEquals(t.at("19:15"), next(t.at("19:00")).minuteTick)
    }

    @Test
    fun kalanSureGorunurkenDakikaDakika() {
        // 19:30:20'de 29 dk 40 sn kaldı → "30 dk"; "29 dk"ya 19:31:00'de düşer.
        assertEquals(t.at("19:31"), next(t.at("19:30") + 20.seconds).minuteTick)
        // Tam dakikada: 19:31'de "29 dk", bir sonraki 19:32.
        assertEquals(t.at("19:32"), next(t.at("19:31")).minuteTick)
        // Son dakika: "1 dk"dan sonra bitiş (geçiş) gelir, dakika tiki yok.
        assertNull(next(t.at("19:59") + 10.seconds).minuteTick)
    }

    @Test
    fun yenilemeAdimiBesDakika() {
        val c = StageConfig(remainingStepMinutes = 5)
        // 19:30'da "30 dk"; 5 dk adımla bir sonraki yenileme 19:35.
        assertEquals(t.at("19:35"), next(t.at("19:30"), config = c).minuteTick)
    }

    @Test
    fun yenilemeAdimiSonDakikayaKirpilir() {
        val c = StageConfig(remainingStepMinutes = 5)
        // 19:57'de "3 dk"; 5 dk sonrası bitişi aşar, son dakikaya (19:59, "1 dk") kırpılır.
        assertEquals(t.at("19:59"), next(t.at("19:57"), config = c).minuteTick)
        assertNull(next(t.at("19:59"), config = c).minuteTick)
    }

    @Test
    fun kilinmisVakitteAsamaSinirlarindaUyandirmaz() {
        // Akşam 19:00'da kılındı: 19:20/19:40/19:50 atlanır, sıradaki geçiş yatsı girişi (20:00).
        val marks = mapOf(Prayer.AKSAM to t.at("19:00"))
        assertEquals(t.at("20:00"), next(t.at("19:05"), marks = marks).transition)
    }

    @Test
    fun araVerdeYalnizcaVakitGirisleriVeBitis() {
        // Ara ver iki gün sürüyor: akşamın aşama sınırları atlanır, sıradaki geçiş yatsı girişi.
        assertEquals(t.at("20:00"), next(t.at("19:05"), pauseEnd = t.at("19:05") + 2.days).transition)
        // Bitiş bir vakit içindeyse o anda geçiş olur; bitişten sonraki aşama sınırları yeniden sayılır.
        val end = t.at("19:30")
        assertEquals(end, next(t.at("19:05"), pauseEnd = end).transition)
    }

    @Test
    fun kilindiAraVerVeBeklemedeDakikaTikiYok() {
        assertNull(next(t.at("19:30"), marks = mapOf(Prayer.AKSAM to t.at("19:00"))).minuteTick)
        assertNull(next(t.at("19:30"), pauseEnd = t.at("19:30") + 1.days).minuteTick)
        assertNull(next(t.at("09:00")).minuteTick)
    }

    @Test
    fun yatsidaTikImsakaGore() {
        // Yatsı 20:00–05:50; kalan süre 05:05'te görünür.
        assertEquals(t.at("05:05", nextDay = true), next(t.at("23:30")).minuteTick)
    }
}
