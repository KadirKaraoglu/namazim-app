package com.kadir.namazim.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.location.DistrictChange
import com.kadir.namazim.location.displayName
import com.kadir.namazim.location.shortName
import com.kadir.namazim.location.turkishUppercase
import com.kadir.namazim.stage.TapAction
import com.kadir.namazim.stage.WidgetText
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.app_name
import namazim.sharedui.generated.resources.app_name_plus
import namazim.sharedui.generated.resources.history_empty
import namazim.sharedui.generated.resources.history_kaza
import namazim.sharedui.generated.resources.history_on_time
import namazim.sharedui.generated.resources.history_paused
import namazim.sharedui.generated.resources.home_longest_streak
import namazim.sharedui.generated.resources.home_pause_end
import namazim.sharedui.generated.resources.home_pause_line
import namazim.sharedui.generated.resources.home_previous_days
import namazim.sharedui.generated.resources.home_scene_description
import namazim.sharedui.generated.resources.home_scene_mark
import namazim.sharedui.generated.resources.home_settings
import namazim.sharedui.generated.resources.home_support
import namazim.sharedui.generated.resources.location_changed_notice
import org.jetbrains.compose.resources.stringResource

/**
 * Ana ekran, tek akış (CLAUDE.md, "Uygulama ekranları"; stitch/01-ana-ekran, html/Ana-*): üstte o anki sahne
 * (kaydırınca ince şeride küçülür; dokunuş widget'taki gibi "kıldım", G-233), bugünün kartı, aşağıda önceki günler
 * ve en uzun seri.
 * Sekme yok; ayarlar sağ üstteki çarktan.
 */
@Composable
fun HomeScreen(
    model: HomeModel,
    notice: DistrictChange?,
    sceneImage: @Composable (sceneId: String, stage: Int) -> Painter,
    actions: HomeActions,
    /** Namazım+ sahibi: başlıkta "Namazım+" (G-138). */
    supporter: Boolean = false,
) {
    val listState = rememberLazyListState()
    // Bilgi satırları eklenip kalkınca öğe sırası kayar; ölçüler yeniden toplanır.
    val itemSizes = rememberItemSizes(listState, (notice != null) to (model.activePause != null))
    val scope = rememberCoroutineScope()
    // Büyük sahne görseli (ilk iki öğe: başlık + görsel) kaydırılıp çıkınca ince şerit görünür.
    val collapsed by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }
    val label = sceneLabel(model.sceneText)
    val image = sceneImage(model.widget.sceneId, model.widget.state.visualStage)

    Box(modifier = Modifier.fillMaxSize().background(NamazimColors.Cream)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        ) {
            item { TopBar(actions, supporter) }
            item {
                SceneHeader(
                    image,
                    label,
                    258.dp,
                    22.sp,
                    centered = model.sceneText == WidgetText.Accepted,
                    // Yalnızca widget'ın da işaretleyeceği anda (aşama 1–4); başka zaman dokunuş bir şey yapmaz.
                    onTap = actions.onScene?.takeIf { model.widget.state.tapAction == TapAction.MARK_PRAYED },
                )
            }
            if (notice != null) {
                item { InfoLine(stringResource(Res.string.location_changed_notice, notice.to.displayName)) }
            }
            if (model.activePause != null) item { PauseLine(actions.onEndPause) }
            item {
                Spacer(Modifier.height(14.dp))
                DayCardView(
                    card = model.card,
                    locationName = model.location.shortName,
                    streakDays = model.streak.current,
                    timeZone = model.timeZone,
                    onPrev = { actions.onSelectDate(model.card.date.minus(1, DateTimeUnit.DAY)) },
                    onNext = { actions.onSelectDate(model.card.date.plus(1, DateTimeUnit.DAY)) },
                    onToday = { actions.onSelectDate(null) },
                    onLocation = actions.onLocation,
                    onRow = { actions.onRow(model.card.date, it) },
                )
            }
            if (model.history.isNotEmpty()) {
                item { SectionTitle(stringResource(Res.string.home_previous_days)) }
                itemsIndexed(model.history, key = { _, day -> day.date.toEpochDays() }) { index, day ->
                    HistoryRow(day, first = index == 0, last = index == model.history.lastIndex) {
                        actions.onSelectDate(day.date)
                        // En üste çıkılır: kart büyük görselin altında tam görünür, ince şerit araya girmez.
                        scope.launch { listState.smoothScrollToTop(itemSizes) }
                    }
                }
            }
            if (model.streak.longest > 0) item { LongestStreak(model.streak.longest) }
        }
        // Yukarı çıkarken şerit solmadan kalkar: solarken yarı saydam kalıyor, altından tarih kartı ve geri gelen
        // büyük görsel aynı anda görünüyordu (cihazda görüldü). O anda görselin alt kenarı zaten ekrana giriyor.
        AnimatedVisibility(visible = collapsed, enter = fadeIn(), exit = ExitTransition.None) {
            CompactBar(image, model.streak.current, model.todayMarks, actions)
        }
    }
}

/** En uzun seri: listenin sonunda küçük gri yazı, rozet yok. */
@Composable
private fun LongestStreak(days: Int) {
    Text(
        stringResource(Res.string.home_longest_streak, days),
        fontSize = 14.sp,
        color = NamazimColors.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
    )
}

@Composable
private fun TopBar(
    actions: HomeActions,
    supporter: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(if (supporter) Res.string.app_name_plus else Res.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = NamazimColors.Text,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        HeaderIcons(actions)
    }
}

