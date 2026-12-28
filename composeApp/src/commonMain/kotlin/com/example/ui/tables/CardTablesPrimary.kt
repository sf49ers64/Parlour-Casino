package com.example.ui.tables

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.engine.*
import com.example.model.RivalId
import com.example.model.TableStakes
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun BlackjackTableView(
    state: BlackjackState,
    bankroll: Int,
    stakes: TableStakes,
    fourColorDeck: Boolean,
    rival: RivalId,
    onSelectBet: (Int) -> Unit,
    onDeal: () -> Unit,
    onHit: () -> Unit,
    onStand: () -> Unit,
    onDouble: () -> Unit,
    onSplit: () -> Unit,
    onNextRound: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finish = LocalTableFinish.current
    val shuffleKey = "bj_${state.shuffleId}"
    val shuffleEndsAt = rememberShuffleEndsAt(shuffleKey)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Table felt arena
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ParlorEspresso.copy(alpha = 0.34f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, finish.brassTrim.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Dealer section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${rival.displayName.substringBefore(" ")} (Dealer)",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmSand
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.dealerCards.isNotEmpty()) {
                            Surface(
                                color = ParlorMahogany,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = if (state.dealerHoleHidden) "Showing ${state.visibleDealerTotal}" else "Dealer ${state.visibleDealerTotal}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrassGoldBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        // 6-deck shoe: riffles on table open and whenever the shoe is reshuffled
                        ShuffleDeckStack(shuffleKey = shuffleKey)
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy((-14).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.dealerCards.isEmpty()) {
                        CardPlaceholderSlot(label = "DEALER")
                        Spacer(Modifier.width(22.dp))
                        CardPlaceholderSlot(label = "21")
                    } else {
                        state.dealerCards.forEachIndexed { idx, card ->
                            val dealDelay = when (idx) {
                                0 -> 110
                                1 -> 330
                                else -> (idx - 1) * 160
                            }
                            ParlorPlayingCard(
                                card = card,
                                faceDown = state.dealerHoleHidden && idx == 1,
                                fourColorDeck = fourColorDeck,
                                dealKey = "bj_${state.dealId}_d_${card.id}",
                                dealDelayMs = dealDelay,
                                shuffleEndsAt = shuffleEndsAt
                            )
                        }
                    }
                }

                // Classic semicircular baize table legend
                Text(
                    text = "BLACKJACK PAYS 3 TO 2 · DEALER STANDS ON ALL 17s",
                    style = MaterialTheme.typography.labelSmall,
                    color = finish.brassTrim.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )

                // Player hands (supports 1 or 2 split hands)
                if (state.playerHands.isEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CardPlaceholderSlot(label = "YOUR")
                        CardPlaceholderSlot(label = "HAND")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                    ) {
                        state.playerHands.forEachIndexed { index, hand ->
                            val isActive = state.phase == BlackjackPhase.PLAYER_TURN && index == state.activeHandIndex
                            Surface(
                                modifier = Modifier.weight(1f),
                                color = if (isActive) BrassGoldContainer.copy(alpha = 0.32f) else Color.Transparent,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (isActive) 1.5.dp else 1.dp,
                                    color = if (isActive) BrassGoldBright else WarmIvory.copy(alpha = 0.16f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (state.playerHands.size > 1) "Hand ${index + 1}" else "Your Hand",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WarmSand
                                        )
                                        Surface(
                                            color = if (hand.isBust) CrimsonContainer else ParlorEspresso,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = hand.totalLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (hand.isBust) CrimsonVelvet else BrassGoldBright,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy((-18).dp)) {
                                        hand.cards.forEachIndexed { cardIdx, card ->
                                            val dealDelay = when {
                                                state.playerHands.size == 1 && hand.cards.size == 2 ->
                                                    if (cardIdx == 0) 0 else 220
                                                state.playerHands.size > 1 && cardIdx == 1 -> index * 140
                                                else -> 0
                                            }
                                            ParlorPlayingCard(
                                                card = card,
                                                fourColorDeck = fourColorDeck,
                                                cardWidth = if (state.playerHands.size > 1) 52.dp else 62.dp,
                                                cardHeight = if (state.playerHands.size > 1) 74.dp else 88.dp,
                                                isHighlighted = hand.result == BlackjackHandResult.BLACKJACK || hand.result == BlackjackHandResult.WIN,
                                                dealKey = "bj_${state.dealId}_p_${index}_${card.id}",
                                                dealDelayMs = dealDelay,
                                                shuffleEndsAt = shuffleEndsAt
                                            )
                                        }
                                    }

                                    Text(
                                        text = if (hand.result != BlackjackHandResult.PENDING) {
                                            "${hand.result.label} · Bet ${hand.wager}"
                                        } else {
                                            "Wager: ${hand.wager} chips"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (hand.result) {
                                            BlackjackHandResult.BLACKJACK, BlackjackHandResult.WIN -> LegalMoveGlow
                                            BlackjackHandResult.BUST, BlackjackHandResult.LOSE -> CrimsonVelvet
                                            else -> BrassGoldBright
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        state.hintText?.let { hint ->
            HintPillBanner(hint)
        }

        // Action Controls
        when (state.phase) {
            BlackjackPhase.BETTING -> {
                Surface(
                    color = ParlorMahogany.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Select Wager: ${state.pendingBet} Chips",
                            style = MaterialTheme.typography.titleSmall,
                            color = BrassGoldBright
                        )
                        WagerChipSelectorRow(
                            chipValues = stakes.chipValues,
                            selectedValue = state.pendingBet,
                            bankroll = bankroll,
                            onSelectChip = onSelectBet
                        )
                        Button(
                            onClick = onDeal,
                            enabled = bankroll >= state.pendingBet,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("blackjack_deal_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGold,
                                contentColor = ParlorEspresso
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Style, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Deal Cards (${state.pendingBet} Chips)", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }

            BlackjackPhase.PLAYER_TURN -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onHit,
                            enabled = state.canHit,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("blackjack_hit_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGoldDeep,
                                contentColor = WarmIvory
                            ),
                            border = BorderStroke(1.2.dp, BrassGold),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hit")
                        }
                        Button(
                            onClick = onStand,
                            enabled = state.canStand,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("blackjack_stand_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGold,
                                contentColor = ParlorEspresso
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.PanTool, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Stand")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onDouble,
                            enabled = state.canDouble(bankroll),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("blackjack_double_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Double (2×)")
                        }
                        FilledTonalButton(
                            onClick = onSplit,
                            enabled = state.canSplit(bankroll),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("blackjack_split_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Split Pair")
                        }
                    }
                }
            }

            BlackjackPhase.DEALER_TURN, BlackjackPhase.SETTLED -> {
                Button(
                    onClick = onNextRound,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("blackjack_next_hand_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrassGold,
                        contentColor = ParlorEspresso
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("New Hand")
                }
            }
        }
    }
}

@Composable
fun TexasHoldemTableView(
    state: TexasHoldemState,
    bankroll: Int,
    stakes: TableStakes,
    rival: RivalId,
    fourColorDeck: Boolean,
    isRivalThinking: Boolean,
    onSelectVariant: (HoldemVariant) -> Unit,
    onSelectBonusAnte: (Int) -> Unit,
    onSelectBonusSideWager: (Int) -> Unit,
    onDealHand: () -> Unit,
    onCheckOrCall: () -> Unit,
    onBetOrRaise: (Int) -> Unit,
    onFold: () -> Unit,
    onBonusPlayFlop: () -> Unit,
    onBonusFold: () -> Unit,
    onBonusStreetAction: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val finish = LocalTableFinish.current
    val shuffleKey = "th_${state.handId}"
    val shuffleEndsAt = rememberShuffleEndsAt(shuffleKey)
    val isBonusMode = state.variant == HoldemVariant.BONUS
    var showBonusPaytable by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mode switcher: Heads-Up Hold'em vs. Texas Hold'em Bonus
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ParlorMahogany.copy(alpha = 0.82f))
                .border(1.dp, BrassGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HoldemVariant.entries.forEach { variant ->
                val selected = state.variant == variant
                val enabled = !state.isHandLive || selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) BrassGoldDeep else Color.Transparent)
                        .border(
                            width = if (selected) 1.2.dp else 0.dp,
                            color = if (selected) BrassGoldBright.copy(alpha = 0.85f) else Color.Transparent,
                            shape = RoundedCornerShape(11.dp)
                        )
                        .clickable(enabled = enabled) { onSelectVariant(variant) }
                        .testTag("holdem_variant_${variant.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = variant.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            selected -> WarmIvory
                            enabled -> WarmSand
                            else -> WarmSand.copy(alpha = 0.42f)
                        }
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ParlorEspresso.copy(alpha = 0.36f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, finish.brassTrim.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Rival / Dealer header + pot/staked pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBonusMode) {
                            "${rival.displayName.substringBefore(" ")} (Dealer)"
                        } else {
                            "${rival.displayName} · Stack ${state.rivalStack}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmSand
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val badgeText = if (isBonusMode) {
                            "STAKED: ${state.totalBonusStaked}"
                        } else {
                            "POT: ${state.pot}"
                        }
                        Surface(
                            color = BrassGoldContainer,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, BrassGold)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = BrassGoldBright,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                            )
                        }
                        // Fresh 52-card deck every hand
                        ShuffleDeckStack(shuffleKey = shuffleKey)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.rivalCards.isEmpty()) {
                        CardPlaceholderSlot(
                            cardWidth = 54.dp,
                            cardHeight = 76.dp,
                            label = if (isBonusMode) "DEALER" else "RIVAL"
                        )
                        CardPlaceholderSlot(cardWidth = 54.dp, cardHeight = 76.dp, label = "HOLE")
                    } else {
                        state.rivalCards.forEachIndexed { idx, c ->
                            ParlorPlayingCard(
                                card = c,
                                faceDown = !state.revealRivalCards,
                                fourColorDeck = fourColorDeck,
                                cardWidth = 54.dp,
                                cardHeight = 76.dp,
                                dealKey = "th_${state.handId}_r_${c.id}",
                                dealDelayMs = 70 + idx * 140,
                                shuffleEndsAt = shuffleEndsAt
                            )
                        }
                    }
                }

                if (state.revealRivalCards && state.rivalEval != null) {
                    Text(
                        text = state.rivalEval.description,
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmSand
                    )
                }

                // Community Board (5 cards)
                Surface(
                    color = ParlorEspresso.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, finish.brassTrim.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = state.street.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            for (i in 0 until 5) {
                                val card = state.communityCards.getOrNull(i)
                                if (card != null) {
                                    val communityDelay = when (i) {
                                        0 -> 0
                                        1 -> 130
                                        2 -> 260
                                        3 -> if (state.street == HoldemStreet.TURN) 0 else 130
                                        else -> if (state.street == HoldemStreet.RIVER || state.street == HoldemStreet.SHOWDOWN) 0 else 260
                                    }
                                    ParlorPlayingCard(
                                        card = card,
                                        fourColorDeck = fourColorDeck,
                                        cardWidth = 54.dp,
                                        cardHeight = 76.dp,
                                        dealKey = "th_${state.handId}_c_${card.id}",
                                        dealDelayMs = communityDelay,
                                        shuffleEndsAt = shuffleEndsAt
                                    )
                                } else {
                                    CardPlaceholderSlot(
                                        cardWidth = 54.dp,
                                        cardHeight = 76.dp,
                                        label = when (i) {
                                            0, 1, 2 -> "FLOP"
                                            3 -> "TURN"
                                            else -> "RIVER"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (isBonusMode) {
                    // Classic Texas Hold'em Bonus felt legend & active wager spots
                    Text(
                        text = "ANTE PAYS 1:1 ON STRAIGHT OR BETTER · BONUS UP TO 1000:1",
                        style = MaterialTheme.typography.labelSmall,
                        color = finish.brassTrim.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                    if (state.totalBonusStaked > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BonusBetSpotPill(
                                label = "BONUS",
                                amount = state.activeBonusBet,
                                highlighted = state.bonusHitTier != null,
                                modifier = Modifier.weight(1f)
                            )
                            BonusBetSpotPill(
                                label = "ANTE",
                                amount = state.activeAnteBet,
                                highlighted = false,
                                modifier = Modifier.weight(1f)
                            )
                            BonusBetSpotPill(
                                label = "FLOP",
                                amount = state.activeFlopBet,
                                highlighted = false,
                                modifier = Modifier.weight(1f)
                            )
                            BonusBetSpotPill(
                                label = "TURN",
                                amount = state.activeTurnBet,
                                highlighted = false,
                                modifier = Modifier.weight(1f)
                            )
                            BonusBetSpotPill(
                                label = "RIVER",
                                amount = state.activeRiverBet,
                                highlighted = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Player hole cards
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (state.playerCards.isEmpty()) {
                            CardPlaceholderSlot(label = "YOU")
                            CardPlaceholderSlot(label = "HOLD")
                        } else {
                            state.playerCards.forEachIndexed { idx, card ->
                                ParlorPlayingCard(
                                    card = card,
                                    fourColorDeck = fourColorDeck,
                                    isHighlighted = true,
                                    dealKey = "th_${state.handId}_p_${card.id}",
                                    dealDelayMs = idx * 140,
                                    shuffleEndsAt = shuffleEndsAt
                                )
                            }
                        }
                    }

                    if (isBonusMode && state.bonusHitTier != null) {
                        Surface(
                            color = BrassGold,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.2.dp, BrassGoldBright),
                            modifier = Modifier.testTag("holdem_bonus_hit_badge")
                        ) {
                            Text(
                                text = "BONUS HIT: ${state.bonusHitTier.label} (${state.bonusHitTier.payoutMultiplier}:1)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = ParlorEspresso,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    state.playerEval?.let { eval ->
                        Surface(
                            color = BrassGoldContainer.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.75f))
                        ) {
                            Text(
                                text = eval.description,
                                style = MaterialTheme.typography.labelMedium,
                                color = BrassGoldBright,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        state.hintText?.let { HintPillBanner(it) }

        if (isBonusMode) {
            HoldemBonusControls(
                state = state,
                bankroll = bankroll,
                stakes = stakes,
                showPaytable = showBonusPaytable,
                onTogglePaytable = { showBonusPaytable = !showBonusPaytable },
                onSelectAnte = onSelectBonusAnte,
                onSelectBonus = onSelectBonusSideWager,
                onDeal = onDealHand,
                onPlayFlop = onBonusPlayFlop,
                onFold = onBonusFold,
                onStreetAction = onBonusStreetAction
            )
        } else if (!state.isHandLive) {
            Button(
                onClick = onDealHand,
                enabled = bankroll >= state.blindUnit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("holdem_deal_button"),
                colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Style, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Deal Hold'em Hand (Blinds ${state.blindUnit}/${state.blindUnit * 2})")
            }
        } else {
            val canAct = state.isPlayerTurn && !isRivalThinking
            val callLabel = if (state.toCall == 0) "Check" else "Call ${state.toCall}"
            val raiseStep = state.blindUnit * 2
            val raiseLabel = if (state.toCall == 0) "Bet $raiseStep" else "Raise +$raiseStep"

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onFold,
                        enabled = canAct,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("holdem_fold_button"),
                        border = BorderStroke(1.dp, CrimsonVelvet.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Fold", color = CrimsonVelvet)
                    }
                    Button(
                        onClick = onCheckOrCall,
                        enabled = canAct,
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("holdem_call_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGoldDeep, contentColor = WarmIvory),
                        border = BorderStroke(1.2.dp, BrassGold),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(callLabel)
                    }
                    Button(
                        onClick = { onBetOrRaise(raiseStep) },
                        enabled = canAct && bankroll > state.toCall,
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("holdem_raise_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(raiseLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun BonusBetSpotPill(
    label: String,
    amount: Int,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val active = amount > 0
    Surface(
        modifier = modifier,
        color = when {
            highlighted -> BrassGold
            active -> BrassGoldContainer.copy(alpha = 0.85f)
            else -> ParlorEspresso.copy(alpha = 0.45f)
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (highlighted || active) 1.dp else 0.75.dp,
            color = when {
                highlighted -> BrassGoldBright
                active -> BrassGold.copy(alpha = 0.75f)
                else -> WarmIvory.copy(alpha = 0.16f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) ParlorEspresso else WarmSand,
                maxLines = 1
            )
            Text(
                text = if (active) "$amount" else "—",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = when {
                    highlighted -> ParlorEspresso
                    active -> BrassGoldBright
                    else -> WarmSand.copy(alpha = 0.5f)
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HoldemBonusControls(
    state: TexasHoldemState,
    bankroll: Int,
    stakes: TableStakes,
    showPaytable: Boolean,
    onTogglePaytable: () -> Unit,
    onSelectAnte: (Int) -> Unit,
    onSelectBonus: (Int) -> Unit,
    onDeal: () -> Unit,
    onPlayFlop: () -> Unit,
    onFold: () -> Unit,
    onStreetAction: (Boolean) -> Unit
) {
    if (!state.isHandLive) {
        val totalInitial = state.bonusAnteUnit + state.bonusSideWager
        Surface(
            color = ParlorMahogany.copy(alpha = 0.88f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Ante: ${state.bonusAnteUnit} Chips (Flop Play = ${state.bonusAnteUnit * 2})",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrassGoldBright
                )
                WagerChipSelectorRow(
                    chipValues = stakes.chipValues,
                    selectedValue = state.bonusAnteUnit,
                    bankroll = bankroll,
                    onSelectChip = onSelectAnte
                )

                // Optional Hole-Card Bonus side-bet row + collapsible paytable toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.bonusSideWager > 0) {
                            "Hole-Card Bonus: ${state.bonusSideWager} Chips"
                        } else {
                            "Hole-Card Bonus: Off"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmSand
                    )
                    Surface(
                        onClick = onTogglePaytable,
                        color = BrassGoldContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("holdem_bonus_paytable_toggle")
                    ) {
                        Text(
                            text = if (showPaytable) "Hide Paytable" else "Paytable",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                val bonusOptions = listOf(0) + stakes.chipValues.take(3)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bonusOptions.forEach { amount ->
                        val selected = state.bonusSideWager == amount
                        val canAfford = amount == 0 || bankroll >= state.bonusAnteUnit + amount
                        Surface(
                            onClick = { if (canAfford || selected) onSelectBonus(amount) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .testTag("holdem_bonus_wager_$amount"),
                            color = if (selected) BrassGoldDeep else ParlorEspresso.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) BrassGoldBright else BrassGold.copy(alpha = 0.3f)
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    text = if (amount == 0) "Off" else "+$amount",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = when {
                                        selected -> WarmIvory
                                        canAfford -> BrassGoldBright
                                        else -> WarmSand.copy(alpha = 0.4f)
                                    }
                                )
                            }
                        }
                    }
                }

                if (showPaytable) {
                    Surface(
                        color = ParlorEspresso.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("holdem_bonus_paytable_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "HOLE-CARD BONUS PAYTABLE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = BrassGoldBright
                            )
                            HoldemBonusTier.entries.forEach { tier ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = tier.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmSand
                                    )
                                    Text(
                                        text = "${tier.payoutMultiplier}:1",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = BrassGold
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDeal,
                    enabled = bankroll >= totalInitial,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("holdem_deal_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Style, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    val label = if (state.bonusSideWager > 0) {
                        "Deal Bonus Hand (${state.bonusAnteUnit} + ${state.bonusSideWager} Bonus)"
                    } else {
                        "Deal Bonus Hand (${state.bonusAnteUnit} Ante)"
                    }
                    Text(label)
                }
            }
        }
    } else {
        when (state.street) {
            HoldemStreet.PRE_FLOP -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onFold,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("holdem_bonus_fold_button"),
                        border = BorderStroke(1.dp, CrimsonVelvet.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Fold", color = CrimsonVelvet)
                    }
                    Button(
                        onClick = onPlayFlop,
                        enabled = bankroll >= state.bonusFlopCost,
                        modifier = Modifier
                            .weight(1.75f)
                            .heightIn(min = 50.dp)
                            .testTag("holdem_bonus_play_flop_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Bet Flop (2× = ${state.bonusFlopCost})")
                    }
                }
            }
            HoldemStreet.FLOP, HoldemStreet.TURN -> {
                val nextLabel = if (state.street == HoldemStreet.FLOP) "Turn" else "River"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onStreetAction(false) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("holdem_bonus_check_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGoldDeep, contentColor = WarmIvory),
                        border = BorderStroke(1.2.dp, BrassGold),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Check")
                    }
                    Button(
                        onClick = { onStreetAction(true) },
                        enabled = bankroll >= state.bonusStreetCost,
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 50.dp)
                            .testTag("holdem_bonus_bet_street_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Bet $nextLabel (${state.bonusStreetCost})")
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
fun HintPillBanner(text: String) {
    Surface(
        color = BrassGoldContainer.copy(alpha = 0.92f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BrassGoldBright),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = BrassGoldBright, modifier = Modifier.size(18.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = WarmIvory
            )
        }
    }
}
