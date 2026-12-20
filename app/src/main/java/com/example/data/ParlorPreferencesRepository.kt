package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.ParlorMusicTrack
import com.example.engine.RouletteVariant
import com.example.model.Difficulty
import com.example.model.MatchOutcome
import com.example.model.RivalId
import com.example.model.SessionTally
import com.example.model.TableStakes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.parlorDataStore: DataStore<Preferences> by preferencesDataStore(name = "parlor_settings")

data class ParlorSettings(
    val darkParlorMode: Boolean = true,
    val tableFinishId: String = "emerald",
    val selectedRivalId: RivalId = RivalId.DUCHESS,
    val difficulty: Difficulty = Difficulty.CLUB,
    val tableStakes: TableStakes = TableStakes.SALON,
    val bankrollChips: Int = 2500,
    val hapticsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicTrack: ParlorMusicTrack = ParlorMusicTrack.EVENING_WALTZ,
    val musicVolume: Float = 0.45f,
    val fourColorDeck: Boolean = false,
    val showBanter: Boolean = true,
    val rouletteVariant: RouletteVariant = RouletteVariant.EUROPEAN,
    /** Lifetime win / loss / push record at each host's table (saved across launches). */
    val hostRecords: Map<RivalId, SessionTally> = emptyMap()
)

class ParlorPreferencesRepository(private val context: Context) {
    private object Keys {
        val DARK_PARLOR = booleanPreferencesKey("dark_parlor_mode")
        val TABLE_FINISH = stringPreferencesKey("table_finish_id")
        val SELECTED_RIVAL = stringPreferencesKey("selected_rival_id")
        val DIFFICULTY = stringPreferencesKey("difficulty")
        val TABLE_STAKES = stringPreferencesKey("table_stakes")
        val BANKROLL_CHIPS = intPreferencesKey("bankroll_chips")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_TRACK = stringPreferencesKey("music_track")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val FOUR_COLOR_DECK = booleanPreferencesKey("four_color_deck")
        val SHOW_BANTER = booleanPreferencesKey("show_banter")
        val ROULETTE_VARIANT = stringPreferencesKey("roulette_variant")
    }

    val settingsFlow: Flow<ParlorSettings> = context.parlorDataStore.data.map { prefs ->
        val rival = RivalId.fromId(prefs[Keys.SELECTED_RIVAL] ?: RivalId.DUCHESS.id)
        ParlorSettings(
            darkParlorMode = prefs[Keys.DARK_PARLOR] ?: true,
            tableFinishId = prefs[Keys.TABLE_FINISH] ?: "emerald",
            selectedRivalId = rival,
            // Stakes and Poker AI are grouped under the chosen host.
            difficulty = rival.defaultDifficulty,
            tableStakes = rival.stakes,
            bankrollChips = (prefs[Keys.BANKROLL_CHIPS] ?: 2500).coerceAtLeast(0),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            musicTrack = ParlorMusicTrack.fromId(prefs[Keys.MUSIC_TRACK] ?: ParlorMusicTrack.EVENING_WALTZ.id),
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
            fourColorDeck = prefs[Keys.FOUR_COLOR_DECK] ?: false,
            showBanter = prefs[Keys.SHOW_BANTER] ?: true,
            rouletteVariant = RouletteVariant.fromId(prefs[Keys.ROULETTE_VARIANT] ?: RouletteVariant.EUROPEAN.id),
            hostRecords = RivalId.entries.associateWith { host ->
                SessionTally(
                    wins = prefs[hostKey(host, "wins")] ?: 0,
                    draws = prefs[hostKey(host, "pushes")] ?: 0,
                    losses = prefs[hostKey(host, "losses")] ?: 0
                )
            }
        )
    }

    suspend fun setDarkParlorMode(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.DARK_PARLOR] = enabled }
    }

    suspend fun setTableFinish(finishId: String) {
        context.parlorDataStore.edit { it[Keys.TABLE_FINISH] = finishId }
    }

    suspend fun setSelectedRival(rival: RivalId) {
        context.parlorDataStore.edit {
            it[Keys.SELECTED_RIVAL] = rival.id
            it[Keys.DIFFICULTY] = rival.defaultDifficulty.name
            it[Keys.TABLE_STAKES] = rival.stakes.id
        }
    }

    suspend fun setBankrollChips(chips: Int) {
        context.parlorDataStore.edit { it[Keys.BANKROLL_CHIPS] = chips.coerceAtLeast(0) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setSfxEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SFX_ENABLED] = enabled }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    suspend fun setMusicTrack(track: ParlorMusicTrack) {
        context.parlorDataStore.edit { it[Keys.MUSIC_TRACK] = track.id }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.parlorDataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setFourColorDeck(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.FOUR_COLOR_DECK] = enabled }
    }

    suspend fun setShowBanter(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SHOW_BANTER] = enabled }
    }

    suspend fun setRouletteVariant(variant: RouletteVariant) {
        context.parlorDataStore.edit { it[Keys.ROULETTE_VARIANT] = variant.id }
    }

    private fun hostKey(host: RivalId, field: String) = intPreferencesKey("host_${host.id}_$field")

    /** Adds one finished hand to the given host's lifetime record. */
    suspend fun recordHostOutcome(host: RivalId, outcome: MatchOutcome) {
        val field = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> "wins"
            MatchOutcome.PLAYER_TWO_WIN -> "losses"
            MatchOutcome.DRAW -> "pushes"
            MatchOutcome.ONGOING -> return
        }
        val key = hostKey(host, field)
        context.parlorDataStore.edit { it[key] = (it[key] ?: 0) + 1 }
    }
}
