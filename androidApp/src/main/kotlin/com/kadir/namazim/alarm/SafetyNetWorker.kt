package com.kadir.namazim.alarm

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Güvenlik ağı (G-100): birkaç saatte bir widget'ı ve alarmları yeniden kurar. Bir alarm kaybolsa bile
 * (üretici pil kısıtları, sistem hatası) widget en geç bu aralıkta toparlanır.
 */
class SafetyNetWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        runCatching { WidgetAlarms.sync(applicationContext, if (tags.contains(ONCE_TAG)) "once" else "safety-net") }
            .fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })

    companion object {
        private const val NAME = "widget-safety-net"
        private const val ONCE_NAME = "widget-sync-once"
        private const val ONCE_TAG = "once"

        /**
         * Hemen bir kez senkronize et. Kendi `goAsync`'i olan alıcılardan (Glance widget alıcısı) çağrılır;
         * Çalışan bir senkronu kesmez; arka arkaya gelen istekler sıraya girer.
         */
        fun runOnce(context: Context) {
            val request = OneTimeWorkRequestBuilder<SafetyNetWorker>().addTag(ONCE_TAG).build()
            WorkManager.getInstance(context).enqueueUniqueWork(ONCE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        private const val INTERVAL_HOURS = 6L

        /** Görev zaten kuruluysa dokunmaz (KEEP). */
        fun ensure(context: Context) {
            val request = PeriodicWorkRequestBuilder<SafetyNetWorker>(INTERVAL_HOURS, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}
