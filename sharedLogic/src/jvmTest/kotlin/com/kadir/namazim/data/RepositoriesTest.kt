package com.kadir.namazim.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.kadir.namazim.Prayer
import com.kadir.namazim.data.db.NamazimDatabase
import com.kadir.namazim.data.db.PrayerRecordEntity
import com.kadir.namazim.data.db.SceneAssignmentEntity
import com.kadir.namazim.data.db.buildNamazimDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class RepositoriesTest {
    private val db = buildNamazimDatabase(Room.inMemoryDatabaseBuilder<NamazimDatabase>(), BundledSQLiteDriver())
    private val records = PrayerRecordRepository(db)
    private val scenes = ScenePlanRepository(db)
    private val pauses = PauseRepository(db)
    private val day = LocalDate(2027, 4, 10)
    private val t0 = Instant.parse("2027-04-10T10:00:00Z")

    @AfterTest
    fun close() = db.close()

    @Test
    fun isaretleOkuGeriAl() =
        runTest {
            records.mark(PrayerRecord(day, Prayer.OGLE, PrayerStatus.ON_TIME, t0))
            records.mark(PrayerRecord(day, Prayer.SABAH, PrayerStatus.KAZA, t0))
            assertEquals(setOf(Prayer.SABAH, Prayer.OGLE), records.recordsFor(day).keys)
            assertEquals(PrayerStatus.KAZA, records.recordsFor(day).getValue(Prayer.SABAH).status)
            assertEquals(t0, records.recordsFor(day).getValue(Prayer.OGLE).markedAt)

            records.unmark(day, Prayer.OGLE)
            assertEquals(setOf(Prayer.SABAH), records.recordsFor(day).keys)
            // Başka günün kaydı etkilenmez.
            assertTrue(records.recordsFor(LocalDate(2027, 4, 9)).isEmpty())
        }

    @Test
    fun ayniVaktinIkinciIsaretiOncekininYerineGecer() =
        runTest {
            records.mark(PrayerRecord(day, Prayer.AKSAM, PrayerStatus.KAZA, t0))
            records.mark(PrayerRecord(day, Prayer.AKSAM, PrayerStatus.ON_TIME, t0 + 1.hours))
            val records = records.recordsBetween(day, day)
            assertEquals(1, records.size)
            assertEquals(PrayerStatus.ON_TIME, records.single().status)
        }

    @Test
    fun aralikTarihVeVakitSirasiyla() =
        runTest {
            val d2 = LocalDate(2027, 4, 11)
            records.mark(PrayerRecord(d2, Prayer.SABAH, PrayerStatus.ON_TIME, t0))
            records.mark(PrayerRecord(day, Prayer.YATSI, PrayerStatus.ON_TIME, t0))
            records.mark(PrayerRecord(day, Prayer.SABAH, PrayerStatus.ON_TIME, t0))
            records.mark(PrayerRecord(LocalDate(2027, 4, 12), Prayer.SABAH, PrayerStatus.ON_TIME, t0))
            assertEquals(
                listOf(day to Prayer.SABAH, day to Prayer.YATSI, d2 to Prayer.SABAH),
                records.recordsBetween(day, d2).map { it.date to it.prayer },
            )
        }

    @Test
    fun kayitAkisiDegisinceYayar() =
        runTest {
            val flow = records.observeRecordsBetween(day, day)
            assertEquals(emptyList(), flow.first())
            records.mark(PrayerRecord(day, Prayer.IKINDI, PrayerStatus.ON_TIME, t0))
            assertEquals(listOf(Prayer.IKINDI), flow.first().map { it.prayer })
        }

    @Test
    fun sahneAtamalariVeGecmis() =
        runTest {
            val d1 = LocalDate(2027, 4, 8)
            val d2 = LocalDate(2027, 4, 9)
            scenes.saveScenes(d1, Prayer.entries.associateWith { "A-${it.name}" })
            scenes.saveScenes(d2, Prayer.entries.associateWith { "B-${it.name}" })
            scenes.saveScenes(day, mapOf(Prayer.SABAH to "C-SABAH"))

            assertEquals(mapOf(Prayer.SABAH to "C-SABAH"), scenes.scenesFor(day))
            // Geçmiş: günden önceki son 7 vakit, eskiden yeniye.
            assertEquals(
                listOf("A-AKSAM", "A-YATSI", "B-SABAH", "B-OGLE", "B-IKINDI", "B-AKSAM", "B-YATSI"),
                scenes.sceneHistoryBefore(day, 7),
            )
            // Kayıt üzerine yazılabilir (ör. katalogdan kalkan sahne yeniden seçildi).
            scenes.saveScenes(day, mapOf(Prayer.SABAH to "C-YENI"))
            assertEquals("C-YENI", scenes.scenesFor(day).getValue(Prayer.SABAH))
        }

    @Test
    fun araVerDonemleri() =
        runTest {
            val pause = pauses.startPause(t0, t0 + 7.days)
            assertEquals(pause, pauses.activePause(t0 + 1.days))
            assertNull(pauses.activePause(t0 - 1.hours))
            assertNull(pauses.activePause(t0 + 7.days))

            pauses.endPause(t0 + 2.days)
            assertNull(pauses.activePause(t0 + 3.days))
            assertEquals(t0 + 2.days, pauses.pauses().single().end)
            assertEquals(1, pauses.observePauses().first().size)
            assertFailsWith<IllegalArgumentException> { pauses.startPause(t0, t0) }
        }

    @Test
    fun araVerTekDonemVeDondumBitisiIleriKaydirmaz() =
        runTest {
            // Onaya iki kez dokunuldu: ilk dönem kapanır, tek açık dönem kalır.
            pauses.startPause(t0, t0 + 7.days)
            val second = pauses.startPause(t0 + 1.hours, t0 + 7.days)
            assertEquals(second, pauses.activePause(t0 + 2.days))
            pauses.endPause(t0 + 3.days)
            assertNull(pauses.activePause(t0 + 4.days))
            assertEquals(listOf(t0 + 1.hours, t0 + 3.days), pauses.pauses().map { it.end })

            // Süresi dolmuş dönemde "Döndüm" bitişi ileri kaydırmaz.
            val expired = pauses.startPause(t0 + 10.days, t0 + 11.days)
            pauses.endPause(t0 + 12.days)
            assertEquals(t0 + 11.days, pauses.pauses().single { it.id == expired.id }.end)
        }

    @Test
    fun bilinmeyenKodluSatirAtlanir() =
        runTest {
            records.mark(PrayerRecord(day, Prayer.OGLE, PrayerStatus.ON_TIME, t0))
            // Daha yeni bir sürümün yedeğinden gelmiş gibi: bilinmeyen durum ve vakit kodları.
            db.records().upsert(PrayerRecordEntity(day.toEpochDays(), 1, 7, 0))
            db.records().upsert(PrayerRecordEntity(day.toEpochDays(), 9, 0, 0))
            db.scenes().upsertAll(listOf(SceneAssignmentEntity(day.toEpochDays(), 9, "X")))
            assertTrue(records.recordsFor(day).isEmpty())
            assertTrue(scenes.scenesFor(day).isEmpty())
        }

    @Test
    fun zamanlamaGunluguYediGunTutulur() =
        runTest {
            val log = TimingLogRepository(db)
            log.record(TimingEntry(t0 - 8.days, t0 - 8.days + 1.minutes))
            log.record(TimingEntry(t0 - 1.days, t0 - 1.days + 30.seconds))
            log.record(TimingEntry(t0, t0 + 2.minutes))
            val recent = log.since(t0 - 30.days)
            // 8 gün önceki kayıt son kayıtla birlikte silindi; yeniden eskiye sıralı.
            assertEquals(listOf(t0, t0 - 1.days), recent.map { it.planned })
            assertEquals(2.minutes, recent.first().delay)
        }

    @Test
    fun hataGunluguYediGunTutulurUzunMetinKesilir() =
        runTest {
            val log = ErrorLogRepository(db)
            log.record(ErrorEntry(t0 - 8.days, "alarm", "eski"))
            log.record(ErrorEntry(t0 - 1.days, "widget", "dün"))
            log.record(ErrorEntry(t0, "widget", "x".repeat(ErrorLogRepository.MAX_MESSAGE + 100)))
            val recent = log.since(t0 - 30.days)
            assertEquals(listOf(t0, t0 - 1.days), recent.map { it.at })
            assertEquals(ErrorLogRepository.MAX_MESSAGE, recent.first().message.length)
            assertEquals("dün", recent.last().message)
        }

    @Test
    fun tumVerileriSil() =
        runTest {
            records.mark(PrayerRecord(day, Prayer.OGLE, PrayerStatus.ON_TIME, t0))
            scenes.saveScenes(day, mapOf(Prayer.OGLE to "S"))
            pauses.startPause(t0, t0 + 1.days)
            TimingLogRepository(db).record(TimingEntry(t0, t0))
            ErrorLogRepository(db).record(ErrorEntry(t0, "widget", "x"))
            db.deleteAllData()
            assertTrue(records.recordsBetween(day, day).isEmpty())
            assertTrue(scenes.scenesFor(day).isEmpty())
            assertTrue(pauses.pauses().isEmpty())
            assertTrue(TimingLogRepository(db).since(t0 - 1.days).isEmpty())
            assertTrue(ErrorLogRepository(db).since(t0 - 1.days).isEmpty())
        }

    @Test
    fun dosyadakiVeriYenidenAcilistaKalir() =
        runTest {
            val dir = Files.createTempDirectory("namazim-db")
            val path = dir.resolve(NamazimDatabase.FILE_NAME).toString()

            fun open() = buildNamazimDatabase(Room.databaseBuilder<NamazimDatabase>(path), BundledSQLiteDriver())

            try {
                val first = open()
                PrayerRecordRepository(first).mark(PrayerRecord(day, Prayer.YATSI, PrayerStatus.KAZA, t0))
                first.close()

                val second = open()
                try {
                    val record = PrayerRecordRepository(second).recordsFor(day).getValue(Prayer.YATSI)
                    assertEquals(PrayerStatus.KAZA, record.status)
                } finally {
                    second.close()
                }
            } finally {
                dir.toFile().deleteRecursively()
            }
        }
}
