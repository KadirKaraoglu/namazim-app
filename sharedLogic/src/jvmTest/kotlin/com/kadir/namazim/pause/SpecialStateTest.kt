package com.kadir.namazim.pause

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.PauseRepository
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.data.createSettingsDataStore
import com.kadir.namazim.data.db.NamazimDatabase
import com.kadir.namazim.data.db.buildNamazimDatabase
import com.kadir.namazim.time.Coordinates
import com.kadir.namazim.time.DiyanetEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

class SpecialStateTest {
    private val tz = TimeZone.of("Europe/Istanbul")
    private val db = buildNamazimDatabase(Room.inMemoryDatabaseBuilder<NamazimDatabase>(), BundledSQLiteDriver())
    private val dir = Files.createTempDirectory("namazim-pause").toFile()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings =
        SettingsRepository(createSettingsDataStore(dir.resolve("s.preferences_pb").path, scope = scope))
    private val engine = DiyanetEngine()
    private val pauses = PauseRepository(db)
    private val special = SpecialState(LocatedTimes(settings, engine), pauses)
    private val fatih =
        SavedLocation(
            "1766104",
            "İstanbul",
            "Fatih",
            Coordinates(41.019, 28.948),
            "Europe/Istanbul",
            LocationSource.LIST,
        )
    private val day = LocalDate(2027, 4, 9)
    private val times = engine.timesFor(day, fatih.coordinates, tz)

    @AfterTest
    fun close() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }

    @Test
    fun yediGunSonraSabahVaktininGirisindeDoner() =
        runTest {
            settings.setLocation(fatih)
            val now = times.ikindi + 10.minutes
            val period = assertNotNull(special.start(now, 7))
            assertEquals(now, period.start)
            assertEquals(engine.timesFor(day.plus(7, DateTimeUnit.DAY), fatih.coordinates, tz).imsak, period.plannedEnd)
            assertEquals(period, special.active(now + 1.minutes))
        }

    @Test
    fun gecedenSonraBaslarsaNamazGunuEsasAlinir() =
        runTest {
            settings.setLocation(fatih)
            // Gece 01:00: namaz günü hâlâ 9 Nisan (imsaka kadar); 1 gün → 10 Nisan imsakı.
            val night = times.yatsi + 180.minutes
            val period = assertNotNull(special.start(night, 1))
            assertEquals(engine.timesFor(day.plus(1, DateTimeUnit.DAY), fatih.coordinates, tz).imsak, period.plannedEnd)
        }

    @Test
    fun donduOncedenKapanir() =
        runTest {
            settings.setLocation(fatih)
            special.start(times.ogle, 3)
            special.end(times.ikindi)
            assertNull(special.active(times.ikindi + 1.minutes))
        }

    @Test
    fun konumYoksaBaslamazAralikDisiHata() =
        runTest {
            assertNull(special.start(times.ogle, 7))
            settings.setLocation(fatih)
            assertFailsWith<IllegalArgumentException> { special.start(times.ogle, 0) }
            assertFailsWith<IllegalArgumentException> { special.start(times.ogle, 41) }
        }
}
