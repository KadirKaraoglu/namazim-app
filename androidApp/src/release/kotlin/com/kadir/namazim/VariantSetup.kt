package com.kadir.namazim

import android.content.Context
import com.kadir.namazim.stage.StageConfig

/** Mağaza sürümü: gerçek saat; geliştirici ekranı bu sürümde yok (G-067). */
@Suppress("UnusedParameter")
fun variantClock(context: Context): AppClock = SystemAppClock

/** Mağaza sürümü: `StageConfig` varsayılanları (G-082). */
@Suppress("UnusedParameter")
fun variantStageConfig(context: Context): () -> StageConfig = { StageConfig() }
