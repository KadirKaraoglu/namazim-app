package com.kadir.namazim.location

import com.kadir.namazim.time.Coordinates

/** Cihaz konumunu bir kez okuma sonucu ("Konumumu bul"). */
sealed interface LocateResult {
    data class Found(
        val position: Coordinates,
    ) : LocateResult

    /** İzin verilmedi: sessizce listeden seçime geçilir, izin bir daha kendiliğinden sorulmaz. */
    data object PermissionDenied : LocateResult

    /** Cihazın konum hizmeti kapalı. */
    data object Disabled : LocateResult

    /** Konum zamanında bulunamadı. */
    data object Unavailable : LocateResult
}

/** Platformun konum okuyucusu: yalnızca yaklaşık konum, yalnızca kullanıcı isteyince (izni de o an ister). */
fun interface DeviceLocator {
    suspend fun locate(): LocateResult
}
