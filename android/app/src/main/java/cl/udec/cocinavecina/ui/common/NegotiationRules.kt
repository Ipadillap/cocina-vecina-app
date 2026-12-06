package cl.udec.cocinavecina.ui.common

import kotlin.math.roundToInt

object NegotiationRules {
    const val MAX_ROUNDS = 3
    const val PRICE_STEP = 100
    const val BUYER = "BUYER"
    const val SELLER = "SELLER"

    /**
     * Ronda en curso (1..MAX_ROUNDS). El backend guarda en `rounds` cuántas contraofertas hizo quien vende:
     * parte en 0 y sube solo al contraofertar, así que la ronda actual es `rounds + 1`.
     */
    fun currentRound(rounds: Int): Int = (rounds + 1).coerceIn(1, MAX_ROUNDS)

    fun roundToStep(price: Double): Int = (price / PRICE_STEP).roundToInt() * PRICE_STEP

    fun isValidStep(price: Int): Boolean = price % PRICE_STEP == 0
}
