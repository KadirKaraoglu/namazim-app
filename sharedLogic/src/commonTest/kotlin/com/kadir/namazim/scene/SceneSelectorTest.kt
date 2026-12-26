package com.kadir.namazim.scene

import com.kadir.namazim.Prayer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SceneSelectorTest {
    /** İlk sürümün 15 sahnesi (assets-src/Namazim/katmanlar/manifest.json). */
    private val firstRelease =
        (1..5).map { Scene("S-IL-0$it", SceneGroup.ILKBAHAR) } +
            (1..3).map { Scene("S-YZ-0$it", SceneGroup.YAZ) } +
            (1..4).map { Scene("S-SB-0$it", SceneGroup.SONBAHAR) } +
            (1..3).map { Scene("S-KS-0$it", SceneGroup.KIS) }

    private fun scene(id: String) = firstRelease.first { it.id == id }

    private fun simulate(
        selector: SceneSelector,
        count: Int,
        random: Random,
        start: List<String> = emptyList(),
    ): List<Scene> {
        val history = start.toMutableList()
        return List(count) { selector.next(history, random).also { history += it.id } }
    }

    /** Kural ihlalleri: son 10 içinde tekrar, art arda aynı mevsim. */
    private fun violations(picks: List<Scene>): List<String> =
        picks.indices.flatMap { i ->
            val previous = picks.subList(maxOf(0, i - 10), i)
            listOfNotNull(
                "#$i ${picks[i].id} son 10 içinde tekrar".takeIf { previous.any { it.id == picks[i].id } },
                "#$i ${picks[i].id} art arda aynı mevsim".takeIf { i > 0 && picks[i - 1].group == picks[i].group },
            )
        }

    @Test
    fun t300_dagilimYaklasikEsit() {
        val selector = SceneSelector(firstRelease)
        val counts = simulate(selector, 10_000, Random(42)).groupingBy { it.id }.eachCount()
        val mean = 10_000.0 / firstRelease.size
        assertEquals(firstRelease.size, counts.size)
        // Kurallar küçük mevsimlerin sahnelerini biraz daha sık getirir (ölçülen ±%5).
        // Her sahne ortalamanın ±%15'i içinde.
        assertTrue(counts.values.all { it in (mean * 0.85).toInt()..(mean * 1.15).toInt() }, "$counts")
    }

    @Test
    fun t300_kisitsizSecimEsitOlasilikli() {
        val selector = SceneSelector(firstRelease)
        val random = Random(7)
        val counts = List(15_000) { selector.next(emptyList(), random).id }.groupingBy { it }.eachCount()
        assertTrue(counts.values.all { it in 850..1150 }, "$counts")
    }

    @Test
    fun t301_t302_yuzVakitlikSimulasyon() {
        val picks = simulate(SceneSelector(firstRelease), 100, Random(42))
        assertEquals(emptyList(), violations(picks))
    }

    @Test
    fun t303_binFarkliTohum() {
        val selector = SceneSelector(firstRelease)
        for (seed in 0 until 1_000) {
            val v = violations(simulate(selector, 100, Random(seed)))
            assertEquals(emptyList(), v, "tohum $seed")
        }
    }

    @Test
    fun t304_sahneSayisiDegisiyor() {
        // 20 sahne: kurallar aynen geçerli.
        val twenty = firstRelease + (6..10).map { Scene("S-IL-" + it.toString().padStart(2, '0'), SceneGroup.ILKBAHAR) }
        assertEquals(emptyList(), violations(simulate(SceneSelector(twenty), 100, Random(1))))
        // Bir mevsimde tek sahne: o sahne her 10 vakitte en fazla bir kez gelir, kural ihlali yok.
        val oneWinter = firstRelease.filterNot { it.id in setOf("S-KS-02", "S-KS-03") }
        assertEquals(emptyList(), violations(simulate(SceneSelector(oneWinter), 100, Random(2))))
    }

    @Test
    fun t305_kayitliSahneKorunur() {
        val selector = SceneSelector(firstRelease)
        val saved = mapOf(Prayer.SABAH to "S-YZ-02", Prayer.OGLE to "S-KS-01")
        val history = listOf("S-IL-01")
        val first = selector.assign(Prayer.entries, saved, history, Random(3))
        assertEquals("S-YZ-02", first.getValue(Prayer.SABAH).id)
        assertEquals("S-KS-01", first.getValue(Prayer.OGLE).id)
        // Yeniden sorgu, kayıtlı atamayı aynen döndürür (farklı tohumla bile).
        val all = first.mapValues { it.value.id }
        assertEquals(first, selector.assign(Prayer.entries, all, history, Random(99)))
        // Kayıtlı ve yeni seçilenler birlikte kurallara uyar.
        assertEquals(emptyList(), violations(listOf(scene("S-IL-01")) + Prayer.entries.map { first.getValue(it) }))
    }

    @Test
    fun eksikVakitSonrakiKayitliKomsusunaGoreSecilir() {
        // Sabah eksik (ör. sahnesi güncellemeyle kalktı), öğle kayıtlı kış: sabah ne önceki (yaz) ne sonraki (kış)
        // mevsimden olur. Çok tohumla denenir.
        val selector = SceneSelector(firstRelease)
        val saved = mapOf(Prayer.SABAH to "S-ESKI-99", Prayer.OGLE to "S-KS-01")
        for (seed in 0 until 300) {
            val result = selector.assign(Prayer.entries, saved, listOf("S-YZ-01"), Random(seed))
            val sabah = result.getValue(Prayer.SABAH)
            assertTrue(sabah.group != SceneGroup.YAZ && sabah.group != SceneGroup.KIS, "tohum $seed: $sabah")
            assertEquals("S-KS-01", result.getValue(Prayer.OGLE).id)
            assertEquals(emptyList(), violations(listOf(scene("S-YZ-01")) + Prayer.entries.map { result.getValue(it) }))
        }
    }

    @Test
    fun katalogdaOlmayanGecmisKimligiPencereyiGenisletmez() {
        val selector = SceneSelector(firstRelease)
        // Son 10 vaktin 9'u kalkmış sahneler; pencerede yalnızca S-IL-01 var. Son bilinen mevsim ilkbahar.
        val history = listOf("S-SB-01") + listOf("S-IL-01") + List(9) { "S-ESKI-$it" }
        val picks = List(500) { selector.next(history, Random(it)) }.toSet()
        assertTrue(picks.none { it.group == SceneGroup.ILKBAHAR }, "$picks")
        // S-SB-01 pencerenin dışında kaldı, yeniden seçilebilir.
        assertTrue(scene("S-SB-01") in picks)
    }

    @Test
    fun yeniGrupKodDegismedenKatilir() {
        // İleride ör. tek figürlü sahneler: yalnızca yeni grup adıyla kataloğa eklenir.
        val figur = SceneGroup("figur")
        val withFigures = firstRelease + (1..3).map { Scene("S-FG-0$it", figur) }
        val picks = simulate(SceneSelector(withFigures), 1_000, Random(11))
        assertEquals(emptyList(), violations(picks))
        assertTrue(picks.any { it.group == figur })
        // Yalnızca figür grubu seçilirse (liste süzülerek) seçici yine çalışır.
        val onlyFigures = simulate(SceneSelector(withFigures.filter { it.group == figur }), 30, Random(12))
        assertTrue(onlyFigures.all { it.group == figur })
    }

    @Test
    fun grupKuraliKapatilabilir() {
        val rules = SceneRules(noSameGroupInARow = false)
        val picks = simulate(SceneSelector(firstRelease, rules), 2_000, Random(13))
        assertTrue(picks.zipWithNext().any { (a, b) -> a.group == b.group })
        assertTrue(picks.indices.all { i -> picks.subList(maxOf(0, i - 10), i).none { it == picks[i] } })
    }

    @Test
    fun katalogdaOlmayanKayitliSahneYenidenSecilir() {
        val selector = SceneSelector(firstRelease)
        val result = selector.assign(listOf(Prayer.SABAH), mapOf(Prayer.SABAH to "S-ESKI-99"), emptyList(), Random(4))
        assertTrue(result.getValue(Prayer.SABAH) in firstRelease)
        // Geçmişteki bilinmeyen kimlik yok sayılır.
        assertTrue(selector.next(listOf("S-ESKI-99"), Random(5)) in firstRelease)
    }

    @Test
    fun t306_ondanAzSahneOnceSon10Gevser() {
        // 8 sahne, iki mevsim: "son 10" sağlanamaz, mevsim kuralı korunur, en eski kullanılan seçilir.
        val eight = (1..4).map { Scene("A$it", SceneGroup.YAZ) } + (1..4).map { Scene("B$it", SceneGroup.KIS) }
        val picks = simulate(SceneSelector(eight), 100, Random(6))
        assertTrue(picks.zipWithNext().none { (a, b) -> a.group == b.group })
        // Gevşeyen kural en eski kullanılan sahneyi seçer: her sahne 8 vakitte bir döner.
        assertTrue(picks.drop(8).windowed(8).all { w -> w.map { it.id }.toSet().size == 8 })
    }

    @Test
    fun t306_tekMevsimdeMevsimKuraliEnSonGevser() {
        val single = (1..12).map { Scene("K$it", SceneGroup.KIS) }
        val picks = simulate(SceneSelector(single), 100, Random(8))
        // Mevsim kuralı sağlanamaz ama "son 10" kuralı hâlâ korunur.
        assertTrue(picks.indices.all { i -> picks.subList(maxOf(0, i - 10), i).none { it == picks[i] } })
        // Tek mevsim ve 10'dan az sahne: ikisi de gevşer, yine de hata yok, döngüsel.
        val three = (1..3).map { Scene("T$it", SceneGroup.YAZ) }
        val loop = simulate(SceneSelector(three), 30, Random(9))
        assertTrue(loop.drop(3).windowed(3).all { w -> w.toSet().size == 3 })
    }

    @Test
    fun tekSahneHepAyniSahne() {
        val only = Scene("S", SceneGroup.YAZ)
        assertEquals(List(5) { only }, simulate(SceneSelector(listOf(only)), 5, Random(0)))
    }

    @Test
    fun ilkSecimdeKisitYok() {
        val selector = SceneSelector(firstRelease)
        val picks = List(200) { selector.next(emptyList(), Random(it)) }.toSet()
        assertEquals(firstRelease.toSet(), picks)
    }

    @Test
    fun gecersizKatalogReddedilir() {
        assertFailsWith<IllegalArgumentException> { SceneSelector(emptyList()) }
        assertFailsWith<IllegalArgumentException> { SceneSelector(firstRelease, SceneRules(recentLimit = -1)) }
    }
}
