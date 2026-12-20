package com.example.engine

import com.example.model.MatchOutcome
import kotlin.random.Random

enum class BlackjackPhase {
    BETTING,
    PLAYER_TURN,
    DEALER_TURN,
    SETTLED
}

enum class BlackjackHandResult(val label: String) {
    PENDING(""),
    BLACKJACK("Blackjack! 3:2"),
    WIN("Win 1:1"),
    PUSH("Push"),
    BUST("Bust"),
    LOSE("Dealer Wins")
}

data class BlackjackHand(
    val cards: List<PlayingCard> = emptyList(),
    val wager: Int = 0,
    val isDoubled: Boolean = false,
    val isFromSplit: Boolean = false,
    val isStood: Boolean = false,
    val result: BlackjackHandResult = BlackjackHandResult.PENDING,
    val payout: Int = 0
) {
    val total: Int
        get() {
            var sum = cards.sumOf { it.rank.blackjackValue }
            var aces = cards.count { it.rank == Rank.ACE }
            while (sum > 21 && aces > 0) {
                sum -= 10
                aces--
            }
            return sum
        }

    val isSoft: Boolean
        get() {
            val raw = cards.sumOf { it.rank.blackjackValue }
            var sum = raw
            var aces = cards.count { it.rank == Rank.ACE }
            while (sum > 21 && aces > 0) {
                sum -= 10
                aces--
            }
            return aces > 0 && sum <= 21
        }

    val isNaturalBlackjack: Boolean
        get() = cards.size == 2 && total == 21 && !isFromSplit

    val isBust: Boolean get() = total > 21

    val totalLabel: String
        get() = when {
            cards.isEmpty() -> "0"
            isNaturalBlackjack -> "21 ★"
            isSoft && total < 21 -> "${total - 10}/$total"
            else -> total.toString()
        }
}

data class BlackjackState(
    val shoe: List<PlayingCard>,
    val playerHands: List<BlackjackHand>,
    val activeHandIndex: Int = 0,
    val dealerCards: List<PlayingCard> = emptyList(),
    val dealerHoleHidden: Boolean = true,
    val pendingBet: Int = 25,
    val phase: BlackjackPhase = BlackjackPhase.BETTING,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val lastNetDelta: Int = 0,
    val statusNote: String = "Stack your chips and tap Deal.",
    val hintText: String? = null,
    val shoeReshuffled: Boolean = false,
    val dealId: Int = 0,
    /** Increments every time the shoe is physically reshuffled; drives the table shuffle animation. */
    val shuffleId: Int = 0
) {
    val activeHand: BlackjackHand? get() = playerHands.getOrNull(activeHandIndex)

    val visibleDealerTotal: Int
        get() {
            val visible = if (dealerHoleHidden && dealerCards.size >= 2) dealerCards.take(1) else dealerCards
            return BlackjackHand(visible).total
        }

    val canHit: Boolean
        get() = phase == BlackjackPhase.PLAYER_TURN && activeHand != null && !activeHand!!.isBust && activeHand!!.total < 21

    val canStand: Boolean
        get() = phase == BlackjackPhase.PLAYER_TURN && activeHand != null

    fun canDouble(bankroll: Int): Boolean {
        val h = activeHand ?: return false
        return phase == BlackjackPhase.PLAYER_TURN && h.cards.size == 2 && bankroll >= h.wager
    }

    fun canSplit(bankroll: Int): Boolean {
        val h = activeHand ?: return false
        return phase == BlackjackPhase.PLAYER_TURN &&
            playerHands.size == 1 &&
            h.cards.size == 2 &&
            h.cards[0].rank.blackjackValue == h.cards[1].rank.blackjackValue &&
            bankroll >= h.wager
    }
}

data class BlackjackDealResult(
    val state: BlackjackState,
    val wagerDeducted: Int,
    val payoutCredited: Int,
    val isBlackjackWin: Boolean
)

object BlackjackEngine {

    fun initialState(defaultBet: Int = 25, random: Random = Random.Default): BlackjackState =
        BlackjackState(
            shoe = DeckFactory.standardDeck(deckCount = 6, random = random),
            playerHands = emptyList(),
            pendingBet = defaultBet,
            phase = BlackjackPhase.BETTING,
            statusNote = "Place your wager and tap Deal."
        )

