package com.kadir.namazim.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.kadir.namazim.AppServices
import com.kadir.namazim.data.UserSettings
import com.kadir.namazim.home.SceneHeader
import com.kadir.namazim.home.sceneLabel
import com.kadir.namazim.location.FindStatus
import com.kadir.namazim.location.StatusLine
import com.kadir.namazim.location.findAndSave
import com.kadir.namazim.scene.SceneCatalog
import com.kadir.namazim.stage.WidgetText
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import com.kadir.namazim.widget.WidgetModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.battery_guide_huawei
import namazim.sharedui.generated.resources.battery_guide_oppo
import namazim.sharedui.generated.resources.battery_guide_other
import namazim.sharedui.generated.resources.battery_guide_samsung
import namazim.sharedui.generated.resources.battery_guide_xiaomi
import namazim.sharedui.generated.resources.location_find
import namazim.sharedui.generated.resources.onb_alarm_card
import namazim.sharedui.generated.resources.onb_alarm_card_text
import namazim.sharedui.generated.resources.onb_alarm_give
import namazim.sharedui.generated.resources.onb_alarm_ok
import namazim.sharedui.generated.resources.onb_alarm_text
import namazim.sharedui.generated.resources.onb_alarm_title
import namazim.sharedui.generated.resources.onb_battery_card
import namazim.sharedui.generated.resources.onb_battery_open
import namazim.sharedui.generated.resources.onb_continue
import namazim.sharedui.generated.resources.onb_done
import namazim.sharedui.generated.resources.onb_find_sub
import namazim.sharedui.generated.resources.onb_intro
import namazim.sharedui.generated.resources.onb_later
import namazim.sharedui.generated.resources.onb_list
import namazim.sharedui.generated.resources.onb_list_sub
import namazim.sharedui.generated.resources.onb_location_note
import namazim.sharedui.generated.resources.onb_location_text
import namazim.sharedui.generated.resources.onb_location_title
import namazim.sharedui.generated.resources.onb_slogan
import namazim.sharedui.generated.resources.onb_start
import namazim.sharedui.generated.resources.onb_status_on
import namazim.sharedui.generated.resources.onb_status_text
import namazim.sharedui.generated.resources.onb_status_turn_on
import namazim.sharedui.generated.resources.onb_streak_caption
import namazim.sharedui.generated.resources.onb_streak_later
import namazim.sharedui.generated.resources.onb_streak_question
import namazim.sharedui.generated.resources.onb_streak_title
import namazim.sharedui.generated.resources.onb_widget_add
import namazim.sharedui.generated.resources.onb_widget_manual
import namazim.sharedui.generated.resources.onb_widget_text
import namazim.sharedui.generated.resources.onb_widget_title
import namazim.sharedui.generated.resources.scene_setup
import namazim.sharedui.generated.resources.settings_status
import org.jetbrains.compose.resources.stringResource

/** 1. adım (html/Ilk-1-Slogan): kış sahnesinin sulanmış fidanı, slogan, "Başla". */
@Composable
internal fun SloganStep(
    sceneImage: @Composable (sceneId: String, stage: Int) -> Painter,
    onStart: () -> Unit,
) {
    StepScaffold(step = 1, onSkip = null, bottom = { PrimaryButton(stringResource(Res.string.onb_start), onStart) }) {
        SceneHeader(sceneImage(SLOGAN_SCENE, SLOGAN_STAGE), label = null, height = 300.dp, fontSize = 22.sp)
        Spacer(Modifier.height(36.dp))
        Title(stringResource(Res.string.onb_slogan), size = 34)
        Spacer(Modifier.height(16.dp))
        Body(stringResource(Res.string.onb_intro))
    }
}

/**
 * 2. adım (html/Ilk-2-Konum; G-047, G-221): "Konumumu bul" ve "Listeden seç" eşit seçenekler. İzin yalnızca
 * "Konumumu bul"a dokununca istenir; verilmezse sessizce listeye geçilir.
 */
@Composable
internal fun LocationStep(
    services: AppServices,
    onSkip: () -> Unit,
    onList: () -> Unit,
    onFound: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<FindStatus?>(null) }

    fun findMe() {
        if (status == FindStatus.Finding) return
        status = FindStatus.Finding
        scope.launch {
            when (val result = findAndSave(services.locator, services.chooser, onChanged = {})) {
                is FindStatus.Found -> onFound()
                null -> {
                    status = null
                    onList()
                }
                else -> status = result
            }
        }
    }

    StepScaffold(
        step = 2,
        onSkip = onSkip,
        bottom = { Note(stringResource(Res.string.onb_location_note)) },
    ) {
        Spacer(Modifier.height(40.dp))
        Title(stringResource(Res.string.onb_location_title), size = 30)
        Spacer(Modifier.height(14.dp))
        Body(stringResource(Res.string.onb_location_text))
        Spacer(Modifier.height(36.dp))
        OptionCard(
            NamazimIcons.Pin,
            stringResource(Res.string.location_find),
            stringResource(Res.string.onb_find_sub),
        ) {
            findMe()
        }
        status?.let {
            Spacer(Modifier.height(10.dp))
            StatusLine(it)
        }
        Spacer(Modifier.height(14.dp))
        OptionCard(NamazimIcons.List, stringResource(Res.string.onb_list), stringResource(Res.string.onb_list_sub)) {
            onList()
        }
    }
}

