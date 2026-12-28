package com.example.ui.screens

import com.example.platform.PlatformBackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import com.example.resources.Res
import com.example.resources.cd_back_button
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.components.ChipBankrollPill
import com.example.ui.tables.*
import com.example.ui.theme.*
import com.example.viewmodel.ActiveTableState
import com.example.viewmodel.ParlorUiState
import com.example.viewmodel.ParlorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveGameTableScreen(
    uiState: ParlorUiState,
    activeTable: ActiveTableState,
    viewModel: ParlorViewModel,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val haptic = LocalHapticFeedback.current
    val settings = uiState.settings

    fun triggerTapHaptic() {
        if (settings.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    PlatformBackHandler {
        viewModel.exitToParlor()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = activeTable.gameType.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (activeTable !is ActiveTableState.Roulette) {
                            val subtitleText = when (activeTable) {
                                is ActiveTableState.TexasHoldem -> activeTable.data.variant.displayName
                                else -> activeTable.gameType.subtitle
                            }
                            Text(
                                text = "$subtitleText · ${settings.tableStakes.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrassGoldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.exitToParlor() },
                        modifier = Modifier.testTag("game_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(Res.string.cd_back_button),
                            tint = WarmIvory
                        )
                    }
                },
                actions = {
                    ChipBankrollPill(
                        bankrollChips = settings.bankrollChips,
                        onRequestRebuy = {
                            triggerTapHaptic()
                            viewModel.topUpParlorChips()
                        }
                    )
                    if (activeTable is ActiveTableState.Roulette) {
                        RouletteVariantFlagButton(
                            variant = activeTable.data.variant,
                            enabled = !activeTable.data.isSpinning,
                            onToggleVariant = {
                                triggerTapHaptic()
                                val next = if (activeTable.data.variant == com.example.engine.RouletteVariant.EUROPEAN) {
                                    com.example.engine.RouletteVariant.AMERICAN
                                } else {
                                    com.example.engine.RouletteVariant.EUROPEAN
                                }
                                viewModel.onRouletteSelectVariant(next)
                            }
                        )
                    } else {
                        Spacer(Modifier.width(4.dp))
                    }
                    val audioOn = settings.musicEnabled || settings.sfxEnabled
                    IconButton(
                        onClick = { viewModel.toggleAllAudioQuick() },
                        modifier = Modifier.testTag("game_audio_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (audioOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = if (audioOn) "Mute parlour audio" else "Enable parlour audio",
                            tint = if (audioOn) BrassGoldBright else WarmSand.copy(alpha = 0.55f)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleQuickSetupSheet(true) },
                        modifier = Modifier.testTag("game_setup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Table settings",
                            tint = WarmIvory
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ParlorEspresso.copy(alpha = 0.88f)
                )
            )
        },
        bottomBar = {
            CasinoActionBar(
                onHint = {
                    triggerTapHaptic()
                    viewModel.requestHint()
                },
                onRebuy = {
                    triggerTapHaptic()
                    viewModel.topUpParlorChips()
                },
                onResetTable = {
                    triggerTapHaptic()
                    viewModel.restartActiveGame()
                },
                onRules = { viewModel.toggleRulebookSheet(true) }
            )
        }
    ) { innerPadding ->
        val isRoulette = activeTable is ActiveTableState.Roulette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(tableFinish.feltTop, tableFinish.feltBottom, ParlorEspresso)
                    )
                )
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = if (isRoulette) 6.dp else 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isRoulette) 8.dp else 10.dp)
            ) {
                if (settings.showBanter) {
                    RivalBanterPlaque(
                        rival = settings.selectedRivalId,
                        banter = uiState.rivalBanter,
                        isThinking = uiState.isRivalThinking
                    )
                }

                // Complimentary free chip refill prompt if bankroll runs below minimum wager
                if (settings.bankrollChips < settings.tableStakes.baseUnit) {
                    Surface(
                        color = CrimsonContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, BrassGoldBright),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Low on parlour chips!",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarmIvory
                            )
                            Button(
                                onClick = {
                                    triggerTapHaptic()
                                    viewModel.topUpParlorChips()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                                modifier = Modifier.testTag("low_chips_rebuy_button")
                            ) {
                                Text("Free +1,000")
                            }
                        }
                    }
                }

                // Interactive Casino Table
                when (activeTable) {
                    is ActiveTableState.Blackjack -> BlackjackTableView(
                        state = activeTable.data,
                        bankroll = settings.bankrollChips,
                        stakes = settings.tableStakes,
                        fourColorDeck = settings.fourColorDeck,
                        rival = settings.selectedRivalId,
                        onSelectBet = {
                            triggerTapHaptic()
                            viewModel.onBlackjackSelectBet(it)
                        },
                        onDeal = {
                            triggerTapHaptic()
                            viewModel.onBlackjackDeal()
                        },
                        onHit = {
                            triggerTapHaptic()
                            viewModel.onBlackjackHit()
                        },
                        onStand = {
                            triggerTapHaptic()
                            viewModel.onBlackjackStand()
                        },
                        onDouble = {
                            triggerTapHaptic()
                            viewModel.onBlackjackDouble()
                        },
                        onSplit = {
                            triggerTapHaptic()
                            viewModel.onBlackjackSplit()
                        },
                        onNextRound = {
                            triggerTapHaptic()
                            viewModel.onBlackjackNextRound()
                        }
                    )

                    is ActiveTableState.TexasHoldem -> TexasHoldemTableView(
                        state = activeTable.data,
                        bankroll = settings.bankrollChips,
                        stakes = settings.tableStakes,
                        rival = settings.selectedRivalId,
                        fourColorDeck = settings.fourColorDeck,
                        isRivalThinking = uiState.isRivalThinking,
                        onSelectVariant = {
                            triggerTapHaptic()
                            viewModel.onHoldemSelectVariant(it)
                        },
                        onSelectBonusAnte = {
                            triggerTapHaptic()
                            viewModel.onHoldemSelectBonusAnte(it)
                        },
                        onSelectBonusSideWager = {
                            triggerTapHaptic()
                            viewModel.onHoldemSelectBonusSideWager(it)
                        },
                        onDealHand = {
                            triggerTapHaptic()
                            viewModel.onHoldemDeal()
                        },
                        onCheckOrCall = {
                            triggerTapHaptic()
                            viewModel.onHoldemCheckOrCall()
                        },
                        onBetOrRaise = { extra ->
                            triggerTapHaptic()
                            viewModel.onHoldemRaise(extra)
                        },
                        onFold = {
                            triggerTapHaptic()
                            viewModel.onHoldemFold()
                        },
                        onBonusPlayFlop = {
                            triggerTapHaptic()
                            viewModel.onHoldemBonusPlayFlop()
                        },
                        onBonusFold = {
                            triggerTapHaptic()
                            viewModel.onHoldemBonusFold()
                        },
                        onBonusStreetAction = { placeBet ->
                            triggerTapHaptic()
                            viewModel.onHoldemBonusStreetAction(placeBet)
                        }
                    )

                    is ActiveTableState.VideoPoker -> VideoPokerTableView(
                        state = activeTable.data,
                        bankroll = settings.bankrollChips,
                        fourColorDeck = settings.fourColorDeck,
                        onChangeCoins = {
                            triggerTapHaptic()
                            viewModel.onVideoPokerSetCoins(it)
                        },
                        onDeal = {
                            triggerTapHaptic()
                            viewModel.onVideoPokerDeal()
                        },
                        onToggleHold = { idx ->
                            triggerTapHaptic()
                            viewModel.onVideoPokerToggleHold(idx)
                        },
                        onDraw = {
                            triggerTapHaptic()
                            viewModel.onVideoPokerDraw()
                        }
                    )

                    is ActiveTableState.Roulette -> RouletteTableView(
                        state = activeTable.data,
                        bankroll = settings.bankrollChips,
                        stakes = settings.tableStakes,
                        onSelectChip = {
                            triggerTapHaptic()
                            viewModel.onRouletteSelectChip(it)
                        },
                        onPlaceBet = { spot ->
                            triggerTapHaptic()
                            viewModel.onRoulettePlaceBet(spot)
                        },
                        onClearBets = {
                            triggerTapHaptic()
                            viewModel.onRouletteClearBets()
                        },
                        onRebet = {
                            triggerTapHaptic()
                            viewModel.onRouletteRebet()
                        },
                        onSpin = {
                            triggerTapHaptic()
                            viewModel.onRouletteSpin()
                        }
                    )

                    is ActiveTableState.Baccarat -> BaccaratTableView(
                        state = activeTable.data,
                        bankroll = settings.bankrollChips,
                        stakes = settings.tableStakes,
                        fourColorDeck = settings.fourColorDeck,
                        onSelectSide = {
                            triggerTapHaptic()
                            viewModel.onBaccaratSelectSide(it)
                        },
                        onSelectWager = {
                            triggerTapHaptic()
                            viewModel.onBaccaratSelectWager(it)
                        },
                        onDeal = {
                            triggerTapHaptic()
                            viewModel.onBaccaratDeal()
                        }
                    )

                    is ActiveTableState.Slots -> SlotsTableView(
                        state = activeTable.data,
                        bankroll = settings.bankrollChips,
                        stakes = settings.tableStakes,
                        onSelectWager = {
                            triggerTapHaptic()
                            viewModel.onSlotsSelectWager(it)
                        },
                        onPullLever = {
                            triggerTapHaptic()
                            viewModel.onSlotsPullLever()
                        }
                    )
                }

                // Status ribbon (omitted on Roulette where the wheel card displays live status & payouts cleanly)
                if (!isRoulette) {
                    Surface(
                        color = ParlorEspresso.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            when (activeTable.outcome) {
                                MatchOutcome.PLAYER_ONE_WIN -> LegalMoveGlow.copy(alpha = 0.75f)
                                MatchOutcome.PLAYER_TWO_WIN -> CrimsonVelvet.copy(alpha = 0.65f)
                                else -> tableFinish.brassTrim.copy(alpha = 0.45f)
                            }
                        )
                    ) {
                        Text(
                            text = activeTable.statusNote,
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmIvory,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (uiState.showRulebookSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleRulebookSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                RulebookContentCard(book = ParlorRulebooks.forGame(activeTable.gameType))
            }
        }
    }

    if (uiState.showQuickSetupSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleQuickSetupSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            QuickTableSetupSheet(
                uiState = uiState,
                onSelectRival = { viewModel.switchHostAtTable(it) },
                onToggleMusic = { viewModel.setMusicEnabled(it) },
                onToggleSfx = { viewModel.setSfxEnabled(it) },
                onClose = { viewModel.toggleQuickSetupSheet(false) }
            )
        }
    }
}

