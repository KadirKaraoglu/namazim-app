package com.kadir.namazim.location

import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.time.Coordinates
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Bir ilçe ve merkezinin koordinatı (G-222); vakitler bu noktayla hesaplanır. */
data class District(
    /** OpenStreetMap'teki ilçe sınırının numarası; kayıtta ilçeyi tanımlar. */
    val id: String,
    /** İlçe adı; il merkezi ilçesinde "Merkez" (ör. Kırşehir'in merkez ilçesi). */
    val name: String,
    val cityName: String,
    val coordinates: Coordinates,
) {
    /** Ekranda görünen ad: "Üsküdar, İstanbul"; merkez ilçede yalnızca il adı ("Kırşehir"). */
    val displayName: String get() = displayName(name, cityName)

    fun toSavedLocation(source: LocationSource): SavedLocation =
        SavedLocation(
            districtId = id,
            city = cityName,
            district = name,
            coordinates = coordinates,
            timeZoneId = TURKIYE_TIME_ZONE,
            source = source,
        )
}

/** Bir il ve ilçeleri; merkez ilçe önce, diğerleri Türkçe alfabe sırasıyla. */
data class City(
    /** Plaka kodu ("01"). */
    val plate: String,
    val name: String,
    val districts: List<District>,
)

/** "Konumumu bul" sonucu: en yakın ilçe ve cihaz konumunun ilçe merkezine uzaklığı. */
data class NearestDistrict(
    val district: District,
    val distanceKm: Double,
)

/** Türkiye'nin saat dilimi; ilk sürüm yalnızca Türkiye (G-203). */
const val TURKIYE_TIME_ZONE = "Europe/Istanbul"

/** İl merkezi ilçesinin adı. */
internal const val MERKEZ = "Merkez"

internal fun displayName(
    district: String,
    city: String,
): String = if (district == MERKEZ || district == city) city else "$district, $city"

/**
 * Gömülü il → ilçe listesi (G-222): © OpenStreetMap katkıcıları (ODbL), geliştirme sırasında bir kez üretilip
 * `DistrictData.kt`'ye yazıldı (tools/konum/ilceler.py); uygulama internete bağlanmaz.
 */
object Districts {
    /**
     * Bir ilçe merkezine bundan uzak cihaz konumu Türkiye dışında sayılır (G-203). Türkiye'nin içinde en yakın
     * ilçe merkezine en uzak nokta 53 km (Tuz Gölü çevresi; docs/gelistirme-gunlugu.md, Adım 10). Sınıra bu kadar
     * yakın yurt dışı noktalar en yakın Türk ilçesini alır; oradaki vakitler bir iki dakikadan fazla ayrılmaz.
     */
    const val MAX_DISTANCE_KM = 60.0

    val cities: List<City> by lazy {
        DISTRICT_DATA
            .map { it.split(';') }
            .groupBy { it[COL_PLATE] }
            .map { (plate, rows) ->
                City(plate, rows.first()[COL_CITY], rows.map(::districtOf))
            }
    }

    private val byId: Map<String, District> by lazy {
        cities.flatMap { it.districts }.associateBy { it.id }
    }

    val all: Collection<District> get() = byId.values

    fun district(id: String): District? = byId[id]

    /** En yakın ilçe; konum Türkiye dışındaysa (en yakın ilçe merkezi [MAX_DISTANCE_KM]'den uzaksa) `null`. */
    fun nearest(position: Coordinates): NearestDistrict? =
        all
            .map { NearestDistrict(it, distanceKm(position, it.coordinates)) }
            .minBy { it.distanceKm }
            .takeIf { it.distanceKm <= MAX_DISTANCE_KM }

    /**
     * İlçe ya da il adıyla arama; büyük/küçük harf ve Türkçe karakterler fark etmez ("uskudar" = "Üsküdar").
     * Önce adı aramayla başlayan ilçeler, sonra adı aramayı içerenler, en sonda ili eşleşen ilçeler gelir.
     */
    fun search(query: String): List<District> {
        val q = query.searchKey()
        if (q.isEmpty()) return emptyList()
        val list = cities.flatMap { it.districts }
        val starts = list.filter { it.name.searchKey().startsWith(q) }
        val contains = list.filter { q in it.name.searchKey() } - starts.toSet()
        val byCity = list.filter { q in it.cityName.searchKey() } - (starts + contains).toSet()
        return starts + contains + byCity
    }
}

// DISTRICT_DATA satırının sütunları: plaka;il;ilçe kimliği;ilçe;enlem;boylam.
private const val COL_PLATE = 0
private const val COL_CITY = 1
private const val COL_ID = 2
private const val COL_NAME = 3
private const val COL_LAT = 4
private const val COL_LON = 5

private fun districtOf(row: List<String>): District =
    District(
        id = row[COL_ID],
        name = row[COL_NAME],
        cityName = row[COL_CITY],
        coordinates = Coordinates(row[COL_LAT].toDouble(), row[COL_LON].toDouble()),
    )

/** Arama anahtarı: küçük harf, Türkçe harfler sadeleştirilmiş (İ/I/ı → i, ç → c, ğ → g, ö → o, ş → s, ü → u). */
internal fun String.searchKey(): String =
    buildString {
        for (c in this@searchKey.trim()) {
            when (c) {
                'İ', 'I', 'ı' -> append('i')
                'Ç', 'ç' -> append('c')
                'Ğ', 'ğ' -> append('g')
                'Ö', 'ö' -> append('o')
                'Ş', 'ş' -> append('s')
                'Ü', 'ü' -> append('u')
                'Â', 'â' -> append('a')
                'Î', 'î' -> append('i')
                'Û', 'û' -> append('u')
                '̇' -> Unit // "i̇": büyük İ'nin küçültülmesinden kalan birleşik nokta
                else -> append(c.lowercaseChar())
            }
        }
    }

/** İki nokta arası büyük çember uzaklığı, km. */
internal fun distanceKm(
    a: Coordinates,
    b: Coordinates,
): Double {
    val dLat = (b.latitude - a.latitude).toRadians()
    val dLon = (b.longitude - a.longitude).toRadians()
    val h =
        sin(dLat / 2).let { it * it } +
            cos(a.latitude.toRadians()) * cos(b.latitude.toRadians()) * sin(dLon / 2).let { it * it }
    return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
}

private fun Double.toRadians(): Double = this * kotlin.math.PI / HALF_TURN_DEGREES

private const val EARTH_RADIUS_KM = 6371.0
private const val HALF_TURN_DEGREES = 180.0
