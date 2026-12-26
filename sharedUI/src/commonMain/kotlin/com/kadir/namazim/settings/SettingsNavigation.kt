package com.kadir.namazim.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.kadir.namazim.AppServices
import com.kadir.namazim.data.UserSettings
import com.kadir.namazim.location.LocationScreen
import com.kadir.namazim.location.shortName
import com.kadir.namazim.support.SupportState
import com.kadir.namazim.support.isSupporter
import com.kadir.namazim.theme.NamazimIcons
import com.kadir.namazim.timing.TimingHealth
import com.kadir.namazim.timing.TimingStatus
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.about_version
import namazim.sharedui.generated.resources.location_title
import namazim.sharedui.generated.resources.settings_about
import namazim.sharedui.generated.resources.settings_advanced
import namazim.sharedui.generated.resources.settings_alarm
import namazim.sharedui.generated.resources.settings_alarm_off
import namazim.sharedui.generated.resources.settings_alarm_on
import namazim.sharedui.generated.resources.settings_backup
import namazim.sharedui.generated.resources.settings_battery
import namazim.sharedui.generated.resources.settings_feedback
import namazim.sharedui.generated.resources.settings_group_about
import namazim.sharedui.generated.resources.settings_group_advanced
import namazim.sharedui.generated.resources.settings_group_basic
import namazim.sharedui.generated.resources.settings_group_data
import namazim.sharedui.generated.resources.settings_group_support
import namazim.sharedui.generated.resources.settings_group_widget
import namazim.sharedui.generated.resources.settings_off
import namazim.sharedui.generated.resources.settings_on
import namazim.sharedui.generated.resources.settings_status
import namazim.sharedui.generated.resources.settings_streak_tolerance
import namazim.sharedui.generated.resources.settings_streak_tolerance_value
import namazim.sharedui.generated.resources.settings_streak_widget
import namazim.sharedui.generated.resources.settings_streak_widget_switch
import namazim.sharedui.generated.resources.settings_streak_widget_text
import namazim.sharedui.generated.resources.settings_timing
import namazim.sharedui.generated.resources.settings_timing_good
import namazim.sharedui.generated.resources.settings_timing_late
import namazim.sharedui.generated.resources.settings_timing_none
import namazim.sharedui.generated.resources.settings_vibration
import namazim.sharedui.generated.resources.settings_vibration_switch
import namazim.sharedui.generated.resources.settings_vibration_text
import namazim.sharedui.generated.resources.settings_widget_add
import namazim.sharedui.generated.resources.settings_widget_text
import namazim.sharedui.generated.resources.settings_widget_text_bg_short
import namazim.sharedui.generated.resources.settings_widget_text_large_short
import namazim.sharedui.generated.resources.settings_widget_text_standard
import namazim.sharedui.generated.resources.special_title
import namazim.sharedui.generated.resources.support_row
import org.jetbrains.compose.resources.stringResource

/**
 * Bir ayar sayfasını çizer. Ayar değişince widget ve alarmlar yenilenir (`onDataChanged`): seri hoşgörüsü
 * seriyi, widget'ta seri widget'ın görünümünü, özel hâl widget'ın hâlini değiştirir.
 */
