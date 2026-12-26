package com.kadir.namazim.streak

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.kadir.namazim.Prayer
import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.PauseRepository
import com.kadir.namazim.data.PrayerRecord
import com.kadir.namazim.data.PrayerRecordRepository
import com.kadir.namazim.data.PrayerStatus
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.data.createSettingsDataStore
import com.kadir.namazim.data.db.NamazimDatabase
import com.kadir.namazim.data.db.buildNamazimDatabase
import com.kadir.namazim.stage.PrayerTitle
import com.kadir.namazim.stage.TapAction
import com.kadir.namazim.stage.WidgetMode
import com.kadir.namazim.stage.WidgetState
import com.kadir.namazim.stage.WidgetText
import com.kadir.namazim.time.Coordinates
import com.kadir.namazim.time.DiyanetEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class StreakCalculatorTest {
    private val tz = TimeZone.of("Europe/Istanbul")
    private val db = buildNamazimDatabase(Room.inMemoryDatabaseBuilder<NamazimDatabase>(), BundledSQLiteDriver())
    private val dir = Files.createTempDirectory("namazim-streak").toFile()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings =
        SettingsRepository(createSettingsDataStore(dir.resolve("s.preferences_pb").path, scope = scope))
    private val records = PrayerRecordRepository(db)
    private val pauses = PauseRepository(db)
    private val engine = DiyanetEngine()
    private val calculator = StreakCalculator(LocatedTimes(settings, engine), settings, records, pauses)
    private val istanbul =
        SavedLocation("x", "İstanbul", "İstanbul", Coordinates(41.010, 28.970), "Europe/Istanbul", LocationSource.LIST)
    private val first = LocalDate(2027, 4, 1)

    private fun date(i: Int) = LocalDate.fromEpochDays(first.toEpochDays() + i)

    private fun times(i: Int) = engine.timesFor(date(i), istanbul.coordinates, tz)

    /** Gün i'de ilk [n] vakti kendi vakitlerinde işaretler. */
    private suspend fun pray(
        i: Int,
        n: Int,
    ) {
        val t = times(i)
        val starts = listOf(t.imsak, t.ogle, t.ikindi, t.aksam, t.yatsi)
        Prayer.entries.take(n).forEachIndexed { k, p ->
            records.mark(PrayerRecord(date(i), p, PrayerStatus.ON_TIME, starts[k] + 5.minutes))
        }
    }

    @AfterTest
    fun close() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }

    @Test
    fun konumYoksaOzetYok() =
        runTest {
            assertNull(calculator.summary(times(0).ogle))
        }

    @Test
    fun kurulumGunundenBugune() =
        runTest {
            settings.setLocation(istanbul)
            settings.setSetupDateIfAbsent(first)
            pray(0, 3)
            pray(1, 5)
            pray(2, 3)
            val s = calculator.summary(times(2).yatsi + 10.minutes)!!
            assertEquals(3, s.current)
            assertTrue(s.todayMet)
            // Kurulum gününden önceki kayıtlar sayılmaz.
            pray(-5, 5)
            assertEquals(3, calculator.summary(times(2).yatsi + 10.minutes)!!.current)
        }

    @Test
    fun t204_geceYarisindanSonraKilinanYatsiOncekiGune() =
        runTest {
            settings.setLocation(istanbul)
            settings.setSetupDateIfAbsent(first)
            pray(0, 2)
            // Yatsı, gece yarısından sonra (ertesi takvim günü) ama imsaktan önce: gün 0'a sayılır.
            records.mark(PrayerRecord(date(0), Prayer.YATSI, PrayerStatus.ON_TIME, times(0).ertesiImsak - 30.minutes))
            val s = calculator.summary(times(0).ertesiImsak - 10.minutes)!!
            assertEquals(1, s.current)
            assertTrue(s.todayMet)
        }

    @Test
    fun araVerGunuSeriyiKirmaz() =
        runTest {
            settings.setLocation(istanbul)
            settings.setSetupDateIfAbsent(first)
            pray(0, 3)
            pauses.startPause(times(1).imsak + 60.minutes, times(2).imsak - 60.minutes)
            pray(2, 3)
            assertEquals(2, calculator.summary(times(2).yatsi)!!.current)
        }

    @Test
    fun hosgoruSiniriAyardanOkunur() =
        runTest {
            settings.setLocation(istanbul)
            settings.setSetupDateIfAbsent(first)
            pray(0, 2)
            pray(1, 2)
            assertEquals(0, calculator.summary(times(1).yatsi)!!.current)
            settings.setMinPrayersPerDay(2)
            assertEquals(2, calculator.summary(times(1).yatsi)!!.current)
        }

    @Test
    fun donumNoktasiDokunusu() {
        val active =
            WidgetState(WidgetMode.ACTIVE, Prayer.YATSI, 2, WidgetText.Name(PrayerTitle.YATSI), TapAction.MARK_PRAYED)
        val config = StreakConfig(3)
        // Dün 9 gün; bugün 2 vakit kılındı, bu dokunuş 3.: seri 10 olur → kutlama.
        val nine = StreakSummary(current = 9, longest = 9, todayCount = 2, todayMet = false, ifTodayMet = 10)
        assertTrue(celebratesOnTap(active, nine, config))
        // Bugün 1 vakit: bu dokunuşla sınır tutmaz.
        assertFalse(celebratesOnTap(active, nine.copy(todayCount = 1), config))
        // Bugün zaten tuttu: yeni dönüm noktası yok.
        assertFalse(celebratesOnTap(active, nine.copy(todayMet = true), config))
        // Dönüm noktası değil (seri 8 olurdu).
        assertFalse(celebratesOnTap(active, nine.copy(ifTodayMet = 8), config))
        // Dokunuş işaretleme yapmıyorsa (kılınmış, bekleme, ara ver) kutlama yok.
        assertFalse(celebratesOnTap(active.copy(tapAction = TapAction.OPEN_APP), nine, config))
    }
}
