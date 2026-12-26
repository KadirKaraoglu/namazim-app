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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.home.TimeRowKind
import com.kadir.namazim.home.rowName
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.time.CalculationMethod
import com.kadir.namazim.time.CalculationSettings
import com.kadir.namazim.time.MinuteAdjustments
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.advanced_adjustments
import namazim.sharedui.generated.resources.advanced_default
import namazim.sharedui.generated.resources.advanced_method
import namazim.sharedui.generated.resources.advanced_minus
import namazim.sharedui.generated.resources.advanced_minutes
import namazim.sharedui.generated.resources.advanced_note
import namazim.sharedui.generated.resources.advanced_plus
import namazim.sharedui.generated.resources.advanced_title
import namazim.sharedui.generated.resources.method_diyanet
import namazim.sharedui.generated.resources.method_diyanet_short
import namazim.sharedui.generated.resources.method_egyptian
import namazim.sharedui.generated.resources.method_isna
import namazim.sharedui.generated.resources.method_karachi
import namazim.sharedui.generated.resources.method_mwl
import namazim.sharedui.generated.resources.method_umm_al_qura
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Gelişmiş (html/Ayar-Gelismis; G-029, G-035): hesaplama yöntemi (varsayılan Diyanet) ve vakit başına ±30 dk
 * düzeltme. Her değişiklik hemen kaydedilir; vakitler, widget ve alarmlar yeniden hesaplanır.
 */
@Composable
internal fun AdvancedPage(
    calculation: CalculationSettings,
    onChange: (CalculationSettings) -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(stringResource(Res.string.advanced_title), onBack) {
        GroupLabel(stringResource(Res.string.advanced_method))
        CardColumn(Modifier.selectableGroup()) {
            CalculationMethod.entries.forEachIndexed { i, method ->
                if (i > 0) HorizontalDivider(color = NamazimColors.Divider)
                MethodRow(method, selected = method == calculation.method) {
                    onChange(calculation.copy(method = method))
                }
            }
        }
        GroupLabel(stringResource(Res.string.advanced_adjustments))
        CardColumn {
            val values = calculation.adjustments.asDisplayList()
            AdjustableTimes.forEachIndexed { i, kind ->
                if (i > 0) HorizontalDivider(color = NamazimColors.Divider)
                AdjustmentRow(rowName(kind, friday = false), values[i]) { delta ->
                    val next = values.toMutableList().also { it[i] = (it[i] + delta).coerceIn(MinuteAdjustments.RANGE) }
                    onChange(calculation.copy(adjustments = next.toAdjustments()))
                }
            }
        }
        PageText(stringResource(Res.string.advanced_note), size = 13)
    }
}

@Composable
internal fun CardColumn(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NamazimColors.Card)
            .border(1.dp, NamazimColors.Border, shape),
    ) { content() }
}

@Composable
private fun MethodRow(
    method: CalculationMethod,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RadioDot(selected)
        Column(Modifier.weight(1f)) {
            Text(stringResource(method.label), fontSize = 16.sp, color = NamazimColors.Text)
            if (method == CalculationMethod.DIYANET) {
                Text(stringResource(Res.string.advanced_default), fontSize = 13.sp, color = NamazimColors.TextSecondary)
            }
        }
    }
}

/** Seçim halkası (html/Ayar-GeriBildirim `.rd`): seçiliyken kalın yeşil halka. */
@Composable
internal fun RadioDot(selected: Boolean) {
    Box(
        Modifier
            .size(22.dp)
            .border(
                if (selected) 7.dp else 1.5.dp,
                if (selected) NamazimColors.Leaf else NamazimColors.EmptyRing,
                CircleShape,
            ),
    )
}

@Composable
private fun AdjustmentRow(
    name: String,
    value: Int,
    onStep: (Int) -> Unit,
) {
    val minus = stringResource(Res.string.advanced_minus, name)
    val plus = stringResource(Res.string.advanced_plus, name)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, fontSize = 16.sp, color = NamazimColors.Text, modifier = Modifier.weight(1f))
        StepButton("−", minus, enabled = value > MinuteAdjustments.RANGE.first) { onStep(-1) }
        Text(
            stringResource(Res.string.advanced_minutes, if (value > 0) "+$value" else value.toString()),
            fontSize = 15.sp,
            fontWeight = if (value == 0) FontWeight.Normal else FontWeight.SemiBold,
            color = if (value == 0) NamazimColors.TextSecondary else NamazimColors.Leaf,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 64.dp),
        )
        StepButton("+", plus, enabled = value < MinuteAdjustments.RANGE.last) { onStep(1) }
    }
}

@Composable
private fun StepButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Box(
            Modifier
                .size(
                    36.dp,
                ).background(if (enabled) NamazimColors.LeafLight else NamazimColors.Divider, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(symbol, fontSize = 20.sp, color = if (enabled) NamazimColors.Leaf else NamazimColors.TextSecondary)
        }
    }
}

/** Düzeltme satırları kartın sırasıyla (İmsak, Güneş, Öğle, İkindi, Akşam, Yatsı). */
private val AdjustableTimes = TimeRowKind.entries

private fun MinuteAdjustments.asDisplayList(): List<Int> = listOf(imsak, gunes, ogle, ikindi, aksam, yatsi)

private fun List<Int>.toAdjustments(): MinuteAdjustments =
    iterator().let { v -> MinuteAdjustments(v.next(), v.next(), v.next(), v.next(), v.next(), v.next()) }

internal val CalculationMethod.label: StringResource
    get() =
        when (this) {
            CalculationMethod.DIYANET -> Res.string.method_diyanet
            CalculationMethod.MUSLIM_WORLD_LEAGUE -> Res.string.method_mwl
            CalculationMethod.ISNA -> Res.string.method_isna
            CalculationMethod.EGYPTIAN -> Res.string.method_egyptian
            CalculationMethod.KARACHI -> Res.string.method_karachi
            CalculationMethod.UMM_AL_QURA -> Res.string.method_umm_al_qura
        }

/** Ayarlar listesindeki kısa değer ("Diyanet"). */
internal val CalculationMethod.shortLabel: StringResource
    get() = if (this == CalculationMethod.DIYANET) Res.string.method_diyanet_short else label
