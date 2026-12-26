package com.kadir.namazim.widget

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
import com.kadir.namazim.stage.StatusLine
import com.kadir.namazim.stage.WidgetMode
import com.kadir.namazim.streak.StreakCalculator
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
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

class WidgetModelLoaderTest {
    private val tz = TimeZone.of("Europe/Istanbul")
    private val db = buildNamazimDatabase(Room.inMemoryDatabaseBuilder<NamazimDatabase>(), BundledSQLiteDriver())
    private val dir = Files.createTempDirectory("namazim-widget").toFile()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings =
        SettingsRepository(createSettingsDataStore(dir.resolve("s.preferences_pb").path, scope = scope))
    private val records = PrayerRecordRepository(db)
    private val scenePlans = ScenePlanRepository(db)
    private val pauses = PauseRepository(db)
    private val engine = DiyanetEngine()

    private fun loader(seed: Int = 1) =
        WidgetModelLoader(
            LocatedTimes(settings, engine),
            settings,
            StreakCalculator(LocatedTimes(settings, engine), settings, records, pauses),
            records,
            scenePlans,
            pauses,
            SceneSelector(SceneCatalog.scenes),
            random = Random(seed),
        )

    private val istanbul =
        SavedLocation(
            "9541",
            "İstanbul",
            "İstanbul",
            Coordinates(41.010, 28.970),
            "Europe/Istanbul",
            LocationSource.LIST,
        )
    private val day = LocalDate(2027, 4, 10)
    private val times = engine.timesFor(day, istanbul.coordinates, tz)

    private fun local(hhmm: String) = LocalDateTime.parse("${day}T$hhmm").toInstant(tz)

