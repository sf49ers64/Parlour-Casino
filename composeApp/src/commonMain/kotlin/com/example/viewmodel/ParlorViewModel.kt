package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ParlorAudioEngine
import com.example.audio.ParlorMusicTrack
import com.example.audio.ParlorSfx
import com.example.data.ParlorSettings
import com.example.data.ParlorSettingsStore
import com.example.engine.*
import com.example.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ParlorTab { PARLOR, RIVALS, RULEBOOK, TABLE }

sealed interface ActiveTableState {
    val gameType: CasinoGameType
    val outcome: MatchOutcome
    val statusNote: String

    data class Blackjack(val data: BlackjackState) : ActiveTableState {
        override val gameType = CasinoGameType.BLACKJACK
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class TexasHoldem(val data: TexasHoldemState) : ActiveTableState {
        override val gameType = CasinoGameType.TEXAS_HOLDEM
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class VideoPoker(val data: VideoPokerState) : ActiveTableState {
        override val gameType = CasinoGameType.VIDEO_POKER
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class Roulette(val data: RouletteState) : ActiveTableState {
        override val gameType = CasinoGameType.ROULETTE
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class Baccarat(val data: BaccaratState) : ActiveTableState {
        override val gameType = CasinoGameType.BACCARAT
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class Slots(val data: SlotsState) : ActiveTableState {
        override val gameType = CasinoGameType.SLOTS
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }
}

data class ParlorUiState(
    val settings: ParlorSettings = ParlorSettings(),
    val selectedTab: ParlorTab = ParlorTab.PARLOR,
    val selectedRulebookGame: CasinoGameType = CasinoGameType.BLACKJACK,
    val activeTable: ActiveTableState? = null,
    val isRivalThinking: Boolean = false,
    val rivalBanter: String = "",
    val showRulebookSheet: Boolean = false,
    val showQuickSetupSheet: Boolean = false,
    val sessionTallies: Map<CasinoGameType, SessionTally> = emptyMap()
) {
    val totalTally: SessionTally
        get() = sessionTallies.values.fold(SessionTally()) { acc, t ->
            SessionTally(acc.wins + t.wins, acc.draws + t.draws, acc.losses + t.losses)
        }
}

class ParlorViewModel(
    private val preferencesRepository: ParlorSettingsStore,
    private val soundEngine: ParlorAudioEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(ParlorUiState())
    val uiState: StateFlow<ParlorUiState> = _uiState.asStateFlow()

    private var tableJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
                soundEngine.updateSettings(
                    sfxEnabled = settings.sfxEnabled,
                    musicEnabled = settings.musicEnabled,
                    track = settings.musicTrack,
                    volume = settings.musicVolume
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        soundEngine.onForegroundChanged(inForeground)
    }

    fun selectTab(tab: ParlorTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectRulebookGame(game: CasinoGameType) {
        _uiState.update { it.copy(selectedRulebookGame = game) }
    }

    fun setTableFinish(finishId: String) {
        viewModelScope.launch { preferencesRepository.setTableFinish(finishId) }
    }

    /**
     * Choosing a host also chooses the table tier: each host is tied to one stakes level
     * and one Poker AI strength (Redbeard = Parlour/Novice, Evelyn = Salon/Club,
     * Barnaby = High Roller/Master). State updates immediately so a table restart
     * picks up the new stakes without waiting on DataStore.
     */
    fun setSelectedRival(rival: RivalId) {
        _uiState.update {
            it.copy(
                settings = it.settings.copy(
                    selectedRivalId = rival,
                    difficulty = rival.defaultDifficulty,
                    tableStakes = rival.stakes
                )
            )
        }
        viewModelScope.launch { preferencesRepository.setSelectedRival(rival) }
    }

    /** Switch host from the in-game setup sheet; a stakes change resets the table. */
    fun switchHostAtTable(rival: RivalId) {
        val stakesChanged = _uiState.value.settings.tableStakes != rival.stakes
        setSelectedRival(rival)
        if (stakesChanged) restartActiveGame()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setSfxEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSfxEnabled(enabled)
            if (enabled) soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        }
    }

    fun setMusicEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMusicEnabled(enabled) }
    }

    fun setMusicTrack(track: ParlorMusicTrack) {
        viewModelScope.launch { preferencesRepository.setMusicTrack(track) }
    }

    fun setMusicVolume(volume: Float) {
        viewModelScope.launch { preferencesRepository.setMusicVolume(volume) }
    }

    fun toggleAllAudioQuick() {
        val current = _uiState.value.settings
        val anyOn = current.musicEnabled || current.sfxEnabled
        viewModelScope.launch {
            preferencesRepository.setMusicEnabled(!anyOn)
            preferencesRepository.setSfxEnabled(!anyOn)
        }
    }

    fun setFourColorDeck(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setFourColorDeck(enabled) }
    }

    fun setShowBanter(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowBanter(enabled) }
    }