/** 3. adım (html/Ilk-3-Seri; G-021): seri hoşgörüsü 1–5, varsayılan 3; "Geç" ayarı değiştirmez. */
@Composable
internal fun StreakStep(
    initial: Int,
    onSkip: () -> Unit,
    onContinue: (Int) -> Unit,
) {
    var value by rememberSaveable { mutableIntStateOf(initial) }
    StepScaffold(
        step = 3,
        onSkip = onSkip,
        bottom = {
            Note(stringResource(Res.string.onb_streak_later))
            Spacer(Modifier.height(16.dp))
            PrimaryButton(stringResource(Res.string.onb_continue)) { onContinue(value) }
        },
    ) {
        Spacer(Modifier.height(48.dp))
        Title(stringResource(Res.string.onb_streak_title), size = 28)
        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(Res.string.onb_streak_question),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 21.sp, lineHeight = 30.sp),
            color = NamazimColors.TextSecondary,
        )
        Spacer(Modifier.height(40.dp))
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            UserSettings.MIN_PRAYERS_RANGE.forEach { n -> NumberChoice(n, selected = n == value) { value = n } }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(Res.string.onb_streak_caption, value),
            fontSize = 15.sp,
            color = NamazimColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun NumberChoice(
    n: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(56.dp)
                .background(if (selected) NamazimColors.Leaf else NamazimColors.Card, CircleShape)
                .border(1.dp, if (selected) NamazimColors.Leaf else NamazimColors.Border, CircleShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            n.toString(),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) NamazimColors.Card else NamazimColors.Text,
        )
    }
}

/**
 * 4. adım (html/Ilk-4-Alarm; G-096, G-196): alarm izni ve pil ayarı kartları. İzin sistem sayfasında verilip
 * dönülünce ✓ görünür. İkisi de geçilebilir; ısrar yok.
 */
@Composable
internal fun AlarmStep(
    setup: SystemSetup,
    onNext: () -> Unit,
) {
    var alarmOk by remember { mutableStateOf(setup.canScheduleExactAlarms()) }
    LifecycleResumeEffect(Unit) {
        alarmOk = setup.canScheduleExactAlarms()
        onPauseOrDispose {}
    }
    StepScaffold(
        step = 4,
        onSkip = onNext,
        bottom = { PrimaryButton(stringResource(Res.string.onb_continue), onNext) },
    ) {
        Spacer(Modifier.height(24.dp))
        Title(stringResource(Res.string.onb_alarm_title), size = 28)
        Spacer(Modifier.height(10.dp))
        Body(stringResource(Res.string.onb_alarm_text), size = 15)
        Spacer(Modifier.height(24.dp))
        SetupCard(
            NamazimIcons.Alarm,
            stringResource(Res.string.onb_alarm_card),
            stringResource(Res.string.onb_alarm_card_text),
        ) {
            if (alarmOk) {
                DoneLabel(stringResource(Res.string.onb_alarm_ok))
            } else {
                SmallButton(stringResource(Res.string.onb_alarm_give), setup::openExactAlarmSettings)
            }
        }
        Spacer(Modifier.height(14.dp))
        SetupCard(NamazimIcons.Battery, stringResource(Res.string.onb_battery_card), batteryGuide(setup.batteryBrand)) {
            SmallButton(stringResource(Res.string.onb_battery_open), setup::openBatterySettings)
        }
    }
}

@Composable
internal fun batteryGuide(brand: BatteryBrand): String =
    stringResource(
        when (brand) {
            BatteryBrand.SAMSUNG -> Res.string.battery_guide_samsung
            BatteryBrand.XIAOMI -> Res.string.battery_guide_xiaomi
            BatteryBrand.HUAWEI -> Res.string.battery_guide_huawei
            BatteryBrand.OPPO -> Res.string.battery_guide_oppo
            BatteryBrand.OTHER -> Res.string.battery_guide_other
        },
    )

/**
 * 5. adım (html/Ilk-5-Widget; G-116, G-194): canlı önizleme (konum seçildiyse o anki vakit, sahne ve aşama;
 * seçilmediyse "Kurulum için dokun") ve sistemin "ana ekrana ekle" penceresi. Başlatıcı desteklemiyorsa kısa
 * rehber gösterilir.
 */