    @AfterTest
    fun close() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }

    @Test
    fun konumYoksaKurulum() =
        runTest {
            assertEquals(WidgetModel.NeedsSetup, loader().load(local("12:00")))
        }

    @Test
    fun ogleVaktindeCanliModelVeSahnelerKaydedilir() =
        runTest {
            settings.setLocation(istanbul)
            val now = times.ogle + 10.minutes
            val model = assertIs<WidgetModel.Live>(loader().load(now))
            assertEquals(Prayer.OGLE, model.state.scenePrayer)
            assertEquals(WidgetMode.ACTIVE, model.state.mode)
            val saved = scenePlans.scenesFor(day)
            assertEquals(Prayer.entries.toSet(), saved.keys)
            assertEquals(saved.getValue(Prayer.OGLE), model.sceneId)
            // Başka tohumla yeniden yükleme aynı sahneyi verir (kayıtlı plan).
            assertEquals(model.sceneId, assertIs<WidgetModel.Live>(loader(seed = 99).load(now)).sceneId)
        }

    @Test
    fun ayniAndaYuklenenWidgetlarAyniSahneyiGosterir() =
        runTest {
            settings.setLocation(istanbul)
            val shared = loader()
            val now = times.aksam + 5.minutes
            val models =
                List(8) { async(Dispatchers.Default) { shared.load(now) } }
                    .awaitAll()
                    .map { assertIs<WidgetModel.Live>(it).sceneId }
            assertEquals(1, models.toSet().size, "$models")
            assertEquals(scenePlans.scenesFor(day).getValue(Prayer.AKSAM), models.first())
        }

    @Test
    fun sonrakiGuncellemeAnlari() =
        runTest {
            assertEquals(null, loader().nextUpdates(local("12:00")))
            settings.setLocation(istanbul)
            // Akşamın ilk yarısında: sıradaki geçiş aşama 2, dakika tiki kalan sürenin görünme anı.
            val now = times.aksam + 1.minutes
            val next = loader().nextUpdates(now)!!
            val length = times.yatsi - times.aksam
            assertEquals(times.aksam + length / 2, next.transition)
            assertEquals(times.yatsi - 45.minutes, next.minuteTick)
            // Kılındıktan sonra dakika tiki yok, geçiş yine planlı.
            records.mark(PrayerRecord(day, Prayer.AKSAM, PrayerStatus.ON_TIME, now))
            assertEquals(null, loader().nextUpdates(now)!!.minuteTick)
            // Ara ver dönemi, bitişi bir sonraki geçişten önceyse geçiş olarak gelir.
            pauses.startPause(now, now + 5.minutes)
            assertEquals(now + 5.minutes, loader().nextUpdates(now + 1.minutes)!!.transition)
        }

    @Test
    fun vakitSatiriVeDakikaTiki() =
        runTest {
            assertEquals(null, loader().loadStatus(local("12:00")))
            settings.setLocation(istanbul)
            // Akşamın girişinden 1 dk sonra: satır kalan süreyi gösterir, dakika tiki bir dakika sonra.
            val now = times.aksam + 1.minutes
            val line = assertIs<StatusLine.Remaining>(loader().loadStatus(now))
            assertEquals(((times.yatsi - now).inWholeMinutes).toInt(), line.minutes)
            assertEquals(now + 1.minutes, loader().nextUpdates(now, withStatusLine = true)!!.minuteTick)
            // Satır kapalıyken widget'ın tiki (kalan sürenin görünme anı) değişmez.
            assertEquals(times.yatsi - 45.minutes, loader().nextUpdates(now)!!.minuteTick)
            // Kılınınca sıradaki vakit; dakika tiki yok.
            records.mark(PrayerRecord(day, Prayer.AKSAM, PrayerStatus.ON_TIME, now))
            assertEquals(StatusLine.Prayed(PrayerTitle.YATSI, times.yatsi), loader().loadStatus(now))
            assertEquals(null, loader().nextUpdates(now, withStatusLine = true)!!.minuteTick)
            // Özel hâlde satır yok.
            pauses.startPause(now, now + 1.days)
            assertEquals(null, loader().loadStatus(now + 1.minutes))
        }

    @Test
    fun kaydirilanSatirGeriGelmeAninaKadarGizli() =
        runTest {
            settings.setLocation(istanbul)
            settings.setStatusNotification(true)
            val now = times.aksam + 1.minutes
            val back = times.yatsi - 45.minutes
            // "Hep dursun"da kaydırma satırı gizlemez.
            settings.setStatusDismissedAt(now)
            assertEquals(null, loader().statusHiddenUntil(now))
            // "Kaydırınca gitsin": seçim değişince eski kaydırma unutulur.
            settings.setStatusDismissible(true)
            assertEquals(null, settings.current().statusDismissedAt)
            settings.setStatusDismissedAt(now)
            assertEquals(back, loader().statusHiddenUntil(now))
            // Gizliyken dakika tiki yok; alarm geri gelme anını bekler.
            assertEquals(back, loader().nextUpdates(now, withStatusLine = true)!!.minuteTick)
            // Uygulamadaki kalan süre etkilenmez.
            assertIs<StatusLine.Remaining>(loader().loadStatus(now))
            assertEquals(null, loader().statusHiddenUntil(back))
            // Kılınınca akşam atlanır, yatsının son 45 dakikası (ertesi imsaktan önce) beklenir.
            records.mark(PrayerRecord(day, Prayer.AKSAM, PrayerStatus.ON_TIME, now + 1.minutes))
            assertEquals(times.ertesiImsak - 45.minutes, loader().statusHiddenUntil(now + 2.minutes))
            // Satır kapatılıp açılınca kaydırma unutulur.
            settings.setStatusNotification(false)
            assertEquals(null, settings.current().statusDismissedAt)
        }

    @Test
    fun seriWidgetModeli() =
        runTest {
            assertEquals(StreakWidgetModel.NeedsSetup, loader().loadStreak(local("12:00")))
            settings.setLocation(istanbul)
            settings.setSetupDateIfAbsent(day)
            records.mark(PrayerRecord(day, Prayer.SABAH, PrayerStatus.KAZA, times.ogle))
            records.mark(PrayerRecord(day, Prayer.OGLE, PrayerStatus.ON_TIME, times.ogle + 5.minutes))
            records.mark(PrayerRecord(day, Prayer.IKINDI, PrayerStatus.ON_TIME, times.ikindi + 5.minutes))
            val model = assertIs<StreakWidgetModel.Live>(loader().loadStreak(times.ikindi + 10.minutes))
            assertEquals(1, model.current)
            assertEquals(
                mapOf(
                    Prayer.SABAH to PrayerStatus.KAZA,
                    Prayer.OGLE to PrayerStatus.ON_TIME,
                    Prayer.IKINDI to PrayerStatus.ON_TIME,
                ),
                model.today,
            )
            // Sahne widget'ında seri rozeti: seri > 0 ve ayar açık.
            val live = assertIs<WidgetModel.Live>(loader().load(times.ikindi + 10.minutes))
            assertTrue(live.showStreak)
            settings.setShowStreakOnWidget(false)
            assertEquals(false, assertIs<WidgetModel.Live>(loader().load(times.ikindi + 10.minutes)).showStreak)
        }

    @Test
    fun sahneVeSeriWidgetiYalnizcaKilinincaSeriGosterir() =
        runTest {
            settings.setLocation(istanbul)
            settings.setSetupDateIfAbsent(day)
            // Aşama 1–4: sahne.
            assertEquals(false, assertIs<WidgetModel.Live>(loader().load(times.ogle + 10.minutes)).showsStreakCard)
            // Bekleme hâli, sabah kılınmamış: sahne.
            assertEquals(false, assertIs<WidgetModel.Live>(loader().load(times.gunes + 10.minutes)).showsStreakCard)
            records.mark(PrayerRecord(day, Prayer.SABAH, PrayerStatus.ON_TIME, times.imsak + 5.minutes))
            // Bekleme hâli, sabah kılınmış: seri kartı.
            assertTrue(assertIs<WidgetModel.Live>(loader().load(times.gunes + 10.minutes)).showsStreakCard)
            records.mark(PrayerRecord(day, Prayer.OGLE, PrayerStatus.ON_TIME, times.ogle + 5.minutes))
            // Kılındı (aşama 5): seri kartı.
            assertTrue(assertIs<WidgetModel.Live>(loader().load(times.ogle + 10.minutes)).showsStreakCard)
            // Özel hâl: sakin sahne.
            pauses.startPause(times.ikindi, times.ikindi + 7.days)
            assertEquals(false, assertIs<WidgetModel.Live>(loader().load(times.ikindi + 10.minutes)).showsStreakCard)
        }

    @Test
    fun widgetYazisiSecenekleriAyardanGelir() =
        runTest {
            settings.setLocation(istanbul)
            val now = times.ikindi + 10.minutes
            val plain = assertIs<WidgetModel.Live>(loader().load(now))
            assertEquals(false to false, plain.largeText to plain.textBackground)
            settings.setWidgetText(large = true, background = true)
            val styled = assertIs<WidgetModel.Live>(loader().load(now))
            assertEquals(true to true, styled.largeText to styled.textBackground)
        }

    @Test
    fun kilindiVeAraVerDepodanOkunur() =
        runTest {
            settings.setLocation(istanbul)
            val now = times.ikindi + 5.minutes
            records.mark(PrayerRecord(day, Prayer.IKINDI, PrayerStatus.ON_TIME, now))
            assertEquals(WidgetMode.PRAYED, assertIs<WidgetModel.Live>(loader().load(now + 1.minutes)).state.mode)

            pauses.startPause(now, now + 60.minutes)
            assertEquals(WidgetMode.PAUSED, assertIs<WidgetModel.Live>(loader().load(now + 2.minutes)).state.mode)
        }

    @Test
    fun geceYarisindanSonraOncekiNamazGunu() =
        runTest {
            settings.setLocation(istanbul)
            val afterMidnight = LocalDateTime.parse("2027-04-11T01:30").toInstant(tz)
            val model = assertIs<WidgetModel.Live>(loader().load(afterMidnight))
            assertEquals(day, model.times.date)
            assertEquals(Prayer.YATSI, model.state.scenePrayer)
            // Ertesi günün sahneleri henüz seçilmedi; yalnızca o namaz günü planlandı.
            assertTrue(scenePlans.scenesFor(LocalDate(2027, 4, 11)).isEmpty())
        }

    @Test
    fun ardisikGunlerinSahneleriKurallaraUyar() =
        runTest {
            settings.setLocation(istanbul)
            val picked = mutableListOf<String>()
            for (offset in 0 until 6) {
                val date = LocalDate.fromEpochDays(day.toEpochDays() + offset)
                loader(seed = offset).load(engine.timesFor(date, istanbul.coordinates, tz).ogle)
                picked += Prayer.entries.map { scenePlans.scenesFor(date).getValue(it) }
            }
            val group = SceneCatalog.scenes.associate { it.id to it.group }
            assertTrue(picked.zipWithNext().none { (a, b) -> group[a] == group[b] }, "$picked")
            assertTrue(picked.indices.all { i -> picked[i] !in picked.subList(maxOf(0, i - 10), i) }, "$picked")
        }
}
