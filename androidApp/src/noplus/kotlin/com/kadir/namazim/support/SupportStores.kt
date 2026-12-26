package com.kadir.namazim.support

import androidx.activity.ComponentActivity

/** Namazım+ kapalı (G-228): Destek sayfası "yakında" der; faturalandırma kütüphanesi bu derlemede yok. */
@Suppress("UnusedParameter")
internal fun createSupportStore(activity: ComponentActivity): SupportStore = ComingSoonSupportStore
