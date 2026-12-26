package com.example.engine

import com.example.model.MatchOutcome
import kotlin.random.Random

enum class BaccaratBetSide(val label: String, val payoutLabel: String) {
    PLAYER("Player", "1:1"),
    BANKER("Banker", "0.95:1"),
    TIE("Tie", "8:1")
}

enum class BaccaratWinner(val shortCode: String, val label: String) {
    PLAYER("P", "Player"),
    BANKER("B", "Banker"),
    TIE("T", "Tie")
}

data class BaccaratState(
    val shoe: List<PlayingCard>,
    val playerCards: List<PlayingCard> = emptyList(),
    val bankerCards: List<PlayingCard> = emptyList(),
    val selectedSide: BaccaratBetSide = BaccaratBetSide.BANKER,
    val wager: Int = 25,
    val isDealing: Boolean = false,
    val lastWinner: BaccaratWinner? = null,
    val beadRoad: List<BaccaratWinner> = emptyList(),
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val lastPayout: Int = 0,
    val lastNetDelta: Int = 0,
    val statusNote: String = "Back Player, Banker, or Tie and tap Deal.",
    val hintText: String? = null,
    val roundId: Int = 0,
    /** Increments every time the 8-deck shoe is reshuffled; drives the table shuffle animation. */
    val shuffleId: Int = 0
) {
    val playerScore: Int get() = BaccaratEngine.handValue(playerCards)
    val bankerScore: Int get() = BaccaratEngine.handValue(bankerCards)
}

data class BaccaratRoundResult(
    val state: BaccaratState,
    val wagerDeducted: Int,
    val payoutCredited: Int,
    val isNaturalOrTieHit: Boolean
)

object BaccaratEngine {

    fun handValue(cards: List<PlayingCard>): Int =
        cards.sumOf { it.rank.baccaratValue } % 10

    fun initialState(defaultWager: Int = 25, random: Random = Random.Default): BaccaratState =
        BaccaratState(
            shoe = DeckFactory.standardDeck(8, random),
            wager = defaultWager,
            statusNote = "Choose Player, Banker, or Tie and tap Deal."
        )

    fun dealRound(
        state: BaccaratState,
        betSide: BaccaratBetSide,
        wager: Int,
        random: Random = Random.Default
    ): BaccaratRoundResult {
        val reshuffle = state.shoe.size < 16
        val shoe = (if (reshuffle) DeckFactory.standardDeck(8, random) else state.shoe).toMutableList()

        val pCards = mutableListOf(shoe.removeAt(0), shoe.removeAt(0))
        val bCards = mutableListOf(shoe.removeAt(0), shoe.removeAt(0))

        val pInitial = handValue(pCards)
        val bInitial = handValue(bCards)
        val isNatural = pInitial >= 8 || bInitial >= 8

        if (!isNatural) {
            var playerThirdCardVal: Int? = null
            if (pInitial <= 5) {
                val third = shoe.removeAt(0)
                pCards.add(third)
                playerThirdCardVal = third.rank.baccaratValue
            }

            val bankerDraws = if (playerThirdCardVal == null) {
                // Player stood on 6 or 7 -> Banker draws on 0..5
                bInitial <= 5
            } else {
                // Official Punto Banco Banker Third-Card Tableau
                when (bInitial) {
                    0, 1, 2 -> true
                    3 -> playerThirdCardVal != 8
                    4 -> playerThirdCardVal in 2..7
                    5 -> playerThirdCardVal in 4..7
                    6 -> playerThirdCardVal in 6..7
                    else -> false
                }
            }
            if (bankerDraws) {
                bCards.add(shoe.removeAt(0))
            }
        }

        val pFinal = handValue(pCards)
        val bFinal = handValue(bCards)
        val winner = when {
            pFinal > bFinal -> BaccaratWinner.PLAYER
            bFinal > pFinal -> BaccaratWinner.BANKER
            else -> BaccaratWinner.TIE
        }

        val payout: Int = when (winner) {
            BaccaratWinner.PLAYER -> if (betSide == BaccaratBetSide.PLAYER) wager * 2 else 0
            BaccaratWinner.BANKER -> if (betSide == BaccaratBetSide.BANKER) wager + ((wager * 95) / 100) else 0
            BaccaratWinner.TIE -> when (betSide) {
                BaccaratBetSide.TIE -> wager * 9 // 8:1 net + stake
                else -> wager // Push on Tie for Player/Banker bets
            }
        }

        val net = payout - wager
        val outcome = when {
            net > 0 -> MatchOutcome.PLAYER_ONE_WIN
            net == 0 -> MatchOutcome.DRAW
            else -> MatchOutcome.PLAYER_TWO_WIN
        }

        val naturalTag = if (isNatural) "Natural " else ""
        val note = when {
            winner == BaccaratWinner.TIE && betSide == BaccaratBetSide.TIE ->
                "Tie at $pFinal! 8:1 salon payout (+$net chips)!"
            winner == BaccaratWinner.TIE ->
                "Tie at $pFinal! Your ${betSide.label} bet pushes."
            net > 0 ->
                "$naturalTag${winner.label} wins $pFinal–$bFinal! You win +$net chips."
            else ->
                "$naturalTag${winner.label} takes it ($pFinal vs $bFinal)."
        }

        val next = state.copy(
            shoe = shoe,
            playerCards = pCards,
            bankerCards = bCards,
            selectedSide = betSide,
            wager = wager,
            isDealing = false,
            lastWinner = winner,
            beadRoad = (listOf(winner) + state.beadRoad).take(18),
            outcome = outcome,
            lastPayout = payout,
            lastNetDelta = net,
            hintText = null,
            statusNote = note,
            roundId = state.roundId + 1,
            shuffleId = if (reshuffle) state.shuffleId + 1 else state.shuffleId
        )
        return BaccaratRoundResult(
            state = next,
            wagerDeducted = wager,
            payoutCredited = payout,
            isNaturalOrTieHit = (winner == BaccaratWinner.TIE && betSide == BaccaratBetSide.TIE) || (isNatural && net > 0)
        )
    }

    fun computeHint(): String =
        "Salon Odds: Banker carries the lowest house edge (1.06%), Player is close behind (1.24%), and Tie is a high-payout 8:1 flyer."
}
