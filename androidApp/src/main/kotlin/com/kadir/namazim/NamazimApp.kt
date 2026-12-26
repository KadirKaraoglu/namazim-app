package com.kadir.namazim

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.kadir.namazim.data.ErrorEntry
import com.kadir.namazim.data.ErrorLogRepository
import com.kadir.namazim.data.LocatedTimes
import com.kadir.namazim.data.PauseRepository
import com.kadir.namazim.data.PrayerRecordRepository
import com.kadir.namazim.data.ScenePlanRepository
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.data.TimingLogRepository
import com.kadir.namazim.data.createSettingsDataStore
import com.kadir.namazim.data.db.NamazimDatabase
import com.kadir.namazim.data.db.buildNamazimDatabase
import com.kadir.namazim.home.HomeLoader
import com.kadir.namazim.location.DistrictChange
import com.kadir.namazim.location.LocationChooser
import com.kadir.namazim.marking.PrayerMarking
import com.kadir.namazim.pause.SpecialState
import com.kadir.namazim.scene.SceneCatalog
import com.kadir.namazim.scene.SceneSelector
import com.kadir.namazim.streak.StreakCalculator
import com.kadir.namazim.time.PrayerTimeCalculator
import com.kadir.namazim.widget.WidgetModelLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Uygulama ve widget aynı süreçte çalışır; depo nesneleri burada **bir kez** kurulur ve ikisi de bunları
 * kullanır (CLAUDE.md, "Veri modeli"). DataStore aynı dosya için süreçte tek örnek olmak zorundadır.
 */
class NamazimApp : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }
}

class AppGraph(
    context: Context,
) {
    val database: NamazimDatabase by lazy {
        val path = context.getDatabasePath(NamazimDatabase.FILE_NAME).absolutePath
        // Android'in kendi SQLite'ı: pakete ayrıca SQLite kütüphanesi girmez (boyut hedefi < 15 MB).
        buildNamazimDatabase(Room.databaseBuilder<NamazimDatabase>(context, path), AndroidSQLiteDriver())
    }

    val records: PrayerRecordRepository by lazy { PrayerRecordRepository(database) }
    val scenePlans: ScenePlanRepository by lazy { ScenePlanRepository(database) }
    val pauses: PauseRepository by lazy { PauseRepository(database) }
    val timingLog: TimingLogRepository by lazy { TimingLogRepository(database) }
    val errorLog: ErrorLogRepository by lazy { ErrorLogRepository(database) }

    val settings: SettingsRepository by lazy {
        SettingsRepository(
            createSettingsDataStore(
                context.filesDir.resolve(SETTINGS_FILE).absolutePath,
                onCorruption = { logError("ayarlar", "Ayar dosyası bozuk, varsayılana dönüldü", it) },
            ),
        )
    }

    /** Günlük yazımı çağıranı bekletmez; widget ve alıcılar hemen devam eder. */
    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Hata yalnızca yerel günlüğe (G-090): cihaz günlüğü (logcat) ve 7 gün tutulan hata günlüğü (G-159).
     * Kullanıcı isterse geri bildirime eklenir (K11d-2). [place] kısa bir yer adı ("widget", "alarm"…).
     * [withDetail] `false` ise istisnanın kendi metni günlüğe girmez, yalnızca türü (konum hataları: metni
     * sistem üretir, koordinat içerebilir; G-227).
     */
    fun logError(
        place: String,
        message: String,
        error: Throwable,
        withDetail: Boolean = true,
    ) {
        Log.w(LOG_TAG, "$place: $message", error)
        val detail = if (withDetail) ": ${error.message.orEmpty()}" else ""
        val text = "$message: ${error::class.simpleName}$detail"
        logScope.launch {
            runCatching { errorLog.record(ErrorEntry(clock.now(), place, text)) }
                .onFailure { Log.w(LOG_TAG, "Hata günlüğü yazılamadı", it) }
        }
    }

    /** Widget yenileme sinyali: her artışta açık widget oturumları modeli yeniden yükler ([refreshWidgets]). */
    val widgetRefresh = MutableStateFlow(0L)

    /** Uygulamanın saati; debug sürümünde geliştirici ekranı ileri/geri alabilir (G-067). */
    val clock: AppClock = variantClock(context)

    /** Konuma göre vakitler: widget, alarm ve işaretleme aynı hesabı kullanır. */
    val located: LocatedTimes by lazy { LocatedTimes(settings, PrayerTimeCalculator()) }

    val locationChooser: LocationChooser by lazy { LocationChooser(settings) { clock.now() } }

    /** Bu açılışta cihaz konumu başka bir ilçeye düştüyse ana ekrandaki bilgi satırı için. */
    val districtChange = MutableStateFlow<DistrictChange?>(null)

    val marking: PrayerMarking by lazy { PrayerMarking(located, records) }

    val streaks: StreakCalculator by lazy { StreakCalculator(located, settings, records, pauses) }

    val specialState: SpecialState by lazy { SpecialState(located, pauses) }

    val homeLoader: HomeLoader by lazy { HomeLoader(located, settings, records, pauses, widgetLoader) }

    val widgetLoader: WidgetModelLoader by lazy {
        WidgetModelLoader(
            located = located,
            settings = settings,
            streaks = streaks,
            records = records,
            scenePlans = scenePlans,
            pauses = pauses,
            selector = SceneSelector(SceneCatalog.scenes),
            stageConfig = variantStageConfig(context),
        )
    }

    /**
     * `runCatching` gibi; hata [logError] ile yerel günlüğe yazılır ve `null` döner. İptal hata değildir
     * (ör. widget oturumu kapandı): yutulmaz, yeniden fırlatılır.
     */
    @Suppress("TooGenericExceptionCaught")
    inline fun <T> runLogged(
        place: String,
        message: String,
        block: () -> T,
    ): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError(place, message, e)
            null
        }

    private companion object {
        const val SETTINGS_FILE = "namazim.preferences_pb"
        const val LOG_TAG = "Namazim"
    }
}

/** Widget ve alıcılar `Context`'ten ortak depoya ulaşır. */
val Context.appGraph: AppGraph get() = (applicationContext as NamazimApp).graph

fun interface AppClock {
    fun now(): Instant

    /** Uygulama saatindeki bir anın sistem saatindeki karşılığı (alarmlar sistem saatiyle kurulur). */
    fun toSystem(instant: Instant): Instant = instant
}

val SystemAppClock = AppClock { Clock.System.now() }