@Composable
internal fun HeaderIcons(actions: HomeActions) {
    actions.onSupport?.let { onSupport ->
        IconButton(onClick = onSupport) {
            Icon(NamazimIcons.Leaf, stringResource(Res.string.home_support), tint = NamazimColors.Leaf)
        }
    }
    IconButton(onClick = actions.onSettings) {
        Icon(NamazimIcons.Gear, stringResource(Res.string.home_settings), tint = NamazimColors.Text)
    }
}

/**
 * Ana ekranın verisi yüklenemediğinde (G-090: hata yalnızca yerel günlüğe): sakin krem ekran, başlık ve çark;
 * kullanıcı ayarlara ve konuma ulaşabilir.
 */
@Composable
fun HomeUnavailable(onSettings: () -> Unit) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(NamazimColors.Cream)
                .safeDrawingPadding()
                .padding(16.dp),
    ) {
        TopBar(HomeActions({ _, _ -> }, {}, {}, onSettings, null, {}), supporter = false)
    }
}

/**
 * O anki sahne görseli ve yazısı (widget'la aynı; sol altta, gölgeli). [centered]: "Allah kabul etsin" widget'ta
 * olduğu gibi altta ortada (G-220). [onTap] varsa sahne dokunulabilir (G-233); TalkBack ne olacağını söyler.
 */
@Suppress("LongParameterList")
@Composable
internal fun SceneHeader(
    image: Painter,
    label: String?,
    height: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    centered: Boolean = false,
    onTap: (() -> Unit)? = null,
) {
    val description = label ?: stringResource(Res.string.home_scene_description)
    val tapLabel = stringResource(Res.string.home_scene_mark)
    Box(
        modifier =
            modifier
                .height(height)
                .clip(RoundedCornerShape(if (height > 100.dp) 24.dp else 16.dp))
                .then(
                    if (onTap != null) {
                        Modifier.clickable(onClickLabel = tapLabel, role = Role.Button, onClick = onTap)
                    } else {
                        Modifier
                    },
                ).clearAndSetSemantics {
                    contentDescription = description
                    if (onTap != null) {
                        role = Role.Button
                        onClick(tapLabel) {
                            onTap()
                            true
                        }
                    }
                },
    ) {
        Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (label != null) {
            Text(
                label,
                style =
                    TextStyle(
                        color = Color.White,
                        fontSize = fontSize,
                        fontWeight = FontWeight.SemiBold,
                        shadow = Shadow(Color.Black.copy(alpha = SHADOW_ALPHA), blurRadius = 8f),
                    ),
                // Widget'taki gibi tek satır (G-220).
                maxLines = 1,
                softWrap = false,
                modifier =
                    if (centered) {
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
                    } else {
                        Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 14.dp)
                    },
            )
        }
    }
}

@Composable
private fun InfoLine(text: String) {
    Text(
        text,
        fontSize = 14.sp,
        color = NamazimColors.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, start = 8.dp, end = 8.dp),
    )
}

/** Özel hâl açıkken kartın üstünde: "Fidan seni bekliyor · Döndüm" (html/Ana-OzelHal); sebep yazmaz. */
@Composable
private fun PauseLine(onEnd: () -> Unit) {
    Row(
        modifier =
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .background(NamazimColors.LeafLight, RoundedCornerShape(20.dp))
                .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.home_pause_line),
            fontSize = 15.sp,
            color = NamazimColors.LeafDark,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onEnd,
            modifier = Modifier.heightIn(min = 44.dp),
            shape = RoundedCornerShape(22.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = NamazimColors.Leaf,
                    contentColor = NamazimColors.Card,
                ),
        ) {
            Text(
                stringResource(Res.string.home_pause_end),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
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
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 10.dp).semantics { heading() },
    )
}

/** Takvim satırı: "14 Eki" + beş çember; özel hâl günleri soluk ve kesikli. Dokununca o gün kartta açılır. */
@Composable
private fun HistoryRow(
    day: HistoryDay,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
) {
    val date = shortDate(day.date)
    val words =
        day.marks.map {
            stringResource(
                when (it) {
                    Mark.ON_TIME -> Res.string.history_on_time
                    Mark.KAZA -> Res.string.history_kaza
                    Mark.PAUSED -> Res.string.history_paused
                    Mark.EMPTY -> Res.string.history_empty
                },
            )
        }
    val shape =
        RoundedCornerShape(
            topStart = if (first) 24.dp else 0.dp,
            topEnd = if (first) 24.dp else 0.dp,
            bottomStart = if (last) 24.dp else 0.dp,
            bottomEnd = if (last) 24.dp else 0.dp,
        )
    Box(modifier = Modifier.fillMaxWidth().background(NamazimColors.Card, shape).clip(shape)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .clearAndSetSemantics { contentDescription = "$date: ${words.joinToString(", ")}" }
                    .height(60.dp)
                    .padding(horizontal = 18.dp)
                    .alpha(if (day.paused) PAUSED_DAY_ALPHA else 1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(date, fontSize = 15.sp, color = NamazimColors.Text, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                day.marks.forEach { MarkCircle(it) }
            }
        }
        if (!last) {
            HorizontalDivider(
                color = NamazimColors.Divider,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 18.dp),
            )
        }
    }
}

private const val SHADOW_ALPHA = 0.75f
private const val PAUSED_DAY_ALPHA = 0.6f