    fun toggleRulebookSheet(show: Boolean) {
        _uiState.update { it.copy(showRulebookSheet = show) }
    }

    fun toggleQuickSetupSheet(show: Boolean) {
        _uiState.update { it.copy(showQuickSetupSheet = show) }
    }

    fun topUpParlorChips() {
        val current = _uiState.value.settings.bankrollChips
        val next = (current + 1000).coerceAtMost(999_999)
        adjustBankroll(next - current)
        soundEngine.playSfx(ParlorSfx.CHIP_STACK)
        _uiState.update {
            it.copy(rivalBanter = "Complimentary +1,000 Parlour Chips stacked on the felt—on the house!")
        }
    }

    /** Plays a sound once the on-table shuffle animation has finished. */
    private fun playSfxAfterShuffle(sfx: ParlorSfx) {
        viewModelScope.launch {
            delay(SHUFFLE_ANIMATION_MS.toLong())
            soundEngine.playSfx(sfx)
        }
    }

    private fun adjustBankroll(delta: Int) {
        if (delta == 0) return
        val updated = (_uiState.value.settings.bankrollChips + delta).coerceAtLeast(0)
        _uiState.update { it.copy(settings = it.settings.copy(bankrollChips = updated)) }
        viewModelScope.launch {
            preferencesRepository.setBankrollChips(updated)
        }
    }

    fun startGame(game: CasinoGameType) {
        tableJob?.cancel()
        refundUnspunRouletteIfAny()
        val settings = _uiState.value.settings
        val stakes = settings.tableStakes
        val initial = createInitialTable(game, stakes, settings.rouletteVariant, settings.holdemVariant)
        val rival = settings.selectedRivalId

        val openSfx = when (game) {
            CasinoGameType.BLACKJACK,
            CasinoGameType.TEXAS_HOLDEM,
            CasinoGameType.VIDEO_POKER,
            CasinoGameType.BACCARAT -> ParlorSfx.CARD_SHUFFLE
            CasinoGameType.ROULETTE -> ParlorSfx.CHIP_CLINK
            CasinoGameType.SLOTS -> ParlorSfx.CHIP_STACK
        }
        soundEngine.playSfx(openSfx)

        _uiState.update {
            it.copy(
                activeTable = initial,
                isRivalThinking = false,
                rivalBanter = rival.greetings.random(),
                showRulebookSheet = false,
                showQuickSetupSheet = false
            )
        }
    }

    fun restartActiveGame() {
        val current = _uiState.value.activeTable ?: return
        startGame(current.gameType)
    }

    fun exitToParlor() {
        tableJob?.cancel()
        refundUnspunRouletteIfAny()
        _uiState.update {
            it.copy(
                activeTable = null,
                isRivalThinking = false,
                showRulebookSheet = false,
                showQuickSetupSheet = false
            )
        }
    }

    private fun refundUnspunRouletteIfAny() {
        val roulette = (_uiState.value.activeTable as? ActiveTableState.Roulette)?.data ?: return
        if (!roulette.isSpinning && roulette.totalBet > 0) {
            adjustBankroll(roulette.totalBet)
        }
    }

    fun requestHint() {
        val ui = _uiState.value
        val active = ui.activeTable ?: return
        if (ui.isRivalThinking) return
        val bankroll = ui.settings.bankrollChips

        val updated: ActiveTableState = when (active) {
            is ActiveTableState.Blackjack -> ActiveTableState.Blackjack(
                active.data.copy(hintText = BlackjackEngine.computeHint(active.data, bankroll))
            )
            is ActiveTableState.TexasHoldem -> ActiveTableState.TexasHoldem(
                active.data.copy(hintText = TexasHoldemEngine.computeHint(active.data))
            )
            is ActiveTableState.VideoPoker -> {
                val mask = if (active.data.phase == VideoPokerPhase.HOLDING) {
                    VideoPokerEngine.computeOptimalHold(active.data.hand)
                } else null
                ActiveTableState.VideoPoker(active.data.copy(hintHoldMask = mask))
            }
            is ActiveTableState.Roulette -> ActiveTableState.Roulette(
                active.data.copy(hintText = RouletteEngine.computeHint(active.data))
            )
            is ActiveTableState.Baccarat -> ActiveTableState.Baccarat(
                active.data.copy(hintText = BaccaratEngine.computeHint())
            )
            is ActiveTableState.Slots -> ActiveTableState.Slots(
                active.data.copy(hintText = SlotsEngine.computeHint())
            )
        }

        soundEngine.playSfx(ParlorSfx.HINT_CHIME)
        _uiState.update {
            it.copy(
                activeTable = updated,
                rivalBanter = it.settings.selectedRivalId.hintQuips.random()
            )
        }
    }

