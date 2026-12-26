package com.kadir.namazim.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.onboarding.PrimaryButton
import com.kadir.namazim.onboarding.SecondaryButton
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import kotlinx.coroutines.launch
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.backup_how
import namazim.sharedui.generated.resources.backup_how_text
import namazim.sharedui.generated.resources.backup_new_phone
import namazim.sharedui.generated.resources.backup_open
import namazim.sharedui.generated.resources.backup_steps
import namazim.sharedui.generated.resources.delete_all
import namazim.sharedui.generated.resources.delete_all_sub
import namazim.sharedui.generated.resources.delete_backup_note
import namazim.sharedui.generated.resources.delete_cancel
import namazim.sharedui.generated.resources.delete_confirm
import namazim.sharedui.generated.resources.delete_text
import namazim.sharedui.generated.resources.delete_title
import namazim.sharedui.generated.resources.settings_backup
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/**
 * Yedekleme ve veri (html/Ayar-Yedekleme; G-152, G-154): Android yedeğinin nasıl çalıştığı, yeni telefona geçiş,
 * sistemin yedek ayarları ve en altta "Tüm verilerimi sil" (kendi onay sayfasını açar). Elle dışa aktarma yok.
 */
@Composable
internal fun BackupPage(
    onOpenBackup: () -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(stringResource(Res.string.settings_backup), onBack) {
        InfoBlock(stringResource(Res.string.backup_how)) { PageText(stringResource(Res.string.backup_how_text)) }
        Text(
            stringResource(Res.string.backup_new_phone),
            style = MaterialTheme.typography.titleMedium,
            color = NamazimColors.Text,
            modifier = Modifier.padding(start = 6.dp, top = 6.dp).semantics { heading() },
        )
        StepsCard(stringArrayResource(Res.array.backup_steps))
        LinkRow(stringResource(Res.string.backup_open), onClick = onOpenBackup)
        Spacer(Modifier.height(24.dp))
        LinkRow(stringResource(Res.string.delete_all), stringResource(Res.string.delete_all_sub), onClick = onDeleteAll)
    }
}

/**
 * "Tüm verilerimi sil" onayı (G-154): ne silineceği ve geri alınamayacağı açıkça yazar; onaylanınca uygulama ilk
 * açılışa döner. Kırmızı kullanılmaz; vazgeçmek de aynı belirginlikte.
 */
@Composable
internal fun DeleteAllPage(
    onDelete: suspend () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    SettingsPage(stringResource(Res.string.delete_title), onBack) {
        PageText(stringResource(Res.string.delete_text), size = 16)
        PageText(stringResource(Res.string.delete_backup_note), size = 13)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(stringResource(Res.string.delete_confirm)) {
            if (!busy) {
                busy = true
                scope.launch { onDelete() }
            }
        }
        SecondaryButton(stringResource(Res.string.delete_cancel), onBack)
    }
}

@Composable
private fun InfoBlock(
    title: String,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Card, shape)
                .border(1.dp, NamazimColors.Border, shape)
                .padding(vertical = 18.dp, horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = NamazimColors.Text,
            modifier = Modifier.padding(horizontal = 6.dp).semantics { heading() },
        )
        content()
    }
}

/** Tek satırlık bağlantı kartı (html/Ayar-Yedekleme `.ln`); [subtitle] altta küçük. */
@Composable
internal fun LinkRow(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(NamazimColors.Card, shape)
                .border(1.dp, NamazimColors.Border, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = NamazimColors.Text)
            subtitle?.let { Text(it, fontSize = 13.sp, color = NamazimColors.TextSecondary) }
        }
        Icon(NamazimIcons.Chevron, null, tint = NamazimColors.TextSecondary, modifier = Modifier.size(20.dp))
    }
}
