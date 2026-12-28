package com.example.data

import com.example.audio.ParlorMusicTrack
import com.example.engine.HoldemVariant
import com.example.engine.RouletteVariant
import com.example.model.MatchOutcome
import com.example.model.RivalId
import com.example.model.SessionTally
import kotlinx.browser.window
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BrowserSettingsStore : ParlorSettingsStore {
    private object Keys {
        const val TABLE_FINISH = "parlour_casino_table_finish_id"
        const val SELECTED_RIVAL = "parlour_casino_selected_rival_id"
        const val BANKROLL_CHIPS = "parlour_casino_bankroll_chips"
        const val HAPTICS = "parlour_casino_haptics_enabled"
        const val SFX_ENABLED = "parlour_casino_sfx_enabled"
        const val MUSIC_ENABLED = "parlour_casino_music_enabled"
        const val MUSIC_TRACK = "parlour_casino_music_track"
        const val MUSIC_VOLUME = "parlour_casino_music_volume"
        const val FOUR_COLOR_DECK = "parlour_casino_four_color_deck"
        const val SHOW_BANTER = "parlour_casino_show_banter"
        const val ROULETTE_VARIANT = "parlour_casino_roulette_variant"
        const val HOLDEM_VARIANT = "parlour_casino_holdem_variant"
    }

    private val _settings = MutableStateFlow(loadInitial())
    override val settingsFlow: Flow<ParlorSettings> = _settings.asStateFlow()

    private fun readString(key: String): String? =
        runCatching { window.localStorage.getItem(key) }.getOrNull()

    private fun writeString(key: String, value: String) {
        runCatching { window.localStorage.setItem(key, value) }
    }

    private fun hostKey(host: RivalId, field: String): String =
        "parlour_casino_host_${host.id}_$field"

    private fun loadInitial(): ParlorSettings {
        val rival = RivalId.fromId(readString(Keys.SELECTED_RIVAL) ?: RivalId.DUCHESS.id)
        return ParlorSettings(
            tableFinishId = readString(Keys.TABLE_FINISH) ?: "emerald",
            selectedRivalId = rival,
            difficulty = rival.defaultDifficulty,
            tableStakes = rival.stakes,
            bankrollChips = (readString(Keys.BANKROLL_CHIPS)?.toIntOrNull() ?: 2500).coerceAtLeast(0),
            hapticsEnabled = readString(Keys.HAPTICS)?.toBooleanStrictOrNull() ?: true,
            sfxEnabled = readString(Keys.SFX_ENABLED)?.toBooleanStrictOrNull() ?: true,
            musicEnabled = readString(Keys.MUSIC_ENABLED)?.toBooleanStrictOrNull() ?: true,
            musicTrack = ParlorMusicTrack.fromId(readString(Keys.MUSIC_TRACK) ?: ParlorMusicTrack.EVENING_WALTZ.id),
            musicVolume = readString(Keys.MUSIC_VOLUME)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.45f,
            fourColorDeck = readString(Keys.FOUR_COLOR_DECK)?.toBooleanStrictOrNull() ?: false,
            showBanter = readString(Keys.SHOW_BANTER)?.toBooleanStrictOrNull() ?: true,
            rouletteVariant = RouletteVariant.fromId(readString(Keys.ROULETTE_VARIANT) ?: RouletteVariant.EUROPEAN.id),
            holdemVariant = HoldemVariant.fromId(readString(Keys.HOLDEM_VARIANT) ?: HoldemVariant.HEADS_UP.id),
            hostRecords = RivalId.entries.associateWith { host ->
                SessionTally(
                    wins = readString(hostKey(host, "wins"))?.toIntOrNull() ?: 0,
                    draws = readString(hostKey(host, "pushes"))?.toIntOrNull() ?: 0,
                    losses = readString(hostKey(host, "losses"))?.toIntOrNull() ?: 0
                )
            }
        )
    }

    override suspend fun setTableFinish(finishId: String) {
        writeString(Keys.TABLE_FINISH, finishId)
        _settings.update { it.copy(tableFinishId = finishId) }
    }

    override suspend fun setSelectedRival(rival: RivalId) {
        writeString(Keys.SELECTED_RIVAL, rival.id)
        _settings.update {
            it.copy(
                selectedRivalId = rival,
                difficulty = rival.defaultDifficulty,
                tableStakes = rival.stakes
            )
        }
    }

    override suspend fun setBankrollChips(chips: Int) {
        val clamped = chips.coerceAtLeast(0)
        writeString(Keys.BANKROLL_CHIPS, clamped.toString())
        _settings.update { it.copy(bankrollChips = clamped) }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        writeString(Keys.HAPTICS, enabled.toString())
        _settings.update { it.copy(hapticsEnabled = enabled) }
    }

    override suspend fun setSfxEnabled(enabled: Boolean) {
        writeString(Keys.SFX_ENABLED, enabled.toString())
        _settings.update { it.copy(sfxEnabled = enabled) }
    }

    override suspend fun setMusicEnabled(enabled: Boolean) {
        writeString(Keys.MUSIC_ENABLED, enabled.toString())
        _settings.update { it.copy(musicEnabled = enabled) }
    }

    override suspend fun setMusicTrack(track: ParlorMusicTrack) {
        writeString(Keys.MUSIC_TRACK, track.id)
        _settings.update { it.copy(musicTrack = track) }
    }

    override suspend fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        writeString(Keys.MUSIC_VOLUME, clamped.toString())
        _settings.update { it.copy(musicVolume = clamped) }
    }

    override suspend fun setFourColorDeck(enabled: Boolean) {
        writeString(Keys.FOUR_COLOR_DECK, enabled.toString())
        _settings.update { it.copy(fourColorDeck = enabled) }
    }

    override suspend fun setShowBanter(enabled: Boolean) {
        writeString(Keys.SHOW_BANTER, enabled.toString())
        _settings.update { it.copy(showBanter = enabled) }
    }

    override suspend fun setRouletteVariant(variant: RouletteVariant) {
        writeString(Keys.ROULETTE_VARIANT, variant.id)
        _settings.update { it.copy(rouletteVariant = variant) }
    }

    override suspend fun setHoldemVariant(variant: HoldemVariant) {
        writeString(Keys.HOLDEM_VARIANT, variant.id)
        _settings.update { it.copy(holdemVariant = variant) }
    }

    override suspend fun recordHostOutcome(host: RivalId, outcome: MatchOutcome) {
        val field = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> "wins"
            MatchOutcome.PLAYER_TWO_WIN -> "losses"
            MatchOutcome.DRAW -> "pushes"
            MatchOutcome.ONGOING -> return
        }
        val current = _settings.value.hostRecords[host] ?: SessionTally()
        val updated = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> current.copy(wins = current.wins + 1)
            MatchOutcome.PLAYER_TWO_WIN -> current.copy(losses = current.losses + 1)
            MatchOutcome.DRAW -> current.copy(draws = current.draws + 1)
            MatchOutcome.ONGOING -> current
        }
        val newValue = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> updated.wins
            MatchOutcome.PLAYER_TWO_WIN -> updated.losses
            MatchOutcome.DRAW -> updated.draws
            MatchOutcome.ONGOING -> return
        }
        writeString(hostKey(host, field), newValue.toString())
        _settings.update { state ->
            state.copy(hostRecords = state.hostRecords + (host to updated))
        }
    }
}
