package com.example.engine

import com.example.model.MatchOutcome
import kotlin.random.Random

enum class RoulettePocketColor { GREEN, RED, BLACK }

enum class RouletteVariant(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val pocketCountLabel: String
) {
    EUROPEAN("european", "European", "European (0)", "37 Pockets · Single Zero"),
    AMERICAN("american", "American", "American (0 & 00)", "38 Pockets · Double Zero");

    companion object {
        fun fromId(id: String): RouletteVariant = entries.find { it.id == id } ?: EUROPEAN
    }
}

sealed interface RouletteBetSpot {
    val label: String
    val payoutMultiplier: Int // Net win multiplier (e.g. 1:1 returns 2x total, 35:1 returns 36x total)
    fun matches(number: Int): Boolean

    data object Red : RouletteBetSpot {
        override val label = "RED"
        override val payoutMultiplier = 1
        override fun matches(number: Int) = number in RouletteEngine.RED_NUMBERS
    }

    data object Black : RouletteBetSpot {
        override val label = "BLACK"
        override val payoutMultiplier = 1
        override fun matches(number: Int) = number in 1..36 && number !in RouletteEngine.RED_NUMBERS
    }

    data object Even : RouletteBetSpot {
        override val label = "EVEN"
        override val payoutMultiplier = 1
        override fun matches(number: Int) = number in 1..36 && number % 2 == 0
    }

    data object Odd : RouletteBetSpot {
        override val label = "ODD"
        override val payoutMultiplier = 1
        override fun matches(number: Int) = number in 1..36 && number % 2 == 1
    }

    data object Low : RouletteBetSpot {
        override val label = "1–18"
        override val payoutMultiplier = 1
        override fun matches(number: Int) = number in 1..18
    }

    data object High : RouletteBetSpot {
        override val label = "19–36"
        override val payoutMultiplier = 1
        override fun matches(number: Int) = number in 19..36
    }

    data object Dozen1 : RouletteBetSpot {
        override val label = "1st 12"
        override val payoutMultiplier = 2
        override fun matches(number: Int) = number in 1..12
    }

    data object Dozen2 : RouletteBetSpot {
        override val label = "2nd 12"
        override val payoutMultiplier = 2
        override fun matches(number: Int) = number in 13..24
    }

    data object Dozen3 : RouletteBetSpot {
        override val label = "3rd 12"
        override val payoutMultiplier = 2
        override fun matches(number: Int) = number in 25..36
    }

    data class Straight(val number: Int) : RouletteBetSpot {
        override val label: String get() = RouletteEngine.pocketLabel(number)
        override val payoutMultiplier = 35
        override fun matches(number: Int) = number == this.number
    }
}

data class RouletteState(
    val variant: RouletteVariant = RouletteVariant.EUROPEAN,
    val bets: Map<RouletteBetSpot, Int> = emptyMap(),
    val previousBets: Map<RouletteBetSpot, Int> = emptyMap(),
    val selectedChip: Int = 25,
    val isSpinning: Boolean = false,
    val lastWinningNumber: Int? = null,
    val wheelRotationDeg: Float = 0f,
    val ballRotationDeg: Float = 0f,
    val history: List<Int> = emptyList(),
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val lastPayout: Int = 0,
    val lastNetDelta: Int = 0,
    val statusNote: String = "Tap any felt spot or number to stack chips, then Spin.",
    val hintText: String? = null
) {
    val totalBet: Int get() = bets.values.sum()
    val outsideBetTotal: Int get() = bets.filterKeys { it !is RouletteBetSpot.Straight }.values.sum()
    val insideBetTotal: Int get() = bets.filterKeys { it is RouletteBetSpot.Straight }.values.sum()
}

data class RouletteSpinResolution(
    val winningNumber: Int,
    val totalReturned: Int,
    val netDelta: Int,
    val isStraightUpHit: Boolean,
    val outcome: MatchOutcome,
    val statusNote: String
)

object RouletteEngine {

    const val DOUBLE_ZERO = 37

