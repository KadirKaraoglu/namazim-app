package com.kadir.namazim.stage

import com.kadir.namazim.time.DailyPrayerTimes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlin.time.Instant

/** Aşama testleri için elle kurulan vakitler (İstanbul saati). Varsayılanlar test planındaki örneklerdir. */
internal val tz = TimeZone.of("Europe/Istanbul")

/** Cuma değil. */
internal val day = LocalDate(2027, 4, 8)

internal fun at(
    date: LocalDate,
    hhmm: String,
): Instant = LocalDateTime(date, LocalTime.parse(hhmm)).toInstant(tz)

/** Aynı günün [hhmm] saati; [nextDay] ise ertesi gün. */
internal fun DailyPrayerTimes.at(
    hhmm: String,
    nextDay: Boolean = false,
): Instant = at(if (nextDay) date.plus(1, DateTimeUnit.DAY) else date, hhmm)

@Suppress("LongParameterList")
internal fun times(
    date: LocalDate = day,
    imsak: String = "05:50",
    gunes: String = "07:10",
    ogle: String = "13:00",
    ikindi: String = "15:40",
    aksam: String = "18:40",
    yatsi: String = "20:00",
    yatsiNextDay: Boolean = false,
    ertesiImsak: String = "05:50",
): DailyPrayerTimes {
    val next = date.plus(1, DateTimeUnit.DAY)
    return DailyPrayerTimes(
        date = date,
        imsak = at(date, imsak),
        gunes = at(date, gunes),
        ogle = at(date, ogle),
        ikindi = at(date, ikindi),
        aksam = at(date, aksam),
        yatsi = at(if (yatsiNextDay) next else date, yatsi),
        ertesiImsak = at(next, ertesiImsak),
    )
}
