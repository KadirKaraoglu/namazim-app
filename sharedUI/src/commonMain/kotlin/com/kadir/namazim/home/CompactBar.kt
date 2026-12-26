package com.kadir.namazim.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.home_streak_days
import namazim.sharedui.generated.resources.home_streak_none
import namazim.sharedui.generated.resources.home_streak_strip
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Kaydırılınca üstte duran ince şerit (html/Ana-Kaydirilmis). */
@Composable
internal fun CompactBar(
    image: Painter,
    streakDays: Int,
    todayMarks: List<Mark>,
    actions: HomeActions,
) {
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(NamazimColors.Cream)
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Görsel kare kalır (kırpılıp şeride sığdırılmaz); yazı bu boyda okunmaz, yalnızca TalkBack'e verilir.
            SceneHeader(image, null, height = COMPACT_SIZE, fontSize = 0.sp, modifier = Modifier.size(COMPACT_SIZE))
            // Seri paneli kareye yakın, sahnenin hemen yanında; ayarlar en sağda.
            StreakStrip(streakDays, todayMarks, Modifier)
            Spacer(Modifier.weight(1f))
            HeaderIcons(actions)
        }
        HorizontalDivider(color = NamazimColors.Border)
    }
}

/**
 * Şeritteki seri paneli: seri widget'ının içeriği (fidan + gün sayısı + bugünün beş vakti). Seri 0 iken sayı
 * yazmaz. Noktalar: vaktinde yaprak yeşili, kaza damla mavisi, işaretsiz boş halka, özel hâl soluk.
 */
@Composable
private fun StreakStrip(
    days: Int,
    todayMarks: List<Mark>,
    modifier: Modifier,
) {
    val description =
        if (days > 0) {
            stringResource(Res.string.home_streak_strip, pluralStringResource(Res.plurals.home_streak_days, days, days))
        } else {
            stringResource(Res.string.home_streak_none)
        }
    Column(
        modifier =
            modifier
                .height(COMPACT_SIZE)
                .background(NamazimColors.Card, RoundedCornerShape(16.dp))
                .border(1.dp, NamazimColors.Border, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp)
                .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(NamazimIcons.Sprout, null, tint = NamazimColors.Leaf, modifier = Modifier.size(20.dp))
            if (days > 0) {
                Text(
                    days.toString(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NamazimColors.Text,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            todayMarks.forEach { mark -> MarkDot(mark) }
        }
    }
}

@Composable
private fun MarkDot(mark: Mark) {
    val shape = CircleShape
    val dot = Modifier.size(9.dp)
    when (mark) {
        Mark.ON_TIME -> Box(dot.background(NamazimColors.Leaf, shape))
        Mark.KAZA -> Box(dot.background(NamazimColors.Drop, shape))
        Mark.EMPTY -> Box(dot.border(1.5.dp, NamazimColors.EmptyRing, shape))
        Mark.PAUSED -> Box(dot.background(NamazimColors.PausedRing, shape))
    }
}

private val COMPACT_SIZE = 64.dp
