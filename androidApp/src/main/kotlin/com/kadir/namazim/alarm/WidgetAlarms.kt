package com.kadir.namazim.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.kadir.namazim.appGraph
import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.TimingEntry
import com.kadir.namazim.location.AndroidDeviceLocation
import com.kadir.namazim.notification.StatusNotification
import com.kadir.namazim.widget.CombinedWidgetReceiver
import com.kadir.namazim.widget.NamazimWidgetReceiver
import com.kadir.namazim.widget.StreakWidgetReceiver
import com.kadir.namazim.widget.WideWidgetReceiver
import com.kadir.namazim.widget.refreshWidgets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Widget'ın kendini zamanında güncellemesi (CLAUDE.md, "Android widget davranışı"; G-061, G-096..G-101).
 * Bildirim çubuğundaki vakit satırı (G-231) da aynı zincirle güncellenir; widget olmasa da satır açıksa alarmlar
 * kurulur.
 *
 * Aynı anda en fazla iki alarm bekler:
 * - **Geçiş:** bir sonraki aşama geçişi; cihazı uyandırır. İzin varsa tam zamanlı, yoksa 10 dk pencereli.
 * - **Dakika:** kalan sürenin bir sonraki değişimi; cihazı uyandırmaz (ekran kapalıyken bekler, G-061).
 * Her alarm çalışınca widget yenilenir ve sıradaki alarmlar yeniden hesaplanır (zincir, G-098).
 */
object WidgetAlarms {
    private const val TAG = "WidgetAlarms"
    private const val ACTION_TRANSITION = "com.kadir.namazim.alarm.TRANSITION"
    private const val ACTION_MINUTE = "com.kadir.namazim.alarm.MINUTE"
    private const val EXTRA_PLANNED = "planned_ms"
    private const val REQUEST_TRANSITION = 1
    private const val REQUEST_MINUTE = 2
    private val FLEX_WINDOW = 10.minutes

    /** Widget'ları yeniler ve alarmları yeniden kurar. Her olayda güvenle çağrılabilir. */
    suspend fun sync(
        context: Context,
        reason: String,
        ensureSafetyNet: Boolean = true,
    ) {
        Log.i(TAG, "sync: $reason")
        refreshWidgets(context)
        context.appGraph.runLogged("bildirim", "Vakit satırı güncellenemedi") { StatusNotification.update(context) }
        schedule(context, ensureSafetyNet)
    }

    /** Tam zamanlı alarm izni var mı (Android 12 öncesinde her zaman var). */
    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Ana ekranda sahne ya da seri widget'ı var mı. */
    fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return listOf(
            NamazimWidgetReceiver::class.java,
            StreakWidgetReceiver::class.java,
            WideWidgetReceiver::class.java,
            CombinedWidgetReceiver::class.java,
        ).any {
            manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty()
        }
    }

    private suspend fun schedule(
        context: Context,
        ensureSafetyNet: Boolean,
    ) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val statusLine = StatusNotification.active(context)
        if (!hasWidgets(context) && !statusLine) {
            cancel(context)
            return
        }
        val graph = context.appGraph
        // `null` sonuç "konum yok, güncelleme yok" demektir ve alarmları kaldırır; hata ise ayrıdır: geçici bir
        // hata kurulu alarmları silmesin, zincir olduğu gibi kalır, güvenlik ağı toparlar. (runLogged ikisini
        // ayırt edemez; "Tüm verilerimi sil"den sonra eski alarm kalıyordu.)
        val next =
            try {
                graph.widgetLoader.nextUpdates(graph.clock.now(), withStatusLine = statusLine)
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                graph.logError("alarm", "Sonraki güncelleme hesaplanamadı; alarmlar korunuyor", e)
                return
            }
        val exact = canScheduleExact(context)
        set(context, alarms, ACTION_TRANSITION, REQUEST_TRANSITION, next?.transition, wakeup = true, exact = exact)
        set(context, alarms, ACTION_MINUTE, REQUEST_MINUTE, next?.minuteTick, wakeup = false, exact = exact)
        if (ensureSafetyNet) SafetyNetWorker.ensure(context)
    }

    /** Son widget kaldırılınca (ve vakit satırı kapalıysa): alarm ve güvenlik ağı kalmaz. */
    fun cancel(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        listOf(ACTION_TRANSITION to REQUEST_TRANSITION, ACTION_MINUTE to REQUEST_MINUTE).forEach { (action, code) ->
            alarms.cancel(pendingIntent(context, action, code, plannedMillis = 0))
        }
        SafetyNetWorker.cancel(context)
    }

    @Suppress("LongParameterList")
    private fun set(
        context: Context,
        alarms: AlarmManager,
        action: String,
        requestCode: Int,
        at: Instant?,
        wakeup: Boolean,
        exact: Boolean,
    ) {
        if (at == null) {
            alarms.cancel(pendingIntent(context, action, requestCode, plannedMillis = 0))
            return
        }
        // Debug sürümünde saat kaydırılmış olabilir: alarm, gerçek saatteki karşılığına kurulur.
        val trigger =
            context.appGraph.clock
                .toSystem(at)
                .toEpochMilliseconds()
        val type = if (wakeup) AlarmManager.RTC_WAKEUP else AlarmManager.RTC
        val intent = pendingIntent(context, action, requestCode, at.toEpochMilliseconds())
        when {
            exact && wakeup -> alarms.setExactAndAllowWhileIdle(type, trigger, intent)
            exact -> alarms.setExact(type, trigger, intent)
            // İzin yoksa sessizce esnek alarm (G-096). Geçiş alarmı Doze'da da çalışmalı: setWindow uykuda
            // bekletilir, setAndAllowWhileIdle bekletilmez.
            wakeup -> alarms.setAndAllowWhileIdle(type, trigger, intent)
            // Dakika alarmı cihazı zaten uyandırmaz; ekran açıkken 10 dk pencere yeterli.
            else -> alarms.setWindow(type, trigger, FLEX_WINDOW.inWholeMilliseconds, intent)
        }
    }

    private fun pendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
        plannedMillis: Long,
    ): PendingIntent {
        val intent =
            Intent(context, WidgetAlarmReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_PLANNED, plannedMillis)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Alarm çalıştı: geçişse zamanlama günlüğüne yazılır (G-105), sonra widget ve zincir yenilenir. */
    internal suspend fun onAlarm(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action == ACTION_TRANSITION) {
            val planned = intent.getLongExtra(EXTRA_PLANNED, 0)
            if (planned > 0) {
                val graph = context.appGraph
                graph.runLogged("alarm", "Zamanlama günlüğü yazılamadı") {
                    graph.timingLog.record(TimingEntry(Instant.fromEpochMilliseconds(planned), graph.clock.now()))
                }
            }
        }
        // Dakika alarmlarında güvenlik ağını her seferinde yeniden kaydetmeye gerek yok.
        sync(context, intent.action ?: "alarm", ensureSafetyNet = intent.action != ACTION_MINUTE)
    }
}

