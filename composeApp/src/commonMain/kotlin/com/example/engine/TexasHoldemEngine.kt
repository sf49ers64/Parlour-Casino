package com.example.engine

import com.example.model.Difficulty
import com.example.model.MatchOutcome
import com.example.model.RivalId
import kotlin.random.Random

enum class HoldemStreet(val label: String) {
    READY("Ready to Deal"),
    PRE_FLOP("Pre-Flop"),
    FLOP("The Flop"),
    TURN("The Turn"),
    RIVER("The River"),
    SHOWDOWN("Showdown")
}

data class TexasHoldemState(
    val deck: List<PlayingCard> = emptyList(),
    val playerCards: List<PlayingCard> = emptyList(),
    val rivalCards: List<PlayingCard> = emptyList(),
    val communityCards: List<PlayingCard> = emptyList(),
    val street: HoldemStreet = HoldemStreet.READY,
    val pot: Int = 0,
    val blindUnit: Int = 20,
    val playerStreetBet: Int = 0,
    val rivalStreetBet: Int = 0,
    val playerTotalCommitted: Int = 0,
    val rivalStack: Int = 1200,
    val isPlayerTurn: Boolean = true,
    val playerActedThisStreet: Boolean = false,
    val rivalActedThisStreet: Boolean = false,
    val revealRivalCards: Boolean = false,
    val playerEval: EvaluatedPokerHand? = null,
    val rivalEval: EvaluatedPokerHand? = null,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val lastNetDelta: Int = 0,
    val statusNote: String = "Tap Deal Hand to post the parlour blinds.",
    val hintText: String? = null,
    val handId: Int = 0
) {
    val toCall: Int get() = (rivalStreetBet - playerStreetBet).coerceAtLeast(0)
    val minRaiseAmount: Int get() = (blindUnit * 2).coerceAtLeast(toCall + blindUnit)
    val isHandLive: Boolean get() = street != HoldemStreet.READY && street != HoldemStreet.SHOWDOWN && outcome == MatchOutcome.ONGOING
}

data class HoldemActionResult(
    val state: TexasHoldemState,
    val chipsDeductedFromPlayer: Int = 0,
    val chipsCreditedToPlayer: Int = 0,
    val cardsDealtCount: Int = 0
)

object TexasHoldemEngine {

    fun initialState(blindUnit: Int = 20): TexasHoldemState =
        TexasHoldemState(
            blindUnit = blindUnit,
            rivalStack = (blindUnit * 60).coerceAtLeast(1000),
            statusNote = "Tap Deal Hand to post the ${blindUnit}/${blindUnit * 2} parlour blinds."
        )

    fun dealNewHand(
        blindUnit: Int,
        playerBankroll: Int,
        previousRivalStack: Int,
        previousHandId: Int = 0,
        random: Random = Random.Default
    ): HoldemActionResult {
        val deck = DeckFactory.standardDeck(1, random).toMutableList()
        val pCards = listOf(deck.removeAt(0), deck.removeAt(0))
        val rCards = listOf(deck.removeAt(0), deck.removeAt(0))

        val smallBlind = blindUnit.coerceAtMost(playerBankroll.coerceAtLeast(10))
        val bigBlind = (blindUnit * 2)
        val rivalStartStack = if (previousRivalStack < bigBlind * 5) (blindUnit * 60).coerceAtLeast(1000) else previousRivalStack
        val actualRivalPost = bigBlind.coerceAtMost(rivalStartStack)

        val state = TexasHoldemState(
            deck = deck,
            playerCards = pCards,
            rivalCards = rCards,
            communityCards = emptyList(),
            street = HoldemStreet.PRE_FLOP,
            pot = smallBlind + actualRivalPost,
            blindUnit = blindUnit,
            playerStreetBet = smallBlind,
            rivalStreetBet = actualRivalPost,
            playerTotalCommitted = smallBlind,
            rivalStack = rivalStartStack - actualRivalPost,
            isPlayerTurn = true,
            playerActedThisStreet = false,
            rivalActedThisStreet = false,
            revealRivalCards = false,
            outcome = MatchOutcome.ONGOING,
            statusNote = "Pre-Flop: You posted $smallBlind SB. Call ${(actualRivalPost - smallBlind).coerceAtLeast(0)}, Raise, or Fold.",
            handId = previousHandId + 1
        )
        return HoldemActionResult(state, chipsDeductedFromPlayer = smallBlind, cardsDealtCount = 4)
    }

