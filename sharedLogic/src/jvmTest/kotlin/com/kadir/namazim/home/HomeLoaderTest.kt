package com.kadir.namazim.home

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
import com.kadir.namazim.data.ScenePlanRepository
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.data.createSettingsDataStore
import com.kadir.namazim.data.db.NamazimDatabase
import com.kadir.namazim.data.db.buildNamazimDatabase
import com.kadir.namazim.scene.SceneCatalog
import com.kadir.namazim.scene.SceneSelector
import com.kadir.namazim.stage.PrayerTitle
import com.kadir.namazim.stage.WidgetText
import com.kadir.namazim.streak.StreakCalculator
import com.kadir.namazim.time.Coordinates
import com.kadir.namazim.time.DiyanetEngine
import com.kadir.namazim.widget.WidgetModelLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

class HomeLoaderTest {
    private val tz = TimeZone.of("Europe/Istanbul")
    private val db = buildNamazimDatabase(Room.inMemoryDatabaseBuilder<NamazimDatabase>(), BundledSQLiteDriver())
    private val dir = Files.createTempDirectory("namazim-home").toFile()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings =
        SettingsRepository(createSettingsDataStore(dir.resolve("s.preferences_pb").path, scope = scope))
    private val records = PrayerRecordRepository(db)
    private val pauses = PauseRepository(db)
    private val engine = DiyanetEngine()
    private val located = LocatedTimes(settings, engine)
    private val streaks = StreakCalculator(located, settings, records, pauses)
    private val loader =
        HomeLoader(
            located,
            settings,
            records,
            pauses,
            WidgetModelLoader(
                located,
                settings,
                streaks,
                records,
                ScenePlanRepository(db),
                pauses,
                SceneSelector(SceneCatalog.scenes),
                random = Random(1),
            ),
        )
    private val fatih =
        SavedLocation(
            "1766104",
            "İstanbul",
            "Fatih",
            Coordinates(41.019, 28.948),
            "Europe/Istanbul",
            LocationSource.LIST,
        )

    // 2027-04-09 Cuma.
    private val day = LocalDate(2027, 4, 9)
    private val times = engine.timesFor(day, fatih.coordinates, tz)

