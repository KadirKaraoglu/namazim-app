package com.kadir.namazim.time

import kotlinx.datetime.LocalDate
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Güneşin sapması (deklinasyon) ve zaman denklemi. NOAA/Meeus düşük doğruluklu formülleri
 * (dakika altı hassasiyet, namaz vakitleri için yeterli).
 */
internal data class SolarPosition(
    /** Derece. */
    val declination: Double,
    /** Dakika: gerçek güneş zamanı − ortalama güneş zamanı. */
    val equationOfTime: Double,
)

internal object Solar {
    /** [date] gününün 00:00 UT anının Jülyen günü. */
    fun julianDayAtMidnightUt(date: LocalDate): Double = date.toEpochDays() + JULIAN_DAY_OF_UNIX_EPOCH

    /** 1970-01-01 00:00 UT'nin Jülyen günü. */
    private const val JULIAN_DAY_OF_UNIX_EPOCH = 2440587.5

    @Suppress("MagicNumber") // Astronomik katsayılar; adlandırmak okumayı zorlaştırır.
    fun position(julianDay: Double): SolarPosition {
        val t = (julianDay - 2451545.0) / 36525.0
        val l0 = (280.46646 + t * (36000.76983 + 0.0003032 * t)).mod(360.0)
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val mr = m.rad
        val center =
            (1.914602 - t * (0.004817 + 0.000014 * t)) * sin(mr) +
                (0.019993 - 0.000101 * t) * sin(2 * mr) +
                0.000289 * sin(3 * mr)
        val trueLongitude = l0 + center
        val omega = 125.04 - 1934.136 * t
        val apparentLongitude = trueLongitude - 0.00569 - 0.00478 * sin(omega.rad)
        val meanObliquity = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val obliquity = meanObliquity + 0.00256 * cos(omega.rad)
        val declination = asin(sin(obliquity.rad) * sin(apparentLongitude.rad)).deg
        val y = tan(obliquity.rad / 2).let { it * it }
        val l0r = l0.rad
        val eqTimeRad =
            y * sin(2 * l0r) - 2 * e * sin(mr) + 4 * e * y * sin(mr) * cos(2 * l0r) -
                0.5 * y * y * sin(4 * l0r) - 1.25 * e * e * sin(2 * mr)
        return SolarPosition(declination, eqTimeRad.deg * 4)
    }
}

internal val Double.rad: Double get() = this * PI / 180.0
internal val Double.deg: Double get() = this * 180.0 / PI