    fun playerCheckOrCall(state: TexasHoldemState, playerBankroll: Int): HoldemActionResult {
        if (!state.isHandLive || !state.isPlayerTurn) return HoldemActionResult(state)
        val callCost = state.toCall.coerceAtMost(playerBankroll)
        val updated = state.copy(
            pot = state.pot + callCost,
            playerStreetBet = state.playerStreetBet + callCost,
            playerTotalCommitted = state.playerTotalCommitted + callCost,
            playerActedThisStreet = true,
            hintText = null
        )

        val bothMatched = updated.playerStreetBet == updated.rivalStreetBet || callCost == playerBankroll
        val readyNextStreet = bothMatched && updated.rivalActedThisStreet
        return if (readyNextStreet) {
            advanceStreet(updated).copy(chipsDeductedFromPlayer = callCost)
        } else {
            val note = if (callCost == 0) "You check. Waiting on rival..." else "You call $callCost chips."
            HoldemActionResult(
                state = updated.copy(isPlayerTurn = false, statusNote = note),
                chipsDeductedFromPlayer = callCost
            )
        }
    }

    fun playerBetOrRaise(state: TexasHoldemState, extraRaise: Int, playerBankroll: Int): HoldemActionResult {
        if (!state.isHandLive || !state.isPlayerTurn) return HoldemActionResult(state)
        val desiredAdd = (state.toCall + extraRaise).coerceAtLeast(state.blindUnit)
        val actualAdd = desiredAdd.coerceAtMost(playerBankroll)
        if (actualAdd <= 0) return playerCheckOrCall(state, playerBankroll)

        val isRaise = state.toCall > 0
        val updated = state.copy(
            pot = state.pot + actualAdd,
            playerStreetBet = state.playerStreetBet + actualAdd,
            playerTotalCommitted = state.playerTotalCommitted + actualAdd,
            isPlayerTurn = false,
            playerActedThisStreet = true,
            rivalActedThisStreet = false,
            hintText = null,
            statusNote = if (isRaise) "You raise by $actualAdd chips!" else "You bet $actualAdd chips!"
        )
        return HoldemActionResult(updated, chipsDeductedFromPlayer = actualAdd)
    }

    fun playerFold(state: TexasHoldemState): HoldemActionResult {
        if (!state.isHandLive) return HoldemActionResult(state)
        val settled = state.copy(
            street = HoldemStreet.SHOWDOWN,
            isPlayerTurn = false,
            revealRivalCards = false,
            rivalStack = state.rivalStack + state.pot,
            outcome = MatchOutcome.PLAYER_TWO_WIN,
            lastNetDelta = -state.playerTotalCommitted,
            hintText = null,
            statusNote = "You folded. Rival collects the ${state.pot}-chip pot."
        )
        return HoldemActionResult(settled)
    }

