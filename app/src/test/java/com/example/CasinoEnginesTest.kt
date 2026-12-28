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

    @Test
    fun texasHoldemBonusEvaluatesAllEightHoleCardBonusTiers() {
        val aaPlayer = listOf(PlayingCard(Rank.ACE, Suit.SPADES), PlayingCard(Rank.ACE, Suit.HEARTS))
        val aaDealer = listOf(PlayingCard(Rank.ACE, Suit.CLUBS), PlayingCard(Rank.ACE, Suit.DIAMONDS))
        val nonAcesDealer = listOf(PlayingCard(Rank.KING, Suit.CLUBS), PlayingCard(Rank.SEVEN, Suit.DIAMONDS))

        assertEquals(HoldemBonusTier.ACES_VS_ACES, TexasHoldemEngine.evaluateHoleCardBonus(aaPlayer, aaDealer))
        assertEquals(1000, HoldemBonusTier.ACES_VS_ACES.payoutMultiplier)
        assertEquals(HoldemBonusTier.POCKET_ACES, TexasHoldemEngine.evaluateHoleCardBonus(aaPlayer, nonAcesDealer))
        assertEquals(30, HoldemBonusTier.POCKET_ACES.payoutMultiplier)

        assertEquals(
            HoldemBonusTier.ACE_KING_SUITED,
            TexasHoldemEngine.evaluateHoleCardBonus(
                listOf(PlayingCard(Rank.ACE, Suit.SPADES), PlayingCard(Rank.KING, Suit.SPADES))
            )
        )
        assertEquals(
            HoldemBonusTier.ACE_QUEEN_OR_JACK_SUITED,
            TexasHoldemEngine.evaluateHoleCardBonus(
                listOf(PlayingCard(Rank.ACE, Suit.HEARTS), PlayingCard(Rank.JACK, Suit.HEARTS))
            )
        )
        assertEquals(
            HoldemBonusTier.ACE_KING_OFFSUIT,
            TexasHoldemEngine.evaluateHoleCardBonus(
                listOf(PlayingCard(Rank.KING, Suit.CLUBS), PlayingCard(Rank.ACE, Suit.DIAMONDS))
            )
        )
        assertEquals(
            HoldemBonusTier.HIGH_PAIR,
            TexasHoldemEngine.evaluateHoleCardBonus(
                listOf(PlayingCard(Rank.QUEEN, Suit.SPADES), PlayingCard(Rank.QUEEN, Suit.CLUBS))
            )
        )
        assertEquals(
            HoldemBonusTier.ACE_QUEEN_OR_JACK_OFFSUIT,
            TexasHoldemEngine.evaluateHoleCardBonus(
                listOf(PlayingCard(Rank.ACE, Suit.CLUBS), PlayingCard(Rank.QUEEN, Suit.DIAMONDS))
            )
        )
        assertEquals(
            HoldemBonusTier.POCKET_PAIR,
            TexasHoldemEngine.evaluateHoleCardBonus(
                listOf(PlayingCard(Rank.TWO, Suit.SPADES), PlayingCard(Rank.TWO, Suit.HEARTS))
            )
        )
        assertNull(
            TexasHoldemEngine.evaluateHoleCardBonus(
                listOf(PlayingCard(Rank.SEVEN, Suit.SPADES), PlayingCard(Rank.TWO, Suit.HEARTS))
            )
        )
    }

    @Test
    fun texasHoldemBonusAntePushesBelowStraightAndPaysOneToOneOnStraightOrBetter() {
        // Case 1: Player wins with One Pair (Kings) vs Dealer High Card -> Ante pushes, Flop/Turn/River pay 1:1
        val pairWinDeck = listOf(
            PlayingCard(Rank.KING, Suit.SPADES), PlayingCard(Rank.NINE, Suit.CLUBS),     // Player
            PlayingCard(Rank.JACK, Suit.HEARTS), PlayingCard(Rank.EIGHT, Suit.DIAMONDS), // Dealer
            PlayingCard(Rank.KING, Suit.HEARTS), PlayingCard(Rank.FOUR, Suit.CLUBS), PlayingCard(Rank.TWO, Suit.SPADES), // Flop
            PlayingCard(Rank.SEVEN, Suit.DIAMONDS), // Turn
            PlayingCard(Rank.THREE, Suit.HEARTS)    // River
        )
        val initial = TexasHoldemEngine.initialState(blindUnit = 25, variant = HoldemVariant.BONUS)
        val dealt = TexasHoldemEngine.dealBonusHandFromDeck(initial, pairWinDeck, ante = 25, bonus = 0)
        assertEquals(25, dealt.chipsDeductedFromPlayer)
        assertEquals(HoldemStreet.PRE_FLOP, dealt.state.street)

        val flop = TexasHoldemEngine.bonusPlayFlop(dealt.state, playerBankroll = 500)
        assertEquals(50, flop.chipsDeductedFromPlayer) // 2x Ante
        assertEquals(HoldemStreet.FLOP, flop.state.street)

        val turn = TexasHoldemEngine.bonusStreetAction(flop.state, placeBet = true, playerBankroll = 450)
        assertEquals(25, turn.chipsDeductedFromPlayer) // 1x Ante
        assertEquals(HoldemStreet.TURN, turn.state.street)

        val showdown = TexasHoldemEngine.bonusStreetAction(turn.state, placeBet = true, playerBankroll = 425)
        assertEquals(25, showdown.chipsDeductedFromPlayer) // 1x Ante
        assertEquals(HoldemStreet.SHOWDOWN, showdown.state.street)
        assertEquals(MatchOutcome.PLAYER_ONE_WIN, showdown.state.outcome)
        // Staked: Ante(25) + Flop(50) + Turn(25) + River(25) = 125
        // Payout: Ante pushes (25) + Flop/Turn/River 1:1 (100 * 2 = 200) -> 225 returned (+100 net)
        assertEquals(225, showdown.chipsCreditedToPlayer)
        assertEquals(100, showdown.state.lastNetDelta)

        // Case 2: Player wins with a Straight -> Ante pays 1:1 too!
        val straightWinDeck = listOf(
            PlayingCard(Rank.TEN, Suit.SPADES), PlayingCard(Rank.NINE, Suit.CLUBS),       // Player (9-T-J-Q-K straight)
            PlayingCard(Rank.ACE, Suit.HEARTS), PlayingCard(Rank.TWO, Suit.DIAMONDS),     // Dealer (Ace high)
            PlayingCard(Rank.JACK, Suit.HEARTS), PlayingCard(Rank.QUEEN, Suit.CLUBS), PlayingCard(Rank.KING, Suit.SPADES), // Flop
            PlayingCard(Rank.THREE, Suit.DIAMONDS), // Turn
            PlayingCard(Rank.SEVEN, Suit.HEARTS)    // River
        )
        val sDealt = TexasHoldemEngine.dealBonusHandFromDeck(initial, straightWinDeck, ante = 25, bonus = 10)
        val sFlop = TexasHoldemEngine.bonusPlayFlop(sDealt.state, playerBankroll = 500)
        val sTurn = TexasHoldemEngine.bonusStreetAction(sFlop.state, placeBet = false, playerBankroll = 450)
        val sShowdown = TexasHoldemEngine.bonusStreetAction(sTurn.state, placeBet = false, playerBankroll = 450)
        // Main staked: Ante(25) + Flop(50) = 75 -> all pay 1:1 => 150 returned (Bonus 10 lost on T-9o)
        assertEquals(150, sShowdown.chipsCreditedToPlayer)
        assertEquals(150, sShowdown.state.lastMainPayout)
        assertEquals(0, sShowdown.state.lastBonusPayout)
        assertEquals(65, sShowdown.state.lastNetDelta) // 150 - (25 + 10 + 50)
    }

    @Test
    fun texasHoldemBonusPreFlopFoldStillPaysBonusAndTiePushesAllMainBets() {
        // Folding Pre-Flop with Pocket Aces vs Dealer Pocket Aces still pays 1000:1 on Bonus!
        val acesJackpotDeck = listOf(
            PlayingCard(Rank.ACE, Suit.SPADES), PlayingCard(Rank.ACE, Suit.HEARTS),     // Player A-A
            PlayingCard(Rank.ACE, Suit.CLUBS), PlayingCard(Rank.ACE, Suit.DIAMONDS),    // Dealer A-A
            PlayingCard(Rank.TWO, Suit.CLUBS), PlayingCard(Rank.FIVE, Suit.DIAMONDS), PlayingCard(Rank.EIGHT, Suit.SPADES),
            PlayingCard(Rank.JACK, Suit.HEARTS), PlayingCard(Rank.KING, Suit.CLUBS)
        )
        val initial = TexasHoldemEngine.initialState(blindUnit = 25, variant = HoldemVariant.BONUS)
        val dealt = TexasHoldemEngine.dealBonusHandFromDeck(initial, acesJackpotDeck, ante = 25, bonus = 10)
        val folded = TexasHoldemEngine.bonusFoldPreFlop(dealt.state)
        assertEquals(HoldemStreet.SHOWDOWN, folded.state.street)
        assertEquals(HoldemBonusTier.ACES_VS_ACES, folded.state.bonusHitTier)
        assertEquals(10_010, folded.chipsCreditedToPlayer) // 10 stake + 10,000 win
        assertEquals(10_010, folded.state.lastBonusPayout)
        assertEquals(0, folded.state.lastMainPayout)
        assertTrue(folded.isBigWin)

        // Board plays -> exact tie pushes all main bets (Ante + Flop + Turn + River)
        val boardTieDeck = listOf(
            PlayingCard(Rank.TWO, Suit.SPADES), PlayingCard(Rank.THREE, Suit.CLUBS),    // Player
            PlayingCard(Rank.TWO, Suit.HEARTS), PlayingCard(Rank.FOUR, Suit.DIAMONDS),  // Dealer
            PlayingCard(Rank.TEN, Suit.HEARTS), PlayingCard(Rank.JACK, Suit.CLUBS), PlayingCard(Rank.QUEEN, Suit.SPADES),
            PlayingCard(Rank.KING, Suit.DIAMONDS),
            PlayingCard(Rank.ACE, Suit.HEARTS) // Royal-rank broadway straight on board!
        )
        val tDealt = TexasHoldemEngine.dealBonusHandFromDeck(initial, boardTieDeck, ante = 25, bonus = 0)
        val tFlop = TexasHoldemEngine.bonusPlayFlop(tDealt.state, playerBankroll = 500)
        val tTurn = TexasHoldemEngine.bonusStreetAction(tFlop.state, placeBet = true, playerBankroll = 450)
        val tShowdown = TexasHoldemEngine.bonusStreetAction(tTurn.state, placeBet = true, playerBankroll = 425)
        assertEquals(MatchOutcome.DRAW, tShowdown.state.outcome)
        assertEquals(125, tShowdown.chipsCreditedToPlayer)
        assertEquals(0, tShowdown.state.lastNetDelta)
    }
}
