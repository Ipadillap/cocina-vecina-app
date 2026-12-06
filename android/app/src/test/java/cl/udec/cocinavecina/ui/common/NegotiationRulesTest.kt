package cl.udec.cocinavecina.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class NegotiationRulesTest {
    @Test
    fun currentRoundStartsAtOneAndCapsAtMax() {
        // `rounds` del backend = contraofertas hechas por quien vende (0..3).
        assertEquals(1, NegotiationRules.currentRound(0))
        assertEquals(2, NegotiationRules.currentRound(1))
        assertEquals(3, NegotiationRules.currentRound(2))
        assertEquals(3, NegotiationRules.currentRound(3))
    }
}