    fun setPendingBet(state: BlackjackState, bet: Int): BlackjackState =
        state.copy(pendingBet = bet.coerceAtLeast(10), hintText = null)

    fun prepareNextRound(state: BlackjackState, defaultBet: Int, random: Random = Random.Default): BlackjackState {
        val reshuffle = state.shoe.size < 45
        val freshShoe = if (reshuffle) DeckFactory.standardDeck(6, random) else state.shoe
        return BlackjackState(
            shoe = freshShoe,
            playerHands = emptyList(),
            dealerCards = emptyList(),
            dealerHoleHidden = true,
            pendingBet = state.pendingBet.coerceAtLeast(defaultBet),
            phase = BlackjackPhase.BETTING,
            outcome = MatchOutcome.ONGOING,
            lastNetDelta = 0,
            statusNote = if (reshuffle) "Fresh 6-deck shoe shuffled! Set your wager." else "Place your wager and tap Deal.",
            shoeReshuffled = reshuffle,
            dealId = state.dealId,
            shuffleId = if (reshuffle) state.shuffleId + 1 else state.shuffleId
        )
    }

    fun deal(state: BlackjackState, betAmount: Int, random: Random = Random.Default): BlackjackDealResult {
        val needsShuffle = state.shoe.size < 20
        val shoe = (if (needsShuffle) DeckFactory.standardDeck(6, random) else state.shoe).toMutableList()
        val p1 = shoe.removeAt(0)
        val d1 = shoe.removeAt(0)
        val p2 = shoe.removeAt(0)
        val d2 = shoe.removeAt(0)

        val playerHand = BlackjackHand(cards = listOf(p1, p2), wager = betAmount)
        val dealerHand = listOf(d1, d2)
        val dealerBJ = BlackjackHand(dealerHand).isNaturalBlackjack
        val playerBJ = playerHand.isNaturalBlackjack

        val nextDealId = state.dealId + 1
        val nextShuffleId = if (needsShuffle) state.shuffleId + 1 else state.shuffleId
        if (playerBJ || dealerBJ) {
            val settled = settleAllHands(
                shoe = shoe,
                playerHands = listOf(playerHand),
                dealerCards = dealerHand,
                pendingBet = betAmount,
                shoeReshuffled = needsShuffle,
                dealId = nextDealId,
                shuffleId = nextShuffleId
            )
            return BlackjackDealResult(
                state = settled.first,
                wagerDeducted = betAmount,
                payoutCredited = settled.second,
                isBlackjackWin = playerBJ && !dealerBJ
            )
        }

        val next = BlackjackState(
            shoe = shoe,
            playerHands = listOf(playerHand),
            activeHandIndex = 0,
            dealerCards = dealerHand,
            dealerHoleHidden = true,
            pendingBet = betAmount,
            phase = BlackjackPhase.PLAYER_TURN,
            outcome = MatchOutcome.ONGOING,
            statusNote = "Your total is ${playerHand.totalLabel} — Hit, Stand, or Double.",
            shoeReshuffled = needsShuffle,
            dealId = nextDealId,
            shuffleId = nextShuffleId
        )
        return BlackjackDealResult(next, wagerDeducted = betAmount, payoutCredited = 0, isBlackjackWin = false)
    }

    fun hit(state: BlackjackState): BlackjackDealResult {
        if (state.phase != BlackjackPhase.PLAYER_TURN) return BlackjackDealResult(state, 0, 0, false)
        val shoe = state.shoe.toMutableList()
        val card = shoe.removeAt(0)
        val hands = state.playerHands.toMutableList()
        val idx = state.activeHandIndex
        val updated = hands[idx].copy(cards = hands[idx].cards + card)
        hands[idx] = updated

        val shouldAdvance = updated.isBust || updated.total == 21
        if (shouldAdvance) {
            hands[idx] = updated.copy(isStood = true)
            return advanceOrFinishDealer(state.copy(shoe = shoe, playerHands = hands, hintText = null))
        }

        val next = state.copy(
            shoe = shoe,
            playerHands = hands,
            hintText = null,
            statusNote = "Drew ${card.shortName} — total ${updated.totalLabel}."
        )
        return BlackjackDealResult(next, 0, 0, false)
    }

