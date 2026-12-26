package com.kadir.namazim

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.kadir.namazim.data.UserSettings
import com.kadir.namazim.home.HomeActions
import com.kadir.namazim.home.HomeModel
import com.kadir.namazim.home.HomeScreen
import com.kadir.namazim.home.HomeUnavailable
import com.kadir.namazim.home.RowAction
import com.kadir.namazim.location.LocationScreen
import com.kadir.namazim.marking.MarkResult
import com.kadir.namazim.onboarding.OnboardingFlow
import com.kadir.namazim.settings.SettingsNavigation
import com.kadir.namazim.settings.SettingsPageId
import com.kadir.namazim.stage.TapAction
import com.kadir.namazim.support.SupportState
import com.kadir.namazim.support.isSupporter
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimTheme
import com.kadir.namazim.widget.WidgetModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * Uygulamanın girişi. İlk açılış bitmediyse ilk açılış akışı; konum seçilmemişse konum ekranı; seçilmişse ana
 * ekran ve çarktan ayarlar. Gezinme kütüphanesiz: basit bir ekran yığını.
 */
@Composable
fun App(services: AppServices) {
    NamazimTheme {
        val settings by services.settings.settings.collectAsState(initial = null)
        val loaded = settings ?: return@NamazimTheme
        if (!loaded.onboardingCompleted) {
            OnboardingFlow(services, loaded)
            return@NamazimTheme
        }
        // İlk açılışta konum geçildiyse önce konum seçilir (widget'ta "Kurulum için dokun", G-089).
        val location = loaded.location
        if (location == null) {
            LocationScreen(null, services.chooser, services.locator, services.onLocationChanged, onBack = null)
            return@NamazimTheme
        }
        var stack by rememberSaveable { mutableStateOf(listOf<String>()) }
        // Ana ekran yığının dibidir; üstünde ayar sayfaları. Geri hareketi bir öncekine döner.
        val top = stack.lastOrNull()?.let(SettingsPageId::valueOf)

        fun push(page: SettingsPageId) {
            stack = stack + page.name
        }

        fun pop() {
            stack = stack.dropLast(1)
        }
        PlatformBackHandler(enabled = stack.isNotEmpty()) { pop() }
        if (top == null) {
            HomeRoute(
                services,
                loaded,
                onSettings = { push(SettingsPageId.LIST) },
                onLocation = { push(SettingsPageId.LOCATION) },
                onSupport = { push(SettingsPageId.SUPPORT) },
            )
        } else {
            SettingsNavigation(top, services, loaded, open = ::push, back = ::pop)
        }
    }
}

/**
 * Ana ekranın verisi: açılışta, uygulamaya her dönüşte, her dakika başında, ayarlar değişince ve her
 * dokunuştan sonra yeniden yüklenir.
 */
@Composable
private fun HomeRoute(
    services: AppServices,
    settings: UserSettings,
    onSettings: () -> Unit,
    onLocation: () -> Unit,
    onSupport: () -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    val support by services.support.state.collectAsState()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val notice by services.districtChange.collectAsState()
    var failed by remember { mutableStateOf(false) }
    val model by produceState<HomeModel?>(null, refresh, selected, settings) {
        // Yeni yükleme bitene kadar önceki görünüm kalır; hata ekranı boşaltmaz, yalnızca ilk yüklemede sakin
        // görünüm gösterilir (G-090).
        val loaded = loadHome(services, selected?.let(LocalDate::parse))
        failed = loaded == null
        if (loaded != null) value = loaded
    }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose {}
    }
    EveryMinute(services.now) { refresh++ }

    val current = model
    if (current == null) {
        if (failed) HomeUnavailable(onSettings) else Box(Modifier.fillMaxSize().background(NamazimColors.Cream))
        return
    }
    HomeScreen(
        model = current,
        notice = notice,
        sceneImage = services.sceneImage,
        supporter = support.isSupporter,
        actions =
            HomeActions(
                onRow = { date, row ->
                    val prayer = row.kind.prayer
                    if (prayer != null && row.action != RowAction.NONE) {
                        scope.launch {
                            val changed = applyRowAction(services, date, prayer, row.action)
                            refresh++
                            if (changed) services.onDataChanged()
                        }
                    }
                },
                onSelectDate = { date -> selected = date?.takeIf { it != current.today }?.toString() },
                onLocation = onLocation,
                onSettings = onSettings,
                // Namazım+ kapalıyken (G-235) ana ekranda destek simgesi yok.
                onSupport = onSupport.takeIf { support != SupportState.ComingSoon },
                onEndPause = {
                    scope.launch {
                        services.special.end(services.now())
                        refresh++
                        services.onDataChanged()
                    }
                },
                onScene = {
                    scope.launch {
                        if (markFromScene(services, current.widget, settings.vibration)) services.onDataChanged()
                        refresh++
                    }
                },
            ),
    )
}

/**
 * Sahneye dokunuş (G-233), widget dokunuşunun aynısı: sahnede **görünen** vakit işaretlenir (bir dakikaya kadar eski
 * görünüm bir sonraki vakti işaretlemesin), kısa titreşim; o günü dönüm noktasına taşıyacaksa işaretleme kutlama
 * ekranında yapılır (G-217). Kılınmış vakitte, bekleme hâlinde ve özel hâlde bir şey olmaz. İşaret bu fonksiyonda
 * değiştiyse `true`.
 */
private suspend fun markFromScene(
    services: AppServices,
    widget: WidgetModel.Live,
    vibration: Boolean,
): Boolean {
    val date = widget.times.date
    val prayer = widget.state.scenePrayer
    val marked =
        when {
            widget.state.tapAction != TapAction.MARK_PRAYED -> false
            widget.celebrateOnTap -> {
                // Kutlama ekranı kendisi işaretler, titretir ve widget'ı günceller.
                services.celebrate(date, prayer)
                false
            }
            else -> services.marking.markDisplayed(date, prayer, services.now()) is MarkResult.Marked
        }
    if (marked && vibration) services.pulse()
    return marked
}

/** Her dakika başında [onTick] (uygulamanın saatiyle; kalan süre ve aşama dakikada bir değişir). */
@Composable
private fun EveryMinute(
    now: () -> Instant,
    onTick: () -> Unit,
) {
    LaunchedEffect(Unit) {
        while (true) {
            delay(MINUTE_MS - now().toEpochMilliseconds() % MINUTE_MS)
            onTick()
        }
    }
}

/** Ana ekranın verisi; yüklenemezse `null`. İptal (anahtar değişti) yutulmaz. */
private suspend fun loadHome(
    services: AppServices,
    date: LocalDate?,
): HomeModel? =
    try {
        services.home.load(services.now(), date)
    } catch (e: CancellationException) {
        throw e
    } catch (
        @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
        services.logError("ana ekran", e)
        null
    }

/**
 * Satıra dokunuşu uygular; işaret gerçekten değiştiyse `true`. Kart bir dakikaya kadar eski olabilir: işaret
 * değişmediyse (vakit henüz girmedi, zaten işaretli) widget ve alarmlar yenilenmez, yalnızca kart tazelenir.
 */
private suspend fun applyRowAction(
    services: AppServices,
    date: LocalDate,
    prayer: Prayer,
    action: RowAction,
): Boolean =
    when (action) {
        RowAction.MARK -> services.marking.markInApp(date, prayer, services.now()) is MarkResult.Marked
        RowAction.UNMARK -> {
            services.marking.unmark(date, prayer)
            true
        }
        RowAction.NONE -> false
    }

private const val MINUTE_MS = 60_000L
