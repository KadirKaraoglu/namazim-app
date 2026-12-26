package com.kadir.namazim.marking

import com.kadir.namazim.Prayer
import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.PrayerRecord
import com.kadir.namazim.data.PrayerRecordRepository
import com.kadir.namazim.data.PrayerStatus
import com.kadir.namazim.stage.PrayerWindow
import com.kadir.namazim.stage.prayerWindows
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** İşaretlemenin sonucu. */
sealed interface MarkResult {
    /** Kaydedildi: vaktinde (yaprak) ya da kaza (damla). */
    data class Marked(
        val record: PrayerRecord,
    ) : MarkResult

    /** Vakit zaten işaretli; kayıt değişmedi (çift dokunuş, yarış). */
    data class AlreadyMarked(
        val record: PrayerRecord,
    ) : MarkResult

    /** Konum seçilmemiş. */
    data object NotApplicable : MarkResult

    /** Vakit henüz girmedi; gelecek vakitler işaretlenemez. */
    data object NotYet : MarkResult
}

/**
 * "Kıldım" işaretleme kuralları (CLAUDE.md, "Aşama kuralları" kenar durumlar; "Uygulama ekranları").
 *
 * Her işaret **belirli bir vakit** içindir (namaz günü + vakit): widget, ekranda gösterdiği vakti gönderir; böylece
 * geç güncellenmiş bir widget'a dokunmak bir sonraki vakti işaretlemez. Durum işaret anına göre belirlenir: vakit
 * içindeyse vaktinde, vakit geçtiyse kaza; girmemiş vakit işaretlenemez. Zaten işaretli vakit değişmez; geri alma
 * ayrıdır ve onaysızdır. Kilit, çift dokunuşta iki kaydın yarışmasını önler.
 */
class PrayerMarking(
    private val located: LocatedTimes,
    private val records: PrayerRecordRepository,
) {
    private val lock = Mutex()

    /**
     * Widget dokunuşu: ekranda görünen [prayer] ([date] namaz günü). Widget'ın "kılındı" kuralıyla aynı: kayıt
     * vakit içinde yapılmışsa işaretli sayılır; vakit dışı eski bir kayıt (ör. saat geri alındı) yenisiyle değişir.
     */
    suspend fun markDisplayed(
        date: LocalDate,
        prayer: Prayer,
        now: Instant,
    ): MarkResult = mark(date, prayer, now) { existing, window -> existing.markedAt in window.start..<window.end }

    /** Uygulamadan işaretleme: vakitte zaten bir kayıt varsa (yaprak ya da damla) dokunulmaz. */
    suspend fun markInApp(
        date: LocalDate,
        prayer: Prayer,
        now: Instant,
    ): MarkResult = mark(date, prayer, now) { _, _ -> true }

    /** Geri alma (yalnızca uygulamadan, onaysız). */
    suspend fun unmark(
        date: LocalDate,
        prayer: Prayer,
    ) {
        lock.withLock { records.unmark(date, prayer) }
    }

    private suspend fun mark(
        date: LocalDate,
        prayer: Prayer,
        now: Instant,
        keepExisting: (PrayerRecord, PrayerWindow) -> Boolean,
    ): MarkResult =
        lock.withLock {
            val times = located.current()?.timesFor?.invoke(date) ?: return@withLock MarkResult.NotApplicable
            val window = prayerWindows(times).first { it.prayer == prayer }
            val existing = records.recordsFor(date)[prayer]
            when {
                existing != null && keepExisting(existing, window) -> MarkResult.AlreadyMarked(existing)
                now < window.start -> MarkResult.NotYet
                else -> {
                    val status = if (now < window.end) PrayerStatus.ON_TIME else PrayerStatus.KAZA
                    val record = PrayerRecord(date, prayer, status, now)
                    records.mark(record)
                    MarkResult.Marked(record)
                }
            }
        }
}
