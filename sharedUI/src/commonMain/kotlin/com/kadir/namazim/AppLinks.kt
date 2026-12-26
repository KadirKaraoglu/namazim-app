package com.kadir.namazim

/**
 * Uygulamanın dış adresleri. Gizlilik politikası `namazim-site` (GitHub Pages, G-155). Geri bildirim adresi
 * e-posta açılınca (G-128, G-229) geliştiriciyle kararlaştırılır; boşken e-posta alıcısız açılır.
 */
object AppLinks {
    val FEEDBACK_EMAIL: String? = null
    const val PRIVACY_URL = "https://kadirkaraoglu.github.io/namazim-site/gizlilik.html"

    /** Gömülü il/ilçe listesinin herkese açık hâli (ODbL paylaşım yükümlülüğü, G-222). */
    const val DISTRICTS_URL = "https://kadirkaraoglu.github.io/namazim-site/veri/"
}
