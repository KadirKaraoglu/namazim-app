package com.kadir.namazim

import androidx.compose.runtime.Composable

/** Sistem geri hareketi; [enabled] iken [onBack] çağrılır (Android: `BackHandler`). */
@Composable
expect fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
)
