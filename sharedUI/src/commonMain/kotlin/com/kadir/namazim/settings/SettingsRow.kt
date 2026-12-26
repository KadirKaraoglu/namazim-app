package com.kadir.namazim.settings

import androidx.compose.ui.graphics.vector.ImageVector

/** Ayarlar listesinin bir satırı: her satır kendi sayfasını açar (CLAUDE.md, "Ayarlar"). */
class SettingsRow(
    val title: String,
    val value: String? = null,
    /** Satırın başındaki küçük amblem (Özel hâl'de lale, G-144). */
    val leading: ImageVector? = null,
    val onClick: () -> Unit,
)

/** Başlıklı bir satır grubu (html/Ayarlar: Temel, Widget, Gelişmiş, Veri, Destek, Hakkında). */
class SettingsGroup(
    val title: String,
    val rows: List<SettingsRow>,
)
