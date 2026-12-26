package com.kadir.namazim.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.home.shortDate
import com.kadir.namazim.onboarding.BatteryBrand
import com.kadir.namazim.onboarding.PrimaryButton
import com.kadir.namazim.onboarding.SmallButton
import com.kadir.namazim.onboarding.SystemSetup
import com.kadir.namazim.onboarding.WidgetKind
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import com.kadir.namazim.timing.TimingDay
import com.kadir.namazim.timing.TimingHealth
import com.kadir.namazim.timing.TimingStatus
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.battery_brand_huawei
import namazim.sharedui.generated.resources.battery_brand_oppo
import namazim.sharedui.generated.resources.battery_brand_other
import namazim.sharedui.generated.resources.battery_brand_samsung
import namazim.sharedui.generated.resources.battery_brand_xiaomi
import namazim.sharedui.generated.resources.battery_device
import namazim.sharedui.generated.resources.battery_note
import namazim.sharedui.generated.resources.battery_others
import namazim.sharedui.generated.resources.battery_steps_huawei
import namazim.sharedui.generated.resources.battery_steps_oppo
import namazim.sharedui.generated.resources.battery_steps_other
import namazim.sharedui.generated.resources.battery_steps_samsung
import namazim.sharedui.generated.resources.battery_steps_xiaomi
import namazim.sharedui.generated.resources.battery_text
import namazim.sharedui.generated.resources.battery_title
import namazim.sharedui.generated.resources.onb_battery_open
import namazim.sharedui.generated.resources.settings_alarm
import namazim.sharedui.generated.resources.settings_alarm_off
import namazim.sharedui.generated.resources.settings_alarm_on
import namazim.sharedui.generated.resources.timing_by_day
import namazim.sharedui.generated.resources.timing_day_count
import namazim.sharedui.generated.resources.timing_day_late
import namazim.sharedui.generated.resources.timing_day_none
import namazim.sharedui.generated.resources.timing_day_ok
import namazim.sharedui.generated.resources.timing_good
import namazim.sharedui.generated.resources.timing_late
import namazim.sharedui.generated.resources.timing_late_hint
import namazim.sharedui.generated.resources.timing_none
import namazim.sharedui.generated.resources.timing_none_text
import namazim.sharedui.generated.resources.timing_private
import namazim.sharedui.generated.resources.timing_summary
import namazim.sharedui.generated.resources.timing_title
import namazim.sharedui.generated.resources.widget_add_button
import namazim.sharedui.generated.resources.widget_add_manual
import namazim.sharedui.generated.resources.widget_add_text
import namazim.sharedui.generated.resources.widget_add_title
import namazim.sharedui.generated.resources.widget_kind_combined
import namazim.sharedui.generated.resources.widget_kind_combined_text
import namazim.sharedui.generated.resources.widget_kind_scene
import namazim.sharedui.generated.resources.widget_kind_scene_text
import namazim.sharedui.generated.resources.widget_kind_streak
import namazim.sharedui.generated.resources.widget_kind_streak_text
import namazim.sharedui.generated.resources.widget_kind_wide
import namazim.sharedui.generated.resources.widget_kind_wide_text
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/**
 * Pil rehberi (html/Ayar-Pil; G-195, G-196): önce telefonun markasının adımları ve "Pil ayarlarını aç", altında
 * başka markalar (K11b-4). Muafiyet izni istenmez; yalnızca yol gösterilir.
 */
