package com.example.engine

import com.example.model.MatchOutcome
import kotlin.random.Random

enum class VideoPokerPhase {
    BETTING,
    HOLDING,
    SETTLED
}

enum class VideoPokerHandRank(
    val displayName: String,
    val baseMultiplier: Int,
    val fiveCoinMultiplier: Int = baseMultiplier
) {
    ROYAL_FLUSH("Royal Flush", 250, 800),
    STRAIGHT_FLUSH("Straight Flush", 50),
    FOUR_OF_A_KIND("Four of a Kind", 25),
    FULL_HOUSE("Full House", 9),
    FLUSH("Flush", 6),
    STRAIGHT("Straight", 4),
    THREE_OF_A_KIND("Three of a Kind", 3),
    TWO_PAIR("Two Pair", 2),
    JACKS_OR_BETTER("Jacks or Better", 1),
    NOTHING("No Winning Hand", 0);

    fun payoutFor(unitBet: Int, coinMultiplier: Int): Int {
        val mult = if (coinMultiplier == 5) fiveCoinMultiplier else baseMultiplier
        return unitBet * coinMultiplier * mult
    }
}

data class VideoPokerState(
    val deck: List<PlayingCard> = emptyList(),
    val hand: List<PlayingCard> = emptyList(),
    val held: List<Boolean> = List(5) { false },
    val unitBet: Int = 10,
    val coinMultiplier: Int = 5, // 1..5 coins (5 unlocks 800x Royal Flush bonus)
    val phase: VideoPokerPhase = VideoPokerPhase.BETTING,
    val currentRank: VideoPokerHandRank = VideoPokerHandRank.NOTHING,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val lastPayout: Int = 0,
    val lastNetDelta: Int = 0,
    val statusNote: String = "Choose 1–5 coins and tap Deal.",
    val hintHoldMask: List<Boolean>? = null,
    val dealId: Int = 0,
    val drawId: Int = 0
) {
    val totalWager: Int get() = unitBet * coinMultiplier
}

data class VideoPokerStepResult(
    val state: VideoPokerState,
    val wagerDeducted: Int = 0,
    val payoutCredited: Int = 0,
    val isBigWin: Boolean = false
)

object VideoPokerEngine {

    val paytableRows: List<VideoPokerHandRank> = listOf(
        VideoPokerHandRank.ROYAL_FLUSH,
        VideoPokerHandRank.STRAIGHT_FLUSH,
        VideoPokerHandRank.FOUR_OF_A_KIND,
        VideoPokerHandRank.FULL_HOUSE,
        VideoPokerHandRank.FLUSH,
        VideoPokerHandRank.STRAIGHT,
        VideoPokerHandRank.THREE_OF_A_KIND,
        VideoPokerHandRank.TWO_PAIR,
        VideoPokerHandRank.JACKS_OR_BETTER
    )

    fun initialState(unitBet: Int = 10): VideoPokerState =
        VideoPokerState(
            unitBet = unitBet,
            coinMultiplier = 5,
            statusNote = "9/6 Jacks or Better — select bet & tap Deal."
        )

    fun setCoinMultiplier(state: VideoPokerState, coins: Int): VideoPokerState {
        if (state.phase == VideoPokerPhase.HOLDING) return state
        return state.copy(coinMultiplier = coins.coerceIn(1, 5), hintHoldMask = null)
    }

    fun setUnitBet(state: VideoPokerState, unitBet: Int): VideoPokerState {
        if (state.phase == VideoPokerPhase.HOLDING) return state
        return state.copy(unitBet = unitBet.coerceAtLeast(5), hintHoldMask = null)
    }

    fun deal(state: VideoPokerState, random: Random = Random.Default): VideoPokerStepResult {
        val deck = DeckFactory.standardDeck(1, random)
        val hand = deck.take(5)
        val remaining = deck.drop(5)
        val current = classifyHand(hand)
        val wager = state.totalWager

        val next = state.copy(
            deck = remaining,
            hand = hand,
            held = List(5) { false },
            phase = VideoPokerPhase.HOLDING,
            currentRank = current,
            outcome = MatchOutcome.ONGOING,
            lastPayout = 0,
            lastNetDelta = 0,
            hintHoldMask = null,
            dealId = state.dealId + 1,
            statusNote = if (current != VideoPokerHandRank.NOTHING) {
                "Dealt ${current.displayName}! Tap cards to HOLD, then Draw."
            } else {
                "Tap cards to HOLD, then press Draw."
            }
        )
        return VideoPokerStepResult(next, wagerDeducted = wager)
    }

    fun toggleHold(state: VideoPokerState, index: Int): VideoPokerState {
        if (state.phase != VideoPokerPhase.HOLDING || index !in 0..4) return state
        val updated = state.held.toMutableList()
        updated[index] = !updated[index]
        return state.copy(held = updated)
    }