@Composable
fun SettingsNavigation(
    page: SettingsPageId,
    services: AppServices,
    settings: UserSettings,
    open: (SettingsPageId) -> Unit,
    back: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val location = settings.location ?: return

    fun save(block: suspend () -> Unit) {
        scope.launch {
            block()
            services.onDataChanged()
        }
    }
    when (page) {
        SettingsPageId.LIST -> SettingsScreen(settingsGroups(services, settings, open), onBack = back)
        SettingsPageId.LOCATION ->
            LocationScreen(location, services.chooser, services.locator, services.onLocationChanged, onBack = back)
        SettingsPageId.STREAK_TOLERANCE ->
            StreakTolerancePage(
                settings.minPrayersPerDay,
                { n -> save { services.settings.setMinPrayersPerDay(n) } },
                back,
            )
        SettingsPageId.STREAK_ON_WIDGET ->
            TogglePage(
                title = stringResource(Res.string.settings_streak_widget),
                label = stringResource(Res.string.settings_streak_widget_switch),
                description = stringResource(Res.string.settings_streak_widget_text),
                checked = settings.showStreakOnWidget,
                onChange = { on -> save { services.settings.setShowStreakOnWidget(on) } },
                onBack = back,
            )
        SettingsPageId.VIBRATION ->
            TogglePage(
                title = stringResource(Res.string.settings_vibration),
                label = stringResource(Res.string.settings_vibration_switch),
                description = stringResource(Res.string.settings_vibration_text),
                checked = settings.vibration,
                onChange = { on -> scope.launch { services.settings.setVibration(on) } },
                onBack = back,
            )
        SettingsPageId.STATUS_NOTIFICATION ->
            StatusNotificationPage(
                enabled = settings.statusNotification,
                dismissible = settings.statusDismissible,
                setup = services.setup,
                onChange = { on -> save { services.settings.setStatusNotification(on) } },
                onDismissible = { value -> save { services.settings.setStatusDismissible(value) } },
                onBack = back,
            )
        SettingsPageId.SPECIAL_STATE -> SpecialStatePage(services, location.timeZone, settings.vibration, onBack = back)
        in WIDGET_PAGES -> WidgetGroupPages(page, services, settings, open, back, ::save)
        else -> MorePages(page, services, settings, open, back, ::save)
    }
}

/** Widget grubunun sayfaları: widget ekle, widget yazısı, pil rehberi, zamanlama sağlığı. */
private val WIDGET_PAGES =
    setOf(
        SettingsPageId.WIDGET_ADD,
        SettingsPageId.WIDGET_GUIDE,
        SettingsPageId.WIDGET_TEXT,
        SettingsPageId.BATTERY,
        SettingsPageId.TIMING,
    )

@Composable
private fun WidgetGroupPages(
    page: SettingsPageId,
    services: AppServices,
    settings: UserSettings,
    open: (SettingsPageId) -> Unit,
    back: () -> Unit,
    save: (suspend () -> Unit) -> Unit,
) {
    when (page) {
        SettingsPageId.WIDGET_ADD ->
            WidgetAddPage(
                onAdd = { kind -> if (!services.setup.requestPinWidget(kind)) open(SettingsPageId.WIDGET_GUIDE) },
                onBack = back,
            )
        SettingsPageId.WIDGET_GUIDE -> WidgetAddGuidePage(back)
        SettingsPageId.WIDGET_TEXT ->
            WidgetTextPage(
                large = settings.widgetLargeText,
                background = settings.widgetTextBackground,
                onLarge = { on -> save { services.settings.setWidgetText(on, settings.widgetTextBackground) } },
                onBackground = { on -> save { services.settings.setWidgetText(settings.widgetLargeText, on) } },
                onBack = back,
            )
        SettingsPageId.BATTERY -> BatteryPage(services.setup, back)
        SettingsPageId.TIMING -> TimingRoute(services, back)
        else -> Unit
    }
}