    fun stand(state: BlackjackState): BlackjackDealResult {
        if (state.phase != BlackjackPhase.PLAYER_TURN) return BlackjackDealResult(state, 0, 0, false)
        val hands = state.playerHands.toMutableList()
        hands[state.activeHandIndex] = hands[state.activeHandIndex].copy(isStood = true)
        return advanceOrFinishDealer(state.copy(playerHands = hands, hintText = null))
    }

    fun doubleDown(state: BlackjackState): BlackjackDealResult {
        val current = state.activeHand ?: return BlackjackDealResult(state, 0, 0, false)
        if (state.phase != BlackjackPhase.PLAYER_TURN || current.cards.size != 2) {
            return BlackjackDealResult(state, 0, 0, false)
        }
        val extraWager = current.wager
        val shoe = state.shoe.toMutableList()
        val card = shoe.removeAt(0)
        val hands = state.playerHands.toMutableList()
        hands[state.activeHandIndex] = current.copy(
            cards = current.cards + card,
            wager = current.wager * 2,
            isDoubled = true,
            isStood = true
        )
        val res = advanceOrFinishDealer(state.copy(shoe = shoe, playerHands = hands, hintText = null))
        return res.copy(wagerDeducted = extraWager)
    }

    fun split(state: BlackjackState): BlackjackDealResult {
        val current = state.activeHand ?: return BlackjackDealResult(state, 0, 0, false)
        if (state.phase != BlackjackPhase.PLAYER_TURN || state.playerHands.size > 1 || current.cards.size != 2) {
            return BlackjackDealResult(state, 0, 0, false)
        }
        val extraWager = current.wager
        val shoe = state.shoe.toMutableList()
        val c1 = shoe.removeAt(0)
        val c2 = shoe.removeAt(0)
        val hand1 = BlackjackHand(
            cards = listOf(current.cards[0], c1),
            wager = current.wager,
            isFromSplit = true
        )
        val hand2 = BlackjackHand(
            cards = listOf(current.cards[1], c2),
            wager = current.wager,
            isFromSplit = true
        )
        val next = state.copy(
            shoe = shoe,
            playerHands = listOf(hand1, hand2),
            activeHandIndex = 0,
            hintText = null,
            statusNote = "Pair split! Playing Hand 1 (${hand1.totalLabel})."
        )
        return BlackjackDealResult(next, wagerDeducted = extraWager, payoutCredited = 0, isBlackjackWin = false)
    }

    private fun advanceOrFinishDealer(state: BlackjackState): BlackjackDealResult {
        val nextIdx = state.activeHandIndex + 1
        if (nextIdx < state.playerHands.size) {
            val nextHand = state.playerHands[nextIdx]
            val advanced = state.copy(
                activeHandIndex = nextIdx,
                statusNote = "Playing Split Hand ${nextIdx + 1} (${nextHand.totalLabel})."
            )
            return BlackjackDealResult(advanced, 0, 0, false)
        }

        // Dealer plays if at least one player hand did not bust
        val shoe = state.shoe.toMutableList()
        val dealerCards = state.dealerCards.toMutableList()
        val anyLive = state.playerHands.any { !it.isBust }
        if (anyLive) {
            while (BlackjackHand(dealerCards).total < 17 && shoe.isNotEmpty()) {
                dealerCards.add(shoe.removeAt(0))
            }
        }

        val (settledState, totalPayout) = settleAllHands(
            shoe = shoe,
            playerHands = state.playerHands,
            dealerCards = dealerCards,
            pendingBet = state.pendingBet,
            shoeReshuffled = false,
            dealId = state.dealId,
            shuffleId = state.shuffleId
        )
        return BlackjackDealResult(settledState, 0, totalPayout, false)
    }

