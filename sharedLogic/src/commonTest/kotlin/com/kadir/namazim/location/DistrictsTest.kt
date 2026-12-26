package com.kadir.namazim.location

import com.kadir.namazim.time.Coordinates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DistrictsTest {
    private fun city(name: String) = Districts.cities.first { it.name == name }

    private fun district(
        city: String,
        name: String,
    ) = city(city).districts.first { it.name == name }

    @Test
    fun t601_listeButunlugu() {
        val cities = Districts.cities
        assertEquals(81, cities.size, "81 il")
        assertEquals(81, cities.map { it.plate }.toSet().size, "Plakalar tekrarsız")
        assertEquals((1..81).map { it.toString().padStart(2, '0') }.toSet(), cities.map { it.plate }.toSet())
        assertEquals(81, cities.map { it.name }.toSet().size, "İl adları tekrarsız")
        val all = cities.flatMap { it.districts }
        assertEquals(973, all.size, "Resmî ilçe sayısı")
        assertEquals(all.size, all.map { it.id }.toSet().size, "İlçe kimlikleri tekrarsız")
        assertEquals(all.size, Districts.all.size)
        cities.forEach { c ->
            assertTrue(c.districts.isNotEmpty(), "${c.name}: en az bir ilçe")
            assertEquals(
                c.districts.size,
                c.districts
                    .map { it.name }
                    .toSet()
                    .size,
                "${c.name}: ilçe adları tekrarsız",
            )
            assertTrue(c.districts.count { it.name == MERKEZ } <= 1, "${c.name}: en fazla bir merkez ilçe")
            c.districts.forEach { d ->
                assertEquals(c.name, d.cityName)
                assertTrue(d.name.isNotBlank())
                assertTrue(d.coordinates.latitude in 35.8..42.2, "${d.displayName}: enlem ${d.coordinates}")
                assertTrue(d.coordinates.longitude in 25.6..44.9, "${d.displayName}: boylam ${d.coordinates}")
            }
        }
        // Büyükşehirler: İstanbul 39 ilçe, merkez ilçe yok.
        assertEquals(39, city("İstanbul").districts.size)
        assertTrue(city("İstanbul").districts.none { it.name == MERKEZ })
    }

    @Test
    fun t601_adlarTurkceVeSiraTurkceAlfabe() {
        val names = Districts.cities.map { it.name }
        listOf("İstanbul", "Iğdır", "Şırnak", "Çanakkale", "Afyonkarahisar", "Ağrı", "Kırıkkale").forEach {
            assertTrue(it in names, "$it listede (Türkçe büyük/küçük harf)")
        }
        assertEquals("Adana", names.first())
        assertEquals("Zonguldak", names.last())
        // Türkçe alfabe: Ç, C'den sonra; Ş, S'den sonra; I (ı), İ'den önce.
        assertTrue(names.indexOf("Çanakkale") in (names.indexOf("Bursa") + 1) until names.indexOf("Denizli"))
        assertTrue(names.indexOf("Şanlıurfa") > names.indexOf("Sivas"))
        assertTrue(names.indexOf("Isparta") < names.indexOf("İstanbul"))
        Districts.cities.filter { c -> c.districts.any { it.name == MERKEZ } }.forEach {
            assertEquals(MERKEZ, it.districts.first().name, "${it.name}: merkez ilçe listenin başında")
        }
        assertEquals(listOf("Adalar", "Arnavutköy", "Ataşehir"), city("İstanbul").districts.take(3).map { it.name })
    }

    @Test
    fun ekrandakiAd() {
        assertEquals("Üsküdar, İstanbul", district("İstanbul", "Üsküdar").displayName)
        assertEquals("Kırşehir", district("Kırşehir", MERKEZ).displayName)
        assertEquals("Mucur, Kırşehir", district("Kırşehir", "Mucur").displayName)
    }

    @Test
    fun t602_ilceKendiMerkezindeKendisidir() {
        Districts.all.forEach { d ->
            val nearest = assertNotNull(Districts.nearest(d.coordinates))
            assertEquals(d.id, nearest.district.id, d.displayName)
            assertEquals(0.0, nearest.distanceKm, 1e-6)
        }
    }

    @Test
    fun t604_enYakinIlce() {
        val kartal = district("İstanbul", "Kartal")
        val near = Coordinates(kartal.coordinates.latitude + 0.005, kartal.coordinates.longitude)
        assertEquals(kartal, Districts.nearest(near)?.district)
        assertEquals("Edirne", Districts.nearest(Coordinates(41.72, 26.36))?.district?.cityName) // Kapıkule
        assertEquals("Yüksekova", Districts.nearest(Coordinates(37.574, 44.287))?.district?.name)
        assertEquals("Bodrum", Districts.nearest(Coordinates(37.035, 27.43))?.district?.name)
        // Tuz Gölü çevresi: Türkiye'nin en yakın ilçe merkezine en uzak yeri, yine Türkiye sayılır.
        assertNotNull(Districts.nearest(Coordinates(38.95, 32.40)))
    }

    @Test
    fun t605_turkiyeDisiNull() {
        listOf(
            Coordinates(52.52, 13.405), // Berlin
            Coordinates(37.98, 23.73), // Atina
            Coordinates(41.72, 44.79), // Tiflis
            Coordinates(33.51, 36.29), // Şam
            Coordinates(35.69, 51.39), // Tahran
        ).forEach { assertNull(Districts.nearest(it), "$it Türkiye dışı") }
    }

    @Test
    fun t606_aramaTurkceKarakterVeBuyukHarfDuyarsiz() {
        val uskudar = district("İstanbul", "Üsküdar")
        assertEquals(uskudar, Districts.search("uskudar").first())
        assertEquals(uskudar, Districts.search("  ÜSKÜDAR ").first())
        val sarikamis = district("Kars", "Sarıkamış")
        assertEquals(sarikamis, Districts.search("sarikamis").first())
        assertEquals(sarikamis, Districts.search("SARIKAMIŞ").first())
        assertEquals(Districts.search("istanbul"), Districts.search("İSTANBUL"))
        assertTrue(Districts.search("").isEmpty())
        assertTrue(Districts.search("   ").isEmpty())
        assertTrue(Districts.search("qqqq").isEmpty())
    }

    @Test
    fun t606_aramaSirasiBaslayanIcerenIl() {
        val results = Districts.search("kadı")
        assertEquals("Kadıköy", results.first().name, "Adı aramayla başlayan önce")
        val firstContains = results.indexOfFirst { !it.name.searchKey().startsWith("kadi") }
        if (firstContains >= 0) {
            assertTrue(results.drop(firstContains).none { it.name.searchKey().startsWith("kadi") })
        }
        // İl adıyla arama o ilin bütün ilçelerini getirir.
        assertTrue(Districts.search("şırnak").containsAll(city("Şırnak").districts))
        assertEquals(results.size, results.toSet().size, "Tekrar yok")
    }

    @Test
    fun aramaAnahtari() {
        assertEquals("istanbul", "İSTANBUL".searchKey())
        assertEquals("igdir", "Iğdır".searchKey())
        assertEquals("cesme", "ÇEŞME".searchKey())
        assertEquals("uskudar", "Üsküdar".searchKey())
        assertEquals("istanbul", "i̇stanbul".searchKey())
    }

    @Test
    fun uzaklik() {
        // İstanbul – Ankara kuş uçuşu ~350 km.
        val d = distanceKm(Coordinates(41.01, 28.97), Coordinates(39.93, 32.85))
        assertTrue(d in 340.0..360.0, "$d")
        assertEquals(0.0, distanceKm(Coordinates(39.0, 35.0), Coordinates(39.0, 35.0)), 1e-9)
    }
}
