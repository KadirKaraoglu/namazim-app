package com.kadir.namazim.time

import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.HighLatitudeRule
import com.batoulapps.adhan2.PrayerAdjustments
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import com.batoulapps.adhan2.CalculationMethod as AdhanMethod
import com.batoulapps.adhan2.Coordinates as AdhanCoordinates

/**
 * "Gelişmiş" altındaki Diyanet dışı yöntemler (G-030). adhan kütüphanesi bu yöntemleri
 * yayımlandıkları tanımlarla hesaplar; yüksek enlemde kütüphanenin önerdiği kural kullanılır (G-031).
 */
class AdhanEngine : PrayerTimeEngine {
    override fun timesFor(
        date: LocalDate,
        location: Coordinates,
        timeZone: TimeZone,
        settings: CalculationSettings,
    ): DailyPrayerTimes {
        val coordinates = AdhanCoordinates(location.latitude, location.longitude)
        val params = parameters(settings, coordinates)
        val today = PrayerTimes(coordinates, date.components(), params)
        val tomorrow = PrayerTimes(coordinates, date.plus(1, DateTimeUnit.DAY).components(), params)
        return DailyPrayerTimes(
            date = date,
            imsak = today.fajr,
            gunes = today.sunrise,
            ogle = today.dhuhr,
            ikindi = today.asr,
            aksam = today.maghrib,
            yatsi = today.isha,
            ertesiImsak = tomorrow.fajr,
        )
    }

    private fun parameters(
        settings: CalculationSettings,
        coordinates: AdhanCoordinates,
    ): CalculationParameters {
        val method =
            when (settings.method) {
                CalculationMethod.MUSLIM_WORLD_LEAGUE -> AdhanMethod.MUSLIM_WORLD_LEAGUE
                CalculationMethod.ISNA -> AdhanMethod.NORTH_AMERICA
                CalculationMethod.EGYPTIAN -> AdhanMethod.EGYPTIAN
                CalculationMethod.KARACHI -> AdhanMethod.KARACHI
                CalculationMethod.UMM_AL_QURA -> AdhanMethod.UMM_AL_QURA
                CalculationMethod.DIYANET -> throw IllegalArgumentException(
                    "Diyanet yöntemi DiyanetEngine ile hesaplanır",
                )
            }
        val a = settings.adjustments
        return method.parameters.copy(
            highLatitudeRule = HighLatitudeRule.recommendedFor(coordinates),
            prayerAdjustments = PrayerAdjustments(a.imsak, a.gunes, a.ogle, a.ikindi, a.aksam, a.yatsi),
        )
    }

    private fun LocalDate.components() = DateComponents(year, month.number, day)
}

/** Yönteme göre doğru motoru seçen giriş noktası. Uygulama yalnızca bunu kullanır. */
class PrayerTimeCalculator(
    private val diyanet: PrayerTimeEngine = DiyanetEngine(),
    private val others: PrayerTimeEngine = AdhanEngine(),
) : PrayerTimeEngine {
    override fun timesFor(
        date: LocalDate,
        location: Coordinates,
        timeZone: TimeZone,
        settings: CalculationSettings,
    ): DailyPrayerTimes =
        if (settings.method == CalculationMethod.DIYANET) {
            diyanet.timesFor(date, location, timeZone, settings)
        } else {
            others.timesFor(date, location, timeZone, settings)
        }
}
