package com.kadir.namazim.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.AppLinks
import com.kadir.namazim.theme.NamazimColors
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.about_districts
import namazim.sharedui.generated.resources.about_licenses
import namazim.sharedui.generated.resources.about_method
import namazim.sharedui.generated.resources.about_not_affiliated
import namazim.sharedui.generated.resources.about_offline
import namazim.sharedui.generated.resources.about_privacy
import namazim.sharedui.generated.resources.about_version
import namazim.sharedui.generated.resources.app_name
import namazim.sharedui.generated.resources.app_name_plus
import namazim.sharedui.generated.resources.licenses_data
import namazim.sharedui.generated.resources.licenses_font
import namazim.sharedui.generated.resources.licenses_libraries
import namazim.sharedui.generated.resources.licenses_lora
import namazim.sharedui.generated.resources.licenses_osm
import namazim.sharedui.generated.resources.licenses_show
import namazim.sharedui.generated.resources.licenses_title
import namazim.sharedui.generated.resources.location_attribution
import namazim.sharedui.generated.resources.onb_slogan
import namazim.sharedui.generated.resources.settings_about
import org.jetbrains.compose.resources.stringResource

/**
 * Hakkında (html/Ayar-Hakkinda; G-222): simge, ad, slogan, sürüm; gizlilik politikası (adres belli olunca) ve
 * lisanslar; internete bağlanmadığı, hesaplama yöntemi ve 1 dk notu, Diyanet ile bağlantısız olduğu, OSM atfı.
 */
@Composable
internal fun AboutPage(
    icon: Painter,
    /** Namazım+ sahibi: adı "Namazım+" (G-138). */
    supporter: Boolean,
    version: String,
    onOpenUrl: (String) -> Unit,
    onLicenses: () -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(stringResource(Res.string.settings_about), onBack) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                icon,
                null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(112.dp).clip(RoundedCornerShape(28.dp)),
            )
            Text(
                stringResource(if (supporter) Res.string.app_name_plus else Res.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = NamazimColors.Text,
            )
            Text(
                stringResource(Res.string.onb_slogan).replace('\n', ' '),
                style = MaterialTheme.typography.titleMedium,
                color = NamazimColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(Res.string.about_version, version),
                fontSize = 14.sp,
                color = NamazimColors.TextSecondary,
            )
        }
        LinkRow(stringResource(Res.string.about_privacy)) { onOpenUrl(AppLinks.PRIVACY_URL) }
        LinkRow(stringResource(Res.string.about_licenses), onClick = onLicenses)
        LinkRow(stringResource(Res.string.about_districts)) { onOpenUrl(AppLinks.DISTRICTS_URL) }
        PageText(stringResource(Res.string.about_offline), size = 14)
        PageText(stringResource(Res.string.about_method), size = 14)
        PageText(stringResource(Res.string.about_not_affiliated), size = 14)
        PageText(stringResource(Res.string.location_attribution), size = 13)
    }
}

/**
 * Lisanslar: veri (OSM, ODbL), yazı tipi (Lora, OFL; metni gömülü) ve derlemede üretilen kütüphane listesi.
 * Kütüphane satırına dokununca lisans metni açılır. Liste uzun (100+): tembel liste.
 */
@Composable
internal fun LicensesPage(
    loadLibraries: suspend () -> OpenSourceLicenses,
    loadFontLicense: suspend () -> String,
    onBack: () -> Unit,
) {
    val data by produceState<OpenSourceLicenses?>(null) { value = loadLibraries() }
    val ofl by produceState<String?>(null) { value = loadFontLicense() }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NamazimColors.Cream).safeDrawingPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { PageHeader(stringResource(Res.string.licenses_title), onBack) }
        item { GroupLabel(stringResource(Res.string.licenses_data)) }
        item { PageText(stringResource(Res.string.licenses_osm), size = 14) }
        item { GroupLabel(stringResource(Res.string.licenses_font)) }
        item {
            LicenseRow(stringResource(Res.string.licenses_lora), null, ofl, expanded = open == LORA) {
                open = if (open == LORA) null else LORA
            }
        }
        item { GroupLabel(stringResource(Res.string.licenses_libraries)) }
        items(data?.libraries.orEmpty(), key = { it.name + it.version }) { lib ->
            val key = lib.name + lib.version
            val texts = remember(lib, data) { lib.licenseIds.mapNotNull { data?.licenses?.get(it) } }
            LicenseRow(
                title = lib.name,
                subtitle = (listOfNotNull(lib.version) + texts.map { it.name }).joinToString(" · "),
                content = texts.mapNotNull { it.content }.joinToString("\n\n").ifBlank { null },
                expanded = open == key,
            ) { open = if (open == key) null else key }
        }
    }
}

@Composable
private fun LicenseRow(
    title: String,
    subtitle: String?,
    content: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Card, shape)
                .border(1.dp, NamazimColors.Border, shape)
                .clickable(enabled = content != null, role = Role.Button, onClick = onToggle)
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, fontSize = 15.sp, color = NamazimColors.Text)
        subtitle?.let { Text(it, fontSize = 12.sp, color = NamazimColors.TextSecondary) }
        if (content != null && !expanded) {
            Text(stringResource(Res.string.licenses_show), fontSize = 12.sp, color = NamazimColors.Leaf)
        }
        if (expanded && content != null) {
            Text(
                content,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = NamazimColors.TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

private const val LORA = "lora-font"
