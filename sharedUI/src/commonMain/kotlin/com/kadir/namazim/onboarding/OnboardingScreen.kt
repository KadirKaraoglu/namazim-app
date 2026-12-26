package com.kadir.namazim.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.AppServices
import com.kadir.namazim.PlatformBackHandler
import com.kadir.namazim.data.UserSettings
import com.kadir.namazim.location.LocationScreen
import com.kadir.namazim.theme.NamazimColors
import kotlinx.coroutines.launch
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.onb_skip
import namazim.sharedui.generated.resources.onb_steps
import org.jetbrains.compose.resources.stringResource

/**
 * İlk açılış (G-116, G-196; html/Ilk-1..5): 1 slogan, 2 konum, 3 seri hoşgörüsü, 4 alarm izni + pil ayarı,
 * 5 "Widget'ı ekle". Her adım geçilebilir; son adımdan sonra (eklense de geçilse de) ilk açılış bir daha
 * gösterilmez. "Listeden seç" konum ekranını açar; seçilince 3. adıma geçilir.
 */
@Composable
fun OnboardingFlow(
    services: AppServices,
    settings: UserSettings,
) {
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var showList by rememberSaveable { mutableStateOf(false) }

    fun finish() {
        scope.launch { services.settings.setOnboardingCompleted(true) }
    }

    PlatformBackHandler(enabled = step > 1 && !showList) { step-- }
    PlatformBackHandler(enabled = showList) { showList = false }

    if (showList) {
        LocationScreen(
            current = settings.location,
            chooser = services.chooser,
            locator = services.locator,
            onChanged = {
                services.onLocationChanged()
                showList = false
                step = STEP_STREAK
            },
            onBack = { showList = false },
        )
        return
    }
    val next: () -> Unit = { step++ }
    when (step) {
        1 -> SloganStep(services.sceneImage, onStart = next)
        2 ->
            LocationStep(
                services,
                onSkip = next,
                onList = { showList = true },
                onFound = {
                    services.onLocationChanged()
                    step = STEP_STREAK
                },
            )
        STEP_STREAK ->
            StreakStep(settings.minPrayersPerDay, onSkip = next) { value ->
                scope.launch { services.settings.setMinPrayersPerDay(value) }
                step++
            }
        STEP_ALARM -> AlarmStep(services.setup, onNext = next)
        else -> WidgetStep(services, settings, onDone = ::finish)
    }
}

/**
 * Adımların ortak çerçevesi: üstte adım noktaları ve (varsa) "Geç", ortada kayan içerik (büyük yazı boyutunda
 * da sığsın diye), altta düğmeler.
 */
@Composable
internal fun StepScaffold(
    step: Int,
    onSkip: (() -> Unit)?,
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(NamazimColors.Cream)
                .safeDrawingPadding()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepDots(step, Modifier.weight(1f))
            if (onSkip != null) {
                TextButton(onClick = onSkip) {
                    Text(stringResource(Res.string.onb_skip), fontSize = 15.sp, color = NamazimColors.TextSecondary)
                }
            }
        }
        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), content = content)
        Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), content = bottom)
    }
}

@Composable
private fun StepDots(
    step: Int,
    modifier: Modifier,
) {
    val description = stringResource(Res.string.onb_steps, step, STEP_COUNT)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(STEP_COUNT) { index ->
            val current = index + 1 == step
            Box(
                Modifier
                    .height(8.dp)
                    .width(if (current) 22.dp else 8.dp)
                    .background(if (current) NamazimColors.Leaf else NamazimColors.StepDot, RoundedCornerShape(4.dp)),
            )
        }
    }
}

/** Alttaki ana düğme (yeşil, 56 dp). */
@Composable
internal fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = NamazimColors.Leaf, contentColor = NamazimColors.Card),
    ) {
        Text(text, fontSize = 17.sp)
    }
}

/** Ana düğmenin altındaki ikincil seçenek ("Sonra"). */
@Composable
internal fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 6.dp)) {
        Text(text, fontSize = 15.sp, color = NamazimColors.TextSecondary)
    }
}

private const val STEP_STREAK = 3
private const val STEP_ALARM = 4
internal const val STEP_COUNT = 5
