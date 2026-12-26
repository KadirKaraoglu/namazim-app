package com.kadir.namazim.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kadir.namazim.MainActivity
import com.kadir.namazim.R
import com.kadir.namazim.alarm.WidgetAlarms
import com.kadir.namazim.alarm.launchAsync
import com.kadir.namazim.appGraph
import com.kadir.namazim.stage.PrayerTitle
import com.kadir.namazim.stage.StatusLine
import com.kadir.namazim.widget.label
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Bildirim çubuğunda vakit (G-231): kullanıcının açtığı sessiz, kalıcı satır. Ses, titreşim, açılır bildirim ve
 * eylem düğmesi yoktur; dokununca uygulama açılır. Widget'la aynı senkronda güncellenir (`WidgetAlarms.sync`).
 * Kaydırınca ne olacağını kullanıcı seçer (G-232): "Hep dursun" ya da "Kaydırınca gitsin".
 */
object StatusNotification {
    private const val TAG = "StatusNotification"
    private const val CHANNEL = "vakit"
    private const val ID = 1
    private const val MINUTES_PER_HOUR = 60

    /** Ayar açık ve uygulama bildirim gösterebiliyor mu: satır gösterilecek mi. */
    suspend fun active(context: Context): Boolean =
        context.appGraph.settings
            .current()
            .statusNotification &&
            allowed(context)

    /** İzin verilmiş, uygulamanın ve kanalın bildirimleri kapatılmamış. */
    fun allowed(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        val channelOff = manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        return hasPermission(context) && manager.areNotificationsEnabled() && !channelOff
    }

    /**
     * Satırı o anki duruma getirir; ayar kapalıysa, izin yoksa, konum yoksa, özel hâldeyse ya da kaydırılıp geri
     * gelme anı henüz gelmediyse (G-232) kaldırır.
     */
    suspend fun update(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        val graph = context.appGraph
        val now = graph.clock.now()
        val userSettings = graph.settings.current()
        val hidden = graph.widgetLoader.statusHiddenUntil(now) != null
        // Geri gelme anı geçti: satır yeniden kaydırılana kadar durur.
        if (!hidden && userSettings.statusDismissedAt != null) graph.settings.setStatusDismissedAt(null)
        val line = if (active(context) && !hidden) graph.widgetLoader.loadStatus(now) else null
        val zone = graph.located.current()?.timeZone
        if (line == null || zone == null || !hasPermission(context)) {
            manager.cancel(ID)
            return
        }
        ensureChannel(context)
        val (title, text) = line.texts(context, zone)
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_fidan)
                .setColor(ContextCompat.getColor(context, R.color.namazim_leaf))
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openApp(context))
                .setDeleteIntent(dismissed(context))
                // "Hep dursun"da kaydırılamaz; Android 14+ yine de kaydırtır, o zaman hemen geri konur.
                .setOngoing(!userSettings.statusDismissible)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setLocalOnly(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
        try {
            manager.notify(ID, notification)
        } catch (e: SecurityException) {
            // İzin tam bu arada geri alındı: satır gösterilmez, bir sonraki senkron yeniden dener.
            Log.w(TAG, "Vakit satırı gösterilemedi", e)
        }
    }

    /**
     * Kullanıcı satırı kaydırdı ya da "Tümünü temizle"ye bastı. "Kaydırınca gitsin"de an kaydedilir, satır geri
     * gelme anına kadar gizli kalır (G-232); "Hep dursun"da hemen geri konur.
     */
    internal suspend fun onDismissed(context: Context) {
        val graph = context.appGraph
        if (graph.settings.current().statusDismissible) graph.settings.setStatusDismissedAt(graph.clock.now())
        WidgetAlarms.sync(context, "vakit satırı kaydırıldı", ensureSafetyNet = false)
    }

    private fun dismissed(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, StatusDismissReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Düşük önem: durum çubuğunda simge görünür, ses ve açılır bildirim yok. */
    private fun ensureChannel(context: Context) {
        val channel =
            NotificationChannel(CHANNEL, context.getString(R.string.status_channel), NotificationManager.IMPORTANCE_LOW)
                .apply {
                    description = context.getString(R.string.status_channel_description)
                    setShowBadge(false)
                    enableVibration(false)
                    setSound(null, null)
                }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun openApp(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Başlık ve (varsa) alt satır. */
    private fun StatusLine.texts(
        context: Context,
        zone: TimeZone,
    ): Pair<String, String?> =
        when (this) {
            is StatusLine.Remaining -> remaining(context, title, minutes) to null
            is StatusLine.Prayed -> context.getString(R.string.widget_accepted) to next(context, next, nextAt, zone)
            is StatusLine.Waiting -> next(context, next, nextAt, zone) to null
        }

    private fun remaining(
        context: Context,
        title: PrayerTitle,
        total: Int,
    ): String {
        val name = title.label(context)
        val hours = total / MINUTES_PER_HOUR
        val minutes = total % MINUTES_PER_HOUR
        return when {
            hours == 0 -> context.getString(R.string.status_remaining, name, minutes)
            minutes == 0 -> context.getString(R.string.status_remaining_hours, name, hours)
            else -> context.getString(R.string.status_remaining_hours_minutes, name, hours, minutes)
        }
    }

    /** "Sıradaki vakit: İkindi 16:12" (konumun saatiyle, uygulamadaki vakit listesi gibi). */
    private fun next(
        context: Context,
        title: PrayerTitle,
        at: Instant,
        zone: TimeZone,
    ): String {
        val time = at.toLocalDateTime(zone).time
        val clock = "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
        return context.getString(R.string.status_next, title.label(context), clock)
    }
}

/** Vakit satırı kaydırıldı (dışa kapalı alıcı, G-232). */
class StatusDismissReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        launchAsync(context) { StatusNotification.onDismissed(context) }
    }
}