@Composable
private fun RivalBanterPlaque(
    rival: RivalId,
    banter: String,
    isThinking: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp),
        color = ParlorMahogany.copy(alpha = 0.9f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(rival.portraitRes),
                    contentDescription = rival.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .border(2.dp, if (isThinking) LegalMoveGlow else BrassGold, CircleShape)
                )
                if (isThinking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(52.dp),
                        strokeWidth = 2.dp,
                        color = BrassGoldBright
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rival.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = BrassGoldBright
                )
                Text(
                    text = if (banter.isNotBlank()) "“$banter”" else "Fresh cards on the baize — place your wager.",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = WarmIvory,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CasinoActionBar(
    onHint: () -> Unit,
    onRebuy: () -> Unit,
    onResetTable: () -> Unit,
    onRules: () -> Unit
) {
    Surface(
        color = ParlorEspresso.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TableActionButton(
                icon = Icons.Rounded.Lightbulb,
                label = "Hint",
                onClick = onHint,
                tag = "action_hint_button"
            )
            TableActionButton(
                icon = Icons.Rounded.MonetizationOn,
                label = "+1K Chips",
                onClick = onRebuy,
                tag = "action_rebuy_button"
            )
            TableActionButton(
                icon = Icons.Rounded.Refresh,
                label = "Reset",
                onClick = onResetTable,
                tag = "action_restart_button"
            )
            TableActionButton(
                icon = Icons.Rounded.MenuBook,
                label = "Rules",
                onClick = onRules,
                tag = "action_rules_button"
            )
        }
    }
}

