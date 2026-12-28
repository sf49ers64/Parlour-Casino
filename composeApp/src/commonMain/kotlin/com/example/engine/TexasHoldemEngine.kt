package com.example.engine

import com.example.model.Difficulty
import com.example.model.MatchOutcome
import com.example.model.RivalId
import kotlin.random.Random

enum class HoldemVariant(
    val id: String,
    val displayName: String,
    val shortLabel: String
) {
    HEADS_UP("heads_up", "Heads-Up Hold'em", "Heads-Up"),
    BONUS("bonus", "Texas Hold'em Bonus", "Hold'em Bonus");

    companion object {
        fun fromId(id: String): HoldemVariant = entries.find { it.id == id } ?: HEADS_UP
    }
}

enum class HoldemBonusTier(val label: String, val payoutMultiplier: Int) {
    ACES_VS_ACES("A-A vs Dealer A-A", 1000),
    POCKET_ACES("Pocket Aces", 30),
    ACE_KING_SUITED("A-K Suited", 25),
    ACE_QUEEN_OR_JACK_SUITED("A-Q / A-J Suited", 20),
    ACE_KING_OFFSUIT("A-K Offsuit", 15),
    HIGH_PAIR("K-K / Q-Q / J-J", 10),
    ACE_QUEEN_OR_JACK_OFFSUIT("A-Q / A-J Offsuit", 5),
    POCKET_PAIR("10-10 through 2-2", 3)
}

enum class HoldemStreet(val label: String) {
    READY("Ready to Deal"),
    PRE_FLOP("Pre-Flop"),
    FLOP("The Flop"),
    TURN("The Turn"),
    RIVER("The River"),
    SHOWDOWN("Showdown")
}

data class TexasHoldemState(
    val variant: HoldemVariant = HoldemVariant.HEADS_UP,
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
    val handId: Int = 0,
    // Texas Hold'em Bonus mode settings & active wagers
    val bonusAnteUnit: Int = blindUnit,
    val bonusSideWager: Int = 0,
    val activeAnteBet: Int = 0,
    val activeFlopBet: Int = 0,
    val activeTurnBet: Int = 0,
    val activeRiverBet: Int = 0,
    val activeBonusBet: Int = 0,
    val bonusHitTier: HoldemBonusTier? = null,
    val lastBonusPayout: Int = 0,
    val lastMainPayout: Int = 0
) {
    val toCall: Int get() = (rivalStreetBet - playerStreetBet).coerceAtLeast(0)
    val minRaiseAmount: Int get() = (blindUnit * 2).coerceAtLeast(toCall + blindUnit)
    val isHandLive: Boolean get() = street != HoldemStreet.READY && street != HoldemStreet.SHOWDOWN && outcome == MatchOutcome.ONGOING
    val bonusFlopCost: Int get() = activeAnteBet * 2
    val bonusStreetCost: Int get() = activeAnteBet
    val totalBonusStaked: Int get() = activeAnteBet + activeFlopBet + activeTurnBet + activeRiverBet + activeBonusBet
}

data class HoldemActionResult(
    val state: TexasHoldemState,
    val chipsDeductedFromPlayer: Int = 0,
    val chipsCreditedToPlayer: Int = 0,
    val cardsDealtCount: Int = 0,
    val isBigWin: Boolean = false
)

object TexasHoldemEngine {

    fun initialState(
        blindUnit: Int = 20,
        variant: HoldemVariant = HoldemVariant.HEADS_UP
    ): TexasHoldemState = when (variant) {
        HoldemVariant.HEADS_UP -> TexasHoldemState(
            variant = HoldemVariant.HEADS_UP,
            blindUnit = blindUnit,
            bonusAnteUnit = blindUnit,
            rivalStack = (blindUnit * 60).coerceAtLeast(1000),
            statusNote = "Tap Deal Hand to post the $blindUnit/${blindUnit * 2} parlour blinds."
        )
        HoldemVariant.BONUS -> TexasHoldemState(
            variant = HoldemVariant.BONUS,
            blindUnit = blindUnit,
            bonusAnteUnit = blindUnit,
            bonusSideWager = 0,
            rivalStack = (blindUnit * 60).coerceAtLeast(1000),
            statusNote = "Set your Ante (and optional Bonus side bet), then tap Deal Hand."
        )
    }

