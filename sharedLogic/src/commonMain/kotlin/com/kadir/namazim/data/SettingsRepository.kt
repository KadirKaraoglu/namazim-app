package com.kadir.namazim.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kadir.namazim.time.CalculationMethod
import com.kadir.namazim.time.CalculationSettings
import com.kadir.namazim.time.Coordinates
import com.kadir.namazim.time.DiyanetZone
import com.kadir.namazim.time.MinuteAdjustments
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import okio.Path.Companion.toPath
import kotlin.enums.enumEntries
import kotlin.time.Instant

/**
 * Ayar dosyası; dosya yolunu platform verir (Android'de uygulamanın dosya klasörü).
 *
 * @param onCorruption Dosya bozuksa çağrılır (yerel günlüğe yazmak için); ayarlar varsayılana döner.
 * @param scope DataStore'un çalıştığı kapsam; testler kapatabilsin diye dışarıdan verilebilir.
 */
fun createSettingsDataStore(
    path: String,
    onCorruption: (Throwable) -> Unit = {},
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(
        // Bozuk dosyada uygulama çökmesin, varsayılan ayarlarla açılsın; kayıtlar Room'da, etkilenmez.
        corruptionHandler =
            ReplaceFileCorruptionHandler { error ->
                onCorruption(error)
                emptyPreferences()
            },
        scope = scope,
        produceFile = { path.toPath() },
    )

/**
 * Ayarlar (G-150: DataStore). Okunamayan ya da geçersiz bir değer varsayılana döner; ayarlar uygulamayı
 * hiçbir zaman açılamaz hâle getirmez.
 */
@Suppress("TooManyFunctions") // Her ayarın kendi yazıcısı var; ayar ekledikçe büyür.
class SettingsRepository(
    private val store: DataStore<Preferences>,
) {
    val settings: Flow<UserSettings> = store.data.map { it.toSettings() }

    suspend fun current(): UserSettings = settings.first()

    suspend fun setLocation(location: SavedLocation?) {
        store.edit { p ->
            if (location == null) {
                Keys.locationKeys.forEach { p.remove(it) }
            } else {
                location.districtId?.let { p[Keys.DISTRICT_ID] = it } ?: p.remove(Keys.DISTRICT_ID)
                p[Keys.CITY] = location.city
                p[Keys.DISTRICT] = location.district
                p[Keys.LATITUDE] = location.coordinates.latitude
                p[Keys.LONGITUDE] = location.coordinates.longitude
                p[Keys.TIME_ZONE] = location.timeZoneId
                p[Keys.LOCATION_SOURCE] = location.source.name
            }
        }
    }

    suspend fun setMinPrayersPerDay(value: Int) {
        require(value in UserSettings.MIN_PRAYERS_RANGE) { "Seri hoşgörüsü 1..5 olmalı: $value" }
        store.edit { it[Keys.MIN_PRAYERS] = value }
    }

    /** Satır açılıp kapanınca ya da kaydırma seçimi değişince önceki kaydırma unutulur (G-232). */
    suspend fun setStatusNotification(enabled: Boolean) {
        store.edit {
            it[Keys.STATUS_NOTIFICATION] = enabled
            it.remove(Keys.STATUS_DISMISSED_AT)
        }
    }

    suspend fun setStatusDismissible(dismissible: Boolean) {
        store.edit {
            it[Keys.STATUS_DISMISSIBLE] = dismissible
            it.remove(Keys.STATUS_DISMISSED_AT)
        }
    }

    /** Satırın kaydırıldığı an; `null` satır görünür. */
    suspend fun setStatusDismissedAt(at: Instant?) {
        store.edit { p ->
            at?.let { p[Keys.STATUS_DISMISSED_AT] = it.toEpochMilliseconds() } ?: p.remove(Keys.STATUS_DISMISSED_AT)
        }
    }

    suspend fun setVibration(enabled: Boolean) {
        store.edit { it[Keys.VIBRATION] = enabled }
    }

    suspend fun setShowStreakOnWidget(enabled: Boolean) {
        store.edit { it[Keys.STREAK_ON_WIDGET] = enabled }
    }

    /** Widget yazısı seçenekleri (G-092): büyük yazı, yazının arkasında koyu zemin. */
    suspend fun setWidgetText(
        large: Boolean,
        background: Boolean,
    ) {
        store.edit {
            it[Keys.WIDGET_LARGE_TEXT] = large
            it[Keys.WIDGET_TEXT_BACKGROUND] = background
        }
    }

    suspend fun setCalculation(calculation: CalculationSettings) {
        store.edit { p ->
            p[Keys.METHOD] = calculation.method.name
            p[Keys.ZONE] = calculation.zone.name
            Keys.adjustments.zip(calculation.adjustments.asList()).forEach { (key, value) -> p[key] = value }
        }
    }

    /** Kurulum günü yalnızca bir kez yazılır; sonraki çağrılar değiştirmez. */
    suspend fun setSetupDateIfAbsent(date: LocalDate) {
        store.edit { if (Keys.SETUP_DATE !in it) it[Keys.SETUP_DATE] = date.toEpochDays() }
    }

    /** Kurulum gününü değiştirir: yalnızca geliştirici ekranı ve testler için (normalde [setSetupDateIfAbsent]). */
    suspend fun setSetupDate(date: LocalDate) {
        store.edit { it[Keys.SETUP_DATE] = date.toEpochDays() }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        store.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    /** "Tüm verilerimi sil". */
    suspend fun clear() {
        store.edit { it.clear() }
    }
}

private fun Preferences.toSettings(): UserSettings {
    val defaults = UserSettings()
    return UserSettings(
        location = toLocation(),
        minPrayersPerDay =
            this[Keys.MIN_PRAYERS]?.takeIf { it in UserSettings.MIN_PRAYERS_RANGE } ?: defaults.minPrayersPerDay,
        vibration = this[Keys.VIBRATION] ?: defaults.vibration,
        showStreakOnWidget = this[Keys.STREAK_ON_WIDGET] ?: defaults.showStreakOnWidget,
        widgetLargeText = this[Keys.WIDGET_LARGE_TEXT] ?: defaults.widgetLargeText,
        widgetTextBackground = this[Keys.WIDGET_TEXT_BACKGROUND] ?: defaults.widgetTextBackground,
        statusNotification = this[Keys.STATUS_NOTIFICATION] ?: defaults.statusNotification,
        statusDismissible = this[Keys.STATUS_DISMISSIBLE] ?: defaults.statusDismissible,
        statusDismissedAt = this[Keys.STATUS_DISMISSED_AT]?.let(Instant::fromEpochMilliseconds),
        calculation = toCalculation(),
        setupDate = this[Keys.SETUP_DATE]?.let(LocalDate::fromEpochDays),
        onboardingCompleted = this[Keys.ONBOARDING_DONE] ?: defaults.onboardingCompleted,
    )
}

private fun Preferences.toLocation(): SavedLocation? =
    runCatching {
        SavedLocation(
            districtId = this[Keys.DISTRICT_ID],
            city = this[Keys.CITY] ?: return null,
            district = this[Keys.DISTRICT] ?: return null,
            coordinates = Coordinates(this[Keys.LATITUDE] ?: return null, this[Keys.LONGITUDE] ?: return null),
            timeZoneId = this[Keys.TIME_ZONE] ?: return null,
            source = enumOrNull<LocationSource>(this[Keys.LOCATION_SOURCE]) ?: LocationSource.LIST,
        ).also { it.timeZone } // Geçersiz saat dilimi burada yakalanır.
    }.getOrNull()

private fun Preferences.toCalculation(): CalculationSettings {
    val defaults = CalculationSettings()
    // Her düzeltme ayrı denetlenir: geçersiz olan 0'a döner, diğerleri korunur.
    val adjustments = Keys.adjustments.map { key -> this[key]?.takeIf { it in MinuteAdjustments.RANGE } ?: 0 }
    return CalculationSettings(
        method = enumOrNull<CalculationMethod>(this[Keys.METHOD]) ?: defaults.method,
        adjustments = MinuteAdjustments.fromList(adjustments),
        zone = enumOrNull<DiyanetZone>(this[Keys.ZONE]) ?: defaults.zone,
    )
}

private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
    enumEntries<E>().firstOrNull {
        it.name == name
    }

/** Anahtar adları bir kez yazıldıktan sonra değişmez (eski ayarlar okunamaz olur). */
private object Keys {
    // Anahtar adları ilk sürümden ("bölge") kaldı; değişirse kayıtlı konum okunamaz.
    val DISTRICT_ID = stringPreferencesKey("location_region_id")
    val CITY = stringPreferencesKey("location_city")
    val DISTRICT = stringPreferencesKey("location_region")
    val LATITUDE = doublePreferencesKey("location_latitude")
    val LONGITUDE = doublePreferencesKey("location_longitude")
    val TIME_ZONE = stringPreferencesKey("location_time_zone")
    val LOCATION_SOURCE = stringPreferencesKey("location_source")
    val locationKeys = listOf(DISTRICT_ID, CITY, DISTRICT, LATITUDE, LONGITUDE, TIME_ZONE, LOCATION_SOURCE)

    val MIN_PRAYERS = intPreferencesKey("streak_min_prayers")
    val VIBRATION = booleanPreferencesKey("vibration")
    val STREAK_ON_WIDGET = booleanPreferencesKey("streak_on_widget")
    val WIDGET_LARGE_TEXT = booleanPreferencesKey("widget_large_text")
    val WIDGET_TEXT_BACKGROUND = booleanPreferencesKey("widget_text_background")
    val STATUS_NOTIFICATION = booleanPreferencesKey("status_notification")
    val STATUS_DISMISSIBLE = booleanPreferencesKey("status_dismissible")
    val STATUS_DISMISSED_AT = longPreferencesKey("status_dismissed_at")
    val METHOD = stringPreferencesKey("calc_method")
    val ZONE = stringPreferencesKey("calc_zone")
    val adjustments =
        listOf("imsak", "gunes", "ogle", "ikindi", "aksam", "yatsi").map { intPreferencesKey("adjust_$it") }
    val SETUP_DATE = longPreferencesKey("setup_epoch_day")
    val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
}
