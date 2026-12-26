// ÜRETİLMİŞ DOSYA: tools/gorseller/hazirla.py üretir, elle düzenlenmez.
package com.kadir.namazim.widget

import com.kadir.namazim.R

/** Sahne kimliği -> aşama 1..5 görselleri (`hazir_asamaN`). */
private val sceneImages: Map<String, IntArray> =
    mapOf(
        "S-IL-01" to
            intArrayOf(
                R.drawable.sahne_s_il_01_1,
                R.drawable.sahne_s_il_01_2,
                R.drawable.sahne_s_il_01_3,
                R.drawable.sahne_s_il_01_4,
                R.drawable.sahne_s_il_01_5,
            ),
        "S-IL-02" to
            intArrayOf(
                R.drawable.sahne_s_il_02_1,
                R.drawable.sahne_s_il_02_2,
                R.drawable.sahne_s_il_02_3,
                R.drawable.sahne_s_il_02_4,
                R.drawable.sahne_s_il_02_5,
            ),
        "S-IL-03" to
            intArrayOf(
                R.drawable.sahne_s_il_03_1,
                R.drawable.sahne_s_il_03_2,
                R.drawable.sahne_s_il_03_3,
                R.drawable.sahne_s_il_03_4,
                R.drawable.sahne_s_il_03_5,
            ),
        "S-IL-04" to
            intArrayOf(
                R.drawable.sahne_s_il_04_1,
                R.drawable.sahne_s_il_04_2,
                R.drawable.sahne_s_il_04_3,
                R.drawable.sahne_s_il_04_4,
                R.drawable.sahne_s_il_04_5,
            ),
        "S-IL-05" to
            intArrayOf(
                R.drawable.sahne_s_il_05_1,
                R.drawable.sahne_s_il_05_2,
                R.drawable.sahne_s_il_05_3,
                R.drawable.sahne_s_il_05_4,
                R.drawable.sahne_s_il_05_5,
            ),
        "S-YZ-01" to
            intArrayOf(
                R.drawable.sahne_s_yz_01_1,
                R.drawable.sahne_s_yz_01_2,
                R.drawable.sahne_s_yz_01_3,
                R.drawable.sahne_s_yz_01_4,
                R.drawable.sahne_s_yz_01_5,
            ),
        "S-YZ-02" to
            intArrayOf(
                R.drawable.sahne_s_yz_02_1,
                R.drawable.sahne_s_yz_02_2,
                R.drawable.sahne_s_yz_02_3,
                R.drawable.sahne_s_yz_02_4,
                R.drawable.sahne_s_yz_02_5,
            ),
        "S-YZ-03" to
            intArrayOf(
                R.drawable.sahne_s_yz_03_1,
                R.drawable.sahne_s_yz_03_2,
                R.drawable.sahne_s_yz_03_3,
                R.drawable.sahne_s_yz_03_4,
                R.drawable.sahne_s_yz_03_5,
            ),
        "S-SB-01" to
            intArrayOf(
                R.drawable.sahne_s_sb_01_1,
                R.drawable.sahne_s_sb_01_2,
                R.drawable.sahne_s_sb_01_3,
                R.drawable.sahne_s_sb_01_4,
                R.drawable.sahne_s_sb_01_5,
            ),
        "S-SB-02" to
            intArrayOf(
                R.drawable.sahne_s_sb_02_1,
                R.drawable.sahne_s_sb_02_2,
                R.drawable.sahne_s_sb_02_3,
                R.drawable.sahne_s_sb_02_4,
                R.drawable.sahne_s_sb_02_5,
            ),
        "S-SB-03" to
            intArrayOf(
                R.drawable.sahne_s_sb_03_1,
                R.drawable.sahne_s_sb_03_2,
                R.drawable.sahne_s_sb_03_3,
                R.drawable.sahne_s_sb_03_4,
                R.drawable.sahne_s_sb_03_5,
            ),
        "S-SB-04" to
            intArrayOf(
                R.drawable.sahne_s_sb_04_1,
                R.drawable.sahne_s_sb_04_2,
                R.drawable.sahne_s_sb_04_3,
                R.drawable.sahne_s_sb_04_4,
                R.drawable.sahne_s_sb_04_5,
            ),
        "S-KS-01" to
            intArrayOf(
                R.drawable.sahne_s_ks_01_1,
                R.drawable.sahne_s_ks_01_2,
                R.drawable.sahne_s_ks_01_3,
                R.drawable.sahne_s_ks_01_4,
                R.drawable.sahne_s_ks_01_5,
            ),
        "S-KS-02" to
            intArrayOf(
                R.drawable.sahne_s_ks_02_1,
                R.drawable.sahne_s_ks_02_2,
                R.drawable.sahne_s_ks_02_3,
                R.drawable.sahne_s_ks_02_4,
                R.drawable.sahne_s_ks_02_5,
            ),
        "S-KS-03" to
            intArrayOf(
                R.drawable.sahne_s_ks_03_1,
                R.drawable.sahne_s_ks_03_2,
                R.drawable.sahne_s_ks_03_3,
                R.drawable.sahne_s_ks_03_4,
                R.drawable.sahne_s_ks_03_5,
            ),
    )

/** [sceneId] sahnesinin [stage]. aşama görseli; bilinmeyen sahne ya da aşamada `null`. */
internal fun sceneImage(
    sceneId: String,
    stage: Int,
): Int? = sceneImages[sceneId]?.getOrNull(stage - 1)

/** Widget seçicideki önizleme ve sahnesi bilinmeyen durumlar için sakin görünüm. */
internal val fallbackSceneImage: Int = R.drawable.widget_onizleme
