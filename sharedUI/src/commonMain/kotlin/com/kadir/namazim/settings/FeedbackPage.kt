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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.AppLinks
import com.kadir.namazim.AppServices
import com.kadir.namazim.data.ErrorEntry
import com.kadir.namazim.data.ErrorLogRepository
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.data.TimingEntry
import com.kadir.namazim.location.displayName
import com.kadir.namazim.onboarding.PrimaryButton
import com.kadir.namazim.onboarding.SecondaryButton
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.time.CalculationMethod
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.feedback_body_hint
import namazim.sharedui.generated.resources.feedback_bug
import namazim.sharedui.generated.resources.feedback_idea
import namazim.sharedui.generated.resources.feedback_info
import namazim.sharedui.generated.resources.feedback_line_android
import namazim.sharedui.generated.resources.feedback_line_district
import namazim.sharedui.generated.resources.feedback_line_errors
import namazim.sharedui.generated.resources.feedback_line_errors_count
import namazim.sharedui.generated.resources.feedback_line_method
import namazim.sharedui.generated.resources.feedback_line_model
import namazim.sharedui.generated.resources.feedback_line_timing
import namazim.sharedui.generated.resources.feedback_line_timing_count
import namazim.sharedui.generated.resources.feedback_line_version
import namazim.sharedui.generated.resources.feedback_no_mail
import namazim.sharedui.generated.resources.feedback_other
import namazim.sharedui.generated.resources.feedback_play_button
import namazim.sharedui.generated.resources.feedback_play_note
import namazim.sharedui.generated.resources.feedback_play_text
import namazim.sharedui.generated.resources.feedback_preview
import namazim.sharedui.generated.resources.feedback_question
import namazim.sharedui.generated.resources.feedback_rate
import namazim.sharedui.generated.resources.feedback_subject
import namazim.sharedui.generated.resources.feedback_time
import namazim.sharedui.generated.resources.feedback_timing
import namazim.sharedui.generated.resources.feedback_timing_sub
import namazim.sharedui.generated.resources.feedback_write
import namazim.sharedui.generated.resources.settings_feedback
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** Geri bildirim konusu (G-129); e-postanın konusu olur. */
private enum class Topic(
    val label: StringResource,
) {
    BUG(Res.string.feedback_bug),
    WRONG_TIME(Res.string.feedback_time),
    IDEA(Res.string.feedback_idea),
    OTHER(Res.string.feedback_other),
}

/**
 * Geri bildirim (html/Ayar-GeriBildirim; G-128..G-131, G-223): konu seçilir, telefonun e-posta uygulaması hazır
 * doldurulmuş açılır. Eklenecek bilgiler göndermeden önce bu sayfada da gösterilir. Namaz kaydı ve özel hâl bilgisi
 * asla eklenmez. Uygulama internete bağlanmaz.
 */
@Composable
internal fun FeedbackPage(
    services: AppServices,
    location: SavedLocation,
    method: CalculationMethod,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var topic by rememberSaveable { mutableStateOf(Topic.BUG) }
    var withTiming by rememberSaveable { mutableStateOf(false) }
    var noMail by rememberSaveable { mutableStateOf(false) }
    val setup = services.setup
    val lines =
        buildList {
            add(stringResource(Res.string.feedback_line_version, setup.appVersion))
            add(stringResource(Res.string.feedback_line_android, setup.systemVersion))
            add(stringResource(Res.string.feedback_line_model, setup.model))
            if (topic == Topic.WRONG_TIME) {
                add(stringResource(Res.string.feedback_line_district, location.displayName))
                add(stringResource(Res.string.feedback_line_method, stringResource(method.label)))
            }
        }
    val timing by produceState(emptyList<TimingEntry>()) { value = services.timing.recent(services.now()) }
    val timingTitle = stringResource(Res.string.feedback_line_timing)
    val errors by produceState(emptyList<ErrorEntry>()) {
        value = services.errorLog.since(services.now() - ErrorLogRepository.RETENTION_DAYS.days).take(MAX_ERROR_LINES)
    }
    val errorsTitle = stringResource(Res.string.feedback_line_errors)
    val subject = stringResource(Res.string.feedback_subject, stringResource(topic.label))
    val hint = stringResource(Res.string.feedback_body_hint)

    SettingsPage(stringResource(Res.string.settings_feedback), onBack) {
        Text(
            stringResource(Res.string.feedback_question),
            style = MaterialTheme.typography.titleLarge,
            color = NamazimColors.Text,
            modifier = Modifier.padding(start = 6.dp, top = 4.dp),
        )
        TopicCard(topic) { topic = it }
        if (topic == Topic.BUG) TimingCheck(withTiming) { withTiming = it }
        PageText(stringResource(Res.string.feedback_info))
        val logCounts =
            listOf(
                stringResource(Res.string.feedback_line_timing_count, timing.size),
                stringResource(Res.string.feedback_line_errors_count, errors.size),
            )
        PreviewCard(lines + if (topic == Topic.BUG && withTiming) logCounts else emptyList())
        if (noMail) PageText(stringResource(Res.string.feedback_no_mail), size = 14)
        PrimaryButton(stringResource(Res.string.feedback_write)) {
            scope.launch {
                val attached =
                    if (topic == Topic.BUG &&
                        withTiming
                    ) {
                        listOf("", timingTitle) + timing.map(::timingLine) +
                            listOf("", errorsTitle) + errors.map(::errorLine)
                    } else {
                        emptyList()
                    }
                val body = (listOf(hint, "", "", "—") + lines + attached).joinToString("\n")
                noMail = !setup.sendEmail(AppLinks.FEEDBACK_EMAIL.orEmpty(), subject, body)
            }
        }
        SecondaryButton(stringResource(Res.string.feedback_rate), setup::openStore)
    }
}

