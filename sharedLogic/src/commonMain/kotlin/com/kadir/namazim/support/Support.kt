package com.kadir.namazim.support

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Namazım+ planları (G-137): Play'de tek abonelik ürünü, iki temel plan. Kimlikler Play Console'daki ürünle aynı
 * olmalı; fiyat burada yoktur, Play'den okunur (G-141).
 */
enum class SupportPlan(
    val basePlanId: String,
) {
    /** İptal edilene kadar her ay yenilenir. */
    MONTHLY("aylik"),

    /** Ön ödemeli (prepaid) bir ay; yenilenmez. */
    ONE_MONTH("bir-ay"),
    ;

    companion object {
        const val PRODUCT_ID = "namazim_plus"

        fun of(basePlanId: String): SupportPlan? = entries.firstOrNull { it.basePlanId == basePlanId }
    }
}

/** Bir planın Play'den gelen, biçimlendirilmiş fiyatı ("50,00 TL"). */
data class SupportOffer(
    val plan: SupportPlan,
    val price: String,
)

sealed interface SupportState {
    /** Namazım+ bu derlemede kapalı (G-228): Destek sayfasında yalnızca "Namazım+ yakında". */
    data object ComingSoon : SupportState

    data object Loading : SupportState

    /** Play'e ulaşılamadı ya da ürün bulunamadı: sakin bir satır, kırmızı ya da hata mesajı yok. */
    data object Unavailable : SupportState

    /** [supporter]: etkin bir Namazım+ satın alması var (adın yanında "+", G-138). */
    data class Ready(
        val offers: List<SupportOffer>,
        val supporter: Boolean,
    ) : SupportState
}

val SupportState.isSupporter: Boolean get() = (this as? SupportState.Ready)?.supporter == true

/**
 * Platformun satın alma deposu (Android: Play Faturalandırma, yalnızca `namazim.plus` açıkken). Bu modül
 * platform API'si içermez; ekranlar yalnızca bu arayüzü görür.
 */
interface SupportStore {
    val state: StateFlow<SupportState>

    /** Ürünleri ve satın almaları Play'den yeniden okur. */
    suspend fun refresh()

    /** Satın alma akışını başlatır; sonuç [state]'e yansır (satın alınınca teşekkür, G-139). */
    fun purchase(plan: SupportPlan)

    /** Play'in abonelik yönetimi sayfası. */
    fun manage()
}

/** Namazım+ kapalıyken (G-228): her zaman "yakında", hiçbir şey satın alınmaz. */
object ComingSoonSupportStore : SupportStore {
    private val flow = MutableStateFlow<SupportState>(SupportState.ComingSoon)
    override val state: StateFlow<SupportState> = flow.asStateFlow()

    override suspend fun refresh() = Unit

    override fun purchase(plan: SupportPlan) = Unit

    override fun manage() = Unit
}

/**
 * Play'den gelen temel plan → fiyat eşlemesinden teklifler: bilinmeyen planlar atlanır, sıra [SupportPlan]
 * sırasıdır (önce aylık). Hiç plan yoksa boş liste (çağıran "ulaşılamadı" gösterir).
 */
fun offersFrom(pricesByBasePlan: Map<String, String>): List<SupportOffer> =
    SupportPlan.entries.mapNotNull { plan -> pricesByBasePlan[plan.basePlanId]?.let { SupportOffer(plan, it) } }
