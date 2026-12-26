package com.kadir.namazim.support

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SupportTest {
    @Test
    fun tekliflerPlanSirasiylaBilinmeyenAtlanir() {
        val offers = offersFrom(mapOf("bir-ay" to "50,00 TL", "yillik" to "500 TL", "aylik" to "50,00 TL"))
        assertEquals(listOf(SupportPlan.MONTHLY, SupportPlan.ONE_MONTH), offers.map { it.plan })
        assertTrue(offersFrom(emptyMap()).isEmpty())
    }

    @Test
    fun planKimligindenPlan() {
        assertEquals(SupportPlan.ONE_MONTH, SupportPlan.of("bir-ay"))
        assertEquals(null, SupportPlan.of("yillik"))
    }

    @Test
    fun kapaliDepoHepYakindaVeDestekciDegil() {
        val state = ComingSoonSupportStore.state.value
        assertEquals(SupportState.ComingSoon, state)
        assertFalse(state.isSupporter)
        assertTrue(SupportState.Ready(emptyList(), supporter = true).isSupporter)
    }
}