    @AfterTest
    fun close() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }

    private suspend fun setUp(setup: LocalDate = day.minus(3, DateTimeUnit.DAY)) {
        settings.setLocation(fatih)
        settings.setSetupDate(setup)
    }

    private fun HomeModel.row(kind: TimeRowKind) = card.rows.first { it.kind == kind }

    @Test
    fun konumYoksaNull() =
        runTest {
            assertNull(loader.load(times.ogle))
        }

    @Test
    fun bugununKartiAltiSatirOAnkiVakitVurgulu() =
        runTest {
            setUp()
            val home = assertNotNull(loader.load(times.ikindi + 10.minutes))
            assertEquals(day, home.card.date)
            assertTrue(home.card.isToday)
            assertTrue(home.card.friday, "Cuma: öğle satırı Cuma yazar")
            assertEquals(TimeRowKind.entries, home.card.rows.map { it.kind })
            assertEquals(
                listOf(TimeRowKind.IKINDI),
                home.card.rows
                    .filter { it.current }
                    .map { it.kind },
            )
            assertNull(home.row(TimeRowKind.GUNES).mark, "Güneş'te çember yok")
            assertEquals(RowAction.NONE, home.row(TimeRowKind.GUNES).action)
            assertEquals(times.yatsi, home.row(TimeRowKind.YATSI).time)
            assertEquals("Fatih", home.location.district)
        }

    @Test
    fun sahneYazisindaKalanSureHerZaman() =
        runTest {
            setUp()
            // İkindinin başında widget yalnızca vakit adını yazar; uygulama kalan süreyi de (G-231).
            val now = times.ikindi + 10.minutes
            val home = assertNotNull(loader.load(now))
            assertEquals(WidgetText.Name(PrayerTitle.IKINDI), home.widget.state.text)
            assertEquals(
                WidgetText.NameWithRemaining(PrayerTitle.IKINDI, (times.aksam - now).inWholeMinutes.toInt()),
                home.sceneText,
            )
            // Kılınınca widget'ınki gibi.
            records.mark(PrayerRecord(day, Prayer.IKINDI, PrayerStatus.ON_TIME, now))
            assertEquals(WidgetText.Accepted, assertNotNull(loader.load(now)).sceneText)
        }

    @Test
    fun bugununIsaretleriGecmisGuneBakarkenDeBugunu() =
        runTest {
            setUp()
            records.mark(PrayerRecord(day, Prayer.OGLE, PrayerStatus.ON_TIME, times.ogle + 5.minutes))
            records.mark(PrayerRecord(day, Prayer.SABAH, PrayerStatus.KAZA, times.ogle + 6.minutes))
            val yesterday = day.minus(1, DateTimeUnit.DAY)
            val home = assertNotNull(loader.load(times.ikindi + 10.minutes, selected = yesterday))
            assertEquals(yesterday, home.card.date)
            assertEquals(listOf(Mark.KAZA, Mark.ON_TIME, Mark.EMPTY, Mark.EMPTY, Mark.EMPTY), home.todayMarks)
        }

    @Test
    fun dokunusKurallariVakitIciGecmisGelecek() =
        runTest {
            setUp()
            val home = assertNotNull(loader.load(times.ikindi + 10.minutes))
            assertEquals(RowAction.MARK, home.row(TimeRowKind.IMSAK).action, "Geçmiş vakit: damla")
            assertEquals(RowAction.MARK, home.row(TimeRowKind.IKINDI).action, "Vakit içi: yaprak")
            assertEquals(RowAction.NONE, home.row(TimeRowKind.AKSAM).action, "Henüz girmedi")
            assertEquals(Mark.EMPTY, home.row(TimeRowKind.AKSAM).mark)
        }

    @Test
    fun isaretliVakitGeriAlinirTakvimdeGorunur() =
        runTest {
            setUp()
            records.mark(PrayerRecord(day, Prayer.OGLE, PrayerStatus.ON_TIME, times.ogle + 5.minutes))
            val yesterday = day.minus(1, DateTimeUnit.DAY)
            records.mark(PrayerRecord(yesterday, Prayer.SABAH, PrayerStatus.KAZA, times.ogle - 1.days))
            val home = assertNotNull(loader.load(times.ikindi + 10.minutes))
            assertEquals(Mark.ON_TIME, home.row(TimeRowKind.OGLE).mark)
            assertEquals(RowAction.UNMARK, home.row(TimeRowKind.OGLE).action)
            // Takvim: dünden kurulum gününe, yeniden eskiye.
            assertEquals(3, home.history.size)
            assertEquals(yesterday, home.history.first().date)
            assertEquals(day.minus(3, DateTimeUnit.DAY), home.history.last().date)
            assertEquals(
                listOf(Mark.KAZA, Mark.EMPTY, Mark.EMPTY, Mark.EMPTY, Mark.EMPTY),
                home.history.first().marks,
            )
        }

    @Test
    fun gecmisGunGelecekGunVeKurulumSiniri() =
        runTest {
            setUp()
            val now = times.ikindi + 10.minutes
            val past = assertNotNull(loader.load(now, day.minus(2, DateTimeUnit.DAY))).card
            assertFalse(past.isToday)
            assertTrue(past.canGoBack)
            assertTrue(past.rows.filter { it.kind.prayer != null }.all { it.action == RowAction.MARK }, "Geçmiş: kaza")
            assertTrue(past.rows.none { it.current })

            val first = assertNotNull(loader.load(now, day.minus(30, DateTimeUnit.DAY))).card
            assertEquals(day.minus(3, DateTimeUnit.DAY), first.date, "Kurulum gününden geriye gidilmez")
            assertFalse(first.canGoBack)

            val future = assertNotNull(loader.load(now, day.plus(2, DateTimeUnit.DAY))).card
            assertTrue(future.isFuture)
            assertTrue(future.canGoForward)
            assertTrue(future.rows.all { it.action == RowAction.NONE }, "Gelecek günler salt okunur")

            val far = assertNotNull(loader.load(now, day.plus(400, DateTimeUnit.DAY))).card
            assertEquals(day.plus(HomeLoader.FUTURE_DAYS, DateTimeUnit.DAY), far.date, "İleriye sınır")
            assertFalse(far.canGoForward)
        }

    @Test
    fun ozelHalGunuNotrVeDokunulmaz() =
        runTest {
            setUp()
            pauses.startPause(times.imsak - 1.days, times.imsak + 3.days)
            val home = assertNotNull(loader.load(times.ikindi + 10.minutes))
            assertNotNull(home.activePause)
            assertEquals(Mark.PAUSED, home.row(TimeRowKind.IKINDI).mark)
            assertEquals(RowAction.NONE, home.row(TimeRowKind.IKINDI).action)
            assertTrue(home.history.first().paused)
            assertTrue(
                home.history
                    .first()
                    .marks
                    .all { it == Mark.PAUSED },
            )
            assertFalse(home.history.last().paused)
        }

    @Test
    fun geceYarisindanSonraYatsiHalaBugun() =
        runTest {
            setUp()
            // Gece 01:00: namaz günü hâlâ dün (imsaka kadar), yatsı o anki vakit.
            val home = assertNotNull(loader.load(times.ertesiImsak - 180.minutes))
            assertEquals(day, home.today)
            assertTrue(home.row(TimeRowKind.YATSI).current)
        }

    @Test
    fun kurulumGunuBugunseTakvimBos() =
        runTest {
            setUp(setup = day)
            val home = assertNotNull(loader.load(times.ikindi + 10.minutes))
            assertTrue(home.history.isEmpty())
            assertFalse(home.card.canGoBack)
        }

    @Test
    fun ozelHalVakitVakitBaslamadanOnceVeDondumdenSonraIsaretlenir() =
        runTest {
            setUp()
            // Özel hâl bugün ikindide başladı, akşamdan önce "Döndüm" dendi.
            pauses.startPause(times.ikindi + 30.minutes, times.ikindi + 3.days)
            pauses.endPause(times.aksam - 10.minutes)
            val home = assertNotNull(loader.load(times.aksam + 10.minutes))
            assertEquals(RowAction.MARK, home.row(TimeRowKind.OGLE).action, "Özel hâlden önceki vakit: kaza")
            assertEquals(Mark.PAUSED, home.row(TimeRowKind.IKINDI).mark)
            assertEquals(RowAction.NONE, home.row(TimeRowKind.IKINDI).action)
            assertEquals(RowAction.MARK, home.row(TimeRowKind.AKSAM).action, "Döndükten sonraki vakit")
            assertNull(home.activePause)
            assertTrue(home.history.none { it.paused })
        }
}
