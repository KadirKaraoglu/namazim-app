package com.kadir.namazim.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.kadir.namazim.data.UserSettings
import com.kadir.namazim.onboarding.NumberChoice
import com.kadir.namazim.onboarding.SmallButton
import com.kadir.namazim.onboarding.SystemSetup
import com.kadir.namazim.stage.StageConfig
import com.kadir.namazim.theme.NamazimColors
import kotlinx.coroutines.launch
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.onb_streak_caption
import namazim.sharedui.generated.resources.onb_streak_question
import namazim.sharedui.generated.resources.onb_streak_title
import namazim.sharedui.generated.resources.settings_status
import namazim.sharedui.generated.resources.settings_status_blocked
import namazim.sharedui.generated.resources.settings_status_dismissible
import namazim.sharedui.generated.resources.settings_status_dismissible_text
import namazim.sharedui.generated.resources.settings_status_fixed
import namazim.sharedui.generated.resources.settings_status_fixed_text
import namazim.sharedui.generated.resources.settings_status_open
import namazim.sharedui.generated.resources.settings_status_swipe
import namazim.sharedui.generated.resources.settings_status_switch
import namazim.sharedui.generated.resources.settings_status_text
import namazim.sharedui.generated.resources.settings_streak_tolerance
import namazim.sharedui.generated.resources.settings_widget_text
import namazim.sharedui.generated.resources.settings_widget_text_bg
import namazim.sharedui.generated.resources.settings_widget_text_bg_text
import namazim.sharedui.generated.resources.settings_widget_text_large
import namazim.sharedui.generated.resources.settings_widget_text_large_text
import org.jetbrains.compose.resources.stringResource

/**
 * Seri hoşgörüsü (G-021): ilk açılıştaki manifesto diliyle 1–5. Seçim hemen kaydedilir; seri hesabı ve widget
 * yeni değere göre yenilenir. "Hedef" sözcüğü kullanılmaz.
 */
@Composable
internal fun StreakTolerancePage(
    value: Int,
    onChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(stringResource(Res.string.settings_streak_tolerance), onBack) {
        Text(
            stringResource(Res.string.onb_streak_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = NamazimColors.Text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        )
        PageText(stringResource(Res.string.onb_streak_question), size = 17)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            UserSettings.MIN_PRAYERS_RANGE.forEach { n -> NumberChoice(n, selected = n == value) { onChange(n) } }
        }
        Text(
            stringResource(Res.string.onb_streak_caption, value),
            fontSize = 15.sp,
            color = NamazimColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Tek bir aç/kapa ayarı: kartta etiket + anahtar, altında ne işe yaradığı (widget'ta seri, titreşim). */
@Composable
internal fun TogglePage(
    title: String,
    label: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(title, onBack) {
        ToggleRow(label, checked, onChange)
        PageText(description)
    }
}

/**
 * Widget yazısı (ek erişilebilirlik, G-092): büyük yazı ve yazının arkasında koyu zemin. Cihazda deneniyor;
 * kalıp kalmayacağına geliştiriciyle karar verilecek (A-003).
 */
@Composable
internal fun WidgetTextPage(
    large: Boolean,
    background: Boolean,
    onLarge: (Boolean) -> Unit,
    onBackground: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(stringResource(Res.string.settings_widget_text), onBack) {
        ToggleRow(stringResource(Res.string.settings_widget_text_large), large, onLarge)
        PageText(stringResource(Res.string.settings_widget_text_large_text))
        ToggleRow(stringResource(Res.string.settings_widget_text_bg), background, onBackground)
        PageText(stringResource(Res.string.settings_widget_text_bg_text))
    }
}

/** Aç/kapa satırı: dokunma satırın tamamında; anahtar yalnızca gösterir (TalkBack tek öğe okur). */
@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .background(NamazimColors.Card, shape)
                .border(1.dp, NamazimColors.Border, shape)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 16.sp, color = NamazimColors.Text, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = NamazimColors.Leaf,
                    checkedThumbColor = NamazimColors.Card,
                    uncheckedTrackColor = NamazimColors.Divider,
                    uncheckedThumbColor = NamazimColors.TextSecondary,
                    uncheckedBorderColor = NamazimColors.Border,
                ),
        )
    }
}

/**
 * Bildirim çubuğunda vakit (G-231): varsayılan kapalı. Açılırken bildirim izni istenir; reddedilirse anahtar
 * kapalı kalır ve bildirim ayarlarına giden düğme görünür. İzin sonradan sistem ayarından kapatılırsa da aynı.
 * Satır açıkken kaydırınca ne olacağı seçilir (G-232): "Hep dursun" (varsayılan) ya da "Kaydırınca gitsin".
 */
@Suppress("LongParameterList")
@Composable
internal fun StatusNotificationPage(
    enabled: Boolean,
    dismissible: Boolean,
    setup: SystemSetup,
    onChange: (Boolean) -> Unit,
    onDismissible: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    // Sistem ayarından dönünce izin yeniden okunur.
    var allowed by remember { mutableStateOf(setup.notificationsAllowed()) }
    var denied by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        allowed = setup.notificationsAllowed()
        onPauseOrDispose {}
    }
    SettingsPage(stringResource(Res.string.settings_status), onBack) {
        ToggleRow(stringResource(Res.string.settings_status_switch), enabled && allowed) { on ->
            if (!on) {
                onChange(false)
            } else {
                scope.launch {
                    allowed = setup.requestNotificationPermission()
                    denied = !allowed
                    if (allowed) onChange(true)
                }
            }
        }
        PageText(stringResource(Res.string.settings_status_text))
        if ((enabled || denied) && !allowed) {
            PageText(stringResource(Res.string.settings_status_blocked))
            SmallButton(stringResource(Res.string.settings_status_open), setup::openNotificationSettings)
        }
        if (enabled && allowed) {
            GroupLabel(stringResource(Res.string.settings_status_swipe))
            CardColumn(Modifier.selectableGroup()) {
                ChoiceRow(
                    stringResource(Res.string.settings_status_fixed),
                    stringResource(Res.string.settings_status_fixed_text),
                    selected = !dismissible,
                ) { onDismissible(false) }
                HorizontalDivider(color = NamazimColors.Divider)
                ChoiceRow(
                    stringResource(Res.string.settings_status_dismissible),
                    // Geri gelme anı widget'ta kalan sürenin göründüğü an (StageConfig, G-084).
                    stringResource(
                        Res.string.settings_status_dismissible_text,
                        StageConfig().remainingVisibleBefore,
                    ),
                    selected = dismissible,
                ) { onDismissible(true) }
            }
        }
    }
}

/** Seçenek satırı: halka, ad ve altında tek satırlık açıklama (TalkBack tek öğe okur). */
@Composable
private fun ChoiceRow(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RadioDot(selected)
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = NamazimColors.Text)
            Text(description, fontSize = 13.sp, lineHeight = 18.sp, color = NamazimColors.TextSecondary)
        }
    }
}
