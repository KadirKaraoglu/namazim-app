package com.kadir.namazim.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.location.turkishUppercase
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.home_settings
import namazim.sharedui.generated.resources.location_back
import org.jetbrains.compose.resources.stringResource

/** Ayarlar (html/Ayarlar): başlıklı gruplar halinde satırlar; her satır kendi sayfasını açar (G-143). */
@Composable
fun SettingsScreen(
    groups: List<SettingsGroup>,
    onBack: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NamazimColors.Cream).safeDrawingPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { PageHeader(stringResource(Res.string.home_settings), onBack) }
        groups.forEach { group ->
            item { GroupLabel(group.title) }
            item { RowGroup(group.rows) }
        }
    }
}

/** Alt sayfaların ortak çerçevesi: geri + başlık, altında kayan içerik (büyük yazı boyutunda da sığar). */
@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(NamazimColors.Cream)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PageHeader(title, onBack)
        content()
    }
}

@Composable
internal fun PageHeader(
    title: String,
    onBack: () -> Unit,
) {
    Row(modifier = Modifier.heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(NamazimIcons.Back, stringResource(Res.string.location_back), tint = NamazimColors.Text)
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = NamazimColors.Text,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** Grup başlığı: küçük, aralıklı büyük harf (html/Ayarlar `.gl`). */
@Composable
internal fun GroupLabel(text: String) {
    Text(
        text.turkishUppercase(),
        style = TextStyle(fontSize = 12.sp, letterSpacing = 1.sp),
        color = NamazimColors.TextSecondary,
        modifier = Modifier.padding(start = 8.dp, top = 10.dp).semantics { heading() },
    )
}

/** Sayfalardaki açıklama metni. */
@Composable
internal fun PageText(
    text: String,
    size: Int = 15,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = TextStyle(fontSize = size.sp, lineHeight = (size * 1.5f).sp),
        color = NamazimColors.TextSecondary,
        modifier = modifier.padding(horizontal = 6.dp),
    )
}

@Composable
private fun RowGroup(rows: List<SettingsRow>) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(NamazimColors.Card)
                .border(1.dp, NamazimColors.Border, shape),
    ) {
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = NamazimColors.Divider)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(onClick = row.onClick)
                        .padding(start = 20.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.leading?.let {
                    Icon(it, null, tint = NamazimColors.Leaf, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(row.title, fontSize = 16.sp, color = NamazimColors.Text, modifier = Modifier.weight(1f))
                // Değerin bir üst sınırı var, gerekirse kendi içinde kırılır: büyük yazı boyutunda uzun bir değer
                // ("Büyük · Koyu zemin") başlığı harf harf bölüyordu. Kısa değerler başlıktan yer almaz.
                row.value?.let {
                    Text(
                        it,
                        fontSize = 14.sp,
                        color = NamazimColors.TextSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(max = VALUE_MAX_WIDTH).padding(start = 8.dp),
                    )
                }
                Icon(NamazimIcons.Chevron, null, tint = NamazimColors.TextSecondary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

private val VALUE_MAX_WIDTH = 150.dp
