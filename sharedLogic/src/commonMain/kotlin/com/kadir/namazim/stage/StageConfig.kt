package com.kadir.namazim.stage

import com.kadir.namazim.Prayer
import kotlinx.datetime.LocalTime

/**
 * Aşama eşiklerinin tek yeri (CLAUDE.md, "Aşama kuralları"). Değerler kesin değildir;
 * geliştirici ekranında denenerek ayarlanır. Kodun geri kalanı bu değerleri sabit yazmaz.
 */
data class StageConfig(
    val default: StageThresholds = StageThresholds(),
    /** Vakte özel geçersiz kılma (G-059). */
    val perPrayer: Map<Prayer, StageThresholds> = emptyMap(),
    /**
     * Yatsıda aşama 1–3'ün sonu, aşama 4'ün başı (G-064, G-083). Kural uygulandığında yatsının aşama 2 ve 3
     * eşikleri gece yarısına göre hesaplanır (`MinutesBeforeEnd` = gece yarısından önce), `stage4Start`
     * kullanılmaz. Kural uygulanmadığında (bkz. [yatsiMidnightMinGapMinutes]) yatsı diğer vakitler gibidir.
     */
    val yatsiMidnight: Midnight = Midnight.Clock(LocalTime(0, 0)),
    /**
     * Gece yarısı yatsı girişine bundan daha yakınsa (ya da girişten önceyse) yatsıda gece yarısı
     * kuralı uygulanmaz, normal yarılama kullanılır (G-064, T-123). Dakika.
     */
    val yatsiMidnightMinGapMinutes: Int = DEFAULT_MIDNIGHT_MIN_GAP,
    /** Kalan süre, vaktin gerçek bitişine kaç dakika kala görünür (G-084). */
    val remainingVisibleBefore: Int = DEFAULT_REMAINING_VISIBLE,
    val remainingVisibleBeforePerPrayer: Map<Prayer, Int> = emptyMap(),
    /** Kalan süre gösterilirken widget'ın kaç dakikada bir yenileneceği (G-060, G-061). */
    val remainingStepMinutes: Int = 1,
) {
    init {
        require(yatsiMidnightMinGapMinutes >= 0) { "yatsiMidnightMinGapMinutes negatif olamaz" }
        require(remainingVisibleBefore >= 0) { "remainingVisibleBefore negatif olamaz" }
        require(remainingVisibleBeforePerPrayer.values.all { it >= 0 }) { "Kalan süre eşiği negatif olamaz" }
        require(remainingStepMinutes >= 1) { "remainingStepMinutes en az 1 olmalı" }
    }

    fun thresholdsFor(prayer: Prayer): StageThresholds = perPrayer[prayer] ?: default

    fun remainingVisibleBeforeFor(prayer: Prayer): Int =
        remainingVisibleBeforePerPrayer[prayer] ?: remainingVisibleBefore

    private companion object {
        const val DEFAULT_MIDNIGHT_MIN_GAP = 60
        const val DEFAULT_REMAINING_VISIBLE = 45
    }
}

/** Aşama 2, 3 ve 4'ün başladığı an. Varsayılan yarılama düzeni (G-082). */
data class StageThresholds(
    val stage2Start: Threshold = Threshold.Fraction(HALF),
    val stage3Start: Threshold = Threshold.Fraction(THREE_QUARTERS),
    val stage4Start: Threshold = Threshold.Fraction(SEVEN_EIGHTHS),
) {
    private companion object {
        const val HALF = 0.5
        const val THREE_QUARTERS = 0.75
        const val SEVEN_EIGHTHS = 0.875
    }
}

sealed interface Threshold {
    /** Vaktin uzunluğuna oran, girişten itibaren (0..1). */
    data class Fraction(
        val value: Double,
    ) : Threshold {
        init {
            require(value in 0.0..1.0) { "Oran 0..1 olmalı: $value" }
        }
    }

    /** Bitişten önceki dakika. */
    data class MinutesBeforeEnd(
        val value: Int,
    ) : Threshold {
        init {
            require(value >= 0) { "Dakika negatif olamaz: $value" }
        }
    }
}

sealed interface Midnight {
    /** Saat olarak gece yarısı; varsayılan 00:00. Öğleden önceki saatler ertesi güne düşer. */
    data class Clock(
        val time: LocalTime,
    ) : Midnight

    /** Şer'i gece yarısı: akşam ile imsakın tam ortası. */
    data object Islamic : Midnight
}
