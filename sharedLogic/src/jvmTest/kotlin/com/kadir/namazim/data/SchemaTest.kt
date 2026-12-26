package com.kadir.namazim.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.kadir.namazim.Prayer
import com.kadir.namazim.data.db.NamazimDatabase
import com.kadir.namazim.data.db.buildNamazimDatabase
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/**
 * Dışa aktarılan şemalar ile kod uyumlu mu ve göçler kayıtları koruyor mu (G-150). Her yeni sürümde buraya
 * "v(N-1) → vN göçü kayıtları korur" testi eklenir; şema dosyası (schemas/) aynı commit'te gelir.
 */
class SchemaTest {
    private val dir = Files.createTempDirectory("namazim-schema")
    private val dbPath = dir.resolve(NamazimDatabase.FILE_NAME)
    private val schemas = Paths.get("schemas")

    @AfterTest
    fun cleanup() {
        dir.toFile().deleteRecursively()
    }

    @Test
    fun surum1SemasindanKurulanDosyaUygulamaylaAcilir() =
        runTest {
            val helper =
                MigrationTestHelper(
                    schemaDirectoryPath = schemas,
                    databasePath = dbPath,
                    driver = BundledSQLiteDriver(),
                    databaseClass = NamazimDatabase::class,
                )
            // Şema dosyasından (kod değil) kurulan v1 veritabanına ham SQL ile kayıt yazılır.
            helper.createDatabase(1).apply {
                execSQL("INSERT INTO prayer_record (epochDay, prayer, status, markedAtMillis) VALUES (20553, 4, 1, 0)")
                close()
            }
            // Uygulama aynı dosyayı açar: Room şema kimliğini doğrular, kayıt okunur.
            val db =
                buildNamazimDatabase(Room.databaseBuilder<NamazimDatabase>(dbPath.toString()), BundledSQLiteDriver())
            val record = PrayerRecordRepository(db).recordsFor(LocalDate.fromEpochDays(20553)).getValue(Prayer.YATSI)
            assertEquals(PrayerStatus.KAZA, record.status)
            db.close()
        }

    @Test
    fun goc1den2yeKayitlarKorunurVeGunlukTablosuGelir() =
        runTest {
            val helper =
                MigrationTestHelper(
                    schemaDirectoryPath = schemas,
                    databasePath = dbPath,
                    driver = BundledSQLiteDriver(),
                    databaseClass = NamazimDatabase::class,
                )
            helper.createDatabase(1).apply {
                execSQL("INSERT INTO prayer_record (epochDay, prayer, status, markedAtMillis) VALUES (20553, 1, 0, 5)")
                execSQL("INSERT INTO scene_assignment (epochDay, prayer, sceneId) VALUES (20553, 1, 'S-IL-01')")
                execSQL("INSERT INTO pause_period (startMillis, plannedEndMillis, endedAtMillis) VALUES (1, 2, NULL)")
                close()
            }
            // Room, 2. sürüm şemasıyla birebir aynı sonucu doğrular.
            helper.runMigrationsAndValidate(2).close()

            val db =
                buildNamazimDatabase(Room.databaseBuilder<NamazimDatabase>(dbPath.toString()), BundledSQLiteDriver())
            val date = LocalDate.fromEpochDays(20553)
            assertEquals(PrayerStatus.ON_TIME, PrayerRecordRepository(db).recordsFor(date).getValue(Prayer.OGLE).status)
            assertEquals("S-IL-01", ScenePlanRepository(db).scenesFor(date).getValue(Prayer.OGLE))
            assertEquals(1, PauseRepository(db).pauses().size)
            TimingLogRepository(
                db,
            ).record(TimingEntry(Instant.fromEpochMilliseconds(10), Instant.fromEpochMilliseconds(20)))
            assertEquals(1, TimingLogRepository(db).since(Instant.fromEpochMilliseconds(0)).size)
            db.close()
        }

    @Test
    fun goc2den3eKayitlarKorunurVeHataGunluguGelir() =
        runTest {
            val helper =
                MigrationTestHelper(
                    schemaDirectoryPath = schemas,
                    databasePath = dbPath,
                    driver = BundledSQLiteDriver(),
                    databaseClass = NamazimDatabase::class,
                )
            helper.createDatabase(2).apply {
                execSQL("INSERT INTO prayer_record (epochDay, prayer, status, markedAtMillis) VALUES (20553, 2, 0, 5)")
                execSQL("INSERT INTO timing_log (plannedMillis, actualMillis) VALUES (10, 20)")
                close()
            }
            helper.runMigrationsAndValidate(3).close()

            val db =
                buildNamazimDatabase(Room.databaseBuilder<NamazimDatabase>(dbPath.toString()), BundledSQLiteDriver())
            val date = LocalDate.fromEpochDays(20553)
            assertEquals(
                PrayerStatus.ON_TIME,
                PrayerRecordRepository(db).recordsFor(date).getValue(Prayer.IKINDI).status,
            )
            assertEquals(1, TimingLogRepository(db).since(Instant.fromEpochMilliseconds(0)).size)
            ErrorLogRepository(db).record(ErrorEntry(Instant.fromEpochMilliseconds(30), "test", "x"))
            assertEquals(1, ErrorLogRepository(db).since(Instant.fromEpochMilliseconds(0)).size)
            db.close()
        }
}
