package com.kadir.namazim.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kadir.namazim.stage.PrayerTitle
import com.kadir.namazim.stage.WidgetText
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.date_long
import namazim.sharedui.generated.resources.date_short
import namazim.sharedui.generated.resources.months
import namazim.sharedui.generated.resources.months_short
import namazim.sharedui.generated.resources.prayer_sabah
import namazim.sharedui.generated.resources.scene_accepted
import namazim.sharedui.generated.resources.scene_remaining
import namazim.sharedui.generated.resources.scene_remaining_hours
import namazim.sharedui.generated.resources.scene_remaining_hours_minutes
import namazim.sharedui.generated.resources.time_aksam
import namazim.sharedui.generated.resources.time_cuma
import namazim.sharedui.generated.resources.time_gunes
import namazim.sharedui.generated.resources.time_ikindi
import namazim.sharedui.generated.resources.time_imsak
import namazim.sharedui.generated.resources.time_ogle
import namazim.sharedui.generated.resources.time_yatsi
import namazim.sharedui.generated.resources.weekdays
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** "15 Ekim Perşembe". */
@Composable
internal fun longDate(date: LocalDate): String =
    stringResource(
        Res.string.date_long,
        date.day,
        stringArrayResource(Res.array.months)[date.month.ordinal],
        stringArrayResource(Res.array.weekdays)[date.dayOfWeek.ordinal],
    )

/** "14 Eki". */
@Composable
internal fun shortDate(date: LocalDate): String =
    stringResource(Res.string.date_short, date.day, stringArrayResource(Res.array.months_short)[date.month.ordinal])

/** "05:52": konumun yerel saatiyle (CLAUDE.md, "Konum"). */
internal fun clock(
    instant: Instant,
    timeZone: TimeZone,
): String =
    instant.toLocalDateTime(timeZone).let { t ->
        "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
    }

@Composable
internal fun rowName(
    kind: TimeRowKind,
    friday: Boolean,
): String =
    stringResource(
        when (kind) {
            TimeRowKind.IMSAK -> Res.string.time_imsak
            TimeRowKind.GUNES -> Res.string.time_gunes
            TimeRowKind.OGLE -> if (friday) Res.string.time_cuma else Res.string.time_ogle
            TimeRowKind.IKINDI -> Res.string.time_ikindi
            TimeRowKind.AKSAM -> Res.string.time_aksam
            TimeRowKind.YATSI -> Res.string.time_yatsi
        },
    )

/** Sahne yazısı: widget'ınkiyle aynı (`WidgetText`); yazı yoksa `null` (bekleme hâli). */
@Composable
internal fun sceneLabel(text: WidgetText): String? =
    when (text) {
        WidgetText.None -> null
        WidgetText.Accepted -> stringResource(Res.string.scene_accepted)
        is WidgetText.Name -> titleName(text.title)
        is WidgetText.NameWithRemaining -> {
            val name = titleName(text.title)
            val hours = text.minutes / MINUTES_PER_HOUR
            val minutes = text.minutes % MINUTES_PER_HOUR
            when {
                hours == 0 -> stringResource(Res.string.scene_remaining, name, minutes)
                minutes == 0 -> stringResource(Res.string.scene_remaining_hours, name, hours)
                else -> stringResource(Res.string.scene_remaining_hours_minutes, name, hours, minutes)
            }
        }
    }

private const val MINUTES_PER_HOUR = 60

@Composable
private fun titleName(title: PrayerTitle): String =
    stringResource(
        when (title) {
            PrayerTitle.SABAH -> Res.string.prayer_sabah
            PrayerTitle.OGLE -> Res.string.time_ogle
            PrayerTitle.CUMA -> Res.string.time_cuma
            PrayerTitle.IKINDI -> Res.string.time_ikindi
            PrayerTitle.AKSAM -> Res.string.time_aksam
            PrayerTitle.YATSI -> Res.string.time_yatsi
        },
    )

/**
 * Vakit çemberi (28 dp): boş, yaprak (vaktinde), damla (kaza), kesikli (özel hâl). [emphasized] o anki vaktin
 * boş çemberi (yeşil halka). İşaret değişince kısa "çember yaprağa dönüşür" geçişi; geri almada tersi.
 * Sistem animasyonları kapalıysa Compose geçişi atlar.
 */
@Composable
internal fun MarkCircle(
    mark: Mark,
    emphasized: Boolean = false,
    size: Dp = 28.dp,
) {
    AnimatedContent(
        targetState = mark,
        transitionSpec = {
            (scaleIn(initialScale = 0.6f) + fadeIn()) togetherWith
                (scaleOut(targetScale = 0.6f) + fadeOut())
        },
        label = "mark",
    ) { m ->
        Box(modifier = Modifier.size(size).markStyle(m, emphasized), contentAlignment = Alignment.Center) {
            when (m) {
                Mark.ON_TIME ->
                    Icon(
                        NamazimIcons.Leaf,
                        null,
                        tint = NamazimColors.Leaf,
                        modifier =
                            Modifier.size(
                                size * ICON_RATIO,
                            ),
                    )
                Mark.KAZA ->
                    Icon(
                        NamazimIcons.Drop,
                        null,
                        tint = NamazimColors.Drop,
                        modifier =
                            Modifier.size(
                                size * ICON_RATIO,
                            ),
                    )
                Mark.EMPTY, Mark.PAUSED -> Unit
            }
        }
    }
}

private fun Modifier.markStyle(
    mark: Mark,
    emphasized: Boolean,
): Modifier =
    when (mark) {
        Mark.ON_TIME -> background(NamazimColors.LeafLight, CircleShape)
        Mark.KAZA -> background(NamazimColors.DropLight, CircleShape)
        Mark.EMPTY ->
            if (emphasized) {
                border(2.dp, NamazimColors.Leaf, CircleShape)
            } else {
                border(1.5.dp, NamazimColors.EmptyRing, CircleShape)
            }
        Mark.PAUSED -> dashedCircle(NamazimColors.PausedRing)
    }

private fun Modifier.dashedCircle(color: Color): Modifier =
    drawBehind {
        val stroke = 1.5.dp.toPx()
        drawCircle(
            color = color,
            radius = size.minDimension / 2 - stroke / 2,
            style =
                Stroke(
                    width = stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                ),
        )
    }

/** Çember içindeki yaprak/damla simgesinin çembere oranı. */
private const val ICON_RATIO = 0.6f
