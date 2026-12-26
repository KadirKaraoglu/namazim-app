package com.kadir.namazim

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.kadir.namazim.stage.StageConfig
import kotlin.time.Clock
import kotlin.time.Instant

/** Debug sürümü: geliştirici ekranının kaydırabildiği ve hızlandırabildiği saat (G-067). */
fun variantClock(context: Context): AppClock =
    DebugClock(context.getSharedPreferences("debug_clock", Context.MODE_PRIVATE))

/** Debug sürümü: geliştirici ekranında canlı değiştirilen aşama eşikleri. */
fun variantStageConfig(context: Context): () -> StageConfig {
    val store = DevStageStore(context.getSharedPreferences("debug_stage", Context.MODE_PRIVATE))
    return store::current
}

/**
 * Gerçek saate eklenen kayma ve hız; uygulama kapanıp açılsa da korunur.
 * Uygulama saati = sistem + kayma + (sistem − çapa) × (hız − 1). Hız 1 iken yalnızca kaymadır.
 */
class DebugClock(
    private val prefs: SharedPreferences,
) : AppClock {
    override fun now(): Instant = at(Clock.System.now().toEpochMilliseconds())

    override fun toSystem(instant: Instant): Instant {
        val millis = (instant.toEpochMilliseconds() - offset + anchor * (speed - 1)) / speed
        return Instant.fromEpochMilliseconds(millis)
    }

    /** Uygulama saatinin gerçek saatten farkı (şu an). */
    val offsetMillis: Long get() = (now() - Clock.System.now()).inWholeMilliseconds

    /** Uygulama saatinin gerçek saate göre kaç kat hızlı aktığı. */
    val speed: Int get() = prefs.getInt(SPEED, 1)

    fun setNow(target: Instant) = save(target, speed)

    /** Hızı değiştirir; uygulama saati olduğu yerden yeni hızla devam eder. */
    fun setSpeed(value: Int) = save(now(), value)

    fun reset() {
        prefs.edit { clear() }
    }

    private val offset: Long get() = prefs.getLong(OFFSET, 0)
    private val anchor: Long get() = prefs.getLong(ANCHOR, 0)

    private fun at(system: Long): Instant =
        Instant.fromEpochMilliseconds(system + offset + (system - anchor) * (speed - 1))

    private fun save(
        target: Instant,
        newSpeed: Int,
    ) {
        val system = Clock.System.now()
        prefs.edit {
            putLong(OFFSET, (target - system).inWholeMilliseconds)
            putLong(ANCHOR, system.toEpochMilliseconds())
            putInt(SPEED, newSpeed)
        }
    }

    private companion object {
        const val OFFSET = "offset_ms"
        const val ANCHOR = "anchor_ms"
        const val SPEED = "speed"
    }
}
