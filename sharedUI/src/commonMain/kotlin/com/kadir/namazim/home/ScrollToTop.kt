package com.kadir.namazim.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow

/**
 * Listenin görülmüş öğelerinin yükseklikleri (piksel). Tepeye dönüş mesafesini tam bilmek için: Compose'un
 * `animateScrollToItem`'ı ekranda olmayan öğeye giderken önce yakına atlayıp sonra canlandırıyor, bu da
 * kaydırmanın ortasında takılma gibi görünüyordu. [layoutKey] değişince (öğe sırası kayar) ölçüler sıfırlanır.
 */
@Composable
internal fun rememberItemSizes(
    state: LazyListState,
    layoutKey: Any,
): MutableMap<Int, Int> {
    val sizes = remember(layoutKey) { mutableMapOf<Int, Int>() }
    LaunchedEffect(state, sizes) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.map { it.index to it.size } }
            .collect { visible -> visible.forEach { (index, size) -> sizes[index] = size } }
    }
    return sizes
}

/**
 * Tek parça, yumuşak (yavaşlayarak duran) tepeye dönüş. Üstteki öğelerden biri hiç ölçülmediyse (ör. süreç
 * yeniden başladı) Compose'un kendi yoluna düşer.
 */
internal suspend fun LazyListState.smoothScrollToTop(sizes: Map<Int, Int>) {
    val first = firstVisibleItemIndex
    val above = (0 until first).map { sizes[it] }
    if (above.any { it == null }) {
        animateScrollToItem(0)
        return
    }
    val distance = above.sumOf { it ?: 0 } + firstVisibleItemScrollOffset
    if (distance <= 0) return
    // Kısa mesafe hızlı, uzun mesafe biraz daha uzun; ama hiçbir zaman ağır değil.
    val duration = (MIN_MS + distance / PX_PER_MS).coerceAtMost(MAX_MS)
    animateScrollBy(-distance.toFloat(), tween(durationMillis = duration, easing = FastOutSlowInEasing))
}

private const val MIN_MS = 300
private const val MAX_MS = 650
private const val PX_PER_MS = 12
