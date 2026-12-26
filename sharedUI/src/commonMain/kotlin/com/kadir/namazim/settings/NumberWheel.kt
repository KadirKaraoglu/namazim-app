package com.kadir.namazim.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.theme.NamazimColors
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Kaydırmalı sayı tekerleği (G-149; alarm uygulamalarındaki gibi): ortadaki değer seçilidir, kaydırma bir değere
 * oturur. Analog çark hissi: her sayı ortaya olan kesirli uzaklığına göre sürekli küçülür, soluklaşır ve silindir
 * yüzeyindeymiş gibi geriye eğilir; renk griden yeşile kayarak geçer. Bunlar çizim aşamasında hesaplanır (kaydırırken
 * yeniden kurma yok). Her yeni değerde hafif bir tık. TalkBack için ayarlanabilir öğedir.
 */
@Composable
internal fun NumberWheel(
    range: IntRange,
    initial: Int,
    unit: String,
    description: String,
    valueText: @Composable (Int) -> String,
    onChange: (Int) -> Unit,
    /** Her yeni değerde hafif tık (platformun titreşimi); `null` ise tık yok. */
    onTick: (() -> Unit)?,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial - range.first)
    val scope = rememberCoroutineScope()
    val itemPx = with(LocalDensity.current) { ITEM_HEIGHT.toPx() }
    val selectedIndex by remember {
        derivedStateOf {
            val extra = if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0
            (state.firstVisibleItemIndex + extra).coerceIn(0, range.last - range.first)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { selectedIndex }.collect { onChange(range.first + it) }
    }
    LaunchedEffect(state) {
        // İlk değer (açılış) tıklamaz; yalnızca çevirirken.
        snapshotFlow { selectedIndex }
            .drop(
                1,
            ).collect { onTick?.invoke() }
    }
    val selected = range.first + selectedIndex
    val selectedText = valueText(selected)

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ITEM_HEIGHT * VISIBLE)
                .adjustable(description, selectedText, selected, range) { value ->
                    scope.launch { state.animateScrollToItem(value - range.first) }
                },
        contentAlignment = Alignment.Center,
    ) {
        // Ortadaki seçili satırın açık yeşil hapı ve birimi (stitch/02-ozel-hal); sayılar hapın içinden geçer.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .height(ITEM_HEIGHT)
                .background(NamazimColors.LeafLight, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                unit,
                style = MaterialTheme.typography.titleLarge,
                color = NamazimColors.Leaf,
                modifier = Modifier.padding(start = UNIT_OFFSET, top = 6.dp),
            )
        }
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(vertical = ITEM_HEIGHT * (VISIBLE / 2)),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(range.toList()) { n -> WheelItem(n, n - range.first, state, itemPx) }
        }
    }
}

/**
 * Bir sayı: gri ve yeşil iki kopya üst üste çizilir, yeşilin görünürlüğü ortaya yakınlıkla artar (renk kayarak
 * geçer). Tüm dönüşüm `graphicsLayer` içinde, yani yalnızca çizimde okunur.
 */
@Composable
private fun WheelItem(
    n: Int,
    index: Int,
    state: LazyListState,
    itemPx: Float,
) {
    val style = MaterialTheme.typography.headlineMedium.copy(fontSize = 34.sp)
    Box(
        modifier =
            Modifier
                .height(ITEM_HEIGHT)
                .graphicsLayer {
                    val d = state.distanceFromCenter(index, itemPx)
                    val a = abs(d).coerceAtMost(MAX_DISTANCE)
                    // Silindir: ortadan uzaklaştıkça geriye eğilir ve küçülür.
                    rotationX = -d.coerceIn(-MAX_DISTANCE, MAX_DISTANCE) * DEGREES_PER_ITEM
                    cameraDistance = CAMERA * density
                    val scale = 1f - SHRINK * a
                    scaleX = scale
                    scaleY = scale
                    alpha = (1f - FADE * a).coerceAtLeast(0f)
                },
        contentAlignment = Alignment.Center,
    ) {
        Text(n.toString(), style = style, color = NamazimColors.TextSecondary)
        Text(
            n.toString(),
            style = style,
            color = NamazimColors.Leaf,
            modifier =
                Modifier.graphicsLayer {
                    alpha = (1f - abs(state.distanceFromCenter(index, itemPx))).coerceIn(0f, 1f)
                },
        )
    }
}

/** Öğenin ortası, görünür alanın ortasından kaç öğe uzakta (kesirli, işaretli; aşağısı artı). */
private fun LazyListState.distanceFromCenter(
    index: Int,
    itemPx: Float,
): Float {
    val info = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return MAX_DISTANCE
    val center = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
    return (info.offset + info.size / 2f - center) / itemPx
}

/** TalkBack'te ayarlanabilir öğe: ses tuşları / kaydırma hareketi değeri bir artırır ya da azaltır. */
private fun Modifier.adjustable(
    description: String,
    valueText: String,
    value: Int,
    range: IntRange,
    onSet: (Int) -> Unit,
): Modifier =
    clearAndSetSemantics {
        contentDescription = description
        stateDescription = valueText
        progressBarRangeInfo =
            ProgressBarRangeInfo(
                value.toFloat(),
                range.first.toFloat()..range.last.toFloat(),
                steps = range.last - range.first - 1,
            )
        setProgress { target ->
            onSet(target.roundToInt().coerceIn(range))
            true
        }
    }

private val ITEM_HEIGHT = 56.dp
private const val VISIBLE = 5

/** Birim yazısı sayının sağında, hapın içinde. */
private val UNIT_OFFSET = 96.dp
private const val MAX_DISTANCE = 3f
private const val DEGREES_PER_ITEM = 22f
private const val SHRINK = 0.12f
private const val FADE = 0.32f
private const val CAMERA = 12f
