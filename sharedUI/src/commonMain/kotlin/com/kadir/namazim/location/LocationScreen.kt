package com.kadir.namazim.location

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.PlatformBackHandler
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import kotlinx.coroutines.launch
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.location_attribution
import namazim.sharedui.generated.resources.location_back
import namazim.sharedui.generated.resources.location_current
import namazim.sharedui.generated.resources.location_disabled
import namazim.sharedui.generated.resources.location_find
import namazim.sharedui.generated.resources.location_finding
import namazim.sharedui.generated.resources.location_found
import namazim.sharedui.generated.resources.location_method
import namazim.sharedui.generated.resources.location_none
import namazim.sharedui.generated.resources.location_outside
import namazim.sharedui.generated.resources.location_private
import namazim.sharedui.generated.resources.location_search
import namazim.sharedui.generated.resources.location_search_hint
import namazim.sharedui.generated.resources.location_title
import namazim.sharedui.generated.resources.location_unavailable
import org.jetbrains.compose.resources.stringResource

/**
 * Konum ekranı (docs/tasarim/html/Ayar-Konum; G-203, G-221, G-222): şu anki ilçe, "Konumumu bul", il → ilçe
 * listesi ve arama. İlk sürümde yurt dışı yok. Seçim kaydedilince [onChanged] çağrılır (widget ve alarmlar).
 */
@Composable
fun LocationScreen(
    current: SavedLocation?,
    chooser: LocationChooser,
    locator: DeviceLocator,
    onChanged: () -> Unit,
    onBack: (() -> Unit)?,
) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var cityId by rememberSaveable { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<FindStatus?>(null) }
    val city = cityId?.let { id -> Districts.cities.firstOrNull { it.plate == id } }
    val results = remember(query) { Districts.search(query) }

    PlatformBackHandler(enabled = city != null && query.isBlank()) { cityId = null }

    fun choose(district: District) {
        scope.launch {
            chooser.choose(district)
            status = null
            onChanged()
        }
    }

    fun findMe() {
        status = FindStatus.Finding
        scope.launch { status = findAndSave(locator, chooser, onChanged) }
    }

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .background(NamazimColors.Cream)
                .safeDrawingPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(onBack) }
        item { CurrentCard(current) }
        item { FindButton(busy = status == FindStatus.Finding, onClick = ::findMe) }
        status?.let { s -> item { StatusLine(s) } }
        item {
            SearchField(query) {
                query = it
                if (it.isNotBlank()) cityId = null
            }
        }
        when {
            query.isNotBlank() -> searchResults(results, current, ::choose)
            city != null -> districtList(city, current, ::choose)
            else -> cityList { cityId = it.plate }
        }
        item { Note(stringResource(Res.string.location_private)) }
        item { Note(stringResource(Res.string.location_attribution)) }
    }
}

/** "Konumumu bul": konumu okur, en yakın ilçeyi kaydeder; ekranda gösterilecek durum satırını döner. */
internal suspend fun findAndSave(
    locator: DeviceLocator,
    chooser: LocationChooser,
    onChanged: () -> Unit,
): FindStatus? =
    when (val result = locator.locate()) {
        is LocateResult.Found ->
            when (val saved = chooser.chooseFromDevice(result.position)) {
                is DeviceLocationResult.Saved -> {
                    onChanged()
                    FindStatus.Found(saved.district.displayName)
                }
                DeviceLocationResult.OutsideTurkey -> FindStatus.Outside
            }
        // İzin verilmezse sessizce listeden seçime geçilir (CLAUDE.md, "Konum").
        LocateResult.PermissionDenied -> null
        LocateResult.Disabled -> FindStatus.Disabled
        LocateResult.Unavailable -> FindStatus.Unavailable
    }

@Composable
private fun Header(onBack: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(NamazimIcons.Back, stringResource(Res.string.location_back), tint = NamazimColors.Text)
            }
        }
        Text(
            stringResource(Res.string.location_title),
            fontSize = 24.sp,
            color = NamazimColors.Text,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun CurrentCard(current: SavedLocation?) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.LeafLight, CardShape)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(Res.string.location_current), fontSize = 13.sp, color = NamazimColors.LeafDark)
        Text(
            current?.displayName ?: stringResource(Res.string.location_none),
            fontSize = 22.sp,
            color = NamazimColors.LeafDeep,
        )
        Text(stringResource(Res.string.location_method), fontSize = 14.sp, color = NamazimColors.LeafDark)
    }
}

@Composable
private fun FindButton(
    busy: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(16.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = NamazimColors.Leaf,
                contentColor = NamazimColors.Card,
                disabledContainerColor = NamazimColors.Leaf.copy(alpha = 0.6f),
                disabledContentColor = NamazimColors.Card,
            ),
    ) {
        Icon(NamazimIcons.Pin, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(if (busy) Res.string.location_finding else Res.string.location_find),
            fontSize = 15.sp,
        )
    }
}

@Composable
internal fun StatusLine(status: FindStatus) {
    val text =
        when (status) {
            FindStatus.Finding -> stringResource(Res.string.location_finding)
            is FindStatus.Found -> stringResource(Res.string.location_found, status.name)
            FindStatus.Outside -> stringResource(Res.string.location_outside)
            FindStatus.Disabled -> stringResource(Res.string.location_disabled)
            FindStatus.Unavailable -> stringResource(Res.string.location_unavailable)
        }
    Text(text, fontSize = 14.sp, color = NamazimColors.TextSecondary, modifier = Modifier.padding(horizontal = 8.dp))
}

@Composable
private fun SearchField(
    query: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(Res.string.location_search)) },
        placeholder = { Text(stringResource(Res.string.location_search_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = NamazimColors.Card,
                unfocusedContainerColor = NamazimColors.Card,
                focusedBorderColor = NamazimColors.Leaf,
                unfocusedBorderColor = NamazimColors.Border,
                focusedLabelColor = NamazimColors.Leaf,
                unfocusedLabelColor = NamazimColors.TextSecondary,
                cursorColor = NamazimColors.Leaf,
            ),
    )
}

internal val CardShape = RoundedCornerShape(24.dp)
