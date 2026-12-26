package com.kadir.namazim.marking

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.kadir.namazim.Prayer
import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.PrayerRecord
import com.kadir.namazim.data.PrayerRecordRepository
import com.kadir.namazim.data.PrayerStatus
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class PrayerMarkingTest {
    private val tz = TimeZone.of("Europe/Istanbul")
    private val db = buildNamazimDatabase(Room.inMemoryDatabaseBuilder<NamazimDatabase>(), BundledSQLiteDriver())
    private val dir = Files.createTempDirectory("namazim-mark").toFile()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings =
        SettingsRepository(createSettingsDataStore(dir.resolve("s.preferences_pb").path, scope = scope))
    private val records = PrayerRecordRepository(db)
    private val engine = DiyanetEngine()
    private val marking = PrayerMarking(LocatedTimes(settings, engine), records)
    private val istanbul =
        SavedLocation("x", "İstanbul", "İstanbul", Coordinates(41.010, 28.970), "Europe/Istanbul", LocationSource.LIST)
    private val day = LocalDate(2027, 4, 10)
    private val times = engine.timesFor(day, istanbul.coordinates, tz)

    @AfterTest
    fun close() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }

    @Test
    fun konumYoksaIsaretlemeYok() =
        runTest {
            assertEquals(MarkResult.NotApplicable, marking.markDisplayed(day, Prayer.OGLE, times.ogle + 5.minutes))
        }

    @Test
    fun widgetGosterdigiVaktiVaktindeIsaretler() =
        runTest {
            settings.setLocation(istanbul)
            val now = times.ikindi + 10.minutes
            val result = assertIs<MarkResult.Marked>(marking.markDisplayed(day, Prayer.IKINDI, now))
            assertEquals(PrayerStatus.ON_TIME, result.record.status)
            assertEquals(now, records.recordsFor(day).getValue(Prayer.IKINDI).markedAt)
            // T-147: ikinci dokunuş kaydı değiştirmez.
            assertIs<MarkResult.AlreadyMarked>(marking.markDisplayed(day, Prayer.IKINDI, now + 1.minutes))
            assertEquals(now, records.recordsFor(day).getValue(Prayer.IKINDI).markedAt)
        }

    @Test
    fun gecGuncellenenWidgetGosterdigiVaktiIsaretler() =
        runTest {
            settings.setLocation(istanbul)
            // İkindi girdi ama widget hâlâ öğleyi gösteriyordu: öğle işaretlenir (vakti geçtiği için kaza),
            // ikindi işaretlenmez.
            val result =
                assertIs<MarkResult.Marked>(
                    marking.markDisplayed(
                        day,
                        Prayer.OGLE,
                        times.ikindi + 30.minutes / 60,
                    ),
                )
            assertEquals(Prayer.OGLE, result.record.prayer)
            assertEquals(PrayerStatus.KAZA, result.record.status)
            assertTrue(Prayer.IKINDI !in records.recordsFor(day))
        }

    @Test
    fun vakitDisiEskiKayitWidgettanYenilenir() =
        runTest {
            settings.setLocation(istanbul)
            // Saat geri alınmış: akşamın kaydı vakit dışında görünüyor; widget kılınmamış gösterir, dokunuş yeniler.
            records.mark(PrayerRecord(day, Prayer.AKSAM, PrayerStatus.ON_TIME, times.yatsi + 60.minutes))
            val now = times.aksam + 5.minutes
            val result = assertIs<MarkResult.Marked>(marking.markDisplayed(day, Prayer.AKSAM, now))
            assertEquals(now, result.record.markedAt)
        }

    @Test
    fun ciftDokunusTekKayit() =
        runTest {
            settings.setLocation(istanbul)
            val now = times.aksam + 5.minutes
            val results =
                List(5) { async(Dispatchers.Default) { marking.markDisplayed(day, Prayer.AKSAM, now) } }.awaitAll()
            assertEquals(1, results.count { it is MarkResult.Marked })
            assertEquals(4, results.count { it is MarkResult.AlreadyMarked })
        }

    @Test
    fun gecemeYarisindanSonraYatsiOncekiGuneYazilir() =
        runTest {
            settings.setLocation(istanbul)
            // T-204: widget o namaz gününün yatsısını gösterir; gece yarısından sonra kılınan yatsı o güne yazılır.
            val afterMidnight = times.ertesiImsak - 60.minutes
            val result = assertIs<MarkResult.Marked>(marking.markDisplayed(day, Prayer.YATSI, afterMidnight))
            assertEquals(day, result.record.date)
            assertEquals(PrayerStatus.ON_TIME, result.record.status)
        }

    @Test
    fun uygulamadanVakitIcindeVaktindeGectiyseKaza() =
        runTest {
            settings.setLocation(istanbul)
            val inWindow = assertIs<MarkResult.Marked>(marking.markInApp(day, Prayer.AKSAM, times.aksam + 5.minutes))
            assertEquals(PrayerStatus.ON_TIME, inWindow.record.status)
            // T-142: vakit bittikten sonra işaret kaza.
            val late = assertIs<MarkResult.Marked>(marking.markInApp(day, Prayer.SABAH, times.ogle))
            assertEquals(PrayerStatus.KAZA, late.record.status)
            // Geçmiş gün de kaza.
            val past = assertIs<MarkResult.Marked>(marking.markInApp(LocalDate(2027, 4, 8), Prayer.OGLE, times.ogle))
            assertEquals(PrayerStatus.KAZA, past.record.status)
        }

    @Test
    fun uygulamadanIkinciIsaretVaktindeKaydiKazayaCevirmez() =
        runTest {
            settings.setLocation(istanbul)
            marking.markInApp(day, Prayer.OGLE, times.ogle + 10.minutes)
            assertIs<MarkResult.AlreadyMarked>(marking.markInApp(day, Prayer.OGLE, times.aksam))
            assertEquals(PrayerStatus.ON_TIME, records.recordsFor(day).getValue(Prayer.OGLE).status)
        }

    @Test
    fun girmemisVakitIsaretlenemez() =
        runTest {
            settings.setLocation(istanbul)
            assertEquals(MarkResult.NotYet, marking.markInApp(day, Prayer.YATSI, times.aksam))
            assertEquals(MarkResult.NotYet, marking.markInApp(LocalDate(2027, 4, 11), Prayer.SABAH, times.aksam))
            assertTrue(records.recordsFor(day).isEmpty())
        }

    @Test
    fun geriAlmaKaydiSiler() =
        runTest {
            settings.setLocation(istanbul)
            marking.markInApp(day, Prayer.OGLE, times.ogle + 1.minutes)
            marking.unmark(day, Prayer.OGLE)
            assertTrue(records.recordsFor(day).isEmpty())
        }
}
