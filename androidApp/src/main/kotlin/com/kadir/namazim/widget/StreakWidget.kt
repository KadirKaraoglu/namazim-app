package com.kadir.namazim.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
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
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kadir.namazim.AppGraph
import com.kadir.namazim.MainActivity
import com.kadir.namazim.Prayer
import com.kadir.namazim.R
import com.kadir.namazim.alarm.SafetyNetWorker
import com.kadir.namazim.appGraph
import com.kadir.namazim.data.PrayerStatus

/**
 * Seri widget'ı (G-026, G-027): krem zemin, yuvarlak köşe, yeşil fidan. Yer varsa sayı + fidan + bugünün 5 vakti,
 * yoksa yalnızca sayı; seri 0 iken yalnızca fidan. Dokununca uygulama açılır, işaretleme yapılmaz.
 */
class StreakWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val graph = context.appGraph
        val initialTick = graph.widgetRefresh.value
        val initial = loadStreakModel(graph)
        provideContent {
            val tick by graph.widgetRefresh.collectAsState()
            val model by produceState(initial, tick) {
                if (tick != initialTick) value = loadStreakModel(graph)
            }
            StreakContent(model)
        }
    }
}

internal suspend fun loadStreakModel(graph: AppGraph): StreakWidgetModel? =
    graph.runLogged("widget", "Seri modeli kurulamadı") { graph.widgetLoader.loadStreak(graph.clock.now()) }

class StreakWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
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

/** [model] `null` (hata) ya da kurulum: yalnızca fidan, dokununca uygulama. */
@Composable
private fun StreakContent(model: StreakWidgetModel?) {
    val context = LocalContext.current
    val live = model as? StreakWidgetModel.Live
    val root =
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .creamCard()
            .clickable(actionStartActivity<MainActivity>())
            .semantics { contentDescription = streakDescription(context, live) }
    Box(modifier = root, contentAlignment = Alignment.Center) {
        StreakPanel(live, LocalSize.current)
    }
}

/** Krem zemin ve köşeler: Android 12 öncesi zemin görselinin kendi sabit köşesi, 12+ sistem köşe yuvarlaklığı. */
internal fun GlanceModifier.creamCard(): GlanceModifier =
    background(ImageProvider(R.drawable.streak_widget_bg)).let {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            it.cornerRadius(android.R.dimen.system_app_widget_background_radius)
        } else {
            it
        }
    }

/**
 * Seri içeriği, [size] alanına göre: yer varsa fidan + sayı + bugünün 5 vakti, yoksa yalnızca sayı; seri 0 ya da
 * model yoksa yalnızca fidan. Seri widget'ı, geniş widget (G-219) ve sahne ve seri widget'ı (G-230) ortak kullanır;
 * [highlight] verilirse o vaktin noktası biraz büyük çizilir ve seri 0 iken de (yer varsa) fidanın altında bugünün
 * noktaları görünür: kılınan vakit ilk günden belli olsun (G-230).
 */
@Composable
internal fun StreakPanel(
    live: StreakWidgetModel.Live?,
    size: DpSize,
    highlight: Prayer? = null,
) {
    val current = live?.current ?: 0
    val roomy = size.width >= ROOMY && size.height >= ROOMY
    when {
        current == 0 && roomy && highlight != null ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(ImageProvider(R.drawable.ic_fidan), null, GlanceModifier.size(40.dp))
                Spacer(GlanceModifier.size(8.dp))
                TodayDots(live?.today.orEmpty(), highlight)
            }
        current == 0 ->
            Image(
                ImageProvider(R.drawable.ic_fidan),
                null,
                GlanceModifier.size(if (roomy) 48.dp else 28.dp),
            )
        !roomy -> Number(current, if (size.width < SMALL) 18.sp else 24.sp)
        else ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(ImageProvider(R.drawable.ic_fidan), null, GlanceModifier.size(28.dp))
                    Number(current, 32.sp)
                }
                Spacer(GlanceModifier.size(8.dp))
                TodayDots(live?.today.orEmpty(), highlight)
            }
    }
}

@Composable
private fun Number(
    value: Int,
    fontSize: androidx.compose.ui.unit.TextUnit,
) {
    Text(
        text = value.toString(),
        style =
            TextStyle(
                color = ColorProvider(TEXT_COLOR),
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
            ),
    )
}

/** Bugünün beş vakti: vaktinde yaprak yeşili, kaza damla mavisi, işaretsiz boş çember. */
@Composable
private fun TodayDots(
    today: Map<Prayer, PrayerStatus>,
    highlight: Prayer?,
) {
    Row(modifier = GlanceModifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Prayer.entries.forEachIndexed { i, prayer ->
            if (i > 0) Spacer(GlanceModifier.width(5.dp))
            val dot =
                when (today[prayer]) {
                    PrayerStatus.ON_TIME -> R.drawable.dot_leaf
                    PrayerStatus.KAZA -> R.drawable.dot_drop
                    null -> R.drawable.dot_empty
                }
            Image(ImageProvider(dot), null, GlanceModifier.size(if (prayer == highlight) 11.dp else 8.dp))
        }
    }
}

internal fun streakDescription(
    context: Context,
    live: StreakWidgetModel.Live?,
): String {
    val streak =
        if (live == null || live.current == 0) {
            context.getString(R.string.widget_a11y_streak_none)
        } else {
            context.resources.getQuantityString(R.plurals.widget_a11y_streak, live.current, live.current)
        }
    val today =
        live
            ?.let {
                " " + context.resources.getQuantityString(R.plurals.widget_a11y_today, it.today.size, it.today.size)
            }.orEmpty()
    return streak + today + " " + context.getString(R.string.widget_a11y_tap_open)
}

private val ROOMY = 100.dp
private val SMALL = 60.dp

/** sharedUI `NamazimColors.Text`; Glance renk kaynağını (kısıtlı API olmadan) yalnızca renk değeriyle alır. */
private val TEXT_COLOR = Color(0xFF3B342C)
