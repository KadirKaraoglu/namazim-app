package com.kadir.namazim.time

/** Kullanıcının seçebileceği hesap yöntemleri. Varsayılan her yerde Diyanet (G-029). */
enum class CalculationMethod {
    DIYANET,
    MUSLIM_WORLD_LEAGUE,
    ISNA,
    EGYPTIAN,
    KARACHI,
    UMM_AL_QURA,
}

/** Vakit bazında kullanıcı düzeltmesi, dakika (G-035). Her biri [RANGE] içinde olmalı. */
data class MinuteAdjustments(
    val imsak: Int = 0,
    val gunes: Int = 0,
    val ogle: Int = 0,
    val ikindi: Int = 0,
    val aksam: Int = 0,
    val yatsi: Int = 0,
) {
    init {
        asList().forEach {
            require(it in RANGE) { "Düzeltme $RANGE aralığında olmalı: $it" }
        }
    }

    internal fun asList(): List<Int> = listOf(imsak, gunes, ogle, ikindi, aksam, yatsi)

    companion object {
        val RANGE = -30..30
        private const val FIELD_COUNT = 6

        /** [asList] sırasıyla (imsak, güneş, öğle, ikindi, akşam, yatsı). */
        internal fun fromList(values: List<Int>): MinuteAdjustments {
            require(values.size == FIELD_COUNT) { "$FIELD_COUNT düzeltme gerekli: $values" }
            val v = values.iterator()
            return MinuteAdjustments(v.next(), v.next(), v.next(), v.next(), v.next(), v.next())
        }
    }
}

/**
 * Diyanet yönteminde konumun bulunduğu bölge. Diyanet Türkiye'de yatsıyı 17°, yurt dışında 16° ile
 * hesaplar (Diyanet tablolarından ölçüldü: Berlin, Münih, Hamburg, New York). Konum verisinden gelir.
 */
enum class DiyanetZone {
    TURKIYE,
    YURT_DISI,
}

data class CalculationSettings(
    val method: CalculationMethod = CalculationMethod.DIYANET,
    val adjustments: MinuteAdjustments = MinuteAdjustments(),
    val zone: DiyanetZone = DiyanetZone.TURKIYE,
)
