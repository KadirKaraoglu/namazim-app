package com.kadir.namazim

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import com.kadir.namazim.data.ErrorLogRepository
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.home.HomeLoader
import com.kadir.namazim.location.DeviceLocator
import com.kadir.namazim.location.DistrictChange
import com.kadir.namazim.location.LocationChooser
import com.kadir.namazim.marking.PrayerMarking
import com.kadir.namazim.onboarding.SystemSetup
import com.kadir.namazim.pause.SpecialState
import com.kadir.namazim.settings.OpenSourceLicenses
import com.kadir.namazim.support.SupportStore
import com.kadir.namazim.timing.TimingHealthLoader
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** Ekranların platformdan aldığı bağımlılıklar. */
class AppServices(
    val settings: SettingsRepository,
    val chooser: LocationChooser,
    val locator: DeviceLocator,
    val home: HomeLoader,
    val marking: PrayerMarking,
    /** Özel hâl: başlatma (ayar sayfası), "Döndüm" (ana ekran ve ayar sayfası). */
    val special: SpecialState,
    /** Zamanlama sağlığı: zamanlama günlüğünün son 7 günü. */
    val timing: TimingHealthLoader,
    /** Hata günlüğünün son 7 günü (geri bildirime isteğe bağlı ek, K11d-2). */
    val errorLog: ErrorLogRepository,
    /** Hata yalnızca yerel günlüğe (G-090): ekran sakin kalır, ayrıntı günlüğe yazılır. */
    val logError: (place: String, error: Throwable) -> Unit,
    /**
     * "Tüm verilerimi sil" (G-154): kayıtlar ve ayarlar silinir, widget ve alarmlar yenilenir; uygulama ilk
     * açılışa döner.
     */
    val deleteAllData: suspend () -> Unit,
    /** Derlemede üretilen kütüphane lisansları (Hakkında → Lisanslar). */
    val licenses: suspend () -> OpenSourceLicenses,
    /** Uygulamanın saati (debug'da geliştirici ekranı kaydırabilir); widget'la aynı. */
    val now: () -> Instant,
    /** Sahne görseli: widget'ın görselleriyle aynı (uygulamaya ikinci kopya girmez). */
    val sceneImage: @Composable (sceneId: String, stage: Int) -> Painter,
    /** Sayı tekerleğinin kısa "tık" titreşimi (ayardaki titreşim kapalıysa çağrılmaz). */
    val tick: () -> Unit,
    /** "Kıldım" titreşimi, widget dokunuşundakinin aynısı (ayardaki titreşim kapalıysa çağrılmaz, G-233). */
    val pulse: () -> Unit,
    /**
     * Dönüm noktası ekranı (G-217): sahneye dokunuş o günü dönüm noktasına taşıyacaksa işaretleme widget'taki
     * gibi kutlama ekranında yapılır (G-233).
     */
    val celebrate: (date: LocalDate, prayer: Prayer) -> Unit,
    /** İşaret ya da özel hâl değişince widget ve alarmlar yenilenir. */
    val onDataChanged: () -> Unit,
    /** Konum elle değişince: widget ve alarmlar yenilenir, açılıştaki "konum değişti" bilgisi silinir. */
    val onLocationChanged: () -> Unit,
    /** Uygulama açılışında ilçe değiştiyse bilgi satırı (CLAUDE.md, "Konum"). */
    val districtChange: StateFlow<DistrictChange?>,
    /** İlk açılışta alarm izni, pil ayarı ve widget ekleme. */
    val setup: SystemSetup,
    /** Namazım+ (G-228): kapalı derlemede her zaman "yakında". */
    val support: SupportStore,
    /** Geri bildirim e-postası açık mı (G-229; kapalıyken yalnızca Play yorumu). */
    val emailFeedback: Boolean,
)
