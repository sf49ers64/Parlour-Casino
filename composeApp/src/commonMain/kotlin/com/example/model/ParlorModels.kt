package com.example.model

import com.example.resources.Res
import com.example.resources.img_rival_captain_1797222828736
import com.example.resources.img_rival_duchess_1797222828540
import com.example.resources.img_rival_professor_1797222827787
import com.example.resources.img_thumb_baccarat
import com.example.resources.img_thumb_blackjack
import com.example.resources.img_thumb_roulette
import com.example.resources.img_thumb_slots
import com.example.resources.img_thumb_texas_holdem
import com.example.resources.img_thumb_video_poker
import org.jetbrains.compose.resources.DrawableResource

enum class CasinoGameType(
    val id: String,
    val title: String,
    val subtitle: String,
    val tagline: String,
    val category: String,
    val tableDescriptor: String,
    val thumbnailRes: DrawableResource,
    val minBetMultiplier: Int = 1
) {
    BLACKJACK(
        id = "blackjack",
        title = "Blackjack",
        subtitle = "Classic 21",
        tagline = "Hit, stand, double & split pairs — Blackjack pays 3:2",
        category = "Table Cards",
        tableDescriptor = "6-Deck Shoe · 3:2",
        thumbnailRes = Res.drawable.img_thumb_blackjack,
        minBetMultiplier = 1
    ),
    TEXAS_HOLDEM(
        id = "texas_holdem",
        title = "Texas Hold'em",
        subtitle = "Heads-Up & Bonus",
        tagline = "Play Heads-Up vs your host or casino Texas Hold'em Bonus (up to 1000:1)",
        category = "Poker Table",
        tableDescriptor = "Heads-Up & Bonus · 1000:1",
        thumbnailRes = Res.drawable.img_thumb_texas_holdem,
        minBetMultiplier = 1
    ),
    VIDEO_POKER(
        id = "video_poker",
        title = "Video Poker",
        subtitle = "Jacks or Better",
        tagline = "Hold your strongest cards and draw for a Royal Flush",
        category = "Draw Poker",
        tableDescriptor = "9/6 Full Pay · 5-Card",
        thumbnailRes = Res.drawable.img_thumb_video_poker,
        minBetMultiplier = 1
    ),
    ROULETTE(
        id = "roulette",
        title = "Roulette",
        subtitle = "European & American",
        tagline = "Switch between 0 & 00 wheels, stack chips & spin",
        category = "Spinning Wheel",
        tableDescriptor = "0 & 00 Wheels · 35:1",
        thumbnailRes = Res.drawable.img_thumb_roulette,
        minBetMultiplier = 1
    ),
    BACCARAT(
        id = "baccarat",
        title = "Baccarat",
        subtitle = "Punto Banco",
        tagline = "Back Player, Banker or Tie with official third-card rules",
        category = "Grand Salon",
        tableDescriptor = "Natural 8 & 9 · Road",
        thumbnailRes = Res.drawable.img_thumb_baccarat,
        minBetMultiplier = 1
    ),
    SLOTS(
        id = "slots",
        title = "Classic Slots",
        subtitle = "Three-Reel Brass",
        tagline = "Spin lucky sevens, diamonds & brass bells for jackpots",
        category = "Parlour Reels",
        tableDescriptor = "3 Reels · Up to 50×",
        thumbnailRes = Res.drawable.img_thumb_slots,
        minBetMultiplier = 1
    )
}

/** Length of the on-table riffle-shuffle animation; cards are dealt after it finishes. */
const val SHUFFLE_ANIMATION_MS = 900

enum class Difficulty(val label: String, val depthLabel: String) {
    NOVICE("Novice", "Friendly parlour pace"),
    CLUB("Club", "Sharp salon regular"),
    MASTER("Master", "Calculating high roller")
}

enum class TableStakes(
    val id: String,
    val label: String,
    val baseUnit: Int,
    val chipValues: List<Int>
) {
    PARLOR(
        id = "parlor",
        label = "Parlour",
        baseUnit = 10,
        chipValues = listOf(10, 25, 50, 100)
    ),
    SALON(
        id = "salon",
        label = "Salon",
        baseUnit = 25,
        chipValues = listOf(25, 50, 100, 250)
    ),
    HIGH_ROLLER(
        id = "high_roller",
        label = "High Roller",
        baseUnit = 100,
        chipValues = listOf(100, 250, 500, 1000)
    );

    companion object {
        fun fromId(id: String): TableStakes = entries.find { it.id == id } ?: PARLOR
    }
}