/** Alarm alıcısı (dışa kapalı). */
class WidgetAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        launchAsync(context) { WidgetAlarms.onAlarm(context, intent) }
    }
}

/**
 * Sistem olayları (G-101): yeniden başlatma, saatin elle değiştirilmesi, saat dilimi değişimi, uygulama
 * güncellemesi, tam zamanlı alarm izninin değişmesi. Hepsinde widget ve alarmlar yeniden kurulur.
 */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        // Alıcı dışa açık: yalnızca beklenen (korumalı, yalnızca sistemin gönderebildiği) olaylar işlenir.
        val action = intent.action ?: return
        if (action !in HANDLED) return
        launchAsync(context) {
            // Konum güncellemesi başarısız olsa da alarmlar her durumda yeniden kurulur.
            try {
                updateLocation(context, action)
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                context.appGraph.logError("konum", "Konum güncellenemedi", e, withDetail = false)
            }
            WidgetAlarms.sync(context, action)
        }
    }

    /**
     * Uygulama güncellenince ilçe listesinden önceki kayıt en yakın ilçeye taşınır. Saat dilimi değişince,
     * konum "Konumumu bul" ile seçildiyse sistemin son bildiği konum denenir (arka planda yeni konum istenmez).
     */
    private suspend fun updateLocation(
        context: Context,
        action: String,
    ) {
        val graph = context.appGraph
        when (action) {
            Intent.ACTION_MY_PACKAGE_REPLACED -> graph.locationChooser.migrateLegacy()
            Intent.ACTION_TIMEZONE_CHANGED -> {
                if (graph.settings
                        .current()
                        .location
                        ?.source != LocationSource.DEVICE
                ) {
                    return
                }
                val position = AndroidDeviceLocation.lastKnown(context) ?: return
                graph.locationChooser.refreshFromDevice(position)
            }
        }
    }

    private companion object {
        val HANDLED =
            setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED (12+; öncesinde gelmez).
                "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
            )
    }
}

/** Alıcıda kısa bir askıya alınabilir iş: `goAsync` ile sistem, iş bitene kadar süreci canlı tutar. */
internal fun BroadcastReceiver.launchAsync(
    context: Context,
    block: suspend () -> Unit,
) {
    // goAsync aynı yayında ikinci kez istenirse null döner (ör. Glance alıcısı zaten istemişse).
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            // Arka planda hiçbir hata uygulamayı çökertmez; yalnızca yerel günlüğe (G-090).
            context.appGraph.logError("alarm", "Arka plan senkronu başarısız", e)
        } finally {
            pending?.finish()
        }
    }
}
