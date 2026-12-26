// ÜRETİLMİŞ DOSYA: tools/gorseller/hazirla.py üretir, elle düzenlenmez.
package com.kadir.namazim.scene

/** Uygulamadaki sahneler (assets-src/Namazim/katmanlar/manifest.json). */
object SceneCatalog {
    val scenes: List<Scene> =
        listOf(
            Scene("S-IL-01", SceneGroup.ILKBAHAR),
            Scene("S-IL-02", SceneGroup.ILKBAHAR),
            Scene("S-IL-03", SceneGroup.ILKBAHAR),
            Scene("S-IL-04", SceneGroup.ILKBAHAR),
            Scene("S-IL-05", SceneGroup.ILKBAHAR),
            Scene("S-YZ-01", SceneGroup.YAZ),
            Scene("S-YZ-02", SceneGroup.YAZ),
            Scene("S-YZ-03", SceneGroup.YAZ),
            Scene("S-SB-01", SceneGroup.SONBAHAR),
            Scene("S-SB-02", SceneGroup.SONBAHAR),
            Scene("S-SB-03", SceneGroup.SONBAHAR),
            Scene("S-SB-04", SceneGroup.SONBAHAR),
            Scene("S-KS-01", SceneGroup.KIS),
            Scene("S-KS-02", SceneGroup.KIS),
            Scene("S-KS-03", SceneGroup.KIS),
        )
}