    private fun settleAllHands(
        shoe: List<PlayingCard>,
        playerHands: List<BlackjackHand>,
        dealerCards: List<PlayingCard>,
        pendingBet: Int,
        shoeReshuffled: Boolean,
        dealId: Int,
        shuffleId: Int
    ): Pair<BlackjackState, Int> {
        val dealerHand = BlackjackHand(dealerCards)
        val dealerTotal = dealerHand.total
        val dealerBJ = dealerHand.isNaturalBlackjack
        val dealerBust = dealerHand.isBust

        var totalWagered = 0
        var totalPayout = 0

        val evaluatedHands = playerHands.map { hand ->
            totalWagered += hand.wager
            val (result, payout) = when {
                hand.isBust -> BlackjackHandResult.BUST to 0
                hand.isNaturalBlackjack && dealerBJ -> BlackjackHandResult.PUSH to hand.wager
                hand.isNaturalBlackjack -> BlackjackHandResult.BLACKJACK to (hand.wager + (hand.wager * 3) / 2)
                dealerBJ -> BlackjackHandResult.LOSE to 0
                dealerBust -> BlackjackHandResult.WIN to (hand.wager * 2)
                hand.total > dealerTotal -> BlackjackHandResult.WIN to (hand.wager * 2)
                hand.total == dealerTotal -> BlackjackHandResult.PUSH to hand.wager
                else -> BlackjackHandResult.LOSE to 0
            }
            totalPayout += payout
            hand.copy(result = result, payout = payout, isStood = true)
        }

        val net = totalPayout - totalWagered
        val outcome = when {
            net > 0 -> MatchOutcome.PLAYER_ONE_WIN
            net < 0 -> MatchOutcome.PLAYER_TWO_WIN
            else -> MatchOutcome.DRAW
        }

        val note = when {
            evaluatedHands.any { it.result == BlackjackHandResult.BLACKJACK } ->
                "Blackjack! Natural 21 pays 3:2 (+${net} chips)."
            dealerBust && net > 0 ->
                "Dealer busts with $dealerTotal! You win +$net chips."
            net > 0 ->
                "You beat the dealer's $dealerTotal (+$net chips)!"
            net == 0 ->
                "Push at $dealerTotal — your wager is returned."
            evaluatedHands.all { it.isBust } ->
                "Busted over 21. Ready for the next deal?"
            else ->
                "Dealer's $dealerTotal takes the hand."
        }

        val settled = BlackjackState(
            shoe = shoe,
            playerHands = evaluatedHands,
            activeHandIndex = 0,
            dealerCards = dealerCards,
            dealerHoleHidden = false,
            pendingBet = pendingBet,
            phase = BlackjackPhase.SETTLED,
            outcome = outcome,
            lastNetDelta = net,
            statusNote = note,
            shoeReshuffled = shoeReshuffled,
            dealId = dealId,
            shuffleId = shuffleId
        )
        return settled to totalPayout
    }

    /**
     * Basic Blackjack Strategy advisor for the Hint button.
     */
    fun computeHint(state: BlackjackState, bankroll: Int): String {
        if (state.phase != BlackjackPhase.PLAYER_TURN) return "Set your chips and tap Deal."
        val hand = state.activeHand ?: return "Tap Deal to begin."
        val dealerUp = state.dealerCards.firstOrNull()?.rank?.blackjackValue ?: 10
        val total = hand.total

        if (state.canSplit(bankroll)) {
            val pairVal = hand.cards[0].rank.blackjackValue
            if (pairVal == 11 || pairVal == 8) return "Basic Strategy: Split ${hand.cards[0].rank.label}s!"
            if (pairVal == 9 && dealerUp !in listOf(7, 10, 11)) return "Basic Strategy: Split 9s against dealer $dealerUp."
        }

        if (hand.isSoft) {
            return when {
                total >= 19 -> "Basic Strategy: Stand on soft $total."
                total == 18 && dealerUp in 3..6 && state.canDouble(bankroll) -> "Basic Strategy: Double on soft 18 vs $dealerUp."
                total == 18 && dealerUp in listOf(2, 7, 8) -> "Basic Strategy: Stand on soft 18."
                else -> "Basic Strategy: Hit soft $total — you cannot bust."
            }
        }

        return when {
            total >= 17 -> "Basic Strategy: Stand on hard $total."
            total == 11 && state.canDouble(bankroll) -> "Basic Strategy: Double Down on 11!"
            total == 10 && dealerUp <= 9 && state.canDouble(bankroll) -> "Basic Strategy: Double Down on 10 vs $dealerUp."
            total in 13..16 && dealerUp in 2..6 -> "Basic Strategy: Stand on $total — let dealer risk busting."
            total == 12 && dealerUp in 4..6 -> "Basic Strategy: Stand on 12 vs dealer $dealerUp."
            else -> "Basic Strategy: Hit on $total against dealer $dealerUp."
        }
    }
}
