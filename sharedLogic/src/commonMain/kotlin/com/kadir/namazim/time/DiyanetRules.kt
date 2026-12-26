package com.kadir.namazim.time

/**
 * İmsak ve yatsının nasıl belirlendiği. Türkiye'de doğrudan açı; yurt dışında (45° ötesi)
 * Diyanet'in takdir kuralı ayrı tanımlanır (A-013).
 *
 * Tüm değerler, o günün 00:00 UT'sinden itibaren dakikadır.
 */
internal interface DiyanetRules {
    fun imsak(day: SolarDay): Double

    fun yatsi(day: SolarDay): Double

    companion object {
        val TURKIYE: DiyanetRules = AngleRules(fajrAngle = -18.0, ishaAngle = -17.0)

        /** Yurt dışı: yatsı 16°. 45° ötesinin yaz takdir kuralı henüz eklenmedi (A-013). */
        val YURT_DISI: DiyanetRules = AngleRules(fajrAngle = -18.0, ishaAngle = -16.0)

        fun of(zone: DiyanetZone): DiyanetRules =
            when (zone) {
                DiyanetZone.TURKIYE -> TURKIYE
                DiyanetZone.YURT_DISI -> YURT_DISI
            }
    }
}

/** Bir günün temel güneş olayları (temkinsiz). */
internal data class SolarDay(
    val latitude: Double,
    val declination: Double,
    val transit: Double,
    val sunrise: Double,
    val sunset: Double,
) {
    /** Güneş batışından ertesi doğuşa kadar (yaklaşık; aynı günün doğuşu + 24 saat). */
    val night: Double get() = sunrise + DiyanetEngine.MINUTES_PER_DAY - sunset

    fun hourAngle(altitude: Double): Double? = DiyanetEngine.hourAngleMinutes(altitude, latitude, declination)
}

/**
 * Açı-tabanlı kural. Güneş o açıya hiç inmiyorsa geçici yedek olarak gecenin yedide biri
 * kullanılır (yatsı batıştan, imsak doğuştan o kadar uzakta). Bu yedek Türkiye enlemlerinde
 * hiç devreye girmez; yurt dışında Diyanet'in gerçek kuralı A-013 ile gelecek.
 */
internal class AngleRules(
    private val fajrAngle: Double,
    private val ishaAngle: Double,
) : DiyanetRules {
    override fun imsak(day: SolarDay): Double =
        day.hourAngle(fajrAngle)?.let { day.transit - it } ?: (day.sunrise - day.night / NIGHT_PORTION)

    override fun yatsi(day: SolarDay): Double =
        day.hourAngle(ishaAngle)?.let { day.transit + it } ?: (day.sunset + day.night / NIGHT_PORTION)

    private companion object {
        const val NIGHT_PORTION = 7.0
    }
}
