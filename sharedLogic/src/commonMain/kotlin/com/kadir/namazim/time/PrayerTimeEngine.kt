package com.kadir.namazim.time

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

/**
 * Vakit hesabının tek giriş noktası (ADR-001). Uygulamanın geri kalanı hangi yöntemin,
 * hangi kodun kullanıldığını bilmez.
 */
interface PrayerTimeEngine {
    /**
     * [date] günü için vakitler: yöntemin temkini, dakikaya yuvarlama ve kullanıcı düzeltmeleri uygulanmış.
     * Hesap [date] gününün 00:00 UT'sine dayanır (Diyanet yöntemi). Bu, saat dilimi UTC'den en fazla
     * birkaç saat sapan yerlerde (Türkiye: +3) yerel güne denk gelir; UTC+13 gibi uç saat dilimleri ve
     * kutup bölgeleri ilk sürümde desteklenmez (G-203). [timeZone] ileride bu düzeltme için ayrılmıştır.
     */
    fun timesFor(
        date: LocalDate,
        location: Coordinates,
        timeZone: TimeZone,
        settings: CalculationSettings = CalculationSettings(),
    ): DailyPrayerTimes
}

/** Enlem ve boylam, derece. Kuzey ve doğu pozitif. */
data class Coordinates(
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(latitude in -MAX_LATITUDE..MAX_LATITUDE) { "Enlem -90..90 olmalı: $latitude" }
        require(longitude in -MAX_LONGITUDE..MAX_LONGITUDE) { "Boylam -180..180 olmalı: $longitude" }
    }

    private companion object {
        const val MAX_LATITUDE = 90.0
        const val MAX_LONGITUDE = 180.0
    }
}

/**
 * Bir günün vakitleri. Her vakit, bir sonrakinin girişine kadar sürer;
 * yatsının bitişi ertesi günün imsakıdır (G-033).
 */
data class DailyPrayerTimes(
    val date: LocalDate,
    val imsak: Instant,
    val gunes: Instant,
    val ogle: Instant,
    val ikindi: Instant,
    val aksam: Instant,
    val yatsi: Instant,
    /** Yatsının bitişi. */
    val ertesiImsak: Instant,
) {
    /** Kronolojik sırayla altı vakit + ertesi imsak. */
    val all: List<Instant> get() = listOf(imsak, gunes, ogle, ikindi, aksam, yatsi, ertesiImsak)
}