    fun switchVariant(
        state: TexasHoldemState,
        target: HoldemVariant,
        defaultAnte: Int = state.blindUnit
    ): TexasHoldemState {
        if (state.isHandLive || state.variant == target) return state
        return initialState(blindUnit = defaultAnte, variant = target).copy(
            handId = state.handId,
            rivalStack = state.rivalStack
        )
    }

    // --- HEADS-UP TEXAS HOLD'EM ---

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
            variant = HoldemVariant.HEADS_UP,
            deck = deck,
            playerCards = pCards,
            rivalCards = rCards,
            communityCards = emptyList(),
            street = HoldemStreet.PRE_FLOP,
            pot = smallBlind + actualRivalPost,
            blindUnit = blindUnit,
            bonusAnteUnit = blindUnit,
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
        if (state.variant != HoldemVariant.HEADS_UP || !state.isHandLive || !state.isPlayerTurn) {
            return HoldemActionResult(state)
        }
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
        if (state.variant != HoldemVariant.HEADS_UP || !state.isHandLive || !state.isPlayerTurn) {
            return HoldemActionResult(state)
        }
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
        if (state.variant != HoldemVariant.HEADS_UP || !state.isHandLive) return HoldemActionResult(state)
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
        if (state.variant != HoldemVariant.HEADS_UP || !state.isHandLive || state.isPlayerTurn) {
            return HoldemActionResult(state)
        }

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
        return HoldemActionResult(
            state = settled,
            chipsCreditedToPlayer = credit,
            isBigWin = cmp > 0 && pEval.category.ordinal >= PokerHandCategory.FLUSH.ordinal
        )
    }

    // --- TEXAS HOLD'EM BONUS POKER (CASINO TABLE VARIANT) ---

    fun setBonusAnte(state: TexasHoldemState, ante: Int): TexasHoldemState {
        if (state.isHandLive) return state
        return state.copy(
            bonusAnteUnit = ante.coerceAtLeast(1),
            hintText = null
        )
    }

    fun setBonusSideWager(state: TexasHoldemState, bonus: Int): TexasHoldemState {
        if (state.isHandLive) return state
        return state.copy(
            bonusSideWager = bonus.coerceAtLeast(0),
            hintText = null
        )
    }

    /**
     * Evaluates the classic Texas Hold'em Bonus hole-card side bet.
     * Pass [dealerCards] once dealer cards are revealed to detect the 1000:1 A-A vs A-A jackpot.
     */
    fun evaluateHoleCardBonus(
        playerCards: List<PlayingCard>,
        dealerCards: List<PlayingCard>? = null
    ): HoldemBonusTier? {
        if (playerCards.size != 2) return null
        val r1 = playerCards[0].rank
        val r2 = playerCards[1].rank
        val suited = playerCards[0].suit == playerCards[1].suit
        val isPair = r1 == r2
        val dealerHasAces = dealerCards != null &&
            dealerCards.size == 2 &&
            dealerCards[0].rank == Rank.ACE &&
            dealerCards[1].rank == Rank.ACE

        fun hasRanks(a: Rank, b: Rank): Boolean = (r1 == a && r2 == b) || (r1 == b && r2 == a)

        return when {
            isPair && r1 == Rank.ACE && dealerHasAces -> HoldemBonusTier.ACES_VS_ACES
            isPair && r1 == Rank.ACE -> HoldemBonusTier.POCKET_ACES
            suited && hasRanks(Rank.ACE, Rank.KING) -> HoldemBonusTier.ACE_KING_SUITED
            suited && (hasRanks(Rank.ACE, Rank.QUEEN) || hasRanks(Rank.ACE, Rank.JACK)) -> HoldemBonusTier.ACE_QUEEN_OR_JACK_SUITED
            !suited && hasRanks(Rank.ACE, Rank.KING) -> HoldemBonusTier.ACE_KING_OFFSUIT
            isPair && (r1 == Rank.KING || r1 == Rank.QUEEN || r1 == Rank.JACK) -> HoldemBonusTier.HIGH_PAIR
            !suited && (hasRanks(Rank.ACE, Rank.QUEEN) || hasRanks(Rank.ACE, Rank.JACK)) -> HoldemBonusTier.ACE_QUEEN_OR_JACK_OFFSUIT
            isPair -> HoldemBonusTier.POCKET_PAIR
            else -> null
        }
    }

    fun dealBonusHand(
        state: TexasHoldemState,
        playerBankroll: Int,
        random: Random = Random.Default
    ): HoldemActionResult {
        val ante = state.bonusAnteUnit.coerceAtLeast(1)
        val bonus = state.bonusSideWager.coerceAtLeast(0)
        val initialCost = ante + bonus
        if (playerBankroll < initialCost) return HoldemActionResult(state)

        val deck = DeckFactory.standardDeck(1, random).toMutableList()
        return dealBonusHandFromDeck(state, deck, ante, bonus)
    }

    /** Deterministic helper for dealing a Texas Hold'em Bonus hand from a prepared deck. */
    fun dealBonusHandFromDeck(
        state: TexasHoldemState,
        preparedDeck: List<PlayingCard>,
        ante: Int,
        bonus: Int
    ): HoldemActionResult {
        val deck = preparedDeck.toMutableList()
        val pCards = listOf(deck.removeAt(0), deck.removeAt(0))
        val dCards = listOf(deck.removeAt(0), deck.removeAt(0))
        val previewBonus = if (bonus > 0) evaluateHoleCardBonus(pCards, dealerCards = null) else null
        val initialCost = ante + bonus

        val bonusNote = if (previewBonus != null) {
            " Bonus hit: ${previewBonus.label} (${previewBonus.payoutMultiplier}:1)!"
        } else ""

        val next = state.copy(
            variant = HoldemVariant.BONUS,
            deck = deck,
            playerCards = pCards,
            rivalCards = dCards,
            communityCards = emptyList(),
            street = HoldemStreet.PRE_FLOP,
            pot = initialCost,
            playerStreetBet = ante,
            rivalStreetBet = 0,
            playerTotalCommitted = initialCost,
            isPlayerTurn = true,
            playerActedThisStreet = false,
            rivalActedThisStreet = false,
            revealRivalCards = false,
            playerEval = null,
            rivalEval = null,
            outcome = MatchOutcome.ONGOING,
            lastNetDelta = 0,
            hintText = null,
            handId = state.handId + 1,
            bonusAnteUnit = ante,
            bonusSideWager = bonus,
            activeAnteBet = ante,
            activeFlopBet = 0,
            activeTurnBet = 0,
            activeRiverBet = 0,
            activeBonusBet = bonus,
            bonusHitTier = previewBonus,
            lastBonusPayout = 0,
            lastMainPayout = 0,
            statusNote = "Pre-Flop: Bet Flop (${ante * 2}) to see 3 cards, or Fold.$bonusNote"
        )
        return HoldemActionResult(next, chipsDeductedFromPlayer = initialCost, cardsDealtCount = 4)
    }

    /** Pre-Flop Play action in Texas Hold'em Bonus: posts 2x Ante and deals the 3-card Flop. */
    fun bonusPlayFlop(state: TexasHoldemState, playerBankroll: Int): HoldemActionResult {
        if (state.variant != HoldemVariant.BONUS || !state.isHandLive || state.street != HoldemStreet.PRE_FLOP) {
            return HoldemActionResult(state)
        }
        val flopCost = state.bonusFlopCost
        if (playerBankroll < flopCost) return HoldemActionResult(state)

        val deck = state.deck.toMutableList()
        val flop = listOf(deck.removeAt(0), deck.removeAt(0), deck.removeAt(0))
        val eval = PokerHandEvaluator.evaluateBest(state.playerCards + flop)

        val next = state.copy(
            deck = deck,
            communityCards = flop,
            street = HoldemStreet.FLOP,
            activeFlopBet = flopCost,
            pot = state.pot + flopCost,
            playerTotalCommitted = state.playerTotalCommitted + flopCost,
            playerEval = eval,
            hintText = null,
            statusNote = "Flop: You hold ${eval.description}. Check or Bet Turn (${state.activeAnteBet})."
        )
        return HoldemActionResult(next, chipsDeductedFromPlayer = flopCost, cardsDealtCount = 3)
    }

    /** Pre-Flop Fold action in Texas Hold'em Bonus: forfeits Ante, still settles any winning Bonus side bet. */
    fun bonusFoldPreFlop(state: TexasHoldemState): HoldemActionResult {
        if (state.variant != HoldemVariant.BONUS || !state.isHandLive || state.street != HoldemStreet.PRE_FLOP) {
            return HoldemActionResult(state)
        }
        val finalBonusTier = if (state.activeBonusBet > 0) {
            evaluateHoleCardBonus(state.playerCards, state.rivalCards)
        } else null
        val bonusReturned = if (finalBonusTier != null && state.activeBonusBet > 0) {
            state.activeBonusBet * (finalBonusTier.payoutMultiplier + 1)
        } else 0
        val totalStaked = state.totalBonusStaked
        val net = bonusReturned - totalStaked
        val outcome = when {
            net > 0 -> MatchOutcome.PLAYER_ONE_WIN
            net == 0 -> MatchOutcome.DRAW
            else -> MatchOutcome.PLAYER_TWO_WIN
        }
        val note = if (finalBonusTier != null && bonusReturned > 0) {
            "Folded Ante — Bonus paid ${finalBonusTier.label} (${finalBonusTier.payoutMultiplier}:1, +$bonusReturned chips)!"
        } else {
            "You folded Pre-Flop and forfeited the ${state.activeAnteBet}-chip Ante."
        }
        val settled = state.copy(
            street = HoldemStreet.SHOWDOWN,
            isPlayerTurn = false,
            revealRivalCards = finalBonusTier != null,
            bonusHitTier = finalBonusTier,
            lastBonusPayout = bonusReturned,
            lastMainPayout = 0,
            outcome = outcome,
            lastNetDelta = net,
            hintText = null,
            statusNote = note
        )
        return HoldemActionResult(
            state = settled,
            chipsCreditedToPlayer = bonusReturned,
            isBigWin = (finalBonusTier?.payoutMultiplier ?: 0) >= 10
        )
    }

    /**
     * Flop or Turn decision in Texas Hold'em Bonus:
     * - On FLOP: [placeBet] adds 1x Ante to Turn bet (or 0 for Check), deals Turn card.
     * - On TURN: [placeBet] adds 1x Ante to River bet (or 0 for Check), deals River card & settles Showdown.
     */
    fun bonusStreetAction(
        state: TexasHoldemState,
        placeBet: Boolean,
        playerBankroll: Int
    ): HoldemActionResult {
        if (state.variant != HoldemVariant.BONUS || !state.isHandLive) return HoldemActionResult(state)
        val cost = if (placeBet) state.bonusStreetCost else 0
        if (cost > playerBankroll) return HoldemActionResult(state)

        val deck = state.deck.toMutableList()
        return when (state.street) {
            HoldemStreet.FLOP -> {
                val turnCard = deck.removeAt(0)
                val board = state.communityCards + turnCard
                val eval = PokerHandEvaluator.evaluateBest(state.playerCards + board)
                val actionLabel = if (placeBet) "Bet $cost on Turn" else "Checked"
                val next = state.copy(
                    deck = deck,
                    communityCards = board,
                    street = HoldemStreet.TURN,
                    activeTurnBet = cost,
                    pot = state.pot + cost,
                    playerTotalCommitted = state.playerTotalCommitted + cost,
                    playerEval = eval,
                    hintText = null,
                    statusNote = "$actionLabel · Turn ${turnCard.shortName}: ${eval.description}. Check or Bet River (${state.activeAnteBet})."
                )
                HoldemActionResult(next, chipsDeductedFromPlayer = cost, cardsDealtCount = 1)
            }
            HoldemStreet.TURN -> {
                val riverCard = deck.removeAt(0)
                val board = state.communityCards + riverCard
                val updated = state.copy(
                    deck = deck,
                    communityCards = board,
                    activeRiverBet = cost,
                    pot = state.pot + cost,
                    playerTotalCommitted = state.playerTotalCommitted + cost,
                    hintText = null
                )
                resolveBonusShowdown(updated, chipsDeductedThisAction = cost)
            }
            else -> HoldemActionResult(state)
        }
    }

    private fun resolveBonusShowdown(
        state: TexasHoldemState,
        chipsDeductedThisAction: Int
    ): HoldemActionResult {
        val pEval = PokerHandEvaluator.evaluateBest(state.playerCards + state.communityCards)
        val dEval = PokerHandEvaluator.evaluateBest(state.rivalCards + state.communityCards)
        val cmp = pEval.compareTo(dEval)

        val streetWagers = state.activeFlopBet + state.activeTurnBet + state.activeRiverBet
        val anteQualifiesForWin = pEval.category.ordinal >= PokerHandCategory.STRAIGHT.ordinal

        val mainReturned = when {
            cmp > 0 -> {
                val anteReturn = if (anteQualifiesForWin) state.activeAnteBet * 2 else state.activeAnteBet
                anteReturn + streetWagers * 2
            }
            cmp == 0 -> state.activeAnteBet + streetWagers
            else -> 0
        }

        val bonusTier = if (state.activeBonusBet > 0) {
            evaluateHoleCardBonus(state.playerCards, state.rivalCards)
        } else null
        val bonusReturned = if (bonusTier != null && state.activeBonusBet > 0) {
            state.activeBonusBet * (bonusTier.payoutMultiplier + 1)
        } else 0

        val totalReturned = mainReturned + bonusReturned
        val totalStaked = state.totalBonusStaked
        val netDelta = totalReturned - totalStaked

        val outcome = when {
            netDelta > 0 -> MatchOutcome.PLAYER_ONE_WIN
            netDelta == 0 -> MatchOutcome.DRAW
            else -> MatchOutcome.PLAYER_TWO_WIN
        }

        val mainNote = when {
            cmp > 0 && anteQualifiesForWin ->
                "Win! ${pEval.description} beats ${dEval.description} — Ante & bets pay 1:1!"
            cmp > 0 ->
                "Win! ${pEval.description} beats ${dEval.description} — Bets pay 1:1 (Ante pushes)."
            cmp == 0 ->
                "Push! Both hold ${pEval.description} — main bets returned."
            else ->
                "Dealer wins with ${dEval.description} over your ${pEval.description}."
        }
        val bonusNote = when {
            bonusTier != null && bonusReturned > 0 ->
                " Bonus ${bonusTier.label} pays ${bonusTier.payoutMultiplier}:1!"
            state.activeBonusBet > 0 -> " Bonus missed."
            else -> ""
        }
        val netPrefix = if (netDelta > 0) "+$netDelta" else "$netDelta"

        val settled = state.copy(
            street = HoldemStreet.SHOWDOWN,
            isPlayerTurn = false,
            revealRivalCards = true,
            playerEval = pEval,
            rivalEval = dEval,
            bonusHitTier = bonusTier,
            lastMainPayout = mainReturned,
            lastBonusPayout = bonusReturned,
            outcome = outcome,
            lastNetDelta = netDelta,
            statusNote = "$mainNote$bonusNote ($netPrefix chips)"
        )
        return HoldemActionResult(
            state = settled,
            chipsDeductedFromPlayer = chipsDeductedThisAction,
            chipsCreditedToPlayer = totalReturned,
            cardsDealtCount = 1,
            isBigWin = (bonusTier?.payoutMultiplier ?: 0) >= 10 ||
                (cmp > 0 && pEval.category.ordinal >= PokerHandCategory.FLUSH.ordinal)
        )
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
        if (!state.isHandLive) {
            return if (state.variant == HoldemVariant.BONUS) {
                "Choose your Ante (and optional Hole-Card Bonus) and tap Deal Hand."
            } else {
                "Tap Deal Hand to play another Hold'em hand."
            }
        }

        if (state.variant == HoldemVariant.BONUS) {
            return when (state.street) {
                HoldemStreet.PRE_FLOP -> {
                    val c1 = state.playerCards.getOrNull(0)
                    val c2 = state.playerCards.getOrNull(1)
                    if (c1 == null || c2 == null) return "Bet Flop (2×) to see the board."
                    val hi = maxOf(c1.rank.pokerValue, c2.rank.pokerValue)
                    val lo = minOf(c1.rank.pokerValue, c2.rank.pokerValue)
                    val suited = c1.suit == c2.suit
                    val isPair = hi == lo
                    val shouldFold = !isPair && !suited && hi <= 7 && lo <= 4
                    if (shouldFold) {
                        "Optimal Hold'em Bonus play: Fold unsuited low rags ($hi-$lo) to save the 2× Flop bet."
                    } else {
                        "Optimal Hold'em Bonus play: Call the 2× Flop bet — over 85% of starting hands are profitable plays!"
                    }
                }
                HoldemStreet.FLOP, HoldemStreet.TURN -> {
                    val eval = PokerHandEvaluator.evaluateBest(state.playerCards + state.communityCards)
                    val streetName = if (state.street == HoldemStreet.FLOP) "Turn" else "River"
                    if (eval.category.ordinal >= PokerHandCategory.ONE_PAIR.ordinal) {
                        "You hold ${eval.description} — Bet $streetName (1×) for value!"
                    } else {
                        "High card only (${eval.description}) — Check to see the next card for free."
                    }
                }
                else -> "Deal the next Hold'em Bonus hand."
            }
        }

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
