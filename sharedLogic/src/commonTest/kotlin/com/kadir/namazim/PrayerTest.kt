package com.kadir.namazim

import kotlin.test.Test
import kotlin.test.assertEquals

class PrayerTest {
    @Test
    fun besFarzVakitGunIcindekiSirasiyla() {
        assertEquals(
            listOf(Prayer.SABAH, Prayer.OGLE, Prayer.IKINDI, Prayer.AKSAM, Prayer.YATSI),
            Prayer.entries,
        )
    }
}
