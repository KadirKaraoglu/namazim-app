package com.kadir.namazim.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.kadir.namazim.Prayer
import com.kadir.namazim.data.db.ErrorLogEntity
import com.kadir.namazim.data.db.NamazimDatabase
import com.kadir.namazim.data.db.PausePeriodEntity
import com.kadir.namazim.data.db.PrayerRecordEntity
import com.kadir.namazim.data.db.SceneAssignmentEntity
import com.kadir.namazim.data.db.TimingLogEntity
import com.kadir.namazim.data.db.code
import com.kadir.namazim.data.db.prayerOf
import com.kadir.namazim.data.db.statusOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/*
 * Room üzerindeki depolar. Uygulama ve widget aynı nesneleri kullanır. Depolar yalnızca saklar; hangi
 * işaretin kaza olduğu gibi kurallar iş mantığındadır.
 */

/** Kılındı kayıtları. */
class PrayerRecordRepository(
    private val db: NamazimDatabase,
) {
    suspend fun mark(record: PrayerRecord) {
        db.records().upsert(record.toEntity())
    }

    suspend fun unmark(
        date: LocalDate,
        prayer: Prayer,
    ) {
        db.records().delete(date.toEpochDays(), prayer.code)
    }

    suspend fun recordsFor(date: LocalDate): Map<Prayer, PrayerRecord> =
        recordsBetween(date, date).associateBy { it.prayer }

    /** [from]..[to] (ikisi dahil) günlerinin kayıtları, tarih ve vakit sırasıyla. */
    suspend fun recordsBetween(
        from: LocalDate,
        to: LocalDate,
    ): List<PrayerRecord> = db.records().between(from.toEpochDays(), to.toEpochDays()).mapNotNull { it.toModel() }

    fun observeRecordsBetween(
        from: LocalDate,
        to: LocalDate,
    ): Flow<List<PrayerRecord>> =
        db.records().observeBetween(from.toEpochDays(), to.toEpochDays()).map { list ->
            list.mapNotNull { it.toModel() }
        }
}

/** Günün planı: vakitlere atanan sahneler ve sahne seçicinin geçmişi. */
class ScenePlanRepository(
    private val db: NamazimDatabase,
) {
    suspend fun scenesFor(date: LocalDate): Map<Prayer, String> =
        db
            .scenes()
            .forDay(date.toEpochDays())
            .mapNotNull { e -> prayerOf(e.prayer)?.let { it to e.sceneId } }
            .toMap()

    suspend fun saveScenes(
        date: LocalDate,
        scenes: Map<Prayer, String>,
    ) {
        db.scenes().upsertAll(scenes.map { (prayer, id) -> SceneAssignmentEntity(date.toEpochDays(), prayer.code, id) })
    }

    /** [date] gününden önceki son [limit] vaktin sahneleri, eskiden yeniye (sahne seçicinin geçmişi). */
    suspend fun sceneHistoryBefore(
        date: LocalDate,
        limit: Int,
    ): List<String> =
        db
            .scenes()
            .latestBefore(date.toEpochDays(), limit)
            .asReversed()
            .map { it.sceneId }
}

/** Ara ver (özel hâl) dönemleri. */
class PauseRepository(
    private val db: NamazimDatabase,
) {
    /**
     * Yeni dönem başlatır. Aynı anda tek dönem olur: açık bir dönem varsa aynı işlemde [start] anında kapanır
     * (ör. onaya iki kez dokunuldu). Böylece "Döndüm" her zaman tek dönemi kapatır.
     */
    suspend fun startPause(
        start: Instant,
        plannedEnd: Instant,
    ): PausePeriod {
        require(plannedEnd > start) { "Ara ver bitişi başlangıçtan sonra olmalı" }
        val entity = PausePeriodEntity(startMillis = start.ms, plannedEndMillis = plannedEnd.ms, endedAtMillis = null)
        val id =
            db.useWriterConnection { connection ->
                connection.immediateTransaction {
                    db.pauses().endActive(start.ms)
                    db.pauses().insert(entity)
                }
            }
        return entity.copy(id = id).toModel()
    }

    /**
     * Erken dönüş ("Döndüm"): [at] anında açık olan dönemi [at] anında kapatır. Açık dönem yoksa (süresi
     * dolmuş ya da zaten kapanmış) hiçbir şey değişmez; bitiş hiçbir zaman ileri kaymaz, başlangıçtan geriye düşmez.
     */
    suspend fun endPause(at: Instant) {
        db.pauses().endActive(at.ms)
    }

    suspend fun pauses(): List<PausePeriod> = db.pauses().all().map { it.toModel() }

    fun observePauses(): Flow<List<PausePeriod>> = db.pauses().observeAll().map { list -> list.map { it.toModel() } }

    suspend fun activePause(at: Instant): PausePeriod? = db.pauses().activeAt(at.ms)?.toModel()
}

