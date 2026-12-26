package com.kadir.namazim.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import com.kadir.namazim.AppGraph
import com.kadir.namazim.MainActivity
import com.kadir.namazim.R
import com.kadir.namazim.alarm.SafetyNetWorker
import com.kadir.namazim.appGraph
import com.kadir.namazim.milestone.MilestoneActivity
import com.kadir.namazim.stage.TapAction
import com.kadir.namazim.stage.WidgetText
import com.kadir.namazim.widget.WidgetModel.Live
import com.kadir.namazim.widget.WidgetModel.NeedsSetup
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DayOfWeek

/**
 * Sahne widget'ı (Jetpack Glance). Ne çizileceğine `sharedLogic` karar verir ([WidgetModelLoader]);
 * burada yalnızca görsel, gölgeli yazı ve TalkBack açıklaması çizilir. Birden fazla widget aynı durumu gösterir.
 */
class NamazimWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val graph = context.appGraph
        val initialTick = graph.widgetRefresh.value
        val initial = loadSceneModel(graph)
        provideContent {
            // Oturum açıkken updateAll yalnızca yeniden çizer; model yenileme sinyaliyle yeniden yüklenir.
            val tick by graph.widgetRefresh.collectAsState()
            val model by produceState(initial, tick) {
                if (tick != initialTick) value = loadSceneModel(graph)
            }
            SceneTile(
                model = model,
                size = LocalSize.current,
                showBadge = true,
                modifier = GlanceModifier.fillMaxSize().appWidgetBackground(),
            )
        }
    }
}

/** `null`: hata. Hata yalnızca yerel günlüğe; widget sakin görünür, kırmızı ya da mesaj yok (G-090). */
internal suspend fun loadSceneModel(graph: AppGraph): WidgetModel? =
    graph.runLogged("widget", "Sahne modeli kurulamadı") { graph.widgetLoader.load(graph.clock.now()) }

/** Tüm sahne widget'larını güncel duruma getirir (uygulama açılınca, işaretlemeden ve alarmlardan sonra). */
suspend fun refreshWidgets(context: Context) {
    context.appGraph.widgetRefresh.update { it + 1 }
    NamazimWidget().updateAll(context)
    StreakWidget().updateAll(context)
    WideWidget().updateAll(context)
    CombinedWidget().updateAll(context)
}

class NamazimWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NamazimWidget()

    /** Widget eklendi ya da sistem güncelleme istedi: alarmlar da kurulur (G-194). */
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // Glance bu yayında goAsync'i zaten kullanıyor; senkronizasyon ayrı bir işe verilir.
        SafetyNetWorker.runOnce(context)
    }

    /** Son sahne widget'ı kaldırıldı: başka widget ve vakit satırı da yoksa alarm ve güvenlik ağı da kalkar. */
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // Alarmlar senkronda kaldırılır; vakit satırı açıksa (G-231) zincir sürer.
        SafetyNetWorker.runOnce(context)
    }
}

/**
 * Sahne: görsel, gölgeli yazı, dokunuş ve TalkBack açıklaması. Sahne widget'ı ve geniş widget (G-219) ortak
 * kullanır. [size] bu bölümün boyutu (Android 12 öncesi kırpma için); [model] `null` ise hata görünümü.
 */
@Composable
internal fun SceneTile(
    model: WidgetModel?,
    size: DpSize,
    showBadge: Boolean,
    modifier: GlanceModifier,
) {
    val context = LocalContext.current
    val image =
        when (model) {
            is Live -> sceneImage(model.sceneId, model.state.visualStage) ?: fallbackSceneImage
            else -> fallbackSceneImage
        }
    val label = widgetLabel(context, model)
    val description = widgetDescription(context, model)
    // Vakit içinde ve kılınmamışsa dokunuş gösterilen vakte "kıldım" der; diğer her durumda uygulamayı açar
    // (G-065, G-066). Dokunuş, widget'ın gösterdiği vakti ve namaz gününü taşır.
    val root =
        modifier
            .clickable(tapAction(model))
            .semantics { contentDescription = description }
    val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    // Android 12+: sistem köşe yuvarlaklığı. Öncesinde Glance kırpamadığı için görsel, widget oranında
    // kırpılıp köşeleri sabit yuvarlatılmış bir bitmap olarak verilir (CLAUDE.md, "Görsel varlıklar").
    val provider =
        if (modern) ImageProvider(image) else ImageProvider(roundedCrop(context, image, size, LEGACY_CORNER))
    Box(
        modifier = if (modern) root.cornerRadius(android.R.dimen.system_app_widget_background_radius) else root,
        contentAlignment = Alignment.BottomStart,
    ) {
        Image(
            provider = provider,
            contentDescription = null,
            contentScale = if (modern) ContentScale.Crop else ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize(),
        )
        if (label != null) {
            val live = model as? Live
            ShadowedLabel(
                label,
                centered = live?.state?.text == WidgetText.Accepted,
                large = live?.largeText == true,
                background = live?.textBackground == true,
            )
        }
        // Seri rozeti (G-216): sağ üst köşe; seri 0 iken ya da ayar kapalıyken yok.
        if (showBadge && model is Live && model.showStreak) StreakBadge(model.streak.current)
    }
}

