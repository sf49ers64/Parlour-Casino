package com.example.engine

import kotlin.random.Random

enum class Suit(val symbol: String, val isRed: Boolean, val displayName: String) {
    SPADES("♠", false, "Spades"),
    HEARTS("♥", true, "Hearts"),
    DIAMONDS("♦", true, "Diamonds"),
    CLUBS("♣", false, "Clubs")
}

enum class Rank(val label: String, val pokerValue: Int, val blackjackValue: Int, val baccaratValue: Int) {
    TWO("2", 2, 2, 2),
    THREE("3", 3, 3, 3),
    FOUR("4", 4, 4, 4),
    FIVE("5", 5, 5, 5),
    SIX("6", 6, 6, 6),
    SEVEN("7", 7, 7, 7),
    EIGHT("8", 8, 8, 8),
    NINE("9", 9, 9, 9),
    TEN("10", 10, 10, 0),
    JACK("J", 11, 10, 0),
    QUEEN("Q", 12, 10, 0),
    KING("K", 13, 10, 0),
    ACE("A", 14, 11, 1)
}

data class PlayingCard(
    val rank: Rank,
    val suit: Suit,
    val id: Int = 0
) {
    val shortName: String get() = "${rank.label}${suit.symbol}"
}

object DeckFactory {
    fun standardDeck(deckCount: Int = 1, random: Random = Random.Default): List<PlayingCard> {
        val list = ArrayList<PlayingCard>(52 * deckCount)
        var counter = 0
        repeat(deckCount) {
            for (suit in Suit.entries) {
                for (rank in Rank.entries) {
                    list.add(PlayingCard(rank, suit, counter++))
                }
            }
        }
        return list.shuffled(random)
    }
}

enum class PokerHandCategory(val tier: Int, val displayName: String) {
    HIGH_CARD(0, "High Card"),
    ONE_PAIR(1, "One Pair"),
    TWO_PAIR(2, "Two Pair"),
    THREE_OF_A_KIND(3, "Three of a Kind"),
    STRAIGHT(4, "Straight"),
    FLUSH(5, "Flush"),
    FULL_HOUSE(6, "Full House"),
    FOUR_OF_A_KIND(7, "Four of a Kind"),
    STRAIGHT_FLUSH(8, "Straight Flush"),
    ROYAL_FLUSH(9, "Royal Flush")
}

data class EvaluatedPokerHand(
    val category: PokerHandCategory,
    val tieBreakers: List<Int>,
    val bestFive: List<PlayingCard>,
    val description: String
) : Comparable<EvaluatedPokerHand> {
    override fun compareTo(other: EvaluatedPokerHand): Int {
        if (category.tier != other.category.tier) {
            return category.tier.compareTo(other.category.tier)
        }
        val size = minOf(tieBreakers.size, other.tieBreakers.size)
        for (i in 0 until size) {
            if (tieBreakers[i] != other.tieBreakers[i]) {
                return tieBreakers[i].compareTo(other.tieBreakers[i])
            }
        }
        return 0
    }
}

object PokerHandEvaluator {

    fun evaluateBest(cards: List<PlayingCard>): EvaluatedPokerHand {
        require(cards.size >= 5) { "Need at least 5 cards to evaluate a poker hand" }
        if (cards.size == 5) return evaluateFive(cards)

        var best: EvaluatedPokerHand? = null
        val n = cards.size
        for (a in 0 until n - 4) {
            for (b in a + 1 until n - 3) {
                for (c in b + 1 until n - 2) {
                    for (d in c + 1 until n - 1) {
                        for (e in d + 1 until n) {
                            val candidate = evaluateFive(listOf(cards[a], cards[b], cards[c], cards[d], cards[e]))
                            if (best == null || candidate > best) {
                                best = candidate
                            }
                        }
                    }
                }
            }
        }
        return best!!
    }

    fun evaluateFive(cards: List<PlayingCard>): EvaluatedPokerHand {
        val sorted = cards.sortedByDescending { it.rank.pokerValue }
        val values = sorted.map { it.rank.pokerValue }
        val isFlush = sorted.all { it.suit == sorted.first().suit }

        val uniqueDesc = values.distinct()
        val straightHigh: Int? = when {
            uniqueDesc.size == 5 && uniqueDesc.first() - uniqueDesc.last() == 4 -> uniqueDesc.first()
            uniqueDesc == listOf(14, 5, 4, 3, 2) -> 5 // Wheel straight A-2-3-4-5
            else -> null
        }

        val groups = values.groupingBy { it }.eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key })

        return when {
            isFlush && straightHigh == 14 -> EvaluatedPokerHand(
                PokerHandCategory.ROYAL_FLUSH, listOf(14), sorted, "Royal Flush"
            )
            isFlush && straightHigh != null -> EvaluatedPokerHand(
                PokerHandCategory.STRAIGHT_FLUSH, listOf(straightHigh), sorted,
                "Straight Flush (${rankName(straightHigh)} High)"
            )
            groups[0].value == 4 -> {
                val quad = groups[0].key
                val kicker = groups[1].key
                EvaluatedPokerHand(
                    PokerHandCategory.FOUR_OF_A_KIND, listOf(quad, kicker), sorted,
                    "Four of a Kind (${rankPlural(quad)})"
                )
            }
            groups[0].value == 3 && groups[1].value == 2 -> {
                val trips = groups[0].key
                val pair = groups[1].key
                EvaluatedPokerHand(
                    PokerHandCategory.FULL_HOUSE, listOf(trips, pair), sorted,
                    "Full House (${rankPlural(trips)} over ${rankPlural(pair)})"
                )
            }
            isFlush -> EvaluatedPokerHand(
                PokerHandCategory.FLUSH, values, sorted,
                "Flush (${rankName(values.first())} High)"
            )
            straightHigh != null -> EvaluatedPokerHand(
                PokerHandCategory.STRAIGHT, listOf(straightHigh), sorted,
                "Straight (${rankName(straightHigh)} High)"
            )
            groups[0].value == 3 -> {
                val trips = groups[0].key
                val kickers = groups.drop(1).map { it.key }
                EvaluatedPokerHand(
                    PokerHandCategory.THREE_OF_A_KIND, listOf(trips) + kickers, sorted,
                    "Three of a Kind (${rankPlural(trips)})"
                )
            }
            groups[0].value == 2 && groups[1].value == 2 -> {
                val highP = groups[0].key
                val lowP = groups[1].key
                val kicker = groups[2].key
                EvaluatedPokerHand(
                    PokerHandCategory.TWO_PAIR, listOf(highP, lowP, kicker), sorted,
                    "Two Pair (${rankPlural(highP)} & ${rankPlural(lowP)})"
                )
            }
            groups[0].value == 2 -> {
                val pair = groups[0].key
                val kickers = groups.drop(1).map { it.key }
                EvaluatedPokerHand(
                    PokerHandCategory.ONE_PAIR, listOf(pair) + kickers, sorted,
                    "Pair of ${rankPlural(pair)}"
                )
            }
            else -> EvaluatedPokerHand(
                PokerHandCategory.HIGH_CARD, values, sorted,
                "${rankName(values.first())} High"
            )
        }
    }

    private fun rankName(v: Int): String = when (v) {
        14 -> "Ace"
        13 -> "King"
        12 -> "Queen"
        11 -> "Jack"
        else -> v.toString()
    }

    private fun rankPlural(v: Int): String = when (v) {
        14 -> "Aces"
        13 -> "Kings"
        12 -> "Queens"
        11 -> "Jacks"
        6 -> "Sixes"
        else -> "${v}s"
    }
}
