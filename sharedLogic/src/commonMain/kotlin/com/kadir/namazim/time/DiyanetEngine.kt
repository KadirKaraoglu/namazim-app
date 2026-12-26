package com.kadir.namazim.time

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Diyanet İşleri Başkanlığı'nın takvim yöntemi (G-197). Diyanet tablolarından çözüldü:
 * - Güneşin konumu günde **bir kez**, o günün 00:00 UT anında hesaplanır ve bütün vakitlerde kullanılır.
 * - İmsak 18°, yatsı Türkiye'de 17°, yurt dışında 16°; güneş doğuş/batışı −0,833° (kırılma + güneş yarıçapı).
 * - İkindi: gölge boyu = 1 + öğle gölgesi (asr-ı evvel).
 * - Temkin (dk): imsak 0, güneş −7, öğle +5, ikindi +4, akşam +7, yatsı 0 (vakithesaplama.diyanet.gov.tr/temkin.php).
 * - Sonuç en yakın dakikaya yuvarlanır.
 * Ölçüm: docs/gelistirme-gunlugu.md, Adım 2.
 */
class DiyanetEngine : PrayerTimeEngine {
    override fun timesFor(
        date: LocalDate,
        location: Coordinates,
        timeZone: TimeZone,
        settings: CalculationSettings,
    ): DailyPrayerTimes {
        require(settings.method == CalculationMethod.DIYANET) { "DiyanetEngine yalnızca DIYANET yöntemini hesaplar" }
        val today = rawUtMinutes(date, location, settings.zone)
        val tomorrow = rawUtMinutes(date.plus(1, DateTimeUnit.DAY), location, settings.zone)
        val adj = settings.adjustments.asList()
        val midnightUtc = date.atStartOfDayIn(TimeZone.UTC)
        val instants = today.mapIndexed { i, ut -> midnightUtc.plusRoundedMinutes(ut + adj[i]) }
        val nextImsak =
            date
                .plus(1, DateTimeUnit.DAY)
                .atStartOfDayIn(TimeZone.UTC)
                .plusRoundedMinutes(tomorrow[0] + adj[0])
        return DailyPrayerTimes(
            date = date,
            imsak = instants[0],
            gunes = instants[1],
            ogle = instants[2],
            ikindi = instants[3],
            aksam = instants[4],
            yatsi = instants[5],
            ertesiImsak = nextImsak,
        )
    }

    /**
     * Temkin eklenmiş, yuvarlanmamış vakitler: [date] gününün 00:00 UT'sinden itibaren dakika
     * (imsak, güneş, öğle, ikindi, akşam, yatsı). Testler yuvarlama sınırını görmek için kullanır.
     */
    internal fun rawUtMinutes(
        date: LocalDate,
        location: Coordinates,
        zone: DiyanetZone = DiyanetZone.TURKIYE,
    ): List<Double> {
        val rules = DiyanetRules.of(zone)
        val sun = Solar.position(Solar.julianDayAtMidnightUt(date))
        val lat = location.latitude
        val transit = NOON_MINUTES - MINUTES_PER_DEGREE * location.longitude - sun.equationOfTime
        val sunrise = transit - requireHourAngle(SUNRISE_ALTITUDE, lat, sun.declination)
        val sunset = transit + requireHourAngle(SUNRISE_ALTITUDE, lat, sun.declination)
        val asr = transit + requireHourAngle(asrAltitude(lat, sun.declination), lat, sun.declination)
        val day = SolarDay(lat, sun.declination, transit, sunrise, sunset)
        val imsak = rules.imsak(day)
        val yatsi = rules.yatsi(day)
        return listOf(imsak, sunrise, transit, asr, sunset, yatsi)
            .zip(TEMKIN) { t, k -> t + k }
    }

    private fun Instant.plusRoundedMinutes(minutes: Double): Instant = this + floor(minutes + HALF).toInt().minutes

    internal companion object {
        const val NOON_MINUTES = 720.0
        const val MINUTES_PER_DEGREE = 4.0
        const val MINUTES_PER_DAY = 1440.0
        const val SUNRISE_ALTITUDE = -0.833
        const val HALF = 0.5

        /** imsak, güneş, öğle, ikindi, akşam, yatsı. */
        val TEMKIN = listOf(0.0, -7.0, 5.0, 4.0, 7.0, 0.0)

        /**
         * Güneşin [altitude] yüksekliğine geldiği saat açısı, dakika. Güneş o yüksekliğe hiç
         * ulaşmıyorsa (yüksek enlem yaz geceleri) `null`.
         */
        fun hourAngleMinutes(
            altitude: Double,
            latitude: Double,
            declination: Double,
        ): Double? {
            val cosH =
                (sin(altitude.rad) - sin(latitude.rad) * sin(declination.rad)) /
                    (cos(latitude.rad) * cos(declination.rad))
            return if (cosH < -1.0 || cosH > 1.0) null else acos(cosH).deg * MINUTES_PER_DEGREE
        }

        fun requireHourAngle(
            altitude: Double,
            latitude: Double,
            declination: Double,
        ): Double =
            requireNotNull(hourAngleMinutes(altitude, latitude, declination)) {
                "Güneş doğmuyor/batmıyor: enlem $latitude (kutup bölgesi desteklenmiyor)"
            }

        /** İkindi: cismin gölgesi = boyu + öğledeki gölgesi. */
        fun asrAltitude(
            latitude: Double,
            declination: Double,
        ): Double = atan(1.0 / (1.0 + tan(abs(latitude - declination).rad))).deg
    }
}
