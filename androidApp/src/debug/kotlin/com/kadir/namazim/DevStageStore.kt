package com.kadir.namazim

import android.content.SharedPreferences
import androidx.core.content.edit
import com.kadir.namazim.stage.Midnight
import com.kadir.namazim.stage.StageConfig
import com.kadir.namazim.stage.StageThresholds
import com.kadir.namazim.stage.Threshold
import kotlinx.datetime.LocalTime

/**
 * Geliştirici ekranının aşama eşikleri (yalnızca debug). Alanlar yazıldığı gibi saklanır; boş alan
 * varsayılan demektir. Geçersiz bir giriş, düzeltilene kadar tüm yapılandırmayı varsayılanda bırakır.
 *
 * Eşik yazımı: `0.5` vaktin yarısı (oran), `30m` bitişe 30 dk kala. Gece yarısı: `00:00` ya da `islami`.
 */
class DevStageStore(
    private val prefs: SharedPreferences,
) {
    fun get(field: Field): String = prefs.getString(field.key, "") ?: ""

    fun set(
        field: Field,
        value: String,
    ) {
        prefs.edit { if (value.isBlank()) remove(field.key) else putString(field.key, value.trim()) }
    }

    fun reset() {
        prefs.edit { clear() }
    }

    /** Etkin yapılandırma; giriş geçersizse varsayılan. */
    fun current(): StageConfig = parse().getOrDefault(StageConfig())

    /** Girişlerden yapılandırma; geçersizse ilk hatanın açıklaması. */
    fun parse(): Result<StageConfig> =
        runCatching {
            val defaults = StageThresholds()
            val base = thresholds(Scope.DEFAULT, defaults)
            val perPrayer =
                Prayer.entries
                    .associateWith { prayer -> thresholds(Scope.of(prayer), base) }
                    .filterValues { it != base }
            val remainingPerPrayer =
                Prayer.entries
                    .mapNotNull { prayer -> int(Field(Scope.of(prayer), Kind.REMAINING))?.let { prayer to it } }
                    .toMap()
            val fallback = StageConfig()
            StageConfig(
                default = base,
                perPrayer = perPrayer,
                yatsiMidnight = midnight(get(MIDNIGHT)) ?: fallback.yatsiMidnight,
                yatsiMidnightMinGapMinutes = int(MIDNIGHT_GAP) ?: fallback.yatsiMidnightMinGapMinutes,
                remainingVisibleBefore = int(Field(Scope.DEFAULT, Kind.REMAINING)) ?: fallback.remainingVisibleBefore,
                remainingVisibleBeforePerPrayer = remainingPerPrayer,
                remainingStepMinutes = int(STEP) ?: fallback.remainingStepMinutes,
            )
        }

    private fun thresholds(
        scope: Scope,
        fallback: StageThresholds,
    ) = StageThresholds(
        stage2Start = threshold(Field(scope, Kind.STAGE2)) ?: fallback.stage2Start,
        stage3Start = threshold(Field(scope, Kind.STAGE3)) ?: fallback.stage3Start,
        stage4Start = threshold(Field(scope, Kind.STAGE4)) ?: fallback.stage4Start,
    )

    private fun threshold(field: Field): Threshold? {
        val text = get(field).ifEmpty { return null }
        return if (text.endsWith("m")) {
            Threshold.MinutesBeforeEnd(text.dropLast(1).trim().toIntOrNull() ?: error("${field.label}: '$text'"))
        } else {
            Threshold.Fraction(text.replace(',', '.').toDoubleOrNull() ?: error("${field.label}: '$text'"))
        }
    }

    private fun int(field: Field): Int? {
        val text = get(field).ifEmpty { return null }
        return text.toIntOrNull() ?: error("${field.label}: '$text'")
    }

    private fun midnight(text: String): Midnight? =
        when {
            text.isEmpty() -> null
            text.equals("islami", ignoreCase = true) -> Midnight.Islamic
            else -> Midnight.Clock(runCatching { LocalTime.parse(text) }.getOrElse { error("Gece yarısı: '$text'") })
        }

    /** Varsayılan ya da tek bir vakit. */
    data class Scope(
        val key: String,
        val label: String,
    ) {
        companion object {
            val DEFAULT = Scope("default", "Varsayılan")

            fun of(prayer: Prayer) = Scope(prayer.name, prayer.name)
        }
    }

    enum class Kind(
        val key: String,
        val label: String,
    ) {
        STAGE2("s2", "Aşama 2"),
        STAGE3("s3", "Aşama 3"),
        STAGE4("s4", "Aşama 4"),
        REMAINING("remaining", "Kalan süre (dk)"),
    }

    data class Field(
        val key: String,
        val label: String,
    ) {
        constructor(scope: Scope, kind: Kind) : this("${scope.key}.${kind.key}", "${scope.label} · ${kind.label}")
    }

    companion object {
        val MIDNIGHT = Field("midnight", "Yatsı gece yarısı")
        val MIDNIGHT_GAP = Field("midnight_gap", "Gece yarısı en az aralık (dk)")
        val STEP = Field("step", "Yenileme adımı (dk)")
    }
}
