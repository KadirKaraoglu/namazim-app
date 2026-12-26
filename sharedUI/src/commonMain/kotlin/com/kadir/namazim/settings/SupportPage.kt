package com.kadir.namazim.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.onboarding.PrimaryButton
import com.kadir.namazim.onboarding.SecondaryButton
import com.kadir.namazim.support.SupportOffer
import com.kadir.namazim.support.SupportPlan
import com.kadir.namazim.support.SupportState
import com.kadir.namazim.support.SupportStore
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.app_name_plus
import namazim.sharedui.generated.resources.support_buy
import namazim.sharedui.generated.resources.support_footer
import namazim.sharedui.generated.resources.support_manage
import namazim.sharedui.generated.resources.support_monthly
import namazim.sharedui.generated.resources.support_monthly_price
import namazim.sharedui.generated.resources.support_monthly_text
import namazim.sharedui.generated.resources.support_one_month
import namazim.sharedui.generated.resources.support_one_month_text
import namazim.sharedui.generated.resources.support_soon_text
import namazim.sharedui.generated.resources.support_soon_title
import namazim.sharedui.generated.resources.support_text
import namazim.sharedui.generated.resources.support_thanks
import namazim.sharedui.generated.resources.support_title
import namazim.sharedui.generated.resources.support_unavailable
import org.jetbrains.compose.resources.stringResource

/**
 * Destek (stitch/03-destek; G-137..G-141, G-228). Namazım+ kapalıyken yalnızca "Namazım+ yakında"; açıkken iki
 * plan (fiyat Play'den), "Namazım+ ol", "Aboneliği yönet". Satın alındıktan sonra yalnızca teşekkür (G-139).
 * Dinî sözcük ve "bağış" yok (D-008); rozet yok.
 */
@Composable
internal fun SupportPage(
    store: SupportStore,
    onBack: () -> Unit,
) {
    val state by store.state.collectAsState()
    LaunchedEffect(store) { store.refresh() }

    SettingsPage(stringResource(Res.string.support_title), onBack) {
        Emblem()
        when (val s = state) {
            SupportState.ComingSoon -> {
                Heading(stringResource(Res.string.support_soon_title))
                CenteredText(stringResource(Res.string.support_soon_text))
            }
            SupportState.Loading -> Heading(stringResource(Res.string.app_name_plus))
            SupportState.Unavailable -> {
                Heading(stringResource(Res.string.app_name_plus))
                CenteredText(stringResource(Res.string.support_text))
                CenteredText(stringResource(Res.string.support_unavailable))
            }
            is SupportState.Ready -> ReadyState(s, store)
        }
    }
}

@Composable
private fun ReadyState(
    state: SupportState.Ready,
    store: SupportStore,
) {
    Heading(stringResource(Res.string.app_name_plus))
    if (state.supporter) {
        CenteredText(stringResource(Res.string.support_thanks), size = 17)
    } else {
        CenteredText(stringResource(Res.string.support_text))
        var selected by rememberSaveable { mutableStateOf(state.offers.first().plan) }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            state.offers.forEach { offer ->
                PlanCard(offer, selected == offer.plan) { selected = offer.plan }
            }
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(stringResource(Res.string.support_buy)) { store.purchase(selected) }
    }
    SecondaryButton(stringResource(Res.string.support_manage), store::manage)
    PageText(
        stringResource(Res.string.support_footer),
        size = 13,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PlanCard(
    offer: SupportOffer,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val (title, text, price) =
        when (offer.plan) {
            SupportPlan.MONTHLY ->
                Triple(
                    stringResource(Res.string.support_monthly),
                    stringResource(Res.string.support_monthly_text),
                    stringResource(Res.string.support_monthly_price, offer.price),
                )
            SupportPlan.ONE_MONTH ->
                Triple(
                    stringResource(Res.string.support_one_month),
                    stringResource(Res.string.support_one_month_text),
                    offer.price,
                )
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .background(NamazimColors.Card, shape)
                .border(if (selected) 2.dp else 1.dp, if (selected) NamazimColors.Leaf else NamazimColors.Border, shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .padding(start = 22.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = NamazimColors.Text)
            Text(text, fontSize = 14.sp, color = NamazimColors.TextSecondary)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(price, fontSize = 17.sp, color = NamazimColors.Leaf)
            // Dokunma kartın tamamında; düğme yalnızca gösterir.
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = NamazimColors.Leaf),
            )
        }
    }
}

@Composable
private fun Emblem() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(72.dp).background(NamazimColors.LeafLight, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(NamazimIcons.Sprout, null, tint = NamazimColors.Leaf, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        color = NamazimColors.Text,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CenteredText(
    text: String,
    size: Int = 15,
) {
    Text(
        text,
        fontSize = size.sp,
        lineHeight = (size * 1.5f).sp,
        color = NamazimColors.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    )
}