    fun executeRivalDecision(
        state: TexasHoldemState,
        rival: RivalId,
        difficulty: Difficulty,
        random: Random = Random.Default
    ): HoldemActionResult {
        if (!state.isHandLive || state.isPlayerTurn) return HoldemActionResult(state)

        val rivalToCall = (state.playerStreetBet - state.rivalStreetBet).coerceAtLeast(0)
        val strength = estimateRivalStrength(state.rivalCards, state.communityCards)

        // Rival style modifiers
        val aggression = when (rival) {
            RivalId.CAPTAIN -> 0.14f
            RivalId.DUCHESS -> 0.08f
            RivalId.PROFESSOR -> 0.04f
        } + when (difficulty) {
            Difficulty.NOVICE -> -0.05f
            Difficulty.CLUB -> 0.02f
            Difficulty.MASTER -> 0.07f
        }

        val bluffRoll = random.nextFloat()
        val effectiveStrength = (strength + aggression + if (bluffRoll < 0.14f) 0.22f else 0f).coerceIn(0f, 1f)

        // Fold threshold when facing a bet
        val potOddsFactor = if (rivalToCall > 0) rivalToCall.toFloat() / (state.pot + rivalToCall).coerceAtLeast(1) else 0f
        if (rivalToCall > 0 && effectiveStrength < potOddsFactor * 0.92f && random.nextFloat() > 0.18f) {
            // Rival folds!
            val net = state.pot - state.playerTotalCommitted
            val won = state.copy(
                street = HoldemStreet.SHOWDOWN,
                isPlayerTurn = false,
                revealRivalCards = false,
                outcome = MatchOutcome.PLAYER_ONE_WIN,
                lastNetDelta = net,
                statusNote = "${rival.displayName} folds! You win the ${state.pot}-chip pot!"
            )
            return HoldemActionResult(won, chipsCreditedToPlayer = state.pot)
        }

        // Consider raising/betting
        val canRaise = state.rivalStack > rivalToCall + state.blindUnit && state.rivalStreetBet < state.blindUnit * 10
        val wantsRaise = canRaise && (
            (rivalToCall == 0 && effectiveStrength > 0.56f) ||
                (rivalToCall > 0 && effectiveStrength > 0.76f)
            )

        if (wantsRaise) {
            val raiseExtra = (state.blindUnit * if (effectiveStrength > 0.85f) 3 else 2)
                .coerceAtMost(state.rivalStack - rivalToCall)
            val totalAdd = rivalToCall + raiseExtra
            val next = state.copy(
                pot = state.pot + totalAdd,
                rivalStreetBet = state.rivalStreetBet + totalAdd,
                rivalStack = state.rivalStack - totalAdd,
                isPlayerTurn = true,
                rivalActedThisStreet = true,
                playerActedThisStreet = false,
                statusNote = if (rivalToCall == 0) {
                    "${rival.displayName} bets $raiseExtra chips."
                } else {
                    "${rival.displayName} raises to ${state.rivalStreetBet + totalAdd}!"
                }
            )
            return HoldemActionResult(next)
        }

        // Otherwise check or call
        val actualCall = rivalToCall.coerceAtMost(state.rivalStack)
        val afterCall = state.copy(
            pot = state.pot + actualCall,
            rivalStreetBet = state.rivalStreetBet + actualCall,
            rivalStack = state.rivalStack - actualCall,
            rivalActedThisStreet = true
        )

        return if (afterCall.playerActedThisStreet) {
            advanceStreet(afterCall)
        } else {
            val msg = if (actualCall == 0) "${rival.displayName} checks." else "${rival.displayName} calls $actualCall."
            HoldemActionResult(afterCall.copy(isPlayerTurn = true, statusNote = "$msg Your turn."))
        }
    }

    private fun advanceStreet(state: TexasHoldemState): HoldemActionResult {
        val deck = state.deck.toMutableList()
        return when (state.street) {
            HoldemStreet.PRE_FLOP -> {
                val flop = listOf(deck.removeAt(0), deck.removeAt(0), deck.removeAt(0))
                val eval = PokerHandEvaluator.evaluateBest(state.playerCards + flop)
                HoldemActionResult(
                    state = state.copy(
                        deck = deck,
                        communityCards = flop,
                        street = HoldemStreet.FLOP,
                        playerStreetBet = 0,
                        rivalStreetBet = 0,
                        playerActedThisStreet = false,
                        rivalActedThisStreet = false,
                        isPlayerTurn = true,
                        playerEval = eval,
                        statusNote = "Flop dealt! You hold ${eval.description}."
                    ),
                    cardsDealtCount = 3
                )
            }
            HoldemStreet.FLOP -> {
                val turnCard = deck.removeAt(0)
                val board = state.communityCards + turnCard
                val eval = PokerHandEvaluator.evaluateBest(state.playerCards + board)
                HoldemActionResult(
                    state = state.copy(
                        deck = deck,
                        communityCards = board,
                        street = HoldemStreet.TURN,
                        playerStreetBet = 0,
                        rivalStreetBet = 0,
                        playerActedThisStreet = false,
                        rivalActedThisStreet = false,
                        isPlayerTurn = true,
                        playerEval = eval,
                        statusNote = "Turn: ${turnCard.shortName} — you hold ${eval.description}."
                    ),
                    cardsDealtCount = 1
                )
            }
            HoldemStreet.TURN -> {
                val riverCard = deck.removeAt(0)
                val board = state.communityCards + riverCard
                val eval = PokerHandEvaluator.evaluateBest(state.playerCards + board)
                HoldemActionResult(
                    state = state.copy(
                        deck = deck,
                        communityCards = board,
                        street = HoldemStreet.RIVER,
                        playerStreetBet = 0,
                        rivalStreetBet = 0,
                        playerActedThisStreet = false,
                        rivalActedThisStreet = false,
                        isPlayerTurn = true,
                        playerEval = eval,
                        statusNote = "River: ${riverCard.shortName} — final betting round!"
                    ),
                    cardsDealtCount = 1
                )
            }
            HoldemStreet.RIVER -> resolveShowdown(state)
            else -> HoldemActionResult(state)
        }
    }

