package com.kadir.namazim.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import com.kadir.namazim.MainActivity
import com.kadir.namazim.R
import com.kadir.namazim.alarm.SafetyNetWorker
import com.kadir.namazim.appGraph

/**
 * Geniş widget (G-219): yeşil çerçeve içinde krem bir kart; kartın başında kare sahne (dokunuş sahne widget'ıyla aynı:
 * "kıldım" ya da uygulama), yanında seri (dokununca uygulama). İki widget'ın parçalarıyla çizilir; sahnede seri rozeti
 * yoktur, seri yanda durur.
 */
class WideWidget : GlanceAppWidget() {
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
            WideContent(scene, streak as? StreakWidgetModel.Live)
        }
    }
}

class WideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WideWidget()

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

/**
 * Açık yeşil zemin üstünde iki parça: kare sahne ve krem seri kartı. Yeşil her ikisinin etrafından ve aralarından eşit
 * kalınlıkta ([FRAME]) geçer. Sahne kare kalır (görseller kare; geniş kırpma fidanı keser), en fazla yarı genişlik.
 */
@Composable
private fun WideContent(
    scene: WidgetModel?,
    streak: StreakWidgetModel.Live?,
) {
    val context = LocalContext.current
    val outer = LocalSize.current
    val size = DpSize(outer.width - FRAME * 2, outer.height - FRAME * 2)
    val side = min(size.height, (size.width - FRAME) / 2)
    val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val frame =
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ImageProvider(R.drawable.wide_widget_frame_bg))
    Box(
        modifier =
            (if (modern) frame.cornerRadius(android.R.dimen.system_app_widget_background_radius) else frame)
                .padding(FRAME),
    ) {
        WideCard(scene, streak, size, side, modern, context)
    }
}

@Composable
private fun WideCard(
    scene: WidgetModel?,
    streak: StreakWidgetModel.Live?,
    size: DpSize,
    side: Dp,
    modern: Boolean,
    context: Context,
) {
    Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        SceneTile(
            model = scene,
            size = DpSize(side, side),
            showBadge = false,
            modifier = GlanceModifier.size(side),
        )
        Spacer(GlanceModifier.width(FRAME))
        val card =
            GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .background(ImageProvider(R.drawable.wide_widget_inner_bg))
        Box(
            modifier =
                (if (modern) card.cornerRadius(INNER_CORNER) else card)
                    .clickable(actionStartActivity<MainActivity>())
                    .semantics { contentDescription = streakDescription(context, streak) },
            contentAlignment = Alignment.Center,
        ) {
            StreakPanel(streak, DpSize(size.width - side - FRAME, size.height))
        }
    }
}

/** Yeşil çerçeve kalınlığı; seri kartının köşesi dış köşeden bu kadar küçük (drawable'larla aynı). */
private val FRAME = 2.dp
private val INNER_CORNER = 14.dp
