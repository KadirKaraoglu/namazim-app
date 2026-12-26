package com.kadir.namazim.notification

import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CompletableDeferred

/**
 * Bildirim izni (Android 13+), yalnızca "Bildirim çubuğunda vakit" açılınca istenir (G-231). İzin istemcisi
 * etkinlik oluşturulurken kaydedilir (Android kuralı); konum izniyle aynı düzen.
 */
class NotificationPermission(
    private val activity: ComponentActivity,
) {
    private var pending: CompletableDeferred<Boolean>? = null

    private val launcher =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pending?.complete(granted)
            pending = null
        }

    /** İzin zaten varsa ya da Android 13 öncesiyse hemen; sonra bildirimlerin gerçekten açık olup olmadığı. */
    suspend fun request(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !StatusNotification.allowed(activity)) {
            val answer = CompletableDeferred<Boolean>().also { pending = it }
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            answer.await()
        }
        return StatusNotification.allowed(activity)
    }
}