enum class RivalId(
    val id: String,
    val displayName: String,
    val title: String,
    val signatureGame: CasinoGameType,
    val defaultDifficulty: Difficulty,
    /** Each host runs one table tier: stakes and Poker AI strength are grouped together. */
    val stakes: TableStakes,
    val bio: String,
    val portraitRes: DrawableResource,
    val greetings: List<String>,
    val playerGoodMoveQuips: List<String>,
    val rivalGoodMoveQuips: List<String>,
    val thinkingQuips: List<String>,
    val hintQuips: List<String>,
    val rivalWinQuips: List<String>,
    val playerWinQuips: List<String>,
    val drawQuips: List<String>
) {
    CAPTAIN(
        id = "captain",
        displayName = "Capt. Redbeard",
        title = "Jovial Riverboat Dealer",
        signatureGame = CasinoGameType.BLACKJACK,
        defaultDifficulty = Difficulty.NOVICE,
        stakes = TableStakes.PARLOR,
        bio = "A hearty retired navigator who dealt cards by brass lantern light from New Orleans to Monte Carlo.",
        portraitRes = Res.drawable.img_rival_captain_1797222828736,
        greetings = listOf(
            "Ahoy! Fresh deck's riffled and the felt is warm—place your chips!",
            "Steady as she goes, friend! Let's see if lady luck sails with you tonight.",
            "Pull up a velvet chair—the parlour shoe is freshly shuffled!"
        ),
        playerGoodMoveQuips = listOf(
            "Blimey! Now that's a bold play worthy of a seasoned captain!",
            "Ha! Look at those cards—you've got wind in your sails!",
            "Well played, matey! Nearly knocked my compass off the table!"
        ),
        rivalGoodMoveQuips = listOf(
            "Har! Full steam ahead—let's see if you can weather this hand!",
            "The house tide rolls in, friend!",
            "Steady hands at the helm—watch this card!"
        ),
        thinkingQuips = listOf(
            "Squinting at the cards...",
            "Weighing the pot by lantern light...",
            "Checking which way the winds blow..."
        ),
        hintQuips = listOf(
            "Need a lighthouse beacon? Try the play I've marked for ye!",
            "If I were holding your hand, matey, I'd steer right there."
        ),
        rivalWinQuips = listOf(
            "The house sweeps the felt! Care to deal another hand?",
            "Smooth sailing for the dealer! Ready to win those chips back?"
        ),
        playerWinQuips = listOf(
            "You cleaned out my table fair and square! Tip of the cap!",
            "Splendid hand! Take the stack—you earned every chip!"
        ),
        drawQuips = listOf(
            "Dead calm! A fair push—your chips stay right where they are.",
            "Honors even across the baize! Deal the next one?"
        )
    ),
    DUCHESS(
        id = "duchess",
        displayName = "Lady Evelyn",
        title = "Grand Salon Hostess",
        signatureGame = CasinoGameType.ROULETTE,
        defaultDifficulty = Difficulty.CLUB,
        stakes = TableStakes.SALON,
        bio = "Toast of the Monte Carlo salons. Reads poker tells over Darjeeling tea and adores the spin of a silver wheel.",
        portraitRes = Res.drawable.img_rival_duchess_1797222828540,
        greetings = listOf(
            "Delightful—the champagne is chilled and the deck is cut. Your wager?",
            "Welcome to the Grand Salon. Shall we test your poise tonight?",
            "Place your chips with elegance, darling—let the cards speak."
        ),
        playerGoodMoveQuips = listOf(
            "Oh, how daring! A truly aristocratic stroke of fortune.",
            "Bravo—exquisite timing across the baize!",
            "Impressive composure. You play like a salon regular."
        ),
        rivalGoodMoveQuips = listOf(
            "A rather tidy turn of the cards, wouldn't you agree?",
            "Everything falls into velvet order.",
            "Never underestimate a calm hand in the drawing room."
        ),
        thinkingQuips = listOf(
            "Reading the table...",
            "Considering an elegant raise...",
            "One moment, darling..."
        ),
        hintQuips = listOf(
            "A small salon courtesy—the numbers favor this choice.",
            "If I were holding those cards, I'd play the highlighted line."
        ),
        rivalWinQuips = listOf(
            "Fortune favors the salon this hand. Shall we deal again?",
            "A lovely coup—care to press your luck once more?"
        ),
        playerWinQuips = listOf(
            "Magnificently played! Those chips belong in your stack.",
            "Well! Color me thoroughly outmaneuvered. Splendid win!"
        ),
        drawQuips = listOf(
            "A poised push—neither side yields a chip!",
            "Perfectly matched hands. Let's settle it on the next deal!"
        )
    ),
    PROFESSOR(
        id = "professor",
        displayName = "Prof. Barnaby",
        title = "Probability Scholar",
        signatureGame = CasinoGameType.TEXAS_HOLDEM,
        defaultDifficulty = Difficulty.MASTER,
        stakes = TableStakes.HIGH_ROLLER,
        bio = "Author of seven monographs on card combinatorics and expected value. Speaks gently, calculates every out.",
        portraitRes = Res.drawable.img_rival_professor_1797222827787,
        greetings = listOf(
            "Splendid! Nothing sharpens probability intuition like a classic casino table.",
            "Adjusting my spectacles—let's see what variance brings this evening!",
            "Fifty-two cards, infinite stories in combinatorics. Place your bet!"
        ),
        playerGoodMoveQuips = listOf(
            "Fascinating! Positive expected value right out of the textbook!",
            "Aha! A statistically sound maneuver—well spotted!",
            "My word, that shifts the pot odds considerably!"
        ),
        rivalGoodMoveQuips = listOf(
            "Observe how expected value governs the long run.",
            "A disciplined line—your reply should be instructive.",
            "Just as Bayes' theorem suggests—let's see the next card."
        ),
        thinkingQuips = listOf(
            "Calculating pot odds...",
            "Counting remaining outs...",
            "Evaluating the distribution..."
        ),
        hintQuips = listOf(
            "A scholar's tip: mathematically, that option yields the highest EV.",
            "Consider the highlighted play—it maximizes your expected return."
        ),
        rivalWinQuips = listOf(
            "The odds converged in my favor! Shall we test another sample?",
            "A most illuminating hand! Ready for the next deal?"
        ),
        playerWinQuips = listOf(
            "Extraordinary! I must record that hand in my ledger!",
            "Masterfully played! You beat both me and the variance!"
        ),
        drawQuips = listOf(
            "Statistical equilibrium—a clean split!",
            "Identical strength! Let's draw fresh cards."
        )
    );

    companion object {
        fun fromId(id: String): RivalId = entries.find { it.id == id } ?: DUCHESS
    }

    /** e.g. "Salon Stakes · Club AI" */
    val tierLabel: String get() = "${stakes.label} Stakes · ${defaultDifficulty.label} AI"
}