@Composable
internal fun BatteryPage(
    setup: SystemSetup,
    onBack: () -> Unit,
) {
    val own = setup.batteryBrand
    SettingsPage(stringResource(Res.string.battery_title), onBack) {
        PageText(stringResource(Res.string.battery_text), size = 16)
        Text(
            stringResource(Res.string.battery_device, setup.deviceName),
            fontSize = 13.sp,
            color = NamazimColors.TextSecondary,
            modifier =
                Modifier
                    .padding(start = 6.dp)
                    .background(NamazimColors.Divider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
        )
        StepsCard(stringArrayResource(own.steps))
        PageText(stringResource(Res.string.battery_note), size = 13)
        PrimaryButton(stringResource(Res.string.onb_battery_open), setup::openBatterySettings)
        GroupLabel(stringResource(Res.string.battery_others))
        BatteryBrand.entries.filter { it != own }.forEach { brand ->
            StepsCard(stringArrayResource(brand.steps), title = stringResource(brand.title))
        }
    }
}

private val BatteryBrand.steps: StringArrayResource
    get() =
        when (this) {
            BatteryBrand.SAMSUNG -> Res.array.battery_steps_samsung
            BatteryBrand.XIAOMI -> Res.array.battery_steps_xiaomi
            BatteryBrand.HUAWEI -> Res.array.battery_steps_huawei
            BatteryBrand.OPPO -> Res.array.battery_steps_oppo
            BatteryBrand.OTHER -> Res.array.battery_steps_other
        }

private val BatteryBrand.title: StringResource
    get() =
        when (this) {
            BatteryBrand.SAMSUNG -> Res.string.battery_brand_samsung
            BatteryBrand.XIAOMI -> Res.string.battery_brand_xiaomi
            BatteryBrand.HUAWEI -> Res.string.battery_brand_huawei
            BatteryBrand.OPPO -> Res.string.battery_brand_oppo
            BatteryBrand.OTHER -> Res.string.battery_brand_other
        }

/** Numaralı adımlar kartı (html/Ayar-Pil `.st`); [title] başka markalar için. */
@Composable
internal fun StepsCard(
    steps: List<String>,
    title: String? = null,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Card, shape)
                .border(1.dp, NamazimColors.Border, shape)
                .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        title?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleMedium,
                color = NamazimColors.Text,
                modifier =
                    Modifier
                        .semantics {
                            heading()
                        },
            )
        }
        steps.forEachIndexed { i, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(26.dp).background(NamazimColors.LeafLight, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        (i + 1).toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NamazimColors.Leaf,
                    )
                }
                Text(
                    step,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = NamazimColors.Text,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Zamanlama sağlığı (html/Ayar-Zamanlama): genel durum, gün gün geçişler, alarm izni. Geç kalan gün kahve ile
 * yazılır; kırmızı yok. Kayıt yalnızca telefonda (Tur 9).
 */
@Composable
internal fun TimingPage(
    health: TimingHealth?,
    exactAlarms: Boolean,
    onBack: () -> Unit,
) {
    SettingsPage(stringResource(Res.string.timing_title), onBack) {
        if (health != null) {
            StatusCard(health)
            GroupLabel(stringResource(Res.string.timing_by_day))
            DaysCard(health.days)
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .background(NamazimColors.Card, RoundedCornerShape(20.dp))
                    .border(1.dp, NamazimColors.Border, RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.settings_alarm),
                fontSize = 15.sp,
                color = NamazimColors.Text,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(if (exactAlarms) Res.string.settings_alarm_on else Res.string.settings_alarm_off),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (exactAlarms) NamazimColors.Leaf else NamazimColors.Muted,
            )
        }
        PageText(stringResource(Res.string.timing_private), size = 13)
    }
}

@Composable
private fun StatusCard(health: TimingHealth) {
    val (title, detail) =
        when (health.status) {
            TimingStatus.GOOD ->
                stringResource(Res.string.timing_good) to
                    stringResource(Res.string.timing_summary, health.total, health.onTime)
            TimingStatus.SOMETIMES_LATE ->
                stringResource(Res.string.timing_late) to
                    stringResource(Res.string.timing_summary, health.total, health.onTime) + "\n" +
                    stringResource(Res.string.timing_late_hint)
            TimingStatus.NO_DATA ->
                stringResource(Res.string.timing_none) to
                    stringResource(Res.string.timing_none_text)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    NamazimColors.LeafLight,
                    RoundedCornerShape(24.dp),
                ).padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).background(NamazimColors.Card, CircleShape), contentAlignment = Alignment.Center) {
            Icon(
                if (health.status == TimingStatus.GOOD) NamazimIcons.Check else NamazimIcons.Alarm,
                null,
                tint = NamazimColors.Leaf,
                modifier = Modifier.size(24.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = NamazimColors.LeafDeep,
                modifier =
                    Modifier
                        .semantics {
                            heading()
                        },
            )
            Text(detail, fontSize = 14.sp, lineHeight = 20.sp, color = NamazimColors.LeafDark)
        }
    }
}