    // Official European Single-Zero wheel sequence clockwise (37 pockets)
    val EUROPEAN_WHEEL_ORDER: List<Int> = listOf(
        0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10,
        5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26
    )

    // Official American Double-Zero wheel sequence clockwise (38 pockets; 37 represents "00")
    val AMERICAN_WHEEL_ORDER: List<Int> = listOf(
        0, 28, 9, 26, 30, 11, 7, 20, 32, 17, 5, 22, 34, 15, 3, 24, 36, 13, 1,
        DOUBLE_ZERO, 27, 10, 25, 29, 12, 8, 19, 31, 18, 6, 21, 33, 16, 4, 23, 35, 14, 2
    )

    // Alias preserved for compatibility
    val WHEEL_ORDER: List<Int> get() = EUROPEAN_WHEEL_ORDER

    val RED_NUMBERS: Set<Int> = setOf(
        1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36
    )

    fun wheelOrder(variant: RouletteVariant): List<Int> = when (variant) {
        RouletteVariant.EUROPEAN -> EUROPEAN_WHEEL_ORDER
        RouletteVariant.AMERICAN -> AMERICAN_WHEEL_ORDER
    }

    fun pocketLabel(number: Int): String = if (number == DOUBLE_ZERO) "00" else number.toString()

    fun pocketColor(number: Int): RoulettePocketColor = when {
        number == 0 || number == DOUBLE_ZERO -> RoulettePocketColor.GREEN
        number in RED_NUMBERS -> RoulettePocketColor.RED
        else -> RoulettePocketColor.BLACK
    }

    fun initialState(
        defaultChip: Int = 25,
        variant: RouletteVariant = RouletteVariant.EUROPEAN
    ): RouletteState = RouletteState(
        variant = variant,
        selectedChip = defaultChip,
        statusNote = "${variant.shortLabel} wheel ready — place your chips and tap Spin."
    )

    fun switchVariant(state: RouletteState, variant: RouletteVariant): Pair<RouletteState, Int> {
        if (state.isSpinning || state.variant == variant) return state to 0
        var refunded = 0
        val nextBets = if (variant == RouletteVariant.EUROPEAN) {
            val doubleZeroSpot = RouletteBetSpot.Straight(DOUBLE_ZERO)
            refunded = state.bets[doubleZeroSpot] ?: 0
            state.bets - doubleZeroSpot
        } else {
            state.bets
        }
        val nextPrev = if (variant == RouletteVariant.EUROPEAN) {
            state.previousBets - RouletteBetSpot.Straight(DOUBLE_ZERO)
        } else {
            state.previousBets
        }
        val nextHistory = if (variant == RouletteVariant.EUROPEAN) {
            state.history.filter { it != DOUBLE_ZERO }
        } else {
            state.history
        }
        val next = state.copy(
            variant = variant,
            bets = nextBets,
            previousBets = nextPrev,
            history = nextHistory,
            lastWinningNumber = if (variant == RouletteVariant.EUROPEAN && state.lastWinningNumber == DOUBLE_ZERO) null else state.lastWinningNumber,
            wheelRotationDeg = 0f,
            ballRotationDeg = 0f,
            hintText = null,
            statusNote = "Switched to ${variant.shortLabel} (${variant.pocketCountLabel})."
        )
        return next to refunded
    }

    fun placeBet(state: RouletteState, spot: RouletteBetSpot, amount: Int): RouletteState {
        if (state.isSpinning || amount <= 0) return state
        if (state.variant == RouletteVariant.EUROPEAN && spot == RouletteBetSpot.Straight(DOUBLE_ZERO)) {
            return state
        }
        val updated = state.bets.toMutableMap()
        updated[spot] = (updated[spot] ?: 0) + amount
        return state.copy(
            bets = updated,
            outcome = MatchOutcome.ONGOING,
            hintText = null,
            statusNote = "Stacked ${updated[spot]} on ${spot.label}. Total bet: ${updated.values.sum()} chips."
        )
    }