enum class MatchOutcome {
    ONGOING,
    PLAYER_ONE_WIN,
    PLAYER_TWO_WIN,
    DRAW
}

data class SessionTally(
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0
) {
    val played: Int get() = wins + draws + losses
}

data class RuleSection(
    val heading: String,
    val body: String
)

data class GameRulebook(
    val game: CasinoGameType,
    val objective: String,
    val sections: List<RuleSection>,
    val parlorTip: String
)

object ParlorRulebooks {
    fun forGame(game: CasinoGameType): GameRulebook = when (game) {
        CasinoGameType.BLACKJACK -> GameRulebook(
            game = game,
            objective = "Beat the dealer's hand by getting closer to 21 without exceeding 21.",
            sections = listOf(
                RuleSection("Card Values", "Number cards count as face value, Jacks/Queens/Kings count as 10, and Aces count as 11 or 1—automatically adjusting to prevent a bust."),
                RuleSection("Actions", "Tap Deal after setting your chip wager. Choose Hit for another card, Stand to keep your total, Double to double your wager for exactly one card, or Split when dealt a pair."),
                RuleSection("Payouts & Dealer Rules", "A natural two-card 21 (Blackjack) pays 3:2. Regular wins pay 1:1, and ties push (wager returned). The dealer stands on all 17s.")
            ),
            parlorTip = "Always stand on hard 17+, double down on 11 against most dealer upcards, and split Aces and Eights."
        )
        CasinoGameType.TEXAS_HOLDEM -> GameRulebook(
            game = game,
            objective = "Play classic Heads-Up No-Limit Hold'em against a parlour rival, or toggle to Texas Hold'em Bonus to face the house with an optional Hole-Card Bonus side bet.",
            sections = listOf(
                RuleSection("Heads-Up Hold'em", "Each player receives 2 private hole cards and bets across Pre-Flop, Flop (3 shared cards), Turn (4th card), and River (5th card) using Check, Call, Raise, All-In, or Fold."),
                RuleSection("Texas Hold'em Bonus", "Post an Ante (plus an optional Bonus side bet). After seeing your 2 hole cards, Fold or Bet Flop (2× Ante). On the Flop and Turn, Check or Bet 1× Ante. There is no post-River bet—both hands go straight to Showdown."),
                RuleSection("Bonus Main-Game Payouts", "Winning Flop, Turn, and River bets pay 1:1. A winning Ante pays 1:1 with a Straight or better and pushes on lower winning hands. Ties push all main wagers."),
                RuleSection("Hole-Card Bonus Side Bet", "Evaluated on your 2 hole cards (even if you fold Pre-Flop): A-A vs. Dealer A-A (1000:1), A-A (30:1), A-K suited (25:1), A-Q/A-J suited (20:1), A-K offsuit (15:1), K-K/Q-Q/J-J (10:1), A-Q/A-J offsuit (5:1), and 10-10 down to 2-2 (3:1).")
            ),
            parlorTip = "In Texas Hold'em Bonus, stay in for the 2× Flop bet with most playable hands—only fold weak unsuited low cards like 7-2 through 8-3."
        )
        CasinoGameType.VIDEO_POKER -> GameRulebook(
            game = game,
            objective = "Build the highest-ranking 5-card poker hand on a single draw to multiply your wager up to 250× (800× at max bet).",
            sections = listOf(
                RuleSection("Deal & Hold", "Choose your 1×–5× coin multiplier and tap Deal. Five cards flip face up; tap any cards you wish to HOLD in place."),
                RuleSection("The Draw", "Tap Draw to replace every unheld card from the remaining 47-card deck. Your final hand is evaluated instantly."),
                RuleSection("9/6 Jacks or Better Paytable", "Jacks or Better (1×), Two Pair (2×), Three of a Kind (3×), Straight (4×), Flush (6×), Full House (9×), Four of a Kind (25×), Straight Flush (50×), Royal Flush (250×, or 800× at 5-coin max!).")
            ),
            parlorTip = "Always hold a high pair (Jacks or better) over a single unsuited high card, and keep 4 cards to a Royal or Straight Flush!"
        )
        CasinoGameType.ROULETTE -> GameRulebook(
            game = game,
            objective = "Predict which numbered pocket on the spinning European (0) or American (0 & 00) wheel the ivory ball will land in.",
            sections = listOf(
                RuleSection("European vs. American", "Toggle wheels right on the table! European uses 37 pockets with a single green 0 (2.70% edge), while American uses 38 pockets adding green 00 (5.26% edge)."),
                RuleSection("Outside & Inside Bets", "Switch cleanly between Outside bets (Red/Black, Even/Odd, 1–18/19–36 at 1:1; Dozens at 2:1) and Straight-Up Inside Numbers (0, 00, 1–36 paying 35:1)."),
                RuleSection("Stacking & Rebet", "Pick a chip value and stack wagers across as many spots as you like before tapping Spin Wheel. Tap Rebet to replay your previous layout instantly.")
            ),
            parlorTip = "European single-zero Roulette offers noticeably friendlier odds than double-zero American wheels, though calling 00 straight-up for 35:1 is a classic thrill!"
        )
        CasinoGameType.BACCARAT -> GameRulebook(
            game = game,
            objective = "Wager on whether the Player hand or Banker hand will finish closest to a total of 9—or call a Tie.",
            sections = listOf(
                RuleSection("Scoring to 9", "Aces count as 1, 2–9 count at face value, and 10/J/Q/K count as 0. Only the last digit counts (e.g., 7 + 8 = 15 -> 5)."),
                RuleSection("Natural & Third-Card Rules", "An 8 or 9 on the first two cards is a Natural and ends the round immediately. Otherwise, official Punto Banco drawing rules apply automatically."),
                RuleSection("Payouts", "Player wins pay 1:1, Banker wins pay 0.95:1 (5% salon commission), and a Tie pays a handsome 8:1 (Player/Banker bets push on ties).")
            ),
            parlorTip = "Statistically, the Banker wager carries the lowest house edge on the entire casino floor."
        )
        CasinoGameType.SLOTS -> GameRulebook(
            game = game,
            objective = "Align three classic parlour symbols across the center brass payline to win chip multipliers.",
            sections = listOf(
                RuleSection("Payline Multipliers", "Triple 777 pays 50×, Triple Diamonds 25×, Triple Brass Bells 15×, Triple Bars 10×, Triple Clovers 7×, and Triple Cherries 5×."),
                RuleSection("Cherry Consolation", "Even a single Cherry on the payline returns 1× your wager, and any two Cherries award 2×!"),
                RuleSection("Free Parlour Chips", "All games use free Parlour Chips—never real money. Tap the chip counter anytime if you need a complimentary parlour rebuy.")
            ),
            parlorTip = "Use the wager selector to step down during quiet stretches or step up when you want to chase the 50× Triple Seven jackpot."
        )
    }
}
