package com.kadir.namazim.time

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * [now] anını içeren namaz gününün vakitleri (G-022): imsaktan ertesi imsaka. Gece yarısından sonra,
 * imsaktan önceki an bir önceki namaz gününe (yatsıya) aittir.
 */
fun namazDayFor(
    now: Instant,
    timeZone: TimeZone,
    timesFor: (LocalDate) -> DailyPrayerTimes,
): DailyPrayerTimes {
    val date = now.toLocalDateTime(timeZone).date
    val today = timesFor(date)
    return if (now < today.imsak) timesFor(date.minus(1, DateTimeUnit.DAY)) else today
}
