package com.kadir.namazim.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.AppServices
import com.kadir.namazim.data.PausePeriod
import com.kadir.namazim.home.longDate
import com.kadir.namazim.onboarding.PrimaryButton
import com.kadir.namazim.pause.SpecialState
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.home_pause_end
import namazim.sharedui.generated.resources.special_active
import namazim.sharedui.generated.resources.special_active_until
import namazim.sharedui.generated.resources.special_days_a11y
import namazim.sharedui.generated.resources.special_days_unit
import namazim.sharedui.generated.resources.special_not_for
import namazim.sharedui.generated.resources.special_note
import namazim.sharedui.generated.resources.special_question
import namazim.sharedui.generated.resources.special_start
import namazim.sharedui.generated.resources.special_text
import namazim.sharedui.generated.resources.special_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Özel hâl (stitch/02-ozel-hal; G-144..G-149, G-191): kapalıyken "Kaç gün sonra döneceksin?" tekerleği (1–40,
 * 7) ve "Başlat"; açıkken ne zaman biteceği ve "Döndüm". Başlangıç her zaman şimdi; sebep sorulmaz.
 */
@Composable
internal fun SpecialStatePage(
    services: AppServices,
    timeZone: TimeZone,
    vibration: Boolean,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var days by rememberSaveable { mutableIntStateOf(SpecialState.DEFAULT_DAYS) }
    val active by produceState<PausePeriod?>(null, refresh) { value = services.special.active(services.now()) }

    SettingsPage(stringResource(Res.string.special_title), onBack) {
        Emblem()
        InfoCard(stringResource(Res.string.special_text), stringResource(Res.string.special_not_for))
        val period = active
        if (period != null) {
            ActiveState(period, timeZone) {
                scope.launch {
                    services.special.end(services.now())
                    services.onDataChanged()
                    refresh++
                }
            }
        } else {
            val question = stringResource(Res.string.special_question)
            Text(
                question,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                color = NamazimColors.Text,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            NumberWheel(
                range = SpecialState.DAYS,
                initial = days,
                unit = stringResource(Res.string.special_days_unit),
                description = question,
                valueText = { n -> pluralStringResource(Res.plurals.special_days_a11y, n, n) },
                onChange = { days = it },
                // Titreşim ayarı kapalıysa tekerlek de tıklamaz.
                onTick = services.tick.takeIf { vibration },
            )
            PageText(stringResource(Res.string.special_note), size = 13, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            PrimaryButton(stringResource(Res.string.special_start)) {
                scope.launch {
                    services.special.start(services.now(), days)
                    services.onDataChanged()
                    refresh++
                }
            }
        }
    }
}

/** Açıkken: ne zaman kendiliğinden biteceği ve "Döndüm" (erken dönüş). */
@Composable
private fun ActiveState(
    period: PausePeriod,
    timeZone: TimeZone,
    onReturn: () -> Unit,
) {
    Text(
        stringResource(Res.string.special_active),
        style = MaterialTheme.typography.titleLarge,
        color = NamazimColors.Text,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).semantics { heading() },
    )
    PageText(
        stringResource(Res.string.special_active_until, longDate(period.plannedEnd.toLocalDateTime(timeZone).date)),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(24.dp))
    PrimaryButton(stringResource(Res.string.home_pause_end), onReturn)
}

/** Sayfanın amblemi: açık yeşil daire içinde lale (G-144; görsel gelince değişecek, G-190). */
@Composable
private fun Emblem() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(72.dp).background(NamazimColors.LeafLight, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(NamazimIcons.Tulip, null, tint = NamazimColors.Leaf, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun InfoCard(
    text: String,
    note: String,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Card, shape)
                .border(1.dp, NamazimColors.Border, shape)
                .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = NamazimColors.Text,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            note,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = NamazimColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
