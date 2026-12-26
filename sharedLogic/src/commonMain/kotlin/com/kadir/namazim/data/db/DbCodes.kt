package com.kadir.namazim.data.db

import com.kadir.namazim.Prayer
import com.kadir.namazim.data.PrayerStatus

/*
 * Veritabanındaki sabit kodlar. Kodlar bir kez yazıldıktan sonra **değişmez**; yeni değer yeni kod alır.
 * Vakit kodları gün içindeki sırayı da verir (sorgularda sıralama için).
 */

internal val Prayer.code: Int
    get() =
        when (this) {
            Prayer.SABAH -> 0
            Prayer.OGLE -> 1
            Prayer.IKINDI -> 2
            Prayer.AKSAM -> 3
            Prayer.YATSI -> 4
        }

/** Bilinmeyen kod (ör. daha yeni bir sürümün yedeği geri yüklendi) `null`: o satır atlanır, uygulama çökmez. */
internal fun prayerOf(code: Int): Prayer? = Prayer.entries.firstOrNull { it.code == code }

internal val PrayerStatus.code: Int
    get() =
        when (this) {
            PrayerStatus.ON_TIME -> 0
            PrayerStatus.KAZA -> 1
        }

internal fun statusOf(code: Int): PrayerStatus? = PrayerStatus.entries.firstOrNull { it.code == code }
