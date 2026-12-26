package com.kadir.namazim.location

import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.time.Coordinates
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** "Konumumu bul" sonucu. */
sealed interface DeviceLocationResult {
    data class Saved(
        val district: District,
    ) : DeviceLocationResult

    /** En yakın ilçe merkezi çok uzak: ilk sürüm yalnızca Türkiye (G-203). Kayıtlı konum değişmez. */
    data object OutsideTurkey : DeviceLocationResult
}

/** Uygulama açılışında cihaz konumu başka bir ilçeye düştü; vakitler sessizce güncellendi (bilgi satırı için). */
data class DistrictChange(
    val from: String,
    val to: District,
)

/**
 * Konum seçimi ve güncellenmesi (CLAUDE.md, "Konum"). Yalnızca ilçe ve ilçe merkezinin koordinatı kaydedilir;
 * cihazın kendi konumu saklanmaz (Tur 9). Kayıttan sonra widget ve alarmların yenilenmesi platformun işidir.
 */
class LocationChooser(
    private val settings: SettingsRepository,
    private val now: () -> Instant,
) {
    /** "Listeden seç". */
    suspend fun choose(district: District) {
        save(district.toSavedLocation(LocationSource.LIST))
    }

    /** "Konumumu bul": en yakın ilçe seçilir (sonra listeden değiştirilebilir). */
    suspend fun chooseFromDevice(position: Coordinates): DeviceLocationResult {
        val nearest = Districts.nearest(position) ?: return DeviceLocationResult.OutsideTurkey
        save(nearest.district.toSavedLocation(LocationSource.DEVICE))
        return DeviceLocationResult.Saved(nearest.district)
    }

    /**
     * Uygulama açılışında okunan cihaz konumu. Yalnızca konum "Konumumu bul" ile seçildiyse ve başka bir ilçeye
     * düştüyse kaydedilir; listeden seçilmiş konuma ve Türkiye dışına dokunulmaz. Değişmediyse `null`.
     */
    suspend fun refreshFromDevice(position: Coordinates): DistrictChange? {
        val current = settings.current().location?.takeIf { it.source == LocationSource.DEVICE }
        val nearest = Districts.nearest(position)?.district
        if (current == null || nearest == null || nearest.id == current.districtId) return null
        settings.setLocation(nearest.toSavedLocation(LocationSource.DEVICE))
        return DistrictChange(from = current.displayName, to = nearest)
    }

    /**
     * İlçe listesinden önce kaydedilmiş konum (ilçe kimliği yok ya da listede artık yok) en yakın ilçeye
     * taşınır; kaynak korunur. Bir şey değiştiyse `true`.
     */
    suspend fun migrateLegacy(): Boolean {
        val current = settings.current().location
        val known = current?.districtId?.let(Districts::district) != null
        val nearest = current?.let { Districts.nearest(it.coordinates)?.district }
        if (current == null || known || nearest == null) return false
        settings.setLocation(nearest.toSavedLocation(current.source))
        return true
    }

    /**
     * Kullanıcının seçtiği konumu kaydeder. İlk seçimin günü kurulum günüdür: seri ve takvim bu günden başlar
     * (`StreakCalculator`); sonraki seçimler değiştirmez.
     */
    private suspend fun save(location: SavedLocation) {
        settings.setLocation(location)
        settings.setSetupDateIfAbsent(now().toLocalDateTime(location.timeZone).date)
    }
}

/** Kartta görünen kısa ad (html/Ana-*): ilçe ("Üsküdar"); merkez ilçede il ("Kırşehir"). */
val SavedLocation.shortName: String get() = if (district == MERKEZ) city else district

/** Kayıtlı konumun ekrandaki adı, ilçe listesindeki biçimle aynı ("Üsküdar, İstanbul"; merkez ilçede "Kırşehir"). */
val SavedLocation.displayName: String get() = displayName(district, city)
