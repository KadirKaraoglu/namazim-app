package com.kadir.namazim.location

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.location_more_results
import namazim.sharedui.generated.resources.location_no_result
import namazim.sharedui.generated.resources.location_selected
import org.jetbrains.compose.resources.stringResource

// Konum ekranının listeleri (LocationScreen): iller, bir ilin ilçeleri, arama sonuçları.

internal fun LazyListScope.cityList(onCity: (City) -> Unit) {
    item {
        ListCard(
            Districts.cities,
            label = { it.name },
            selected = { false },
            chevron = true,
            onClick = onCity,
        )
    }
}

internal fun LazyListScope.districtList(
    city: City,
    current: SavedLocation?,
    onDistrict: (District) -> Unit,
) {
    item { SectionTitle(city.name) }
    item {
        ListCard(city.districts, label = { it.name }, selected = { it.id == current?.districtId }, onClick = onDistrict)
    }
}

/**
 * Arama sonuçları ([results]: `Districts.search`), illere göre gruplanmış; grupların sırası ilk eşleşmelerinin
 * sırasıdır. Kısa aramada neredeyse bütün ilçeler eşleşir; ekranı yormamak için ilk [MAX_RESULTS] gösterilir.
 */
internal fun LazyListScope.searchResults(
    results: List<District>,
    current: SavedLocation?,
    onDistrict: (District) -> Unit,
) {
    if (results.isEmpty()) {
        item { Note(stringResource(Res.string.location_no_result)) }
        return
    }
    results.take(MAX_RESULTS).groupBy { it.cityName }.forEach { (cityName, districts) ->
        item { SectionTitle(cityName) }
        item {
            ListCard(
                districts,
                label = { it.name },
                selected = { it.id == current?.districtId },
                onClick = onDistrict,
            )
        }
    }
    if (results.size > MAX_RESULTS) item { Note(stringResource(Res.string.location_more_results, MAX_RESULTS)) }
}

private const val MAX_RESULTS = 50

/** Türkçe büyük harf: Kotlin'in `uppercase()`'i dile bakmaz, "i"yi "I" yapar ("KIRŞEHIR"). */
internal fun String.turkishUppercase(): String =
    buildString {
        for (c in this@turkishUppercase) {
            when (c) {
                'i' -> append('İ')
                'ı' -> append('I')
                else -> append(c.uppercase())
            }
        }
    }

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.turkishUppercase(),
        fontSize = 12.sp,
        letterSpacing = 1.sp,
        color = NamazimColors.TextSecondary,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp).semantics { heading() },
    )
}

@Composable
private fun <T> ListCard(
    items: List<T>,
    label: (T) -> String,
    selected: (T) -> Boolean,
    chevron: Boolean = false,
    onClick: (T) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(NamazimColors.Card)
                .border(BorderStroke(1.dp, NamazimColors.Border), CardShape),
    ) {
        items.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(color = NamazimColors.Divider)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clickable { onClick(item) }
                        .padding(start = 20.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label(item), fontSize = 16.sp, color = NamazimColors.Text, modifier = Modifier.weight(1f))
                if (selected(item)) {
                    Icon(
                        NamazimIcons.Check,
                        stringResource(Res.string.location_selected),
                        tint = NamazimColors.Leaf,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (chevron) {
                    Icon(
                        NamazimIcons.Chevron,
                        null,
                        tint = NamazimColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun Note(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = NamazimColors.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    )
}
