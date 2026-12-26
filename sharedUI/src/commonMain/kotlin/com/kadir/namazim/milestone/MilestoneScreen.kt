package com.kadir.namazim.milestone

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.milestone_check
import namazim.sharedui.generated.resources.milestone_close
import namazim.sharedui.generated.resources.milestone_line
import org.jetbrains.compose.resources.stringResource

/**
 * Dönüm noktası ekranı (G-217): büyük gün sayısı, "Allah'ım daim etsin", sade bir ✓. Konfeti, ses, rozet, puan yok.
 * Giriş sakin: fidan hafifçe büyüyerek belirir, sayı bir önceki günden sayarak gelir, dua yumuşakça görünür.
 * [animate] `false` ise (sistemde animasyonlar kapalı) her şey doğrudan son hâliyle görünür.
 */
@Composable
fun MilestoneScreen(
    days: Int,
    scene: Painter?,
    animate: Boolean,
    onDone: () -> Unit,
) {
    val imageScale = remember { Animatable(if (animate) START_SCALE else 1f) }
    val imageAlpha = remember { Animatable(if (animate) 0f else 1f) }
    val lineAlpha = remember { Animatable(if (animate) 0f else 1f) }
    var shown by remember { mutableIntStateOf(if (animate) (days - 1).coerceAtLeast(0) else days) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        launch { imageAlpha.animateTo(1f, tween(IMAGE_MS)) }
        launch { imageScale.animateTo(1f, tween(IMAGE_MS)) }
        delay(COUNT_DELAY_MS)
        shown = days
        lineAlpha.animateTo(1f, tween(LINE_MS))
    }
    NamazimTheme {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(NamazimColors.Cream)
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            if (scene != null) {
                Image(
                    painter = scene,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxWidth(IMAGE_WIDTH)
                            .aspectRatio(1f)
                            .scale(imageScale.value)
                            .alpha(imageAlpha.value)
                            .clip(RoundedCornerShape(24.dp)),
                )
            }
            Text(
                text = shown.toString(),
                style = MaterialTheme.typography.displayLarge,
                fontFamily = FontFamily.Serif,
                color = NamazimColors.Leaf,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(Res.string.milestone_line),
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Serif,
                color = NamazimColors.Text,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(lineAlpha.value),
            )
            DoneButton(onDone)
        }
    }
}

/** Yalnızca sade bir onay işareti; TalkBack "Kapat" okur. */
@Composable
private fun DoneButton(onDone: () -> Unit) {
    val close = stringResource(Res.string.milestone_close)
    Button(
        onClick = onDone,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = NamazimColors.Leaf),
        modifier =
            Modifier
                .padding(top = 8.dp)
                .size(64.dp)
                .semantics { contentDescription = close },
    ) {
        Text(stringResource(Res.string.milestone_check), fontSize = 26.sp)
    }
}

private const val IMAGE_WIDTH = 0.7f
private const val START_SCALE = 0.92f
private const val IMAGE_MS = 700
private const val COUNT_DELAY_MS = 500L
private const val LINE_MS = 600
