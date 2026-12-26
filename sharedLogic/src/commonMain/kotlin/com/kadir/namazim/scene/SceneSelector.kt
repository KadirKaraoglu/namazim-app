package com.kadir.namazim.scene

import kotlin.jvm.JvmInline
import kotlin.random.Random

/**
 * Sahnenin ait olduğu grup. İlk sürümde gruplar dört mevsimdir; ileride başka türler (ör. tek bir figürle
 * zamanın daralmasını anlatan sahneler) yalnızca görsel ve manifest eklenerek yeni bir grup olarak gelir,
 * kod değişmez. Seçici grubun ne olduğunu bilmez, yalnızca art arda aynı grubu engeller.
 */
@JvmInline
value class SceneGroup(
    val name: String,
) {
    companion object {
        val ILKBAHAR = SceneGroup("ilkbahar")
        val YAZ = SceneGroup("yaz")
        val SONBAHAR = SceneGroup("sonbahar")
        val KIS = SceneGroup("kis")
    }
}

/**
 * Bir sahne: 5 aşama görseli olan herhangi bir görsel takımı (`hazir_asama1..5`). [id] görsel klasörünün
 * adıdır (ör. "S-IL-01"); katalog görsel hazırlama betiğiyle `manifest.json`'dan üretilir.
 */
data class Scene(
    val id: String,
    val group: SceneGroup,
)

/** Seçim kuralları; sahne türleri çoğaldıkça ayarlanabilsin diye tek yerde. */
data class SceneRules(
    /** Aynı sahne son kaç vakit içinde tekrar etmez. */
    val recentLimit: Int = DEFAULT_RECENT_LIMIT,
    /** Art arda iki vakit aynı grup (mevsim) olmaz. */
    val noSameGroupInARow: Boolean = true,
) {
    init {
        require(recentLimit >= 0) { "recentLimit negatif olamaz" }
    }

    private companion object {
        const val DEFAULT_RECENT_LIMIT = 10
    }
}

/**
 * Her vakit için sahne seçer (CLAUDE.md, "Sahne seçimi"; G-072, G-073).
 *
 * Kurallar: aynı sahne son [SceneRules.recentLimit] vakit içinde tekrar etmez; art arda iki vakit aynı grup
 * olmaz; kurallara uyan **tüm** sahneler arasından eşit olasılıkla seçilir (önce grup seçilmez). Kurallar
 * sağlanamazsa önce "son N vakit" kuralı gevşer (en uzun süredir kullanılmayan sahne), grup kuralı en son
 * gevşer. Seçici hata fırlatmaz, sahne ve grup sayısından bağımsızdır. Hangi grupların dönüşe gireceği,
 * verilen listeyle belirlenir (ör. ileride kullanıcı yalnızca bir grubu seçerse liste o gruba süzülür).
 */
class SceneSelector(
    scenes: List<Scene>,
    private val rules: SceneRules = SceneRules(),
) {
    private val scenes = scenes.distinctBy { it.id }
    private val byId = this.scenes.associateBy { it.id }

    init {
        require(this.scenes.isNotEmpty()) { "Sahne kataloğu boş olamaz" }
    }

    /** [id] katalogda var mı (kayıtlı plan hâlâ geçerli mi). */
    fun knows(id: String): Boolean = id in byId

    /**
     * Sıradaki vaktin sahnesi.
     *
     * @param history Daha önce seçilen sahnelerin kimlikleri, eskiden yeniye. Katalogda olmayan kimlikler
     *   (kaldırılan ya da dönüşten çıkarılan sahne) yok sayılır.
     */
    fun next(
        history: List<String>,
        random: Random,
    ): Scene = pick(history, following = null, random)

    /**
     * Bir günün vakitlerine sahne atar. Kayıtlı sahne korunur, yeniden seçilmez (T-305). Eksik olan
     * (ya da katalogdan kalkmış) vakit, hem önceki hem sonraki komşusuna göre kurallara uygun seçilir.
     *
     * @param slots Vakitler, kronolojik sırayla.
     * @param saved Kayıtlı atamalar (vakit → sahne kimliği).
     * @param history Bu günden **önceki** vakitlerin sahneleri, eskiden yeniye. Günün kayıtlı sahneleri
     *   burada olmamalı; sırayla eklenir.
     */
    fun <K> assign(
        slots: List<K>,
        saved: Map<K, String>,
        history: List<String>,
        random: Random,
    ): Map<K, Scene> {
        val savedScenes = slots.map { saved[it]?.let(byId::get) }
        val running = history.toMutableList()
        return slots.withIndex().associate { (i, slot) ->
            val scene = savedScenes[i] ?: pick(running, following = savedScenes.getOrNull(i + 1), random)
            running += scene.id
            slot to scene
        }
    }

    /**
     * Kademeli seçim: aday listeleri katıdan gevşeğe denenir (önce iki komşunun grubundan da kaçınan,
     * sonra yalnızca öncekinden kaçınan, en son tümü). İlk boş olmayan listede "son N vakit" dışındakilerden
     * rastgele seçilir; hepsi son N vakitteyse en uzun süredir kullanılmayan alınır (G-073). Böylece önce
     * "son N vakit" kuralı, en son grup kuralı gevşer.
     */
    private fun pick(
        history: List<String>,
        following: Scene?,
        random: Random,
    ): Scene {
        // Pencere ham geçmişin son N vakti: kalkmış sahneler de bir vakit sayılır, pencere genişlemez.
        val window = history.takeLast(rules.recentLimit)
        val recent = window.toSet()
        val lastGroup = history.lastOrNull { it in byId }?.let { byId.getValue(it).group }
        val tiers =
            if (rules.noSameGroupInARow) {
                listOf(
                    scenes.filter { it.group != lastGroup && it.group != following?.group },
                    scenes.filter { it.group != lastGroup },
                    scenes,
                )
            } else {
                listOf(scenes)
            }
        val candidates = tiers.first { it.isNotEmpty() }.filter { it != following }.ifEmpty { scenes }
        return candidates.filter { it.id !in recent }.randomOrNull(random)
            ?: candidates.minBy { window.lastIndexOf(it.id) }
    }
}
