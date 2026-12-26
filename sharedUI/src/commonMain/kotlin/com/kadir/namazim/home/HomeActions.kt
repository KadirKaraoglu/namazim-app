package com.kadir.namazim.home

import kotlinx.datetime.LocalDate

/** Ana ekranın dışarıya verdiği olaylar. */
class HomeActions(
    val onRow: (LocalDate, TimeRow) -> Unit,
    /** `null`: bugün. */
    val onSelectDate: (LocalDate?) -> Unit,
    val onLocation: () -> Unit,
    val onSettings: () -> Unit,
    /** Destek sayfası; yoksa simge gösterilmez. */
    val onSupport: (() -> Unit)?,
    val onEndPause: () -> Unit,
    /** Sahneye dokunuş: widget'taki gibi o anki vakti "kıldım" diye işaretler (G-233); yoksa dokunuş bir şey yapmaz. */
    val onScene: (() -> Unit)? = null,
)
