package com.kadir.namazim.location

/** "Konumumu bul" düğmesinin altındaki durum satırı. */
internal sealed interface FindStatus {
    data object Finding : FindStatus

    data class Found(
        val name: String,
    ) : FindStatus

    data object Outside : FindStatus

    data object Disabled : FindStatus

    data object Unavailable : FindStatus
}