    fun clearBets(state: RouletteState): Pair<RouletteState, Int> {
        if (state.isSpinning) return state to 0
        val refunded = state.totalBet
        return state.copy(
            bets = emptyMap(),
            statusNote = "Table cleared. Place your chips to spin."
        ) to refunded
    }

    fun resolveSpin(bets: Map<RouletteBetSpot, Int>, winningNumber: Int): RouletteSpinResolution {
        val totalWager = bets.values.sum()
        var returned = 0
        var straightHit = false

        bets.forEach { (spot, wager) ->
            if (spot.matches(winningNumber)) {
                returned += wager * (spot.payoutMultiplier + 1)
                if (spot is RouletteBetSpot.Straight) straightHit = true
            }
        }

        val net = returned - totalWager
        val label = pocketLabel(winningNumber)
        val colorName = when (pocketColor(winningNumber)) {
            RoulettePocketColor.GREEN -> if (winningNumber == DOUBLE_ZERO) "Green Double-Zero" else "Green Zero"
            RoulettePocketColor.RED -> "Red"
            RoulettePocketColor.BLACK -> "Black"
        }

        val outcome = when {
            net > 0 -> MatchOutcome.PLAYER_ONE_WIN
            net == 0 && totalWager > 0 -> MatchOutcome.DRAW
            else -> MatchOutcome.PLAYER_TWO_WIN
        }

        val note = when {
            straightHit -> "Bullseye! $label $colorName hits 35:1 (+$net chips)!"
            net > 0 -> "$label $colorName! Paid $returned chips (+$net profit)."
            net == 0 && returned > 0 -> "$label $colorName — broke even ($returned returned)."
            else -> "Ball settles on $label $colorName. Place chips for next spin."
        }

        return RouletteSpinResolution(
            winningNumber = winningNumber,
            totalReturned = returned,
            netDelta = net,
            isStraightUpHit = straightHit,
            outcome = outcome,
            statusNote = note
        )
    }

    fun pickRandomPocket(
        variant: RouletteVariant = RouletteVariant.EUROPEAN,
        random: Random = Random.Default
    ): Int {
        val order = wheelOrder(variant)
        return order[random.nextInt(order.size)]
    }

    /**
     * Computes target clockwise wheel rotation so the winning pocket lands cleanly under the 12 o'clock brass pointer.
     */
    fun targetAngleForPocket(
        currentRotation: Float,
        winningNumber: Int,
        variant: RouletteVariant = RouletteVariant.EUROPEAN
    ): Float {
        val order = wheelOrder(variant)
        val index = order.indexOf(winningNumber).coerceAtLeast(0)
        val sliceDeg = 360f / order.size
        val pocketAngle = index * sliceDeg
        val desiredMod = ((360f - pocketAngle) % 360f + 360f) % 360f
        val currentMod = ((currentRotation % 360f) + 360f) % 360f
        val delta = ((desiredMod - currentMod) + 360f) % 360f
        return currentRotation + (360f * 4f) + delta
    }

    fun computeHint(state: RouletteState): String {
        val recent = state.history.take(6)
        val reds = recent.count { pocketColor(it) == RoulettePocketColor.RED }
        val blacks = recent.count { pocketColor(it) == RoulettePocketColor.BLACK }
        val edgeTip = if (state.variant == RouletteVariant.EUROPEAN) {
            "European Single-Zero gives a 2.70% house edge."
        } else {
            "American Double-Zero adds 00 (5.26% edge) — you can switch wheels anytime!"
        }
        return when {
            state.totalBet == 0 -> "$edgeTip Try pairing an Outside bet (Red/Black) with a Straight-Up lucky number."
            reds >= 4 -> "Red has landed $reds of the last ${recent.size} spins — every spin remains independent. $edgeTip"
            blacks >= 4 -> "Black has landed $blacks of the last ${recent.size} spins. $edgeTip"
            else -> "Layout set (${state.totalBet} chips across ${state.bets.size} spot${if (state.bets.size == 1) "" else "s"}). Tap Spin Wheel!"
        }
    }
}
