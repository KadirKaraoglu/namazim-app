package com.kadir.namazim

/**
 * Takip edilen beş farz vakit, gün içindeki sırasıyla.
 *
 * Güneş bir namaz vakti değildir (sabahın bitişi); bu yüzden burada yer almaz.
 * Görünen adlar ("Sabah", cuma günü "Cuma") arayüz katmanında kaynak dosyalarından gelir.
 */
enum class Prayer {
    SABAH,
    OGLE,
    IKINDI,
    AKSAM,
    YATSI,
}
