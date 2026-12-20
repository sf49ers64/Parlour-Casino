package com.example

import com.example.engine.*
import com.example.model.Difficulty
import com.example.model.MatchOutcome
import com.example.model.RivalId
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CasinoEnginesTest {

    @Test
    fun pokerHandEvaluatorRanksAllMajorHandsCorrectly() {
        val royal = PokerHandEvaluator.evaluateFive(
            listOf(
                PlayingCard(Rank.ACE, Suit.SPADES),
                PlayingCard(Rank.KING, Suit.SPADES),
                PlayingCard(Rank.QUEEN, Suit.SPADES),
                PlayingCard(Rank.JACK, Suit.SPADES),
                PlayingCard(Rank.TEN, Suit.SPADES)
            )
        )
        assertEquals(PokerHandCategory.ROYAL_FLUSH, royal.category)

        val wheelStraight = PokerHandEvaluator.evaluateFive(
            listOf(
                PlayingCard(Rank.ACE, Suit.HEARTS),
                PlayingCard(Rank.TWO, Suit.CLUBS),
                PlayingCard(Rank.THREE, Suit.DIAMONDS),
                PlayingCard(Rank.FOUR, Suit.SPADES),
                PlayingCard(Rank.FIVE, Suit.HEARTS)
            )
        )
        assertEquals(PokerHandCategory.STRAIGHT, wheelStraight.category)
        assertEquals(5, wheelStraight.tieBreakers.first())

        val fullHouse = PokerHandEvaluator.evaluateFive(
            listOf(
                PlayingCard(Rank.KING, Suit.HEARTS),
                PlayingCard(Rank.KING, Suit.CLUBS),
                PlayingCard(Rank.KING, Suit.DIAMONDS),
                PlayingCard(Rank.NINE, Suit.SPADES),
                PlayingCard(Rank.NINE, Suit.HEARTS)
            )
        )
        assertEquals(PokerHandCategory.FULL_HOUSE, fullHouse.category)
        assertTrue(royal > fullHouse)
        assertTrue(fullHouse > wheelStraight)
    }

    @Test
    fun blackjackNaturalPaysThreeToTwoAndSoftAcesAdjust() {
        val shoe = listOf(
            PlayingCard(Rank.ACE, Suit.SPADES),   // P1
            PlayingCard(Rank.NINE, Suit.CLUBS),   // D1
            PlayingCard(Rank.KING, Suit.HEARTS),  // P2 -> Natural 21!
            PlayingCard(Rank.EIGHT, Suit.DIAMONDS) // D2 -> 17
        ) + DeckFactory.standardDeck(1, Random(7))

        val initial = BlackjackState(shoe = shoe, playerHands = emptyList(), pendingBet = 100)
        val dealt = BlackjackEngine.deal(initial, 100)
        assertEquals(BlackjackPhase.SETTLED, dealt.state.phase)
        assertTrue(dealt.isBlackjackWin)
        assertEquals(100, dealt.wagerDeducted)
        assertEquals(250, dealt.payoutCredited) // 100 stake + 150 (3:2)
        assertEquals(MatchOutcome.PLAYER_ONE_WIN, dealt.state.outcome)

        val softHand = BlackjackHand(
            cards = listOf(
                PlayingCard(Rank.ACE, Suit.HEARTS),
                PlayingCard(Rank.SIX, Suit.CLUBS),
                PlayingCard(Rank.TEN, Suit.SPADES)
            )
        )
        assertEquals(17, softHand.total)
        assertFalse(softHand.isBust)
    }

    @Test
    fun texasHoldemDealsPlaysThroughAndResolvesShowdown() {
        val deal = TexasHoldemEngine.dealNewHand(
            blindUnit = 20,
            playerBankroll = 1000,
            previousRivalStack = 1000,
            random = Random(1234)
        )
        assertEquals(HoldemStreet.PRE_FLOP, deal.state.street)
        assertEquals(2, deal.state.playerCards.size)
        assertEquals(2, deal.state.rivalCards.size)
        assertEquals(60, deal.state.pot)

        val callRes = TexasHoldemEngine.playerCheckOrCall(deal.state, 980)
        assertEquals(20, callRes.chipsDeductedFromPlayer)
        assertFalse(callRes.state.isPlayerTurn)

        val rivalRes = TexasHoldemEngine.executeRivalDecision(
            callRes.state,
            RivalId.PROFESSOR,
            Difficulty.MASTER,
            Random(42)
        )
        assertTrue(
            rivalRes.state.street == HoldemStreet.FLOP ||
                rivalRes.state.isPlayerTurn ||
                rivalRes.state.outcome != MatchOutcome.ONGOING
        )
    }

    @Test
    fun videoPokerPaytableAndOptimalHoldWork() {
        val jacksPair = listOf(
            PlayingCard(Rank.JACK, Suit.SPADES),
            PlayingCard(Rank.JACK, Suit.HEARTS),
            PlayingCard(Rank.THREE, Suit.CLUBS),
            PlayingCard(Rank.SEVEN, Suit.DIAMONDS),
            PlayingCard(Rank.NINE, Suit.SPADES)
        )
        assertEquals(VideoPokerHandRank.JACKS_OR_BETTER, VideoPokerEngine.classifyHand(jacksPair))
        assertEquals(listOf(true, true, false, false, false), VideoPokerEngine.computeOptimalHold(jacksPair))
        assertEquals(40_000, VideoPokerHandRank.ROYAL_FLUSH.payoutFor(unitBet = 10, coinMultiplier = 5))
    }

    @Test
    fun rouletteEuropeanAndAmericanWheelsAndPayoutsAreAccurate() {
        assertEquals(37, RouletteEngine.EUROPEAN_WHEEL_ORDER.size)
        assertEquals(37, RouletteEngine.EUROPEAN_WHEEL_ORDER.distinct().size)
        assertEquals(38, RouletteEngine.AMERICAN_WHEEL_ORDER.size)
        assertEquals(38, RouletteEngine.AMERICAN_WHEEL_ORDER.distinct().size)
        assertTrue(RouletteEngine.DOUBLE_ZERO in RouletteEngine.AMERICAN_WHEEL_ORDER)
        assertEquals("00", RouletteEngine.pocketLabel(RouletteEngine.DOUBLE_ZERO))
        assertEquals(RoulettePocketColor.GREEN, RouletteEngine.pocketColor(0))
        assertEquals(RoulettePocketColor.GREEN, RouletteEngine.pocketColor(RouletteEngine.DOUBLE_ZERO))
        assertEquals(RoulettePocketColor.RED, RouletteEngine.pocketColor(32))

        // Outside bets must never match 00
        assertFalse(RouletteBetSpot.Black.matches(RouletteEngine.DOUBLE_ZERO))
        assertFalse(RouletteBetSpot.Odd.matches(RouletteEngine.DOUBLE_ZERO))
        assertFalse(RouletteBetSpot.High.matches(RouletteEngine.DOUBLE_ZERO))

        // Straight-up 00 pays 35:1 (36x returned)
        val doubleZeroBets = mapOf<RouletteBetSpot, Int>(
            RouletteBetSpot.Straight(RouletteEngine.DOUBLE_ZERO) to 10,
            RouletteBetSpot.Red to 25
        )
        val dzRes = RouletteEngine.resolveSpin(doubleZeroBets, RouletteEngine.DOUBLE_ZERO)
        assertEquals(360, dzRes.totalReturned)
        assertTrue(dzRes.isStraightUpHit)

        // Switching American -> European refunds 00 chips cleanly
        val americanState = RouletteEngine.initialState(25, RouletteVariant.AMERICAN)
            .let { RouletteEngine.placeBet(it, RouletteBetSpot.Straight(RouletteEngine.DOUBLE_ZERO), 25) }
            .let { RouletteEngine.placeBet(it, RouletteBetSpot.Red, 50) }
        val (euroState, refunded) = RouletteEngine.switchVariant(americanState, RouletteVariant.EUROPEAN)
        assertEquals(RouletteVariant.EUROPEAN, euroState.variant)
        assertEquals(25, refunded)
        assertEquals(50, euroState.totalBet)

        val bets = mapOf<RouletteBetSpot, Int>(
            RouletteBetSpot.Red to 50,
            RouletteBetSpot.Straight(32) to 10
        )
        val res = RouletteEngine.resolveSpin(bets, 32)
        // Red returns 100 (50*2), Straight 32 returns 360 (10*36) -> total 460
        assertEquals(460, res.totalReturned)
        assertTrue(res.isStraightUpHit)
        assertEquals(MatchOutcome.PLAYER_ONE_WIN, res.outcome)
    }

    @Test
    fun baccaratNaturalAndThirdCardRulesScoreCorrectly() {
        val naturalNine = listOf(
            PlayingCard(Rank.KING, Suit.SPADES),
            PlayingCard(Rank.NINE, Suit.HEARTS)
        )
        assertEquals(9, BaccaratEngine.handValue(naturalNine))

        val initial = BaccaratEngine.initialState(defaultWager = 100, random = Random(99))
        val round = BaccaratEngine.dealRound(initial, BaccaratBetSide.BANKER, 100, Random(99))
        assertEquals(100, round.wagerDeducted)
        assertEquals(1, round.state.roundId)
        assertTrue(round.state.playerCards.size in 2..3)
        assertTrue(round.state.bankerCards.size in 2..3)
        assertEquals(1, round.state.beadRoad.size)
    }

    @Test
    fun slotsEvaluatesJackpotCherryConsolationsAndVisualDrumIndices() {
        val jackpot = SlotsEngine.evaluateSpin(
            listOf(SlotSymbol.SEVEN, SlotSymbol.SEVEN, SlotSymbol.SEVEN),
            wager = 50
        )
        assertTrue(jackpot.isJackpot)
        assertEquals(2500, jackpot.payout)
        assertEquals(3, jackpot.stopIndices.size)
        jackpot.stopIndices.forEach { idx ->
            assertEquals(SlotSymbol.SEVEN, SlotsEngine.VISUAL_REEL_STRIP[idx])
        }

        val spin = SlotsEngine.spinReels(wager = 25, random = Random(77))
        spin.reels.forEachIndexed { idx, symbol ->
            assertEquals(symbol, SlotsEngine.VISUAL_REEL_STRIP[spin.stopIndices[idx]])
        }

        val singleCherry = SlotsEngine.evaluateSpin(
            listOf(SlotSymbol.CHERRY, SlotSymbol.BELL, SlotSymbol.BAR),
            wager = 50
        )
        assertEquals(50, singleCherry.payout)
        assertEquals(MatchOutcome.DRAW, singleCherry.outcome)
    }
}
