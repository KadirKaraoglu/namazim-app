package com.kadir.namazim.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.kadir.namazim.time.Coordinates
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Cihaz konumunu bir kez okur (CLAUDE.md, "Konum"): yalnızca yaklaşık konum izni, arka plan konumu yok, Google
 * Play Hizmetleri yok (sistemin `LocationManager`'ı). Konum yalnızca ilçeye çevrilmek için okunur, saklanmaz.
 */
object AndroidDeviceLocation {
    private val TIMEOUT = 30.seconds

    /** Sistemin elinde bundan yeni bir konum varsa beklemeden o kullanılır. */
    private val FRESH = 2.minutes

    /**
     * Yeni konum zamanında gelmezse (iç mekân, dolaşım: cihazda ölçüldü) bundan yeni son konuma düşülür. İlçe
     * için yeterince doğru; bulunan ilçe ekranda yazar ve değiştirilebilir.
     */
    private val FALLBACK_MAX_AGE = 30.minutes

    /** Saat dilimi olayında en eski son konum (günler önceki bir konum ilçeyi yanlış yere taşımasın). */
    private val LAST_KNOWN_MAX_AGE = 10.minutes

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * İzin varsa konum: sistemin [FRESH]'ten yeni konumu, yoksa en fazla [TIMEOUT] beklenen yeni konum, o da
     * gelmezse [FALLBACK_MAX_AGE]'den yeni son konum. Konum kapalıysa [LocateResult.Disabled]. İzin istemez.
     */
    suspend fun current(context: Context): LocateResult {
        val manager = context.getSystemService(LocationManager::class.java)
        val provider = manager?.let(::provider)
        return when {
            !hasPermission(context) -> LocateResult.PermissionDenied
            manager == null -> LocateResult.Unavailable
            !LocationManagerCompat.isLocationEnabled(manager) || provider == null -> LocateResult.Disabled
            else ->
                (
                    recent(manager, FRESH)
                        ?: withTimeoutOrNull(TIMEOUT) { fetch(context, manager, provider) }
                        ?: recent(manager, FALLBACK_MAX_AGE)
                )?.toResult()
        } ?: LocateResult.Unavailable
    }

    /**
     * Saat dilimi değişim olayında: yeni bir konum istenmez (arka planda konum okunmaz), yalnızca sistemin en fazla
     * [LAST_KNOWN_MAX_AGE] eski son konumu. Yoksa ya da izin yoksa `null`.
     */
    fun lastKnown(context: Context): Coordinates? {
        val manager = context.getSystemService(LocationManager::class.java)
        if (!hasPermission(context) || manager == null) return null
        return recent(manager, LAST_KNOWN_MAX_AGE)?.let { Coordinates(it.latitude, it.longitude) }
    }

    /** Sistemin sağlayıcılardan bildiği en yeni konum, [maxAge]'den eski değilse. */
    private fun recent(
        manager: LocationManager,
        maxAge: Duration,
    ): Location? =
        try {
            manager
                .getProviders(true)
                .mapNotNull { manager.getLastKnownLocation(it) }
                .filter { it.age() <= maxAge }
                .maxByOrNull { it.elapsedRealtimeNanos }
        } catch (_: SecurityException) {
            null
        }

    /**
     * Yaklaşık konum izniyle kullanılabilen sağlayıcı: önce sistemin birleşik sağlayıcısı, sonra ağ, sonra GPS.
     * Pasif sağlayıcı kendisi konum aramadığı için kullanılmaz (30 sn boşuna beklenirdi).
     */
    private fun provider(manager: LocationManager): String? {
        val enabled = manager.getProviders(true)
        val preferred =
            buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.GPS_PROVIDER)
            }
        return preferred.firstOrNull { it in enabled }
    }

    private suspend fun fetch(
        context: Context,
        manager: LocationManager,
        provider: String,
    ): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(
                    manager,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location -> if (cont.isActive) cont.resume(location) }
            } catch (_: SecurityException) {
                cont.resume(null)
            }
        }

    private fun Location.age(): Duration = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos).nanoseconds

    private fun Location.toResult(): LocateResult = LocateResult.Found(Coordinates(latitude, longitude))
}

/**
 * Etkinliğe bağlı konum okuyucu: izin yoksa **o an** ister ("Konumumu bul"a dokununca). İzin istemcisi
 * etkinlik oluşturulurken kaydedilir (Android kuralı).
 */
class ActivityDeviceLocator(
    private val activity: ComponentActivity,
) : DeviceLocator {
    private var pending: CompletableDeferred<Boolean>? = null

    private val launcher =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pending?.complete(granted)
            pending = null
        }

    override suspend fun locate(): LocateResult {
        if (!AndroidDeviceLocation.hasPermission(activity)) {
            val answer = CompletableDeferred<Boolean>().also { pending = it }
            launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (!answer.await()) return LocateResult.PermissionDenied
        }
        return AndroidDeviceLocation.current(activity)
    }
}