@Composable
private fun DaysCard(days: List<TimingDay>) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Card, shape)
                .border(1.dp, NamazimColors.Border, shape)
                .padding(vertical = 6.dp),
    ) {
        days.forEach { day ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    shortDate(day.date),
                    fontSize = 15.sp,
                    color = NamazimColors.Text,
                    maxLines = 1,
                    softWrap = false,
                    // Büyük yazı boyutunda tarih bölünmesin: sütun en az 64 dp, gerekirse genişler.
                    modifier = Modifier.widthIn(min = 64.dp).padding(end = 8.dp),
                )
                Text(
                    if (day.count > 0) pluralStringResource(Res.plurals.timing_day_count, day.count, day.count) else "",
                    fontSize = 14.sp,
                    color = NamazimColors.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                DayStatus(day)
            }
        }
    }
}

@Composable
private fun DayStatus(day: TimingDay) {
    val (text, color) =
        when {
            day.count == 0 -> stringResource(Res.string.timing_day_none) to NamazimColors.TextSecondary
            day.late == 0 -> stringResource(Res.string.timing_day_ok) to NamazimColors.Leaf
            else ->
                pluralStringResource(Res.plurals.timing_day_late, day.late, day.late, day.maxDelayMinutes) to
                    NamazimColors.Muted
        }
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = color)
}

/** Başlatıcı widget eklemeyi doğrudan desteklemiyorsa kısa rehber (G-116). */
@Composable
internal fun WidgetAddGuidePage(onBack: () -> Unit) {
    SettingsPage(stringResource(Res.string.widget_add_title), onBack) {
        PageText(stringResource(Res.string.widget_add_manual), size = 16)
    }
}

/**
 * Widget'ı ekle: dört widget'tan biri seçilip sistemin "ana ekrana ekle" penceresi açılır (G-116, G-230). Başlatıcı
 * desteklemiyorsa çağıran kısa rehbere geçer. Birden fazla widget eklenirse hepsi aynı durumu gösterir.
 */
@Composable
internal fun WidgetAddPage(
    onAdd: (WidgetKind) -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(stringResource(Res.string.widget_add_title), onBack) {
        PageText(stringResource(Res.string.widget_add_text), size = 16)
        WidgetKind.entries.forEach { kind ->
            val (name, description) = kind.texts
            val shape = RoundedCornerShape(24.dp)
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(NamazimColors.Card, shape)
                        .border(1.dp, NamazimColors.Border, shape)
                        .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(name),
                    style = MaterialTheme.typography.titleMedium,
                    color = NamazimColors.Text,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(description),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = NamazimColors.TextSecondary,
                )
                SmallButton(stringResource(Res.string.widget_add_button)) { onAdd(kind) }
            }
        }
    }
}

private val WidgetKind.texts: Pair<StringResource, StringResource>
    get() =
        when (this) {
            WidgetKind.SCENE -> Res.string.widget_kind_scene to Res.string.widget_kind_scene_text
            WidgetKind.STREAK -> Res.string.widget_kind_streak to Res.string.widget_kind_streak_text
            WidgetKind.WIDE -> Res.string.widget_kind_wide to Res.string.widget_kind_wide_text
            WidgetKind.COMBINED -> Res.string.widget_kind_combined to Res.string.widget_kind_combined_text
        }
