package com.kadir.namazim.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PrayerRecordDao {
    @Upsert
    suspend fun upsert(record: PrayerRecordEntity)

    @Query("DELETE FROM prayer_record WHERE epochDay = :epochDay AND prayer = :prayer")
    suspend fun delete(
        epochDay: Long,
        prayer: Int,
    )

    @Query("SELECT * FROM prayer_record WHERE epochDay BETWEEN :fromDay AND :toDay ORDER BY epochDay, prayer")
    suspend fun between(
        fromDay: Long,
        toDay: Long,
    ): List<PrayerRecordEntity>

    @Query("SELECT * FROM prayer_record WHERE epochDay BETWEEN :fromDay AND :toDay ORDER BY epochDay, prayer")
    fun observeBetween(
        fromDay: Long,
        toDay: Long,
    ): Flow<List<PrayerRecordEntity>>

    @Query("DELETE FROM prayer_record")
    suspend fun deleteAll()
}

@Dao
interface SceneAssignmentDao {
    @Upsert
    suspend fun upsertAll(assignments: List<SceneAssignmentEntity>)

    @Query("SELECT * FROM scene_assignment WHERE epochDay = :epochDay ORDER BY prayer")
    suspend fun forDay(epochDay: Long): List<SceneAssignmentEntity>

    /** [beforeDay] gününden önceki son [limit] vakit, yeniden eskiye. */
    @Query(
        "SELECT * FROM scene_assignment WHERE epochDay < :beforeDay ORDER BY epochDay DESC, prayer DESC LIMIT :limit",
    )
    suspend fun latestBefore(
        beforeDay: Long,
        limit: Int,
    ): List<SceneAssignmentEntity>

    @Query("DELETE FROM scene_assignment")
    suspend fun deleteAll()
}

@Dao
interface PausePeriodDao {
    @Insert
    suspend fun insert(period: PausePeriodEntity): Long

    /** [atMillis] anında açık olan dönemleri o anda kapatır. */
    @Query(
        "UPDATE pause_period SET endedAtMillis = :atMillis " +
            "WHERE startMillis <= :atMillis AND COALESCE(endedAtMillis, plannedEndMillis) > :atMillis",
    )
    suspend fun endActive(atMillis: Long)

    @Query(
        "SELECT * FROM pause_period " +
            "WHERE startMillis <= :atMillis AND COALESCE(endedAtMillis, plannedEndMillis) > :atMillis " +
            "ORDER BY startMillis DESC LIMIT 1",
    )
    suspend fun activeAt(atMillis: Long): PausePeriodEntity?

    @Query("SELECT * FROM pause_period ORDER BY startMillis")
    suspend fun all(): List<PausePeriodEntity>

    @Query("SELECT * FROM pause_period ORDER BY startMillis")
    fun observeAll(): Flow<List<PausePeriodEntity>>

    @Query("DELETE FROM pause_period")
    suspend fun deleteAll()
}

@Dao
interface TimingLogDao {
    @Insert
    suspend fun insert(entry: TimingLogEntity)

    @Query("SELECT * FROM timing_log WHERE plannedMillis >= :fromMillis ORDER BY plannedMillis DESC")
    suspend fun since(fromMillis: Long): List<TimingLogEntity>

    @Query("DELETE FROM timing_log WHERE plannedMillis < :beforeMillis")
    suspend fun deleteBefore(beforeMillis: Long)

    @Query("DELETE FROM timing_log")
    suspend fun deleteAll()
}

@Dao
interface ErrorLogDao {
    @Insert
    suspend fun insert(entry: ErrorLogEntity)

    @Query("SELECT * FROM error_log WHERE atMillis >= :fromMillis ORDER BY atMillis DESC")
    suspend fun since(fromMillis: Long): List<ErrorLogEntity>

    @Query("DELETE FROM error_log WHERE atMillis < :beforeMillis")
    suspend fun deleteBefore(beforeMillis: Long)

    @Query("DELETE FROM error_log")
    suspend fun deleteAll()
}