@Composable
internal fun WidgetStep(
    services: AppServices,
    settings: UserSettings,
    onDone: () -> Unit,
) {
    var manual by rememberSaveable { mutableStateOf(false) }
    val preview by produceState<WidgetModel.Live?>(null, settings.location) {
        value = if (settings.location == null) null else loadPreview(services)
    }
    StepScaffold(
        step = STEP_COUNT,
        onSkip = null,
        bottom = {
            if (manual) {
                PrimaryButton(stringResource(Res.string.onb_done), onDone)
            } else {
                PrimaryButton(stringResource(Res.string.onb_widget_add)) {
                    if (services.setup.requestPinWidget()) onDone() else manual = true
                }
                SecondaryButton(stringResource(Res.string.onb_later), onDone)
            }
        },
    ) {
        Spacer(Modifier.height(12.dp))
        val live = preview
        val image =
            if (live != null) {
                services.sceneImage(live.sceneId, live.state.visualStage)
            } else {
                services.sceneImage(SceneCatalog.scenes.first().id, 1)
            }
        val label = if (live != null) sceneLabel(live.state.text) else stringResource(Res.string.scene_setup)
        HomeScreenPreview(image, label, centered = live?.state?.text == WidgetText.Accepted)
        Spacer(Modifier.height(28.dp))
        Title(stringResource(Res.string.onb_widget_title), size = 28)
        Spacer(Modifier.height(14.dp))
        Body(stringResource(if (manual) Res.string.onb_widget_manual else Res.string.onb_widget_text))
        Spacer(Modifier.height(24.dp))
        StatusNotificationCard(services, settings.statusNotification)
    }
}

/**
 * Bildirim çubuğunda vakit (G-231): ilk açılışta bir kez sunulur, varsayılan kapalı. "Aç"a dokununca bildirim
 * izni istenir; reddedilirse kart olduğu gibi kalır (Ayarlar'dan yeniden denenebilir).
 */
@Composable
private fun StatusNotificationCard(
    services: AppServices,
    enabled: Boolean,
) {
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(services.setup.notificationsAllowed()) }
    SetupCard(
        NamazimIcons.Sprout,
        stringResource(Res.string.settings_status),
        stringResource(Res.string.onb_status_text),
    ) {
        if (enabled && allowed) {
            DoneLabel(stringResource(Res.string.onb_status_on))
        } else {
            SmallButton(stringResource(Res.string.onb_status_turn_on)) {
                scope.launch {
                    allowed = services.setup.requestNotificationPermission()
                    if (allowed) {
                        services.settings.setStatusNotification(true)
                        services.onDataChanged()
                    }
                }
            }
        }
    }
}

private suspend fun loadPreview(services: AppServices): WidgetModel.Live? =
    try {
        services.home.load(services.now(), null)?.widget
    } catch (e: CancellationException) {
        throw e
    } catch (
        @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
        services.logError("ilk açılış", e)
        null
    }

/** Telefonun ana ekranı gibi bir zemin: solda 2×2 widget, yanında ve altında soluk uygulama simgeleri. */
@Composable
private fun HomeScreenPreview(
    image: Painter,
    label: String?,
    centered: Boolean,
) {
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.PreviewWall, RoundedCornerShape(32.dp))
                .padding(22.dp),
    ) {
        val gap = 16.dp
        val cell = (maxWidth - gap * (GRID_COLUMNS - 1)) / GRID_COLUMNS
        val widget = cell * 2 + gap
        // Önizleme bir resim gibidir: yazı sistem yazı boyutuyla büyüyüp kareden taşmasın (widget'ta tek satır, G-220).
        val labelSize = (PREVIEW_LABEL_SP / LocalDensity.current.fontScale).sp
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                SceneHeader(image, label, widget, labelSize, Modifier.size(widget), centered)
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(2) { AppRow(2, cell, gap) }
                }
            }
            AppRow(GRID_COLUMNS, cell, gap)
        }
    }
}

@Composable
private fun AppRow(
    count: Int,
    cell: Dp,
    gap: Dp,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        repeat(count) {
            Box(Modifier.size(cell).background(Color.White.copy(alpha = APP_GHOST_ALPHA), RoundedCornerShape(16.dp)))
        }
    }
}

/** Slogan adımının görseli: uygulama simgesinin sahnesi (G-209), sulanmış fidan. */
private const val SLOGAN_SCENE = "S-KS-01"
private const val SLOGAN_STAGE = 5
private const val APP_GHOST_ALPHA = 0.55f
private const val GRID_COLUMNS = 4
private const val PREVIEW_LABEL_SP = 13f
