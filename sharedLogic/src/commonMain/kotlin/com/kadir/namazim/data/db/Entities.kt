package com.kadir.namazim.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/*
 * Tablolar yalnızca ilkel türler tutar; dönüşüm depoda (Repository) yapılır. Tarih = namaz gününün
 * epoch günü, an = epoch milisaniye. Vakit ve durum, enum sırasından bağımsız sabit kodlarla saklanır
 * (DbCodes.kt): enum'a yeni değer eklenmesi ya da sıranın değişmesi eski kayıtları bozmaz.
 */

@Entity(tableName = "prayer_record", primaryKeys = ["epochDay", "prayer"])
data class PrayerRecordEntity(
    val epochDay: Long,
    val prayer: Int,
    val status: Int,
    val markedAtMillis: Long,
)

/** Bir vakte atanan sahne (günün planı, G-037). Sahne geçmişi de bu tablodan okunur. */
@Entity(tableName = "scene_assignment", primaryKeys = ["epochDay", "prayer"])
data class SceneAssignmentEntity(
    val epochDay: Long,
    val prayer: Int,
    val sceneId: String,
)

@Entity(tableName = "pause_period")
data class PausePeriodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startMillis: Long,
    val plannedEndMillis: Long,
    val endedAtMillis: Long?,
)

/** Zamanlama günlüğü (G-105): her aşama geçişi alarmının planlanan ve gerçekleşen anı. 7 gün tutulur. */
@Entity(tableName = "timing_log")
data class TimingLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plannedMillis: Long,
    val actualMillis: Long,
)

/**
 * Hata günlüğü (G-090, G-159): yalnızca cihazda, 7 gün. Yer ve teknik hata metni tutulur; namaz kaydı, konum
 * ya da kişisel bilgi yazılmaz. Kullanıcı isterse geri bildirime eklenir (K11d-2).
 */
@Entity(tableName = "error_log")
data class ErrorLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atMillis: Long,
    val place: String,
    val message: String,
)