@Composable
private fun TableActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .defaultMinSize(minWidth = 72.dp, minHeight = 48.dp)
            .testTag(tag),
        colors = ButtonDefaults.textButtonColors(contentColor = WarmIvory)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(21.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun QuickTableSetupSheet(
    uiState: ParlorUiState,
    onSelectRival: (RivalId) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val settings = uiState.settings
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Table Setup", style = MaterialTheme.typography.headlineSmall)

        Text("Parlour Audio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.musicEnabled,
                onClick = { onToggleMusic(!settings.musicEnabled) },
                modifier = Modifier.weight(1f),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = settings.musicEnabled,
                    selectedBorderColor = BrassGold,
                    selectedBorderWidth = 1.dp
                ),
                label = { Text("Music") },
                leadingIcon = {
                    Icon(
                        imageVector = if (settings.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            FilterChip(
                selected = settings.sfxEnabled,
                onClick = { onToggleSfx(!settings.sfxEnabled) },
                modifier = Modifier.weight(1f),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = settings.sfxEnabled,
                    selectedBorderColor = BrassGold,
                    selectedBorderWidth = 1.dp
                ),
                label = { Text("Cards & Chips") },
                leadingIcon = {
                    Icon(
                        imageVector = if (settings.sfxEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }

        Text(
            "Host · Stakes & Poker AI (changing tier resets table)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RivalId.entries.forEach { rival ->
                val selected = settings.selectedRivalId == rival
                Surface(
                    onClick = { onSelectRival(rival) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        if (selected) 2.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(rival.portraitRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .border(1.dp, BrassGold, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rival.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                rival.tierLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Active host",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Back to Table")
        }
        Spacer(Modifier.height(6.dp))
    }
}
