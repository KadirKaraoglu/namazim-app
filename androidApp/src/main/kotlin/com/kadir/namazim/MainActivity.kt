package com.kadir.namazim

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.lifecycleScope
import com.kadir.namazim.alarm.WidgetAlarms
import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.deleteAllData
import com.kadir.namazim.location.ActivityDeviceLocator
import com.kadir.namazim.location.AndroidDeviceLocation
import com.kadir.namazim.location.LocateResult
import com.kadir.namazim.milestone.MilestoneActivity
import com.kadir.namazim.notification.NotificationPermission
import com.kadir.namazim.scene.SceneCatalog
import com.kadir.namazim.setup.AndroidLicenses
import com.kadir.namazim.setup.AndroidSystemSetup
import com.kadir.namazim.support.createSupportStore
import com.kadir.namazim.timing.TimingHealthLoader
import com.kadir.namazim.widget.MarkPrayedAction
import com.kadir.namazim.widget.sceneImage
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val locator = ActivityDeviceLocator(this)
    private val notificationPermission = NotificationPermission(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = appGraph
        val services =
            AppServices(
                settings = graph.settings,
                chooser = graph.locationChooser,
                locator = locator,
                home = graph.homeLoader,
                marking = graph.marking,
                special = graph.specialState,
                timing = TimingHealthLoader(graph.timingLog),
                errorLog = graph.errorLog,
                logError = { place, error -> graph.logError(place, "Uygulama ekranı", error) },
                licenses = { AndroidLicenses.load(this@MainActivity) },
                deleteAllData = {
                    // Kayıtlar tek işlemde, sonra ayarlar (ilk açılış bayrağı da silinir); widget kurulum hâline döner.
                    // İptal edilemez: ayarlar silinince uygulama ilk açılışa geçer ve silme sayfası ekrandan kalkar;
                    // sayfanın eşyordamı iptal olunca alarmlar kaldırılmadan kalıyordu.
                    withContext(NonCancellable) {
                        graph.database.deleteAllData()
                        graph.settings.clear()
                        graph.districtChange.value = null
                        WidgetAlarms.sync(this@MainActivity, "delete-all")
                    }
                },
                now = graph.clock::now,
                sceneImage = { id, stage -> painterResource(sceneImage(id, stage) ?: appFallbackImage) },
                tick = { Haptics.tick(this@MainActivity) },
                pulse = { Haptics.pulse(this@MainActivity) },
                celebrate = { date, prayer ->
                    startActivity(
                        Intent(this@MainActivity, MilestoneActivity::class.java)
                            .putExtra(MarkPrayedAction.EXTRA_DATE, date.toEpochDays())
                            .putExtra(MarkPrayedAction.EXTRA_PRAYER, prayer.name),
                    )
                },
                onDataChanged = { lifecycleScope.launch { WidgetAlarms.sync(this@MainActivity, "app") } },
                onLocationChanged = {
                    // Elle seçilen konum, açılıştaki "konum değişti" bilgisini geçersiz kılar.
                    graph.districtChange.value = null
                    lifecycleScope.launch { WidgetAlarms.sync(this@MainActivity, "location") }
                },
                districtChange = graph.districtChange,
                setup = AndroidSystemSetup(this, notificationPermission),
                // Namazım+ ve e-posta derleme ayarına bağlı; geliştirici onayı olmadan açılmaz (G-228, G-229).
                support = createSupportStore(this),
                emailFeedback = BuildConfig.FEEDBACK_EMAIL,
            )
        setContent {
            App(services)
        }
        if (savedInstanceState == null) lifecycleScope.launch { refreshLocation() }
    }

    override fun onResume() {
        super.onResume()
        // Uygulama açılınca widget güncel duruma gelir ve alarmlar onarılır (G-104, G-194).
        lifecycleScope.launch { WidgetAlarms.sync(this@MainActivity, "app-open") }
    }

    /**
     * Uygulama açılışında konum (CLAUDE.md, "Konum"): ilçe listesinden önceki kayıt en yakın ilçeye taşınır;
     * konum "Konumumu bul" ile seçildiyse ve izin varsa cihaz konumu okunur, ilçe değiştiyse vakitler sessizce
     * güncellenir. İzin burada istenmez.
     */
    private suspend fun refreshLocation() {
        val graph = appGraph
        var changed = graph.locationChooser.migrateLegacy()
        val location = graph.settings.current().location
        if (location?.source == LocationSource.DEVICE && AndroidDeviceLocation.hasPermission(this)) {
            val result = AndroidDeviceLocation.current(this)
            if (result is LocateResult.Found) {
                graph.locationChooser.refreshFromDevice(result.position)?.let {
                    graph.districtChange.value = it
                    changed = true
                }
            }
        }
        if (changed) WidgetAlarms.sync(this, "location")
    }
}

/**
 * Sahnesi bilinmeyen durumda uygulamada gösterilen görsel: kataloğun ilk sahnesinin 1. aşaması. (Widget'ın
 * yedeği bir takma ad XML'i; Compose onu çizemez.)
 */
private val appFallbackImage: Int by lazy {
    sceneImage(SceneCatalog.scenes.first().id, 1) ?: error("Sahne kataloğu boş")
}
