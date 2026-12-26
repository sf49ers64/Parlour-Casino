package com.example.ui.tables

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.*
import com.example.model.TableStakes
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun VideoPokerTableView(
    state: VideoPokerState,
    bankroll: Int,
    fourColorDeck: Boolean,
    onChangeCoins: (Int) -> Unit,
    onDeal: () -> Unit,
    onToggleHold: (Int) -> Unit,
    onDraw: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finish = LocalTableFinish.current
    // Video poker deals from a fresh 52-card deck each hand
    val shuffleKey = "vp_${state.dealId}"
    val shuffleEndsAt = rememberShuffleEndsAt(shuffleKey)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 9/6 Jacks or Better Vintage Paytable Cabinet
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ParlorEspresso.copy(alpha = 0.80f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, finish.brassTrim.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "9/6 JACKS OR BETTER PAYTABLE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = BrassGoldBright
                    )
                    Text(
                        text = "${state.coinMultiplier}× BET (${state.totalWager})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldBaizeLight
                    )
                }
                Spacer(Modifier.height(4.dp))
                VideoPokerEngine.paytableRows.forEach { rank ->
                    val active = state.currentRank == rank && state.hand.isNotEmpty()
                    val payout = rank.payoutFor(state.unitBet, state.coinMultiplier)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (active) BrassGoldContainer.copy(alpha = 0.85f) else Color.Transparent,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = rank.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) BrassGoldBright else WarmSand
                        )
                        Text(
                            text = "$payout",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (active) LegalMoveGlow else BrassGold
                        )
                    }
                }
            }
        }

        // Five-Card Interactive Draw Tray
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ParlorEspresso.copy(alpha = 0.34f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, finish.brassTrim.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FRESH DECK EACH HAND",
                        style = MaterialTheme.typography.labelSmall,
                        color = finish.brassTrim.copy(alpha = 0.72f)
                    )
                    ShuffleDeckStack(shuffleKey = shuffleKey)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    for (idx in 0 until 5) {
                        val card = state.hand.getOrNull(idx)
                        val isHeld = state.held.getOrElse(idx) { false }
                        val isHinted = state.hintHoldMask?.getOrElse(idx) { false } == true
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (card != null) {
                                val drawOrder = (0 until idx).count { !state.held.getOrElse(it) { false } }
                                val dealDelay = if (state.phase == VideoPokerPhase.HOLDING) {
                                    idx * 85
                                } else {
                                    drawOrder * 110
                                }
                                ParlorPlayingCard(
                                    card = card,
                                    fourColorDeck = fourColorDeck,
                                    isHeld = isHeld,
                                    isHinted = isHinted && !isHeld,
                                    cardWidth = 60.dp,
                                    cardHeight = 86.dp,
                                    dealKey = "vp_${state.dealId}_${card.id}",
                                    dealDelayMs = dealDelay,
                                    shuffleEndsAt = shuffleEndsAt,
                                    onClick = if (state.phase == VideoPokerPhase.HOLDING) {
                                        { onToggleHold(idx) }
                                    } else null,
                                    modifier = Modifier.testTag("vp_card_$idx")
                                )
                            } else {
                                CardPlaceholderSlot(cardWidth = 60.dp, cardHeight = 86.dp, label = "DRAW")
                            }
                            Text(
                                text = when {
                                    isHeld -> "HELD"
                                    isHinted -> "TIP"
                                    state.phase == VideoPokerPhase.HOLDING -> "TAP"
                                    else -> ""
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = when {
                                    isHeld -> BrassGoldBright
                                    isHinted -> LegalMoveGlow
                                    else -> WarmSand.copy(alpha = 0.55f)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Coin multiplier bar (1..5) + Deal / Draw button
        if (state.phase != VideoPokerPhase.HOLDING) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                (1..5).forEach { coins ->
                    val selected = state.coinMultiplier == coins
                    FilterChip(
                        selected = selected,
                        onClick = { onChangeCoins(coins) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vp_coin_$coins"),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = BrassGold,
                            selectedBorderWidth = 1.dp
                        ),
                        label = {
                            Text(
                                text = "${coins}×",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    )
                }
            }

            Button(
                onClick = onDeal,
                enabled = bankroll >= state.totalWager,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("vp_deal_button"),
                colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Style, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Deal 5 Cards (${state.totalWager} Chips)")
            }
        } else {
            Button(
                onClick = onDraw,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("vp_draw_button"),
                colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                val keepCount = state.held.count { it }
                Text("Draw ${5 - keepCount} Card${if (5 - keepCount == 1) "" else "s"} (Hold $keepCount)")
            }
        }
    }
}

@Composable
fun BaccaratTableView(
    state: BaccaratState,
    bankroll: Int,
    stakes: TableStakes,
    fourColorDeck: Boolean,
    onSelectSide: (BaccaratBetSide) -> Unit,
    onSelectWager: (Int) -> Unit,
    onDeal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finish = LocalTableFinish.current
    // 8-deck shoe: riffles on table open and whenever the shoe is reshuffled
    val shuffleKey = "bac_${state.shuffleId}"
    val shuffleEndsAt = rememberShuffleEndsAt(shuffleKey)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Punto Banco Tableau
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ParlorEspresso.copy(alpha = 0.36f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, finish.brassTrim.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "8-DECK SHOE · ${state.shoe.size} CARDS",
                        style = MaterialTheme.typography.labelSmall,
                        color = finish.brassTrim.copy(alpha = 0.72f)
                    )
                    ShuffleDeckStack(shuffleKey = shuffleKey)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BaccaratHandPanel(
                        title = "PLAYER",
                        score = if (state.playerCards.isEmpty()) null else state.playerScore,
                        cards = state.playerCards,
                        roundId = state.roundId,
                        shuffleEndsAt = shuffleEndsAt,
                        isBanker = false,
                        accentColor = Color(0xFF4F9CE8),
                        isWinner = state.lastWinner == BaccaratWinner.PLAYER,
                        fourColorDeck = fourColorDeck,
                        modifier = Modifier.weight(1f)
                    )
                    BaccaratHandPanel(
                        title = "BANKER",
                        score = if (state.bankerCards.isEmpty()) null else state.bankerScore,
                        cards = state.bankerCards,
                        roundId = state.roundId,
                        shuffleEndsAt = shuffleEndsAt,
                        isBanker = true,
                        accentColor = CrimsonVelvet,
                        isWinner = state.lastWinner == BaccaratWinner.BANKER,
                        fourColorDeck = fourColorDeck,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Bead Road History
                if (state.beadRoad.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Road:", style = MaterialTheme.typography.labelSmall, color = WarmSand)
                        state.beadRoad.take(11).forEach { w ->
                            val bg = when (w) {
                                BaccaratWinner.PLAYER -> Color(0xFF215E9C)
                                BaccaratWinner.BANKER -> CrimsonVelvetDeep
                                BaccaratWinner.TIE -> EmeraldBaize
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(1.dp, BrassGold.copy(alpha = 0.65f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = w.shortCode,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = WarmIvory
                                )
                            }
                        }
                    }
                }
            }
        }

        state.hintText?.let { HintPillBanner(it) }

        // Betting Spots: Player / Tie / Banker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BaccaratBetSide.entries.forEach { side ->
                val selected = state.selectedSide == side
                val spotAccent = when (side) {
                    BaccaratBetSide.PLAYER -> Color(0xFF4F9CE8)
                    BaccaratBetSide.BANKER -> CrimsonVelvet
                    BaccaratBetSide.TIE -> EmeraldBaizeLight
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 66.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !state.isDealing) { onSelectSide(side) }
                        .testTag("baccarat_side_${side.name.lowercase()}"),
                    color = if (selected) BrassGoldContainer.copy(alpha = 0.92f) else ParlorMahogany.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) BrassGoldBright else spotAccent.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = side.label.uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) BrassGoldBright else spotAccent
                        )
                        Text(
                            text = "Pays ${side.payoutLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmSand
                        )
                    }
                }
            }
        }

        // Chip selector + Deal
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
                    text = "Backing ${state.selectedSide.label} · ${state.wager} Chips",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrassGoldBright
                )
                WagerChipSelectorRow(
                    chipValues = stakes.chipValues,
                    selectedValue = state.wager,
                    bankroll = bankroll,
                    onSelectChip = onSelectWager
                )
                Button(
                    onClick = onDeal,
                    enabled = !state.isDealing && bankroll >= state.wager,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("baccarat_deal_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Style, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.isDealing) "Dealing Punto Banco..." else "Deal Baccarat (${state.wager} Chips)")
                }
            }
        }
    }
}

