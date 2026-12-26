package com.kadir.namazim.milestone

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.lifecycleScope
import com.kadir.namazim.Haptics
import com.kadir.namazim.Prayer
import com.kadir.namazim.alarm.WidgetAlarms
import com.kadir.namazim.appGraph
import com.kadir.namazim.marking.MarkResult
import com.kadir.namazim.stage.PRAYED_STAGE
import com.kadir.namazim.streak.isMilestone
import com.kadir.namazim.widget.MarkPrayedAction
import com.kadir.namazim.widget.WidgetModel
import com.kadir.namazim.widget.sceneImage
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

/**
 * Dönüm noktası (G-217). Widget, dokunuşun o günü bir dönüm noktasına taşıyacağını bildiğinde dokunuşu buraya
 * yönlendirir (Android uygulamanın kendiliğinden açılmasına izin vermez; kullanıcının dokunuşu açar).
 *
 * Etkinlik saydam açılır: kutlama yoksa (ör. arada başka yerden işaretlendi) hiçbir şey görünmeden kapanır.
 * Kendi görevinde çalışır ve son uygulamalarda görünmez; ✓ ana ekrana döndürür. Ekran döndürülse ya da süreç
 * yeniden kurulsa da sonuç korunur; işaretleme yarıda kesilmez (iş yeniden çalışırsa vakit zaten işaretlidir).
 */
class MilestoneActivity : ComponentActivity() {
    private var days by mutableStateOf<Int?>(null)
    private var sceneRes by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        days = savedInstanceState?.getInt(KEY_DAYS)?.takeIf { it > 0 }
        sceneRes = savedInstanceState?.getInt(KEY_SCENE)?.takeIf { it != 0 }
        setContent {
            days?.let { n ->
                MilestoneScreen(n, sceneRes?.let { painterResource(it) }, animationsEnabled()) { finish() }
            }
        }
        if (days == null) markAndCelebrate()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        days?.let { outState.putInt(KEY_DAYS, it) }
        sceneRes?.let { outState.putInt(KEY_SCENE, it) }
    }

    private fun markAndCelebrate() {
        val graph = appGraph
        val date = intent.getLongExtra(MarkPrayedAction.EXTRA_DATE, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }
        val prayer =
            intent.getStringExtra(MarkPrayedAction.EXTRA_PRAYER)?.let { n ->
                Prayer.entries.firstOrNull { it.name == n }
            }
        lifecycleScope.launch {
            // Döndürmede eşyordam iptal edilse bile işaretleme ve widget güncellemesi tamamlanır.
            val outcome = withContext(NonCancellable) { runCatching { work(date, prayer) } }
            outcome.onFailure { graph.logError("dönüm noktası", "İşlenemedi", it) }
            val celebration = outcome.getOrNull()
            val vibration = runCatching { graph.settings.current().vibration }.getOrDefault(false)
            if (celebration != null) {
                sceneRes = celebration.second
                days = celebration.first
                if (vibration) Haptics.celebrate(this@MilestoneActivity)
            } else {
                finish()
            }
        }
    }

    /** İşaretler, widget'ı yeniler; dönüm noktasına ulaşıldıysa (gün sayısı, sahne görseli), değilse `null`. */
    private suspend fun work(
        date: Long?,
        prayer: Prayer?,
    ): Pair<Int, Int?>? {
        val graph = appGraph
        val now = graph.clock.now()
        val result =
            if (date != null &&
                prayer != null
            ) {
                graph.marking.markDisplayed(LocalDate.fromEpochDays(date), prayer, now)
            } else {
                null
            }
        val streak = graph.streaks.summary(now)
        val model = graph.widgetLoader.load(now) as? WidgetModel.Live
        WidgetAlarms.sync(this, "milestone")
        // AlreadyMarked: iş yeniden çalıştı (süreç yeniden kuruldu) ve vakit ilk çalışmada işaretlenmişti.
        val marked = result is MarkResult.Marked || result is MarkResult.AlreadyMarked
        val reached = streak?.takeIf { marked && it.todayMet && isMilestone(it.current) } ?: return null
        return reached.current to model?.let { sceneImage(it.sceneId, PRAYED_STAGE) }
    }

    /** Sistemde animasyonlar kapatıldıysa (erişilebilirlik) giriş animasyonu atlanır. */
    private fun animationsEnabled(): Boolean =
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

    private companion object {
        const val KEY_DAYS = "days"
        const val KEY_SCENE = "scene"
    }
}
