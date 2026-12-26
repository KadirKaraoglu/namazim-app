package com.kadir.namazim.data.db

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.SQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlin.coroutines.CoroutineContext

/**
 * Uygulama ve widget'ın ortak veritabanı (G-150). Şema değişince sürüm artar, göç yazılır ve test edilir;
 * yıkıcı göç (fallbackToDestructiveMigration) **asla** kullanılmaz. Şemalar `sharedLogic/schemas/`'ta.
 */
@Database(
    entities = [
        PrayerRecordEntity::class,
        SceneAssignmentEntity::class,
        PausePeriodEntity::class,
        TimingLogEntity::class,
        ErrorLogEntity::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        // 2: zamanlama günlüğü tablosu eklendi (G-105).
        AutoMigration(from = 1, to = 2),
        // 3: hata günlüğü tablosu eklendi (G-090, G-159).
        AutoMigration(from = 2, to = 3),
    ],
)
@ConstructedBy(NamazimDatabaseConstructor::class)
abstract class NamazimDatabase : RoomDatabase() {
    abstract fun records(): PrayerRecordDao

    abstract fun scenes(): SceneAssignmentDao

    abstract fun pauses(): PausePeriodDao

    abstract fun timingLog(): TimingLogDao

    abstract fun errorLog(): ErrorLogDao

    companion object {
        const val FILE_NAME = "namazim.db"
    }
}

/** Room derlemede her hedef için gerçeğini üretir. */
@Suppress("KotlinNoActualForExpect")
expect object NamazimDatabaseConstructor : RoomDatabaseConstructor<NamazimDatabase> {
    override fun initialize(): NamazimDatabase
}

/**
 * Platformun verdiği kurucudan veritabanını kurar. Android'de dosya yolu ve sürücü `androidApp`'te verilir;
 * böylece bu modül Android API'si içermez.
 */
fun buildNamazimDatabase(
    builder: RoomDatabase.Builder<NamazimDatabase>,
    driver: SQLiteDriver,
    queryContext: CoroutineContext = Dispatchers.IO,
): NamazimDatabase =
    builder
        .setDriver(driver)
        .setQueryCoroutineContext(queryContext)
        .build()
