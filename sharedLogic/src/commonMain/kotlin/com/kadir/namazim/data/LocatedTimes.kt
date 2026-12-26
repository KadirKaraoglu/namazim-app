package com.kadir.namazim.data

import com.kadir.namazim.time.DailyPrayerTimes
import com.kadir.namazim.time.PrayerTimeEngine
import com.kadir.namazim.time.namazDayFor
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

/**
 * Kullanıcının konumuna ve hesap ayarlarına göre vakitler: "hangi konum, hangi saat dilimi, hangi namaz günü"
 * sorusunun tek cevabı. Widget, alarm planlayıcı ve işaretleme aynı yerden okur; ikisi farklı vakit hesaplayamaz.
 */
class LocatedTimes(
    private val settings: SettingsRepository,
    private val engine: PrayerTimeEngine,
) {
    class Located(
        val timeZone: TimeZone,
        val timesFor: (LocalDate) -> DailyPrayerTimes,
    ) {
        /** [now] anını içeren namaz günü (G-022). */
        fun namazDay(now: Instant): DailyPrayerTimes = namazDayFor(now, timeZone, timesFor)
    }

    /** Konum seçilmemişse `null`. */
    suspend fun current(): Located? {
        val s = settings.current()
        val location = s.location ?: return null
        val timeZone = location.timeZone
        return Located(timeZone) { date -> engine.timesFor(date, location.coordinates, timeZone, s.calculation) }
    }
}