@Composable
private fun BaccaratHandPanel(
    title: String,
    score: Int?,
    cards: List<PlayingCard>,
    roundId: Int,
    shuffleEndsAt: Long,
    isBanker: Boolean,
    accentColor: Color,
    isWinner: Boolean,
    fourColorDeck: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = if (isWinner) BrassGoldContainer.copy(alpha = 0.34f) else ParlorEspresso.copy(alpha = 0.38f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isWinner) 1.8.dp else 1.dp,
            color = if (isWinner) BrassGoldBright else accentColor.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
                if (score != null) {
                    Surface(color = ParlorEspresso, shape = RoundedCornerShape(50)) {
                        Text(
                            text = score.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = BrassGoldBright,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy((-18).dp)) {
                if (cards.isEmpty()) {
                    CardPlaceholderSlot(cardWidth = 52.dp, cardHeight = 74.dp)
                    Spacer(Modifier.width(24.dp))
                    CardPlaceholderSlot(cardWidth = 52.dp, cardHeight = 74.dp)
                } else {
                    cards.forEachIndexed { idx, c ->
                        val dealDelay = when (idx) {
                            0 -> if (isBanker) 130 else 0
                            1 -> if (isBanker) 390 else 260
                            else -> if (isBanker) 700 else 560
                        }
                        ParlorPlayingCard(
                            card = c,
                            fourColorDeck = fourColorDeck,
                            cardWidth = 52.dp,
                            cardHeight = 74.dp,
                            isHighlighted = isWinner,
                            dealKey = "bac_${roundId}_${if (isBanker) "b" else "p"}_${c.id}",
                            dealDelayMs = dealDelay,
                            shuffleEndsAt = shuffleEndsAt
                        )
                    }
                }
            }
        }
    }
}
