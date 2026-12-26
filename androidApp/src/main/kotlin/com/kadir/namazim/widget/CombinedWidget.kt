package com.kadir.namazim.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import com.kadir.namazim.MainActivity
import com.kadir.namazim.alarm.SafetyNetWorker
import com.kadir.namazim.appGraph
import kotlinx.datetime.DayOfWeek

/**
 * Sahne ve seri widget'ı (G-230): vakit kılınana kadar sahne widget'ı (dokunuş "kıldım"), kılınınca seri widget'ı
 * (dokununca uygulama). Kılındı/kılınmadı farkı widget'ın bütünüyle görünür. Hangisinin çizileceğine `sharedLogic`
 * karar verir ([WidgetModel.Live.showsStreakCard]); sahnede seri rozeti yoktur, seri kılınınca zaten görünür.
 */
class CombinedWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val graph = context.appGraph
        val initialTick = graph.widgetRefresh.value
        val initialScene = loadSceneModel(graph)
        val initialStreak = loadStreakModel(graph)
        provideContent {
            val tick by graph.widgetRefresh.collectAsState()
            val scene by produceState(initialScene, tick) {
                if (tick != initialTick) value = loadSceneModel(graph)
            }
            val streak by produceState(initialStreak, tick) {
                if (tick != initialTick) value = loadStreakModel(graph)
            }
            CombinedContent(scene, streak as? StreakWidgetModel.Live)
        }
    }
}

class CombinedWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CombinedWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        SafetyNetWorker.runOnce(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // Alarmlar senkronda kaldırılır; vakit satırı açıksa (G-231) zincir sürer.
        SafetyNetWorker.runOnce(context)
    }
}

@Composable
private fun CombinedContent(
    scene: WidgetModel?,
    streak: StreakWidgetModel.Live?,
) {
    val live = scene as? WidgetModel.Live
    if (live == null || !live.showsStreakCard) {
        SceneTile(
            model = scene,
            size = LocalSize.current,
            showBadge = false,
            modifier = GlanceModifier.fillMaxSize().appWidgetBackground(),
        )
        return
    }
    val context = LocalContext.current
    val root =
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .creamCard()
            .clickable(actionStartActivity<MainActivity>())
            .semantics {
                contentDescription =
                    "${prayedDescription(context, live)} ${streakDescription(context, streak)}"
            }
    Box(modifier = root, contentAlignment = Alignment.Center) {
        // Kılınan vaktin noktası belirgin: hangi vakitte olunduğu seri kartında da görünür.
        StreakPanel(streak, LocalSize.current, highlight = live.state.scenePrayer)
    }
}

/** Seri kartında TalkBack önce kılınan vakti söyler ("Cuma kılındı. Allah kabul etsin."), sonra seriyi. */
private fun prayedDescription(
    context: Context,
    live: WidgetModel.Live,
): String {
    val friday = live.times.date.dayOfWeek == DayOfWeek.FRIDAY
    return live.state.text.toDescription(context, live.state.scenePrayer, friday)
}