/** Gelişmiş, veri, destek ve Hakkında grubunun sayfaları. */
@Composable
private fun MorePages(
    page: SettingsPageId,
    services: AppServices,
    settings: UserSettings,
    open: (SettingsPageId) -> Unit,
    back: () -> Unit,
    save: (suspend () -> Unit) -> Unit,
) {
    val location = settings.location ?: return
    when (page) {
        SettingsPageId.ADVANCED ->
            AdvancedPage(settings.calculation, { c -> save { services.settings.setCalculation(c) } }, back)
        SettingsPageId.BACKUP ->
            BackupPage(services.setup::openBackupSettings, { open(SettingsPageId.DELETE_ALL) }, back)
        SettingsPageId.DELETE_ALL -> DeleteAllPage(services.deleteAllData, back)
        SettingsPageId.FEEDBACK ->
            if (services.emailFeedback) {
                FeedbackPage(services, location, settings.calculation.method, back)
            } else {
                PlayFeedbackPage(services.setup::openStore, back)
            }
        SettingsPageId.SUPPORT -> SupportPage(services.support, back)
        SettingsPageId.ABOUT ->
            AboutPage(
                icon = services.sceneImage(ABOUT_ICON_SCENE, 1),
                supporter =
                    services.support.state
                        .collectAsState()
                        .value.isSupporter,
                version = services.setup.appVersion,
                onOpenUrl = services.setup::openUrl,
                onLicenses = { open(SettingsPageId.LICENSES) },
                onBack = back,
            )
        SettingsPageId.LICENSES ->
            LicensesPage(services.licenses, { Res.readBytes("files/lora_ofl.txt").decodeToString() }, back)
        else -> Unit
    }
}

/** Ayarlar listesinin satırları (html/Ayarlar); değerler o anki ayarlardan. */
@Composable
private fun settingsGroups(
    services: AppServices,
    settings: UserSettings,
    open: (SettingsPageId) -> Unit,
): List<SettingsGroup> {
    // Değerler listeye her dönüşte yeniden okunur: özel hâl bitmiş, alarm izni sistem ayarında değişmiş olabilir.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose {}
    }
    val support by services.support.state.collectAsState()
    return listOf(
        basicGroup(services, settings, refresh, open),
        widgetGroup(services, settings, refresh, open),
        SettingsGroup(
            stringResource(Res.string.settings_group_advanced),
            listOf(
                SettingsRow(
                    stringResource(Res.string.settings_advanced),
                    stringResource(settings.calculation.method.shortLabel),
                ) {
                    open(SettingsPageId.ADVANCED)
                },
            ),
        ),
        SettingsGroup(
            stringResource(Res.string.settings_group_data),
            listOf(SettingsRow(stringResource(Res.string.settings_backup)) { open(SettingsPageId.BACKUP) }),
        ),
        SettingsGroup(
            stringResource(Res.string.settings_group_support),
            listOfNotNull(
                // Namazım+ (G-140): kapalı derlemede satır hiç görünmez (G-235).
                SettingsRow(stringResource(Res.string.support_row)) { open(SettingsPageId.SUPPORT) }
                    .takeIf { support != SupportState.ComingSoon },
                SettingsRow(stringResource(Res.string.settings_feedback)) { open(SettingsPageId.FEEDBACK) },
            ),
        ),
        SettingsGroup(
            stringResource(Res.string.settings_group_about),
            listOf(
                SettingsRow(
                    stringResource(Res.string.settings_about),
                    stringResource(Res.string.about_version, services.setup.appVersion),
                ) { open(SettingsPageId.ABOUT) },
            ),
        ),
    )
}

@Composable
private fun basicGroup(
    services: AppServices,
    settings: UserSettings,
    refresh: Int,
    open: (SettingsPageId) -> Unit,
): SettingsGroup {
    val specialOn by produceState(false, refresh) { value = services.special.active(services.now()) != null }
    // İzin sistem ayarından kapatılmışsa satır görünmez; listede de "Kapalı" yazar.
    val statusOn = settings.statusNotification && remember(refresh) { services.setup.notificationsAllowed() }
    val on = stringResource(Res.string.settings_on)
    val off = stringResource(Res.string.settings_off)
    return SettingsGroup(
        stringResource(Res.string.settings_group_basic),
        listOf(
            SettingsRow(stringResource(Res.string.location_title), settings.location?.shortName) {
                open(SettingsPageId.LOCATION)
            },
            SettingsRow(
                stringResource(Res.string.settings_streak_tolerance),
                stringResource(Res.string.settings_streak_tolerance_value, settings.minPrayersPerDay),
            ) { open(SettingsPageId.STREAK_TOLERANCE) },
            SettingsRow(
                stringResource(Res.string.settings_streak_widget),
                if (settings.showStreakOnWidget) on else off,
            ) {
                open(SettingsPageId.STREAK_ON_WIDGET)
            },
            SettingsRow(stringResource(Res.string.settings_status), if (statusOn) on else off) {
                open(SettingsPageId.STATUS_NOTIFICATION)
            },
            SettingsRow(stringResource(Res.string.special_title), if (specialOn) on else off, NamazimIcons.Tulip) {
                open(SettingsPageId.SPECIAL_STATE)
            },
            SettingsRow(stringResource(Res.string.settings_vibration), if (settings.vibration) on else off) {
                open(SettingsPageId.VIBRATION)
            },
        ),
    )
}

