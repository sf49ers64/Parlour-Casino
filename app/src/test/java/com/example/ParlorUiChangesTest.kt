package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.engine.HoldemVariant
import com.example.engine.TexasHoldemEngine
import com.example.model.CasinoGameType
import com.example.model.RivalId
import com.example.model.TableStakes
import com.example.ui.components.ParlorHeroBanner
import com.example.ui.screens.ParlorCabinetScreen
import com.example.ui.screens.RivalsGalleryScreen
import com.example.ui.screens.RulebookLibraryScreen
import com.example.ui.screens.TableSettingsScreen
import com.example.ui.tables.TexasHoldemTableView
import com.example.ui.theme.ParlorClassicsTheme
import com.example.viewmodel.ParlorUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class ParlorUiChangesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun heroBannerShowsTitleWithoutSubtitleOrBankroll() {
        composeRule.setContent {
            ParlorClassicsTheme {
                ParlorHeroBanner()
            }
        }
        composeRule.onNodeWithText("Parlour - Casino").assertIsDisplayed()
        composeRule.onNodeWithText("Classic Tabletop Casino Games", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("bankroll_chip_pill").assertDoesNotExist()
    }

    @Test
    fun lobbyPlacesBankrollNextToCasinoFloorHeading() {
        composeRule.setContent {
            ParlorClassicsTheme {
                ParlorCabinetScreen(
                    uiState = ParlorUiState(),
                    onPlayGame = {},
                    onSelectHost = {},
                    onTopUpChips = {}
                )
            }
        }
        val headingNode = composeRule.onNodeWithText("The Casino Floor")
        val bankrollNode = composeRule.onNodeWithTag("bankroll_chip_pill")
        headingNode.assertIsDisplayed()
        bankrollNode.assertIsDisplayed()
        composeRule.onNodeWithText("Classic Tabletop Casino Games", substring = true).assertDoesNotExist()

        // Verify the bankroll pill sits on the same horizontal row to the right of "The Casino Floor"
        val headingBounds = headingNode.fetchSemanticsNode().boundsInRoot
        val bankrollBounds = bankrollNode.fetchSemanticsNode().boundsInRoot
        val headingCenterY = (headingBounds.top + headingBounds.bottom) / 2f
        val bankrollCenterY = (bankrollBounds.top + bankrollBounds.bottom) / 2f
        assertTrue("Bankroll pill should align vertically with The Casino Floor", abs(headingCenterY - bankrollCenterY) < 12f)
        assertTrue("Bankroll pill should appear to the right of The Casino Floor", bankrollBounds.left > headingBounds.left)
    }

    @Test
    fun hostsScreenDisplaysSitAtTableButton() {
        composeRule.setContent {
            ParlorClassicsTheme {
                RivalsGalleryScreen(
                    uiState = ParlorUiState(),
                    onSelectRival = {},
                    onChallengeRival = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("challenge_rival_captain").assertIsDisplayed()
    }

    @Test
    fun rulebookReplacesHoyleWithParlour() {
        composeRule.setContent {
            ParlorClassicsTheme {
                RulebookLibraryScreen(
                    selectedGame = CasinoGameType.BLACKJACK,
                    onSelectGame = {},
                    onPlayGame = {}
                )
            }
        }
        composeRule.onNodeWithText("Parlour Casino Rulebook").assertIsDisplayed()
        composeRule.onNodeWithText("Hoyle", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun settingsRemovesEveningLightingAndReplacesHoyle() {
        composeRule.setContent {
            ParlorClassicsTheme {
                TableSettingsScreen(
                    uiState = ParlorUiState(),
                    onSelectFinish = {},
                    onToggleHaptics = {},
                    onToggleSfx = {},
                    onToggleMusic = {},
                    onSelectMusicTrack = {},
                    onChangeMusicVolume = {},
                    onToggleFourColorDeck = {},
                    onToggleBanter = {},
                    onTopUpChips = {}
                )
            }
        }
        composeRule.onNodeWithText("Classic Parlour club green").assertIsDisplayed()
        composeRule.onNodeWithTag("music_volume_slider").assertIsDisplayed()
        composeRule.onNodeWithText("Hoyle", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Evening Parlour Lighting").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_dark_parlor").assertDoesNotExist()
    }

    @Test
    fun texasHoldemBonusTableDisplaysVariantToggleBonusChipsAndPaytable() {
        val bonusState = TexasHoldemEngine.initialState(blindUnit = 25, variant = HoldemVariant.BONUS)
        composeRule.setContent {
            ParlorClassicsTheme {
                TexasHoldemTableView(
                    state = bonusState,
                    bankroll = 2500,
                    stakes = TableStakes.PARLOR,
                    rival = RivalId.CAPTAIN,
                    fourColorDeck = false,
                    isRivalThinking = false,
                    onSelectVariant = {},
                    onSelectBonusAnte = {},
                    onSelectBonusSideWager = {},
                    onDealHand = {},
                    onCheckOrCall = {},
                    onBetOrRaise = {},
                    onFold = {},
                    onBonusPlayFlop = {},
                    onBonusFold = {},
                    onBonusStreetAction = {}
                )
            }
        }

        composeRule.onNodeWithTag("holdem_variant_heads_up").assertIsDisplayed()
        composeRule.onNodeWithTag("holdem_variant_bonus").assertIsDisplayed()
        composeRule.onNodeWithTag("holdem_bonus_wager_0").assertIsDisplayed()
        composeRule.onNodeWithTag("holdem_deal_button").assertIsDisplayed()
        composeRule.onNodeWithTag("holdem_bonus_paytable_card").assertDoesNotExist()

        composeRule.onNodeWithTag("holdem_bonus_paytable_toggle").performClick()
        composeRule.onNodeWithTag("holdem_bonus_paytable_card").assertIsDisplayed()
        composeRule.onNodeWithText("1000:1").assertIsDisplayed()
    }
}
