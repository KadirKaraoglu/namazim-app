package com.kadir.namazim.pause

import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.PausePeriod
import com.kadir.namazim.data.PauseRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlin.time.Instant

/**
 * Özel hâl (kodda "ara ver", G-144..G-146): ayarlar sayfasından "şimdi" başlar, "kaç gün sonra döneceksin?"
 * cevabına göre biter. Dönüş, o günün namaz gününün başıdır (imsak): namaz günü yarıda bölünmez, dönülen gün
 * sabah vaktinden itibaren normal işler.
 */
class SpecialState(
    private val located: LocatedTimes,
    private val pauses: PauseRepository,
) {
    /** Konum seçilmemişse `null` (vakit bilinmeden dönüş anı hesaplanamaz). */
    suspend fun start(
        now: Instant,
        days: Int,
    ): PausePeriod? {
        require(days in DAYS) { "Özel hâl 1..40 gün olmalı: $days" }
        val here = located.current() ?: return null
        val today = here.namazDay(now).date
        val returnAt = here.timesFor(today.plus(days, DateTimeUnit.DAY)).imsak
        return pauses.startPause(now, returnAt)
    }

    /** "Döndüm" (ana ekran ya da ayar sayfası): açık dönem şimdi kapanır. */
    suspend fun end(now: Instant) {
        pauses.endPause(now)
    }

    suspend fun active(now: Instant): PausePeriod? = pauses.activePause(now)

    companion object {
        /** G-145: 1–40 gün, varsayılan 7 (aralık geliştirmede ayarlanabilir). */
        val DAYS = 1..40
        const val DEFAULT_DAYS = 7
    }
}
