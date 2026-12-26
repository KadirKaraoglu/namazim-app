package com.kadir.namazim.theme

import androidx.compose.ui.graphics.Color

/**
 * Onaylanan tasarımın renkleri (G-183, docs/tasarim/). Kırmızı yoktur ve eklenmez.
 */
object NamazimColors {
    /** Ekran zemini (krem). */
    val Cream = Color(0xFFF7F1E3)

    /** Kart zemini. */
    val Card = Color(0xFFFBF7EE)

    /** Kart kenarı ve ayraçlar. */
    val Border = Color(0xFFE8DFCB)

    /** İlk açılışın adım noktaları (seçili olmayan). */
    val StepDot = Color(0xFFD9CFBA)

    /** İlk açılış 5. adımdaki ana ekran örneğinin zemini. */
    val PreviewWall = Color(0xFFDCE4D3)

    /** Vurgu: yaprak yeşili (düğmeler, seri, kılındı). */
    val Leaf = Color(0xFF2F6B3A)

    /** Açık yeşil vurgu zemini (o anki vakit, yaprak çemberi). */
    val LeafLight = Color(0xFFE3EDD9)

    /** Açık yeşil zemindeki metin. */
    val LeafDark = Color(0xFF2F4A2F)

    /** Açık yeşil zemindeki başlık. */
    val LeafDeep = Color(0xFF22432A)

    /** Liste satırları arası ince çizgi. */
    val Divider = Color(0xFFEFE7D6)

    /** Boş vakit çemberi. */
    val EmptyRing = Color(0xFFCFC4AE)

    /** Özel hâl gününün kesikli çemberi (nötr). */
    val PausedRing = Color(0xFFD3C8B2)

    /** Ana metin: sıcak koyu kahve-gri. */
    val Text = Color(0xFF3B342C)

    /** İkincil metin (krem zeminde yeterli kontrast). */
    val TextSecondary = Color(0xFF6F6556)

    /** Kaza işareti: su damlası. */
    val Drop = Color(0xFF4F7FA6)

    /** Su damlası çemberinin zemini. */
    val DropLight = Color(0xFFE4EEF6)

    /** Dikkat gerektiren ama alarm vermeyen durumlar (ör. geciken geçiş). Material'in hata rengi de budur. */
    val Muted = Color(0xFF7A5A2E)
}
