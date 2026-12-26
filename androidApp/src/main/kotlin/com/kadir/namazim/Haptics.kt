package com.kadir.namazim

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

/**
 * Titreşimler. Ayardaki "titreşim" kapalıysa çağıran hiç çağırmaz. Hata (titreşim servisi yok vb.) yutulur:
 * titreşim isteğe bağlıdır, işaretlemeyi ve widget'ı bekletmez.
 */
object Haptics {
    private const val TAG = "Haptics"
    private const val PULSE_MS = 70L
    private const val MAX_AMPLITUDE = 255
    private const val TICK_MS = 18L
    private const val TICK_AMPLITUDE = 180

    /**
     * Dönüm noktası ritimleri (G-217): her adım (süre ms, güç 0..255). Genlik ayarı olmayan cihazda güç > 0 olan
     * adımlar varsayılan güçle çalar. Geliştiriciyle cihazda denenip biri seçilecek.
     */
    @Suppress("MagicNumber") // Ritimler veridir: (süre ms, güç).
    enum class Rhythm(
        vararg val steps: Pair<Long, Int>,
    ) {
        /** Kalp atışı: iki yumuşak vuruş, sonra uzun ve sönen bir dalga. */
        HEARTBEAT(70L to 170, 110L to 0, 90L to 230, 260L to 0, 220L to 255, 200L to 190, 200L to 120, 160L to 60),

        /** Yükselen: giderek güçlenen dört kısa vuruş, sonra yavaşça sönen uzun titreşim. */
        RISING(
            40L to 90,
            90L to 0,
            45L to 140,
            90L to 0,
            50L to 200,
            90L to 0,
            60L to 255,
            220L to 0,
            220L to 255,
            180L to 180,
            180L to 110,
            160L to 50,
        ),

        /** Damlalar: aralıkları açılan üç damla, sonunda yumuşak bir dalga. */
        DROPS(50L to 220, 180L to 0, 50L to 220, 300L to 0, 50L to 220, 420L to 0, 250L to 160, 200L to 90),
    }

    /** Seçilen ritim: kalp atışı (geliştirici cihazda üçünü deneyip seçti, G-217). */
    val CELEBRATE = Rhythm.HEARTBEAT

    /** "Kıldım": tek, kısa, parmak ekrandayken de hissedilen vuruş (G-215). */
    fun pulse(context: Context) = vibrate(context) { amplitude -> VibrationEffect.createOneShot(PULSE_MS, amplitude) }

    /**
     * Sayı tekerleğinin "tık"ı: çok kısa, orta güçte. Compose'un hazır efekti (`performHapticFeedback`) Samsung'da
     * hissedilmedi (sistem dokunma titreşimine ve sessiz moda bağlı, G-215'teki gibi); motor doğrudan sürülür.
     */
    fun tick(context: Context) =
        vibrate(context) { max ->
            VibrationEffect.createOneShot(TICK_MS, if (max == MAX_AMPLITUDE) TICK_AMPLITUDE else max)
        }

    fun celebrate(
        context: Context,
        rhythm: Rhythm = CELEBRATE,
    ) = vibrate(context) { max ->
        val timings = longArrayOf(0) + rhythm.steps.map { it.first }
        val scaled =
            intArrayOf(0) +
                rhythm.steps.map { (_, level) ->
                    when {
                        level == 0 -> 0
                        max == MAX_AMPLITUDE -> level
                        else -> VibrationEffect.DEFAULT_AMPLITUDE
                    }
                }
        VibrationEffect.createWaveform(timings, scaled, -1)
    }

    private fun vibrate(
        context: Context,
        effectFor: (amplitude: Int) -> VibrationEffect,
    ) {
        runCatching {
            val vibrator: Vibrator? =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Vibrator::class.java)
                }
            if (vibrator == null || !vibrator.hasVibrator()) return
            val amplitude = if (vibrator.hasAmplitudeControl()) MAX_AMPLITUDE else VibrationEffect.DEFAULT_AMPLITUDE
            val effect = effectFor(amplitude)
            // Widget dokunuşu arka planda işlenir; Android "dokunma" türündeki arka plan titreşimlerini yok sayar
            // (cihaz testinde görüldü). Arka planda da izinli tür: 13+ donanım geri bildirimi, öncesinde bildirim.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(
                    effect,
                    VibrationAttributes.createForUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK),
                )
            } else {
                val audio =
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audio)
            }
        }.onFailure { Log.w(TAG, "Titreşim yok", it) }
    }
}
