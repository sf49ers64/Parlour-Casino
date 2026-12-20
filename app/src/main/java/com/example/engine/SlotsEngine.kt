package com.example.engine

import com.example.model.MatchOutcome
import kotlin.random.Random

enum class SlotSymbol(
    val displayName: String,
    val badgeText: String,
    val tripleMultiplier: Int,
    val weight: Int
) {
    SEVEN("Lucky 777", "7", 50, 2),
    DIAMOND("Crown Diamond", "◆", 25, 3),
    BELL("Brass Bell", "🔔", 15, 5),
    BAR("Gold Bar", "BAR", 10, 6),
    CLOVER("Parlour Clover", "♣", 7, 8),
    CHERRY("Ruby Cherry", "🍒", 5, 10)
}

data class SlotsState(
    val reels: List<SlotSymbol> = listOf(SlotSymbol.SEVEN, SlotSymbol.DIAMOND, SlotSymbol.BELL),
    val reelStopIndices: List<Int> = listOf(0, 1, 2),
    val spinId: Int = 0,
    val wager: Int = 25,
    val isSpinning: Boolean = false,
    val lastWinLabel: String = "",
    val lastPayout: Int = 0,
    val lastNetDelta: Int = 0,
    val spinCount: Int = 0,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Select your wager and pull the brass lever!",
    val hintText: String? = null
)

data class SlotsSpinResult(
    val reels: List<SlotSymbol>,
    val stopIndices: List<Int>,
    val payout: Int,
    val netDelta: Int,
    val winLabel: String,
    val outcome: MatchOutcome,
    val isJackpot: Boolean,
    val statusNote: String
)

object SlotsEngine {

    /**
     * Circular 12-stop visual drum strip used for smooth vertical reel rotation.
     */
    val VISUAL_REEL_STRIP: List<SlotSymbol> = listOf(
        SlotSymbol.SEVEN,
        SlotSymbol.CHERRY,
        SlotSymbol.CLOVER,
        SlotSymbol.BAR,
        SlotSymbol.CHERRY,
        SlotSymbol.BELL,
        SlotSymbol.CLOVER,
        SlotSymbol.DIAMOND,
        SlotSymbol.CHERRY,
        SlotSymbol.BAR,
        SlotSymbol.CLOVER,
        SlotSymbol.BELL
    )

    private val weightedStrip: List<SlotSymbol> = buildList {
        SlotSymbol.entries.forEach { sym ->
            repeat(sym.weight) { add(sym) }
        }
    }

    fun initialState(defaultWager: Int = 25): SlotsState =
        SlotsState(
            reels = listOf(SlotSymbol.SEVEN, SlotSymbol.DIAMOND, SlotSymbol.BELL),
            reelStopIndices = listOf(
                visualIndexFor(SlotSymbol.SEVEN, 0),
                visualIndexFor(SlotSymbol.DIAMOND, 1),
                visualIndexFor(SlotSymbol.BELL, 2)
            ),
            wager = defaultWager,
            statusNote = "Three-Reel Brass Bandit — pull the lever to spin!"
        )

    fun visualIndexFor(symbol: SlotSymbol, salt: Int = 0): Int {
        val matches = VISUAL_REEL_STRIP.indices.filter { VISUAL_REEL_STRIP[it] == symbol }
        return if (matches.isEmpty()) 0 else matches[salt.mod(matches.size)]
    }

    fun spinReels(wager: Int, random: Random = Random.Default): SlotsSpinResult {
        val reels = List(3) { weightedStrip[random.nextInt(weightedStrip.size)] }
        val indices = reels.mapIndexed { i, sym -> visualIndexFor(sym, random.nextInt(12) + i) }
        return evaluateSpin(reels, wager, indices)
    }

    fun evaluateSpin(
        reels: List<SlotSymbol>,
        wager: Int,
        stopIndices: List<Int> = reels.mapIndexed { i, sym -> visualIndexFor(sym, i) }
    ): SlotsSpinResult {
        require(reels.size == 3)
        val (a, b, c) = reels
        val cherries = reels.count { it == SlotSymbol.CHERRY }

        val (mult, label, jackpot) = when {
            a == b && b == c -> Triple(a.tripleMultiplier, "Triple ${a.displayName} (${a.tripleMultiplier}×)", a == SlotSymbol.SEVEN || a == SlotSymbol.DIAMOND)
            cherries == 2 -> Triple(2, "Double Cherries (2×)", false)
            cherries == 1 -> Triple(1, "Cherry Return (1×)", false)
            else -> Triple(0, "No Match", false)
        }

        val payout = wager * mult
        val net = payout - wager
        val outcome = when {
            net > 0 -> MatchOutcome.PLAYER_ONE_WIN
            net == 0 -> MatchOutcome.DRAW
            else -> MatchOutcome.PLAYER_TWO_WIN
        }

        val note = when {
            jackpot -> "JACKPOT! $label pays $payout chips (+$net)!"
            net > 0 -> "$label! Won $payout chips (+$net profit)."
            net == 0 -> "Single Cherry — your $wager-chip wager is returned!"
            else -> "Reels stop dry — pull again for the Triple 777!"
        }

        return SlotsSpinResult(
            reels = reels,
            stopIndices = stopIndices,
            payout = payout,
            netDelta = net,
            winLabel = label,
            outcome = outcome,
            isJackpot = jackpot,
            statusNote = note
        )
    }

    fun computeHint(): String =
        "Parlour Tip: Even 1 or 2 Cherries return 1×–2× your wager, while Triple 777 awards the 50× grand jackpot."
}
