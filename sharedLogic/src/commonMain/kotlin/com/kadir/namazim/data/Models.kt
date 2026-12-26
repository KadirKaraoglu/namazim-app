package com.kadir.namazim.data

import com.kadir.namazim.Prayer
import com.kadir.namazim.time.CalculationSettings
import com.kadir.namazim.time.Coordinates
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Instant

/** Bir vaktin nasıl işaretlendiği: vakit içinde (yaprak) ya da vakit geçtikten sonra (kaza, damla). */
enum class PrayerStatus {
    ON_TIME,
    KAZA,
}

/** Kılındı kaydı. [date] namaz günüdür (G-022): gece yarısından sonra kılınan yatsı önceki güne aittir. */
data class PrayerRecord(
    val date: LocalDate,
    val prayer: Prayer,
    val status: PrayerStatus,
    val markedAt: Instant,
)

/**
 * Ara ver (özel hâl) dönemi. [plannedEnd] seçilen gün sayısından gelir; erken dönüşte ("Döndüm")
 * [endedAt] yazılır.
 */
data class PausePeriod(
    val id: Long,
    val start: Instant,
    val plannedEnd: Instant,
    val endedAt: Instant? = null,
) {
    val end: Instant get() = endedAt ?: plannedEnd

    operator fun contains(instant: Instant): Boolean = instant >= start && instant < end
}

enum class LocationSource {
    /** "Konumumu bul": cihaz konumundan en yakın ilçe. */
    DEVICE,

    /** "Listeden seç". */
    LIST,
}

/**
 * Kullanıcının konumu (CLAUDE.md, "Veri modeli"). Türkiye'de ilçe ve ilçe merkezinin koordinatı tutulur,
 * cihazın GPS konumu saklanmaz (Tur 9). Yalnızca son konum tutulur.
 */
data class SavedLocation(
    /** İlçe kimliği (G-222, OpenStreetMap numarası); ilçe listesinden önceki kayıtlarda boş olabilir. */
    val districtId: String?,
    val city: String,
    val district: String,
    val coordinates: Coordinates,
    val timeZoneId: String,
    val source: LocationSource,
) {
    val timeZone: TimeZone get() = TimeZone.of(timeZoneId)
}

/** Ayarlar (DataStore). Varsayılanlar ilk açılıştaki değerlerdir. */
data class UserSettings(
    val location: SavedLocation? = null,
    /** Seri hoşgörüsü (G-021): günün seriyi sürdürmesi için gereken vakit sayısı, 1..5. */
    val minPrayersPerDay: Int = DEFAULT_MIN_PRAYERS,
    val vibration: Boolean = true,
    /** Sahne widget'ının köşesinde seri sayısı (G-216). */
    val showStreakOnWidget: Boolean = true,
    /** Ek erişilebilirlik (G-092): widget yazısı daha büyük. Cihazda deneniyor (A-003). */
    val widgetLargeText: Boolean = false,
    /** Ek erişilebilirlik (G-092): widget yazısının arkasında yarı saydam koyu zemin. Cihazda deneniyor (A-003). */
    val widgetTextBackground: Boolean = false,
    /** Bildirim çubuğunda vakit (G-231): sessiz, kalıcı satır. Varsayılan kapalı. */
    val statusNotification: Boolean = false,
    /** Satır kaydırılınca (G-232): `false` "Hep dursun" (varsayılan), `true` "Kaydırınca gitsin". */
    val statusDismissible: Boolean = false,
    /** Durum, ayar değil: "Kaydırınca gitsin"de satırın kaydırıldığı an; satır geri gelince silinir. */
    val statusDismissedAt: Instant? = null,
    val calculation: CalculationSettings = CalculationSettings(),
    /** Kurulum günü: takvim bu güne kadar geri gider. */
    val setupDate: LocalDate? = null,
    val onboardingCompleted: Boolean = false,
) {
    companion object {
        const val DEFAULT_MIN_PRAYERS = 3
        val MIN_PRAYERS_RANGE = 1..5
    }
}

/** Zamanlama günlüğü kaydı (G-105). [delay] eksi olamaz pratikte; alarm erken çalışmaz. */
data class TimingEntry(
    val planned: Instant,
    val actual: Instant,
) {
    val delay: Duration get() = actual - planned
}

/** Hata günlüğünün bir satırı: ne zaman, nerede (ör. "widget"), teknik metin (istisna türü ve iletisi). */
data class ErrorEntry(
    val at: Instant,
    val place: String,
    val message: String,
)