/** Zamanlama günlüğü (G-105): yalnızca cihazda, son [RETENTION_DAYS] gün. */
class TimingLogRepository(
    private val db: NamazimDatabase,
) {
    /** Kaydeder ve süresi geçen kayıtları siler. */
    suspend fun record(entry: TimingEntry) {
        db.timingLog().insert(TimingLogEntity(plannedMillis = entry.planned.ms, actualMillis = entry.actual.ms))
        db.timingLog().deleteBefore((entry.actual - RETENTION_DAYS.days).ms)
    }

    /** [since] anından sonra planlanan kayıtlar, yeniden eskiye. */
    suspend fun since(since: Instant): List<TimingEntry> =
        db.timingLog().since(since.ms).map {
            TimingEntry(Instant.fromEpochMilliseconds(it.plannedMillis), Instant.fromEpochMilliseconds(it.actualMillis))
        }

    companion object {
        const val RETENTION_DAYS = 7
    }
}

/** Hata günlüğü (G-090, G-159): yalnızca cihazda, son [RETENTION_DAYS] gün. */
class ErrorLogRepository(
    private val db: NamazimDatabase,
) {
    /** Kaydeder ve süresi geçen kayıtları siler. Uzun metin [MAX_MESSAGE] karakterde kesilir. */
    suspend fun record(entry: ErrorEntry) {
        db.errorLog().insert(
            ErrorLogEntity(atMillis = entry.at.ms, place = entry.place, message = entry.message.take(MAX_MESSAGE)),
        )
        db.errorLog().deleteBefore((entry.at - RETENTION_DAYS.days).ms)
    }

    /** [since] anından sonraki kayıtlar, yeniden eskiye. */
    suspend fun since(since: Instant): List<ErrorEntry> =
        db
            .errorLog()
            .since(
                since.ms,
            ).map { ErrorEntry(Instant.fromEpochMilliseconds(it.atMillis), it.place, it.message) }

    companion object {
        const val RETENTION_DAYS = 7
        const val MAX_MESSAGE = 500
    }
}

/** "Tüm verilerimi sil": bütün tablolar tek işlemde boşalır (ayarlar ayrıca, [SettingsRepository.clear]). */
suspend fun NamazimDatabase.deleteAllData() {
    useWriterConnection { connection ->
        connection.immediateTransaction {
            records().deleteAll()
            scenes().deleteAll()
            pauses().deleteAll()
            timingLog().deleteAll()
            errorLog().deleteAll()
        }
    }
}

private val Instant.ms: Long get() = toEpochMilliseconds()

private fun PrayerRecord.toEntity() = PrayerRecordEntity(date.toEpochDays(), prayer.code, status.code, markedAt.ms)

private fun PrayerRecordEntity.toModel(): PrayerRecord? =
    PrayerRecord(
        date = LocalDate.fromEpochDays(epochDay),
        prayer = prayerOf(prayer) ?: return null,
        status = statusOf(status) ?: return null,
        markedAt = Instant.fromEpochMilliseconds(markedAtMillis),
    )

private fun PausePeriodEntity.toModel() =
    PausePeriod(
        id = id,
        start = Instant.fromEpochMilliseconds(startMillis),
        plannedEnd = Instant.fromEpochMilliseconds(plannedEndMillis),
        endedAt = endedAtMillis?.let(Instant::fromEpochMilliseconds),
    )