/**
 * Dokunuş: vakit içinde ve kılınmamışsa gösterilen vakte "kıldım" (G-065, G-066); bu dokunuş günü bir dönüm
 * noktasına taşıyorsa işaretleme kutlama ekranında yapılır (G-217); diğer her durumda uygulama açılır.
 */
private fun tapAction(model: WidgetModel?): Action {
    val markable = model.markableLive() ?: return actionStartActivity<MainActivity>()
    val parameters = MarkPrayedAction.parametersFor(markable.times.date, markable.state.scenePrayer)
    return if (markable.celebrateOnTap) {
        actionStartActivity<MilestoneActivity>(parameters)
    } else {
        actionRunCallback<MarkPrayedAction>(parameters)
    }
}

/**
 * Gölgeli yazı: tek satır, boyutu widget genişliğine göre küçülür; sol altta, "Allah kabul etsin" ortada (G-220).
 * Vakit adı ortada fidanın toprağına denk geldiği için sol altta kalır. Ek erişilebilirlik (G-092): [large] daha
 * büyük yazı, [background] yazının arkasında yarı saydam koyu zemin.
 */
@Composable
private fun ShadowedLabel(
    label: String,
    centered: Boolean,
    large: Boolean,
    background: Boolean,
) {
    val context = LocalContext.current
    val layout =
        when {
            centered && large -> R.layout.widget_text_accepted_large
            centered -> R.layout.widget_text_accepted
            large -> R.layout.widget_text_large
            else -> R.layout.widget_text
        }
    val text = RemoteViews(context.packageName, layout)
    text.setTextViewText(R.id.widget_text, label)
    // Zemin her çizimde açıkça konur ya da kaldırılır: sistem görünümü bazen yeniden kurmadan yalnızca bu
    // komutları eskisinin üstüne uygular; "kapalıyken hiçbir şey yapma" eski zemini yerinde bırakıyordu.
    val density = context.resources.displayMetrics.density
    val h = if (background) (BG_PADDING_H.value * density).toInt() else 0
    val v = if (background) (BG_PADDING_V.value * density).toInt() else 0
    text.setInt(R.id.widget_text, "setBackgroundResource", if (background) R.drawable.widget_text_bg else 0)
    text.setViewPadding(R.id.widget_text, h, v, h, v)
    AndroidRemoteViews(remoteViews = text, modifier = GlanceModifier.fillMaxWidth().padding(TEXT_PADDING))
}

@Composable
private fun StreakBadge(current: Int) {
    val context = LocalContext.current
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        val badge = RemoteViews(context.packageName, R.layout.widget_streak_badge)
        badge.setTextViewText(R.id.streak_badge, current.toString())
        AndroidRemoteViews(remoteViews = badge, modifier = GlanceModifier.padding(BADGE_PADDING))
    }
}

/** Widget yazısı; yazı yoksa `null` (bekleme hâli, G-062). */
internal fun widgetLabel(
    context: Context,
    model: WidgetModel?,
): String? =
    when (model) {
        null -> context.getString(R.string.widget_error)
        NeedsSetup -> context.getString(R.string.widget_setup)
        is Live -> model.state.text.toLabel(context)
    }

/** TalkBack açıklaması: durum + dokunuşun ne yapacağı. */
internal fun widgetDescription(
    context: Context,
    model: WidgetModel?,
): String =
    when (model) {
        null -> context.getString(R.string.widget_a11y_app) + " " + context.getString(R.string.widget_a11y_tap_open)
        NeedsSetup ->
            context.getString(R.string.widget_a11y_app) + " " +
                context.getString(R.string.widget_a11y_tap_setup)
        is Live -> {
            val friday = model.times.date.dayOfWeek == DayOfWeek.FRIDAY
            val tap = if (model.markableLive() != null) R.string.widget_a11y_tap_mark else R.string.widget_a11y_tap_open
            val streak =
                if (model.showStreak) {
                    " " +
                        context.resources.getQuantityString(
                            R.plurals.widget_a11y_streak,
                            model.streak.current,
                            model.streak.current,
                        )
                } else {
                    ""
                }
            model.state.text.toDescription(context, model.state.scenePrayer, friday) + streak + " " +
                context.getString(tap)
        }
    }

/** Dokunuşun "kıldım" diyeceği canlı model; değilse `null`. Tıklama ve TalkBack aynı kuralı kullanır. */
private fun WidgetModel?.markableLive(): Live? = (this as? Live)?.takeIf { it.state.tapAction == TapAction.MARK_PRAYED }

private val BADGE_PADDING = 10.dp
private val TEXT_PADDING = 12.dp
private val BG_PADDING_H = 8.dp
private val BG_PADDING_V = 3.dp
private val LEGACY_CORNER = 16.dp