    // --- BLACKJACK INTERACTIONS ---

    fun onBlackjackSelectBet(bet: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.Blackjack ?: return
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.Blackjack(BlackjackEngine.setPendingBet(active.data, bet)))
        }
    }

    fun onBlackjackDeal() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Blackjack ?: return
        val bet = active.data.pendingBet
        if (ui.settings.bankrollChips < bet) return

        val res = BlackjackEngine.deal(active.data, bet)
        adjustBankroll(-res.wagerDeducted + res.payoutCredited)

        val shuffled = res.state.shuffleId != active.data.shuffleId
        if (shuffled) {
            // Riffle plays on the felt first, then the cards fly out of the shoe
            soundEngine.playSfx(ParlorSfx.CARD_SHUFFLE)
            playSfxAfterShuffle(ParlorSfx.CARD_DEAL)
        } else {
            soundEngine.playSfx(ParlorSfx.CARD_DEAL)
        }
        if (res.state.phase == BlackjackPhase.SETTLED) {
            if (shuffled) {
                viewModelScope.launch {
                    delay(SHUFFLE_ANIMATION_MS + 400L)
                    playOutcomeSfx(res.state.outcome, isJackpot = res.isBlackjackWin)
                }
            } else {
                playOutcomeSfx(res.state.outcome, isJackpot = res.isBlackjackWin)
            }
            recordRoundAndBanter(CasinoGameType.BLACKJACK, res.state.outcome, ActiveTableState.Blackjack(res.state))
        } else {
            _uiState.update { it.copy(activeTable = ActiveTableState.Blackjack(res.state)) }
        }
    }

    fun onBlackjackHit() {
        val active = _uiState.value.activeTable as? ActiveTableState.Blackjack ?: return
        val res = BlackjackEngine.hit(active.data)
        adjustBankroll(res.payoutCredited)
        soundEngine.playSfx(ParlorSfx.CARD_DEAL)
        if (res.state.phase == BlackjackPhase.SETTLED) {
            playOutcomeSfx(res.state.outcome)
            recordRoundAndBanter(CasinoGameType.BLACKJACK, res.state.outcome, ActiveTableState.Blackjack(res.state))
        } else {
            _uiState.update { it.copy(activeTable = ActiveTableState.Blackjack(res.state)) }
        }
    }

    fun onBlackjackStand() {
        val active = _uiState.value.activeTable as? ActiveTableState.Blackjack ?: return
        val res = BlackjackEngine.stand(active.data)
        adjustBankroll(res.payoutCredited)
        soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        if (res.state.phase == BlackjackPhase.SETTLED) {
            playOutcomeSfx(res.state.outcome)
            recordRoundAndBanter(CasinoGameType.BLACKJACK, res.state.outcome, ActiveTableState.Blackjack(res.state))
        } else {
            _uiState.update { it.copy(activeTable = ActiveTableState.Blackjack(res.state)) }
        }
    }

    fun onBlackjackDouble() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Blackjack ?: return
        if (!active.data.canDouble(ui.settings.bankrollChips)) return
        val res = BlackjackEngine.doubleDown(active.data)
        adjustBankroll(-res.wagerDeducted + res.payoutCredited)
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        soundEngine.playSfx(ParlorSfx.CARD_DEAL)
        if (res.state.phase == BlackjackPhase.SETTLED) {
            playOutcomeSfx(res.state.outcome)
            recordRoundAndBanter(CasinoGameType.BLACKJACK, res.state.outcome, ActiveTableState.Blackjack(res.state))
        } else {
            _uiState.update { it.copy(activeTable = ActiveTableState.Blackjack(res.state)) }
        }
    }

    fun onBlackjackSplit() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Blackjack ?: return
        if (!active.data.canSplit(ui.settings.bankrollChips)) return
        val res = BlackjackEngine.split(active.data)
        adjustBankroll(-res.wagerDeducted)
        soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        _uiState.update {
            it.copy(
                activeTable = ActiveTableState.Blackjack(res.state),
                rivalBanter = it.settings.selectedRivalId.playerGoodMoveQuips.random()
            )
        }
    }

    fun onBlackjackNextRound() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Blackjack ?: return
        val next = BlackjackEngine.prepareNextRound(active.data, ui.settings.tableStakes.baseUnit)
        soundEngine.playSfx(if (next.shoeReshuffled) ParlorSfx.CARD_SHUFFLE else ParlorSfx.CARD_SNAP)
        _uiState.update { it.copy(activeTable = ActiveTableState.Blackjack(next)) }
    }

    // --- TEXAS HOLD'EM INTERACTIONS ---

    fun onHoldemSelectVariant(variant: HoldemVariant) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.TexasHoldem ?: return
        if (active.data.isHandLive || active.data.variant == variant) return

        val switched = TexasHoldemEngine.switchVariant(
            state = active.data,
            target = variant,
            defaultAnte = ui.settings.tableStakes.baseUnit
        )
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(
                settings = it.settings.copy(holdemVariant = variant),
                activeTable = ActiveTableState.TexasHoldem(switched)
            )
        }
        viewModelScope.launch {
            preferencesRepository.setHoldemVariant(variant)
        }
    }

    fun onHoldemSelectBonusAnte(ante: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.TexasHoldem ?: return
        if (active.data.isHandLive) return
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.TexasHoldem(TexasHoldemEngine.setBonusAnte(active.data, ante)))
        }
    }

    fun onHoldemSelectBonusSideWager(bonus: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.TexasHoldem ?: return
        if (active.data.isHandLive) return
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.TexasHoldem(TexasHoldemEngine.setBonusSideWager(active.data, bonus)))
        }
    }

    fun onHoldemBonusDeal() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.TexasHoldem ?: return
        val data = active.data
        val needed = data.bonusAnteUnit + data.bonusSideWager
        if (data.isHandLive || ui.settings.bankrollChips < needed) return

        tableJob?.cancel()
        val res = TexasHoldemEngine.dealBonusHand(data, ui.settings.bankrollChips)
        if (res.chipsDeductedFromPlayer <= 0) return

        adjustBankroll(-res.chipsDeductedFromPlayer)
        soundEngine.playSfx(ParlorSfx.CARD_SHUFFLE)
        playSfxAfterShuffle(ParlorSfx.CARD_DEAL)
        _uiState.update {
            it.copy(
                activeTable = ActiveTableState.TexasHoldem(res.state),
                isRivalThinking = false,
                rivalBanter = if (res.state.bonusHitTier != null) {
                    it.settings.selectedRivalId.playerGoodMoveQuips.random()
                } else {
                    it.settings.selectedRivalId.greetings.random()
                }
            )
        }
    }

    fun onHoldemBonusPlayFlop() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.TexasHoldem ?: return
        if (ui.settings.bankrollChips < active.data.bonusFlopCost) return

        val res = TexasHoldemEngine.bonusPlayFlop(active.data, ui.settings.bankrollChips)
        if (res.cardsDealtCount <= 0) return
        adjustBankroll(-res.chipsDeductedFromPlayer)
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        soundEngine.playSfx(ParlorSfx.CARD_DEAL)
        _uiState.update { it.copy(activeTable = ActiveTableState.TexasHoldem(res.state)) }
    }

    fun onHoldemBonusFold() {
        val active = _uiState.value.activeTable as? ActiveTableState.TexasHoldem ?: return
        val res = TexasHoldemEngine.bonusFoldPreFlop(active.data)
        adjustBankroll(res.chipsCreditedToPlayer)
        soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        playOutcomeSfx(res.state.outcome, isJackpot = res.isBigWin)
        recordRoundAndBanter(CasinoGameType.TEXAS_HOLDEM, res.state.outcome, ActiveTableState.TexasHoldem(res.state))
    }

    fun onHoldemBonusStreetAction(placeBet: Boolean) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.TexasHoldem ?: return
        val res = TexasHoldemEngine.bonusStreetAction(active.data, placeBet, ui.settings.bankrollChips)
        if (res.cardsDealtCount <= 0 && res.state.outcome == MatchOutcome.ONGOING) return

        adjustBankroll(-res.chipsDeductedFromPlayer + res.chipsCreditedToPlayer)
        if (res.chipsDeductedFromPlayer > 0) soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        soundEngine.playSfx(ParlorSfx.CARD_DEAL)

        if (res.state.outcome != MatchOutcome.ONGOING) {
            playOutcomeSfx(res.state.outcome, isJackpot = res.isBigWin)
            recordRoundAndBanter(CasinoGameType.TEXAS_HOLDEM, res.state.outcome, ActiveTableState.TexasHoldem(res.state))
        } else {
            _uiState.update { it.copy(activeTable = ActiveTableState.TexasHoldem(res.state)) }
        }
    }

    fun onHoldemDeal() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.TexasHoldem ?: return
        if (active.data.variant == HoldemVariant.BONUS) {
            onHoldemBonusDeal()
            return
        }
        val blind = ui.settings.tableStakes.baseUnit
        if (ui.settings.bankrollChips < blind) return

        tableJob?.cancel()
        val res = TexasHoldemEngine.dealNewHand(
            blindUnit = blind,
            playerBankroll = ui.settings.bankrollChips,
            previousRivalStack = active.data.rivalStack,
            previousHandId = active.data.handId
        )
        adjustBankroll(-res.chipsDeductedFromPlayer)
        soundEngine.playSfx(ParlorSfx.CARD_SHUFFLE)
        playSfxAfterShuffle(ParlorSfx.CARD_DEAL)
        _uiState.update {
            it.copy(
                activeTable = ActiveTableState.TexasHoldem(res.state),
                isRivalThinking = false,
                rivalBanter = it.settings.selectedRivalId.greetings.random()
            )
        }
    }

    fun onHoldemCheckOrCall() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.TexasHoldem ?: return
        if (ui.isRivalThinking) return

        val res = TexasHoldemEngine.playerCheckOrCall(active.data, ui.settings.bankrollChips)
        adjustBankroll(-res.chipsDeductedFromPlayer + res.chipsCreditedToPlayer)
        applyHoldemTransition(res, playerChipAction = res.chipsDeductedFromPlayer > 0)
    }

    fun onHoldemRaise(extraRaise: Int) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.TexasHoldem ?: return
        if (ui.isRivalThinking) return

        val res = TexasHoldemEngine.playerBetOrRaise(active.data, extraRaise, ui.settings.bankrollChips)
        adjustBankroll(-res.chipsDeductedFromPlayer + res.chipsCreditedToPlayer)
        applyHoldemTransition(res, playerChipAction = true)
    }

    fun onHoldemFold() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.TexasHoldem ?: return
        if (ui.isRivalThinking) return

        val res = TexasHoldemEngine.playerFold(active.data)
        soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        playOutcomeSfx(res.state.outcome)
        recordRoundAndBanter(CasinoGameType.TEXAS_HOLDEM, res.state.outcome, ActiveTableState.TexasHoldem(res.state))
    }

    private fun applyHoldemTransition(res: HoldemActionResult, playerChipAction: Boolean) {
        when {
            res.cardsDealtCount > 0 -> soundEngine.playSfx(ParlorSfx.CARD_DEAL)
            playerChipAction -> soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
            else -> soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        }

        if (res.state.outcome != MatchOutcome.ONGOING) {
            playOutcomeSfx(res.state.outcome, isJackpot = res.isBigWin)
            recordRoundAndBanter(CasinoGameType.TEXAS_HOLDEM, res.state.outcome, ActiveTableState.TexasHoldem(res.state))
            return
        }

        _uiState.update { it.copy(activeTable = ActiveTableState.TexasHoldem(res.state)) }

        if (!res.state.isPlayerTurn && res.state.isHandLive) {
            scheduleHoldemRivalAction()
        }
    }

    private fun scheduleHoldemRivalAction() {
        val rival = _uiState.value.settings.selectedRivalId
        val difficulty = _uiState.value.settings.difficulty
        tableJob?.cancel()
        _uiState.update {
            it.copy(
                isRivalThinking = true,
                rivalBanter = rival.thinkingQuips.random()
            )
        }

        tableJob = viewModelScope.launch {
            delay(540L)
            val current = (_uiState.value.activeTable as? ActiveTableState.TexasHoldem)?.data ?: return@launch
            if (!current.isHandLive || current.isPlayerTurn) {
                _uiState.update { it.copy(isRivalThinking = false) }
                return@launch
            }
            val res = TexasHoldemEngine.executeRivalDecision(current, rival, difficulty)
            adjustBankroll(res.chipsCreditedToPlayer)

            if (res.cardsDealtCount > 0) {
                soundEngine.playSfx(ParlorSfx.CARD_DEAL)
            } else {
                soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
            }

            if (res.state.outcome != MatchOutcome.ONGOING) {
                playOutcomeSfx(res.state.outcome)
                _uiState.update { it.copy(isRivalThinking = false) }
                recordRoundAndBanter(CasinoGameType.TEXAS_HOLDEM, res.state.outcome, ActiveTableState.TexasHoldem(res.state))
            } else {
                _uiState.update {
                    it.copy(
                        activeTable = ActiveTableState.TexasHoldem(res.state),
                        isRivalThinking = false,
                        rivalBanter = rival.rivalGoodMoveQuips.random()
                    )
                }
            }
        }
    }

    // --- VIDEO POKER INTERACTIONS ---

    fun onVideoPokerSetCoins(coins: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.VideoPoker ?: return
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.VideoPoker(VideoPokerEngine.setCoinMultiplier(active.data, coins)))
        }
    }

    fun onVideoPokerDeal() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.VideoPoker ?: return
        if (ui.settings.bankrollChips < active.data.totalWager) return

        val res = VideoPokerEngine.deal(active.data)
        adjustBankroll(-res.wagerDeducted)
        // Fresh 52-card deck each hand: riffle first, then deal five
        soundEngine.playSfx(ParlorSfx.CARD_SHUFFLE)
        playSfxAfterShuffle(ParlorSfx.CARD_DEAL)
        _uiState.update { it.copy(activeTable = ActiveTableState.VideoPoker(res.state)) }
    }

    fun onVideoPokerToggleHold(index: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.VideoPoker ?: return
        soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.VideoPoker(VideoPokerEngine.toggleHold(active.data, index)))
        }
    }

    fun onVideoPokerDraw() {
        val active = _uiState.value.activeTable as? ActiveTableState.VideoPoker ?: return
        val res = VideoPokerEngine.draw(active.data)
        adjustBankroll(res.payoutCredited)
        soundEngine.playSfx(ParlorSfx.CARD_DEAL)
        playOutcomeSfx(res.state.outcome, isJackpot = res.isBigWin)
        recordRoundAndBanter(CasinoGameType.VIDEO_POKER, res.state.outcome, ActiveTableState.VideoPoker(res.state))
    }

    // --- ROULETTE INTERACTIONS ---

    fun onRouletteSelectVariant(variant: RouletteVariant) {
        val active = _uiState.value.activeTable as? ActiveTableState.Roulette ?: return
        if (active.data.isSpinning || active.data.variant == variant) return
        val (switched, refunded) = RouletteEngine.switchVariant(active.data, variant)
        if (refunded > 0) adjustBankroll(refunded)
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.Roulette(switched))
        }
        viewModelScope.launch {
            preferencesRepository.setRouletteVariant(variant)
        }
    }

    fun onRouletteSelectChip(value: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.Roulette ?: return
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.Roulette(active.data.copy(selectedChip = value)))
        }
    }

    fun onRoulettePlaceBet(spot: RouletteBetSpot) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Roulette ?: return
        val chip = active.data.selectedChip
        if (active.data.isSpinning || ui.settings.bankrollChips < chip) return

        adjustBankroll(-chip)
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        val next = RouletteEngine.placeBet(active.data, spot, chip)
        _uiState.update { it.copy(activeTable = ActiveTableState.Roulette(next)) }
    }

    fun onRouletteClearBets() {
        val active = _uiState.value.activeTable as? ActiveTableState.Roulette ?: return
        val (cleared, refund) = RouletteEngine.clearBets(active.data)
        if (refund > 0) {
            adjustBankroll(refund)
            soundEngine.playSfx(ParlorSfx.UNDO_TAP)
            _uiState.update { it.copy(activeTable = ActiveTableState.Roulette(cleared)) }
        }
    }

    fun onRouletteRebet() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Roulette ?: return
        if (active.data.isSpinning || active.data.previousBets.isEmpty() || active.data.totalBet > 0) return
        val needed = active.data.previousBets.values.sum()
        if (ui.settings.bankrollChips < needed) return

        adjustBankroll(-needed)
        soundEngine.playSfx(ParlorSfx.CHIP_STACK)
        _uiState.update {
            it.copy(
                activeTable = ActiveTableState.Roulette(
                    active.data.copy(
                        bets = active.data.previousBets,
                        outcome = MatchOutcome.ONGOING,
                        statusNote = "Previous layout restored ($needed chips). Tap Spin!"
                    )
                )
            )
        }
    }

    fun onRouletteSpin() {
        val active = _uiState.value.activeTable as? ActiveTableState.Roulette ?: return
        val data = active.data
        if (data.isSpinning || data.totalBet <= 0) return

        val winningNumber = RouletteEngine.pickRandomPocket(data.variant)
        val targetRot = RouletteEngine.targetAngleForPocket(data.wheelRotationDeg, winningNumber, data.variant)
        val targetBallRot = data.ballRotationDeg - (360f * 6f)
        val lockedBets = data.bets

        tableJob?.cancel()
        soundEngine.playSfx(ParlorSfx.ROULETTE_SPIN)
        _uiState.update {
            it.copy(
                activeTable = ActiveTableState.Roulette(
                    data.copy(
                        isSpinning = true,
                        wheelRotationDeg = targetRot,
                        ballRotationDeg = targetBallRot,
                        hintText = null,
                        statusNote = "No more bets! Ivory ball spinning across the ${data.variant.displayName} wheel..."
                    )
                )
            )
        }

        tableJob = viewModelScope.launch {
            delay(1550L)
            val current = (_uiState.value.activeTable as? ActiveTableState.Roulette)?.data ?: return@launch
            val resolution = RouletteEngine.resolveSpin(lockedBets, winningNumber)
            adjustBankroll(resolution.totalReturned)
            playOutcomeSfx(resolution.outcome, isJackpot = resolution.isStraightUpHit)

            val settled = current.copy(
                bets = emptyMap(),
                previousBets = lockedBets,
                isSpinning = false,
                lastWinningNumber = winningNumber,
                history = (listOf(winningNumber) + current.history).take(14),
                outcome = resolution.outcome,
                lastPayout = resolution.totalReturned,
                lastNetDelta = resolution.netDelta,
                statusNote = resolution.statusNote
            )
            recordRoundAndBanter(CasinoGameType.ROULETTE, resolution.outcome, ActiveTableState.Roulette(settled))
        }
    }

    // --- BACCARAT INTERACTIONS ---

    fun onBaccaratSelectSide(side: BaccaratBetSide) {
        val active = _uiState.value.activeTable as? ActiveTableState.Baccarat ?: return
        if (active.data.isDealing) return
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.Baccarat(active.data.copy(selectedSide = side, hintText = null)))
        }
    }

    fun onBaccaratSelectWager(wager: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.Baccarat ?: return
        if (active.data.isDealing) return
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.Baccarat(active.data.copy(wager = wager, hintText = null)))
        }
    }

    fun onBaccaratDeal() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Baccarat ?: return
        val data = active.data
        if (data.isDealing || ui.settings.bankrollChips < data.wager) return

        tableJob?.cancel()
        adjustBankroll(-data.wager)

        val result = BaccaratEngine.dealRound(data, data.selectedSide, data.wager)
        val hasThirdCard = result.state.playerCards.size > 2 || result.state.bankerCards.size > 2
        val shuffled = result.state.shuffleId != data.shuffleId
        // When the 8-deck shoe is reshuffled, the riffle animation runs before the deal
        val leadInMs = if (shuffled) SHUFFLE_ANIMATION_MS.toLong() else 0L
        val revealDelayMs = if (hasThirdCard) 880L else 620L
        if (shuffled) soundEngine.playSfx(ParlorSfx.CARD_SHUFFLE) else soundEngine.playSfx(ParlorSfx.CARD_DEAL)

        // Emit cards immediately with new roundId so they fly out staggered (P1 -> B1 -> P2 -> B2 -> 3rd)
        _uiState.update {
            it.copy(
                activeTable = ActiveTableState.Baccarat(
                    result.state.copy(
                        isDealing = true,
                        lastWinner = null,
                        beadRoad = data.beadRoad,
                        outcome = MatchOutcome.ONGOING,
                        statusNote = "Dealing Player & Banker cards..."
                    )
                )
            )
        }

        tableJob = viewModelScope.launch {
            if (leadInMs > 0) {
                delay(leadInMs)
                soundEngine.playSfx(ParlorSfx.CARD_DEAL)
            }
            delay(260L)
            soundEngine.playSfx(ParlorSfx.CARD_DEAL)
            delay(revealDelayMs - 260L)
            soundEngine.playSfx(ParlorSfx.CARD_SNAP)
            adjustBankroll(result.payoutCredited)
            playOutcomeSfx(result.state.outcome, isJackpot = result.isNaturalOrTieHit)
            recordRoundAndBanter(CasinoGameType.BACCARAT, result.state.outcome, ActiveTableState.Baccarat(result.state))
        }
    }

    // --- CLASSIC SLOTS INTERACTIONS ---

    fun onSlotsSelectWager(wager: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.Slots ?: return
        if (active.data.isSpinning) return
        soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
        _uiState.update {
            it.copy(activeTable = ActiveTableState.Slots(active.data.copy(wager = wager, hintText = null)))
        }
    }

    fun onSlotsPullLever() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Slots ?: return
        val data = active.data
        if (data.isSpinning || ui.settings.bankrollChips < data.wager) return

        val finalResult = SlotsEngine.spinReels(data.wager)
        val nextSpinId = data.spinId + 1
        adjustBankroll(-data.wager)
        soundEngine.playSfx(ParlorSfx.SLOT_SPIN)

        // Trigger smooth cylindrical drum rotation on all 3 reels with staggered mechanical stops
        _uiState.update {
            it.copy(
                activeTable = ActiveTableState.Slots(
                    data.copy(
                        reels = finalResult.reels,
                        reelStopIndices = finalResult.stopIndices,
                        spinId = nextSpinId,
                        isSpinning = true,
                        lastPayout = 0,
                        lastWinLabel = "",
                        hintText = null,
                        outcome = MatchOutcome.ONGOING,
                        statusNote = "Brass drums rotating..."
                    )
                )
            )
        }

        tableJob?.cancel()
        tableJob = viewModelScope.launch {
            delay(920L)
            soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
            delay(360L)
            soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
            delay(360L)
            soundEngine.playSfx(ParlorSfx.CHIP_CLINK)
            delay(90L)

            adjustBankroll(finalResult.payout)
            playOutcomeSfx(finalResult.outcome, isJackpot = finalResult.isJackpot)
            val settled = data.copy(
                reels = finalResult.reels,
                reelStopIndices = finalResult.stopIndices,
                spinId = nextSpinId,
                isSpinning = false,
                lastWinLabel = finalResult.winLabel,
                lastPayout = finalResult.payout,
                lastNetDelta = finalResult.netDelta,
                spinCount = data.spinCount + 1,
                outcome = finalResult.outcome,
                statusNote = finalResult.statusNote
            )
            recordRoundAndBanter(CasinoGameType.SLOTS, finalResult.outcome, ActiveTableState.Slots(settled))
        }
    }

    // --- SHARED OUTCOME AUDIO, TALLIES & RIVAL BANTER ---

    private fun playOutcomeSfx(outcome: MatchOutcome, isJackpot: Boolean = false) {
        when {
            isJackpot -> soundEngine.playSfx(ParlorSfx.JACKPOT_FANFARE)
            outcome == MatchOutcome.PLAYER_ONE_WIN -> soundEngine.playSfx(ParlorSfx.VICTORY_FANFARE)
            outcome == MatchOutcome.PLAYER_TWO_WIN -> soundEngine.playSfx(ParlorSfx.DEFEAT_CADENCE)
            outcome == MatchOutcome.DRAW -> soundEngine.playSfx(ParlorSfx.PUSH_CADENCE)
            else -> Unit
        }
    }

    private fun recordRoundAndBanter(
        game: CasinoGameType,
        outcome: MatchOutcome,
        nextTable: ActiveTableState
    ) {
        if (outcome != MatchOutcome.ONGOING) {
            val host = _uiState.value.settings.selectedRivalId
            viewModelScope.launch { preferencesRepository.recordHostOutcome(host, outcome) }
        }
        _uiState.update { state ->
            val rival = state.settings.selectedRivalId
            val banter = when (outcome) {
                MatchOutcome.PLAYER_ONE_WIN -> rival.playerWinQuips.random()
                MatchOutcome.PLAYER_TWO_WIN -> rival.rivalWinQuips.random()
                MatchOutcome.DRAW -> rival.drawQuips.random()
                MatchOutcome.ONGOING -> state.rivalBanter
            }
            val prev = state.sessionTallies[game] ?: SessionTally()
            val updatedTally = when (outcome) {
                MatchOutcome.PLAYER_ONE_WIN -> prev.copy(wins = prev.wins + 1)
                MatchOutcome.PLAYER_TWO_WIN -> prev.copy(losses = prev.losses + 1)
                MatchOutcome.DRAW -> prev.copy(draws = prev.draws + 1)
                MatchOutcome.ONGOING -> prev
            }
            state.copy(
                activeTable = nextTable,
                rivalBanter = banter,
                sessionTallies = if (outcome != MatchOutcome.ONGOING) {
                    state.sessionTallies + (game to updatedTally)
                } else state.sessionTallies
            )
        }
    }

    private fun createInitialTable(
        game: CasinoGameType,
        stakes: TableStakes,
        rouletteVariant: RouletteVariant = RouletteVariant.EUROPEAN,
        holdemVariant: HoldemVariant = HoldemVariant.HEADS_UP
    ): ActiveTableState {
        val defaultBet = stakes.chipValues.getOrElse(1) { stakes.baseUnit }
        return when (game) {
            CasinoGameType.BLACKJACK -> ActiveTableState.Blackjack(BlackjackEngine.initialState(defaultBet))
            CasinoGameType.TEXAS_HOLDEM -> ActiveTableState.TexasHoldem(TexasHoldemEngine.initialState(stakes.baseUnit, holdemVariant))
            CasinoGameType.VIDEO_POKER -> ActiveTableState.VideoPoker(VideoPokerEngine.initialState(stakes.baseUnit))
            CasinoGameType.ROULETTE -> ActiveTableState.Roulette(RouletteEngine.initialState(defaultBet, rouletteVariant))
            CasinoGameType.BACCARAT -> ActiveTableState.Baccarat(BaccaratEngine.initialState(defaultBet))
            CasinoGameType.SLOTS -> ActiveTableState.Slots(SlotsEngine.initialState(defaultBet))
        }
    }
}