/** Aynı hata dakikada bir tekrarlanabilir; e-postaya en yeni bu kadar satır girer. */
private const val MAX_ERROR_LINES = 30

/** "19.10 12:20 → +35 sn": telefonun saat dilimiyle (günlük yereldir). */
private fun timingLine(entry: TimingEntry): String = "${shortTime(entry.planned)} → +${entry.delay.inWholeSeconds} sn"

/** "19.10 12:20 · widget · Sahne modeli kurulamadı: IllegalStateException: …" */
private fun errorLine(entry: ErrorEntry): String = "${shortTime(entry.at)} · ${entry.place} · ${entry.message}"

private fun shortTime(at: Instant): String {
    val t = at.toLocalDateTime(TimeZone.currentSystemDefault())

    fun two(n: Int) = n.toString().padStart(2, '0')
    return "${two(t.day)}.${two(t.month.ordinal + 1)} ${two(t.hour)}:${two(t.minute)}"
}

@Composable
private fun TopicCard(
    selected: Topic,
    onSelect: (Topic) -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NamazimColors.Card)
            .border(1.dp, NamazimColors.Border, shape)
            .selectableGroup(),
    ) {
        Topic.entries.forEachIndexed { i, t ->
            if (i > 0) HorizontalDivider(color = NamazimColors.Divider)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(selected = t == selected, role = Role.RadioButton) { onSelect(t) }
                        .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                RadioDot(t == selected)
                Text(stringResource(t.label), fontSize = 16.sp, color = NamazimColors.Text)
            }
        }
    }
}

@Composable
private fun TimingCheck(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Card, shape)
                .border(1.dp, NamazimColors.Border, shape)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
                .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.padding(horizontal = 10.dp),
            colors =
                CheckboxDefaults.colors(
                    checkedColor = NamazimColors.Leaf,
                    uncheckedColor = NamazimColors.EmptyRing,
                ),
        )
        Column {
            Text(stringResource(Res.string.feedback_timing), fontSize = 15.sp, color = NamazimColors.Text)
            Text(stringResource(Res.string.feedback_timing_sub), fontSize = 13.sp, color = NamazimColors.TextSecondary)
        }
    }
}

/** Göndermeden önce gösterilen ekler (G-223). */
@Composable
private fun PreviewCard(lines: List<String>) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Divider, RoundedCornerShape(16.dp))
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(stringResource(Res.string.feedback_preview), fontSize = 12.sp, color = NamazimColors.TextSecondary)
        lines.forEach { Text(it, fontSize = 13.sp, color = NamazimColors.Text) }
    }
}

/**
 * İlk sürümün geri bildirimi (G-229): yalnızca Google Play yorumu; kişisel veri bize gelmez. E-posta seçeneği hiç
 * görünmez. Play Console yorumun yanında telefon modelini ve Android sürümünü gösterir.
 */
@Composable
internal fun PlayFeedbackPage(
    onOpenStore: () -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(stringResource(Res.string.settings_feedback), onBack) {
        PageText(stringResource(Res.string.feedback_play_text), size = 16)
        PageText(stringResource(Res.string.feedback_play_note), size = 14)
        PrimaryButton(stringResource(Res.string.feedback_play_button), onOpenStore)
    }
}
