package com.kadir.namazim.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import kotlinx.datetime.TimeZone
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.home_back_to_today
import namazim.sharedui.generated.resources.home_next_day
import namazim.sharedui.generated.resources.home_prev_day
import namazim.sharedui.generated.resources.home_streak_days
import namazim.sharedui.generated.resources.mark_empty_late
import namazim.sharedui.generated.resources.mark_empty_later
import namazim.sharedui.generated.resources.mark_empty_now
import namazim.sharedui.generated.resources.mark_kaza
import namazim.sharedui.generated.resources.mark_on_time
import namazim.sharedui.generated.resources.mark_paused
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Bugünün kartı (stitch/01-ana-ekran, html/Ana-GecmisGun): tarih ‹ ›, konum (dokununca konum ayarı), seri ya da
 * "Bugüne dön", altı satır. O anki vakit hafif yeşil zeminli; Güneş'te çember yok.
 */
@Composable
internal fun DayCardView(
    card: DayCard,
    locationName: String,
    streakDays: Int,
    timeZone: TimeZone,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onLocation: () -> Unit,
    onRow: (TimeRow) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Card, CardShape)
                .border(1.dp, NamazimColors.Border, CardShape)
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
    ) {
        DateHeader(card, onPrev, onNext)
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).clickable(onClick = onLocation).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(NamazimIcons.Pin, null, tint = NamazimColors.TextSecondary, modifier = Modifier.size(18.dp))
                Text(locationName, fontSize = 14.sp, color = NamazimColors.TextSecondary)
            }
            if (card.isToday) {
                if (streakDays > 0) StreakChip(streakDays)
            } else {
                Text(
                    stringResource(Res.string.home_back_to_today),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NamazimColors.Leaf,
                    modifier = Modifier.clickable(onClick = onToday).padding(10.dp),
                )
            }
        }
        HorizontalDivider(color = NamazimColors.Divider, modifier = Modifier.padding(horizontal = 14.dp))
        Spacer(Modifier.size(4.dp))
        card.rows.forEach { row -> TimeRowView(row, card.friday, timeZone) { onRow(row) } }
    }
}

/** Kartın başlığı: ‹ tarih ›. */
@Composable
private fun DateHeader(
    card: DayCard,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev, enabled = card.canGoBack) {
            Icon(
                NamazimIcons.ChevronStart,
                stringResource(Res.string.home_prev_day),
                tint = if (card.canGoBack) NamazimColors.Text else NamazimColors.Border,
            )
        }
        Text(
            longDate(card.date),
            style = MaterialTheme.typography.titleLarge,
            color = NamazimColors.Text,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = onNext, enabled = card.canGoForward) {
            Icon(
                NamazimIcons.Chevron,
                stringResource(Res.string.home_next_day),
                tint = if (card.canGoForward) NamazimColors.Text else NamazimColors.Border,
            )
        }
    }
}

@Composable
internal fun StreakChip(days: Int) {
    Row(
        modifier = Modifier.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(NamazimIcons.Sprout, null, tint = NamazimColors.Leaf, modifier = Modifier.size(18.dp))
        Text(
            pluralStringResource(Res.plurals.home_streak_days, days, days),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = NamazimColors.Leaf,
        )
    }
}

@Composable
private fun TimeRowView(
    row: TimeRow,
    friday: Boolean,
    timeZone: TimeZone,
    onClick: () -> Unit,
) {
    val name = rowName(row.kind, friday)
    val sunrise = row.mark == null
    val description = rowDescription(name, row)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .background(if (row.current) NamazimColors.LeafLight else NamazimColors.Card, RoundedCornerShape(16.dp))
                .alpha(if (row.mark == Mark.PAUSED) PAUSED_ALPHA else 1f)
                .then(
                    if (row.action == RowAction.NONE) {
                        Modifier.clearAndSetSemantics { contentDescription = description }
                    } else {
                        Modifier
                            .clickable(onClick = onClick)
                            .clearAndSetSemantics {
                                contentDescription = description
                                role = Role.Button
                            }
                    },
                ).padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name,
            fontSize = if (sunrise) 15.sp else 17.sp,
            color =
                if (sunrise) {
                    NamazimColors.TextSecondary
                } else if (row.current) {
                    NamazimColors.LeafDeep
                } else {
                    NamazimColors.Text
                },
            modifier = Modifier.weight(1f),
        )
        Text(
            clock(row.time, timeZone),
            fontSize = if (sunrise) 14.sp else 16.sp,
            color = NamazimColors.TextSecondary,
            textAlign = TextAlign.End,
            // Büyük sistem yazı boyutunda saat bölünmesin: alan en az 64 dp, gerekirse genişler.
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 64.dp).padding(start = 8.dp, end = 10.dp),
        )
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            val mark = row.mark
            if (mark == null) {
                Box(Modifier.size(5.dp).background(NamazimColors.Border, CircleShape))
            } else {
                MarkCircle(mark, emphasized = row.current)
            }
        }
    }
}

@Composable
private fun rowDescription(
    name: String,
    row: TimeRow,
): String {
    val mark = row.mark ?: return name
    return stringResource(
        when {
            mark == Mark.ON_TIME -> Res.string.mark_on_time
            mark == Mark.KAZA -> Res.string.mark_kaza
            mark == Mark.PAUSED -> Res.string.mark_paused
            row.action == RowAction.NONE -> Res.string.mark_empty_later
            row.current -> Res.string.mark_empty_now
            else -> Res.string.mark_empty_late
        },
        name,
    )
}

internal val CardShape = RoundedCornerShape(24.dp)
private const val PAUSED_ALPHA = 0.8f