    fun draw(state: VideoPokerState): VideoPokerStepResult {
        if (state.phase != VideoPokerPhase.HOLDING) return VideoPokerStepResult(state)
        val remaining = state.deck.toMutableList()
        val finalHand = state.hand.mapIndexed { idx, card ->
            if (state.held[idx]) card else remaining.removeAt(0)
        }
        val rank = classifyHand(finalHand)
        val payout = rank.payoutFor(state.unitBet, state.coinMultiplier)
        val wager = state.totalWager
        val net = payout - wager

        val outcome = when {
            payout > wager -> MatchOutcome.PLAYER_ONE_WIN
            payout == wager -> MatchOutcome.DRAW
            else -> MatchOutcome.PLAYER_TWO_WIN
        }

        val note = when {
            payout > wager -> "${rank.displayName}! Paid $payout chips (+$net profit)!"
            payout == wager -> "Jacks or Better! Even money returned ($payout chips)."
            else -> "No qualifying hand. Deal again for another shot!"
        }

        val next = state.copy(
            deck = remaining,
            hand = finalHand,
            phase = VideoPokerPhase.SETTLED,
            currentRank = rank,
            outcome = outcome,
            lastPayout = payout,
            lastNetDelta = net,
            hintHoldMask = null,
            drawId = state.drawId + 1,
            statusNote = note
        )
        return VideoPokerStepResult(
            state = next,
            payoutCredited = payout,
            isBigWin = rank.ordinal <= VideoPokerHandRank.FULL_HOUSE.ordinal
        )
    }

    fun classifyHand(cards: List<PlayingCard>): VideoPokerHandRank {
        if (cards.size != 5) return VideoPokerHandRank.NOTHING
        val eval = PokerHandEvaluator.evaluateFive(cards)
        return when (eval.category) {
            PokerHandCategory.ROYAL_FLUSH -> VideoPokerHandRank.ROYAL_FLUSH
            PokerHandCategory.STRAIGHT_FLUSH -> VideoPokerHandRank.STRAIGHT_FLUSH
            PokerHandCategory.FOUR_OF_A_KIND -> VideoPokerHandRank.FOUR_OF_A_KIND
            PokerHandCategory.FULL_HOUSE -> VideoPokerHandRank.FULL_HOUSE
            PokerHandCategory.FLUSH -> VideoPokerHandRank.FLUSH
            PokerHandCategory.STRAIGHT -> VideoPokerHandRank.STRAIGHT
            PokerHandCategory.THREE_OF_A_KIND -> VideoPokerHandRank.THREE_OF_A_KIND
            PokerHandCategory.TWO_PAIR -> VideoPokerHandRank.TWO_PAIR
            PokerHandCategory.ONE_PAIR -> {
                val pairVal = eval.tieBreakers.firstOrNull() ?: 0
                if (pairVal >= Rank.JACK.pokerValue) VideoPokerHandRank.JACKS_OR_BETTER
                else VideoPokerHandRank.NOTHING
            }
            PokerHandCategory.HIGH_CARD -> VideoPokerHandRank.NOTHING
        }
    }

    /**
     * Practical optimal Jacks-or-Better hold recommender for the Hint feature.
     */
    fun computeOptimalHold(hand: List<PlayingCard>): List<Boolean> {
        if (hand.size != 5) return List(5) { false }
        val rank = classifyHand(hand)

        // Pat hands: Royal, Straight Flush, Quads, Full House, Flush, Straight -> hold all 5
        if (rank in listOf(
                VideoPokerHandRank.ROYAL_FLUSH,
                VideoPokerHandRank.STRAIGHT_FLUSH,
                VideoPokerHandRank.FOUR_OF_A_KIND,
                VideoPokerHandRank.FULL_HOUSE,
                VideoPokerHandRank.FLUSH,
                VideoPokerHandRank.STRAIGHT
            )
        ) {
            return List(5) { true }
        }

        // Check 4 to a Flush
        val bySuit = hand.withIndex().groupBy { it.value.suit }
        val fourFlush = bySuit.values.firstOrNull { it.size == 4 }
        if (fourFlush != null && rank == VideoPokerHandRank.NOTHING) {
            val idxs = fourFlush.map { it.index }.toSet()
            return List(5) { it in idxs }
        }

        // Hold trips, two pair, or any pair
        val counts = hand.groupingBy { it.rank }.eachCount()
        val pairedRanks = counts.filterValues { it >= 2 }.keys
        if (pairedRanks.isNotEmpty()) {
            return hand.map { it.rank in pairedRanks }
        }

        // Otherwise hold high cards (J, Q, K, A)
        val highMask = hand.map { it.rank.pokerValue >= Rank.JACK.pokerValue }
        if (highMask.any { it }) return highMask

        return List(5) { false }
    }
}
