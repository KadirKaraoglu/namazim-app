package com.kadir.namazim.setup

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.net.toUri
import com.kadir.namazim.alarm.WidgetAlarms
import com.kadir.namazim.notification.NotificationPermission
import com.kadir.namazim.notification.StatusNotification
import com.kadir.namazim.onboarding.BatteryBrand
import com.kadir.namazim.onboarding.SystemSetup
import com.kadir.namazim.onboarding.WidgetKind
import com.kadir.namazim.widget.CombinedWidgetReceiver
import com.kadir.namazim.widget.NamazimWidgetReceiver
import com.kadir.namazim.widget.StreakWidgetReceiver
import com.kadir.namazim.widget.WideWidgetReceiver

/** İlk açılış ve ayarların Android tarafı: alarm izni, pil ayarları, widget ekleme, sistem sayfaları, e-posta. */
class AndroidSystemSetup(
    private val activity: Activity,
    private val notificationPermission: NotificationPermission,
) : SystemSetup {
    override fun canScheduleExactAlarms(): Boolean = WidgetAlarms.canScheduleExact(activity)

    override fun notificationsAllowed(): Boolean = StatusNotification.allowed(activity)

    override suspend fun requestNotificationPermission(): Boolean = notificationPermission.request()

    override fun openNotificationSettings() {
        val intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
        if (!start(intent)) start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
    }

    override fun openExactAlarmSettings() {
        // İzin yalnızca Android 12+'da var; öncesinde kart zaten ✓ gösterir.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            start(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri()))
        }
    }

    override val batteryBrand: BatteryBrand
        get() =
            when (Build.MANUFACTURER.lowercase()) {
                "samsung" -> BatteryBrand.SAMSUNG
                "xiaomi", "redmi", "poco" -> BatteryBrand.XIAOMI
                "huawei", "honor" -> BatteryBrand.HUAWEI
                "oppo", "realme", "oneplus" -> BatteryBrand.OPPO
                else -> BatteryBrand.OTHER
            }

    override val deviceName: String
        get() =
            Settings.Global.getString(activity.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
                ?: "${Build.MANUFACTURER.replaceFirstChar { it.titlecase() }} ${Build.MODEL}"

    /**
     * Samsung'da rehber "Ayarlar › Pil"den başladığından One UI'ın pil sayfası açılır ("Arka plan kullanım
     * sınırları" orada; S20 FE'de doğrulandı). Genel `ACTION_POWER_USAGE_SUMMARY` Samsung'da yalnızca "Pil
     * aktivitesi"ni açıyor. Diğer markalarda rehber uygulamanın sayfasından gider; açılamazsa da o sayfa açılır.
     */
    override fun openBatterySettings() {
        val opened = batteryBrand == BatteryBrand.SAMSUNG && start(Intent(SAMSUNG_BATTERY))
        if (!opened) start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
    }

    override fun requestPinWidget(kind: WidgetKind): Boolean {
        val manager = AppWidgetManager.getInstance(activity)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val receiver =
            when (kind) {
                WidgetKind.SCENE -> NamazimWidgetReceiver::class.java
                WidgetKind.STREAK -> StreakWidgetReceiver::class.java
                WidgetKind.WIDE -> WideWidgetReceiver::class.java
                WidgetKind.COMBINED -> CombinedWidgetReceiver::class.java
            }
        return manager.requestPinAppWidget(ComponentName(activity, receiver), null, null)
    }

    override val appVersion: String
        get() =
            activity.packageManager
                .getPackageInfo(activity.packageName, 0)
                .versionName
                .orEmpty()

    override val systemVersion: String get() = Build.VERSION.RELEASE

    override val model: String
        get() = "${Build.MANUFACTURER.replaceFirstChar { it.titlecase() }} ${Build.MODEL}"

    override fun sendEmail(
        to: String,
        subject: String,
        body: String,
    ): Boolean {
        // mailto: yalnızca e-posta uygulamalarını açar; konu ve metin ek alanlarla verilir (G-128).
        val intent =
            Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
        return start(intent)
    }

    override fun openStore() {
        val id = activity.packageName
        val market = Intent(Intent.ACTION_VIEW, "market://details?id=$id".toUri())
        // Samsung'da market:// bağlantısını Galaxy Store da açar ve sistem seçim penceresi çıkar; geri bildirim
        // Play yorumuyla alındığı için (G-229) önce doğrudan Play Store.
        if (!start(Intent(market).setPackage(PLAY_STORE)) && !start(market)) {
            start(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$id".toUri()))
        }
    }

    override fun openBackupSettings() {
        if (!start(Intent(GOOGLE_BACKUP_SETTINGS)) && !start(Intent(BACKUP_SETTINGS))) {
            start(Intent(Settings.ACTION_SETTINGS))
        }
    }

    override fun openUrl(url: String) {
        start(Intent(Intent.ACTION_VIEW, url.toUri()))
    }

    private fun packageUri() = "package:${activity.packageName}".toUri()

    private fun start(intent: Intent): Boolean =
        try {
            activity.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Ayar sayfası açılamadı: ${intent.action}", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Ayar sayfası dışarıya kapalı: ${intent.action}", e)
            false
        }

    private companion object {
        const val TAG = "NamazimSetup"

        const val PLAY_STORE = "com.android.vending"

        /** One UI "Cihaz bakımı"nın pil sayfası. */
        const val SAMSUNG_BATTERY = "com.samsung.android.sm.ACTION_BATTERY"

        /**
         * Google Play hizmetlerinin yedek sayfası: Auto Backup'ın gittiği yer. S20 FE'de sistemin eylemi yok,
         * genel ayarlara düşüyordu; bu eylem doğrudan "Yedekle" sayfasını açtı.
         */
        const val GOOGLE_BACKUP_SETTINGS = "com.google.android.gms.backup.ACTION_BACKUP_SETTINGS"

        /** Sistemin "Yedekle ve sıfırla" sayfası (gizli ama yaygın eylem; yoksa genel ayarlar). */
        const val BACKUP_SETTINGS = "android.settings.BACKUP_AND_RESET_SETTINGS"
    }
}