    private fun resolveShowdown(state: TexasHoldemState): HoldemActionResult {
        val pEval = PokerHandEvaluator.evaluateBest(state.playerCards + state.communityCards)
        val rEval = PokerHandEvaluator.evaluateBest(state.rivalCards + state.communityCards)
        val cmp = pEval.compareTo(rEval)

        val (outcome, credit, rivalAdd, note) = when {
            cmp > 0 -> Quad4(
                MatchOutcome.PLAYER_ONE_WIN,
                state.pot,
                0,
                "Showdown Win! Your ${pEval.description} beats ${rEval.description} (+${state.pot - state.playerTotalCommitted} chips)."
            )
            cmp < 0 -> Quad4(
                MatchOutcome.PLAYER_TWO_WIN,
                0,
                state.pot,
                "Rival wins with ${rEval.description} over your ${pEval.description}."
            )
            else -> {
                val half = state.pot / 2
                Quad4(
                    MatchOutcome.DRAW,
                    half,
                    state.pot - half,
                    "Split pot! Both players hold ${pEval.description}."
                )
            }
        }

        val settled = state.copy(
            street = HoldemStreet.SHOWDOWN,
            isPlayerTurn = false,
            revealRivalCards = true,
            playerEval = pEval,
            rivalEval = rEval,
            rivalStack = state.rivalStack + rivalAdd,
            outcome = outcome,
            lastNetDelta = credit - state.playerTotalCommitted,
            statusNote = note
        )
        return HoldemActionResult(settled, chipsCreditedToPlayer = credit)
    }

    private data class Quad4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private fun estimateRivalStrength(hole: List<PlayingCard>, board: List<PlayingCard>): Float {
        if (hole.size < 2) return 0.35f
        if (board.size < 3) {
            val hi = maxOf(hole[0].rank.pokerValue, hole[1].rank.pokerValue)
            val lo = minOf(hole[0].rank.pokerValue, hole[1].rank.pokerValue)
            val isPair = hi == lo
            val suited = hole[0].suit == hole[1].suit
            val gap = (hi - lo).coerceAtMost(4)
            return when {
                isPair && hi >= 11 -> 0.88f
                isPair -> 0.65f + (hi / 50f)
                hi == 14 && lo >= 10 -> 0.80f
                hi >= 12 && lo >= 10 -> 0.68f + if (suited) 0.06f else 0f
                suited && gap <= 2 -> 0.56f
                else -> (0.28f + (hi + lo) / 60f).coerceAtMost(0.62f)
            }
        }
        val eval = PokerHandEvaluator.evaluateBest(hole + board)
        return when (eval.category) {
            PokerHandCategory.ROYAL_FLUSH, PokerHandCategory.STRAIGHT_FLUSH -> 0.99f
            PokerHandCategory.FOUR_OF_A_KIND -> 0.97f
            PokerHandCategory.FULL_HOUSE -> 0.93f
            PokerHandCategory.FLUSH -> 0.86f
            PokerHandCategory.STRAIGHT -> 0.80f
            PokerHandCategory.THREE_OF_A_KIND -> 0.74f
            PokerHandCategory.TWO_PAIR -> 0.66f
            PokerHandCategory.ONE_PAIR -> {
                val pairRank = eval.tieBreakers.firstOrNull() ?: 7
                if (pairRank >= 11) 0.58f else 0.44f
            }
            PokerHandCategory.HIGH_CARD -> 0.28f
        }
    }

    fun computeHint(state: TexasHoldemState): String {
        if (!state.isHandLive) return "Tap Deal Hand to play another Hold'em hand."
        val strength = estimateRivalStrength(state.playerCards, state.communityCards)
        val toCall = state.toCall
        return when {
            strength >= 0.74f -> "Strong hand! Raise for value to build the pot."
            strength >= 0.54f && toCall == 0 -> "Solid equity — consider a value bet or check to trap."
            strength >= 0.46f -> "Playable equity — Call $toCall to see the next card."
            toCall == 0 -> "Marginal holding — Check for a free card."
            else -> "Tough spot facing a $toCall bet — Folding preserves your stack."
        }
    }
}