/**
 * Widget grubu: widget'ı ekle, widget yazısı (ek erişilebilirlik, G-092), alarm izni (sistem sayfasını açar,
 * G-096), pil rehberi, zamanlama sağlığı.
 */
@Composable
private fun widgetGroup(
    services: AppServices,
    settings: UserSettings,
    refresh: Int,
    open: (SettingsPageId) -> Unit,
): SettingsGroup {
    val exact = remember(refresh) { services.setup.canScheduleExactAlarms() }
    val status by produceState<TimingStatus?>(null, refresh) {
        value = services.timing.load(services.now(), TimeZone.currentSystemDefault(), exact).status
    }
    return SettingsGroup(
        stringResource(Res.string.settings_group_widget),
        listOf(
            SettingsRow(stringResource(Res.string.settings_widget_add)) { open(SettingsPageId.WIDGET_ADD) },
            SettingsRow(stringResource(Res.string.settings_widget_text), widgetTextLabel(settings)) {
                open(SettingsPageId.WIDGET_TEXT)
            },
            SettingsRow(
                stringResource(Res.string.settings_alarm),
                stringResource(if (exact) Res.string.settings_alarm_on else Res.string.settings_alarm_off),
                onClick = services.setup::openExactAlarmSettings,
            ),
            SettingsRow(stringResource(Res.string.settings_battery)) { open(SettingsPageId.BATTERY) },
            SettingsRow(stringResource(Res.string.settings_timing), status?.let { timingLabel(it) }) {
                open(SettingsPageId.TIMING)
            },
        ),
    )
}

/** "Standart", "Büyük", "Koyu zemin" ya da "Büyük · Koyu zemin". */
@Composable
private fun widgetTextLabel(settings: UserSettings): String {
    val parts =
        listOfNotNull(
            stringResource(Res.string.settings_widget_text_large_short).takeIf { settings.widgetLargeText },
            stringResource(Res.string.settings_widget_text_bg_short).takeIf { settings.widgetTextBackground },
        )
    return if (parts.isEmpty()) stringResource(Res.string.settings_widget_text_standard) else parts.joinToString(" · ")
}

@Composable
private fun timingLabel(status: TimingStatus): String =
    stringResource(
        when (status) {
            TimingStatus.GOOD -> Res.string.settings_timing_good
            TimingStatus.SOMETIMES_LATE -> Res.string.settings_timing_late
            TimingStatus.NO_DATA -> Res.string.settings_timing_none
        },
    )

/** Zamanlama sağlığı: günlük telefonun saat dilimine göre (yerel kayıt); izin her girişte yeniden okunur. */
@Composable
private fun TimingRoute(
    services: AppServices,
    back: () -> Unit,
) {
    val exact = remember { services.setup.canScheduleExactAlarms() }
    val health by produceState<TimingHealth?>(null) {
        value = services.timing.load(services.now(), TimeZone.currentSystemDefault(), exact)
    }
    TimingPage(health, exact, back)
}

/** Hakkında'daki simge: uygulama simgesinin kaynağı S-KS-01'in 1. aşaması (G-209). */
private const val ABOUT_ICON_SCENE = "S-KS-01"
