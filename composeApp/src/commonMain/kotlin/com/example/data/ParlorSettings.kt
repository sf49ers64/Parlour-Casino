package com.example.data

import com.example.audio.ParlorMusicTrack
import com.example.engine.HoldemVariant
import com.example.engine.RouletteVariant
import com.example.model.Difficulty
import com.example.model.MatchOutcome
import com.example.model.RivalId
import com.example.model.SessionTally
import com.example.model.TableStakes
import kotlinx.coroutines.flow.Flow

data class ParlorSettings(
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
    val holdemVariant: HoldemVariant = HoldemVariant.HEADS_UP,
    /** Lifetime win / loss / push record at each host's table (saved across launches). */
    val hostRecords: Map<RivalId, SessionTally> = emptyMap()
)

interface ParlorSettingsStore {
    val settingsFlow: Flow<ParlorSettings>
    suspend fun setTableFinish(finishId: String)
    suspend fun setSelectedRival(rival: RivalId)
    suspend fun setBankrollChips(chips: Int)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setSfxEnabled(enabled: Boolean)
    suspend fun setMusicEnabled(enabled: Boolean)
    suspend fun setMusicTrack(track: ParlorMusicTrack)
    suspend fun setMusicVolume(volume: Float)
    suspend fun setFourColorDeck(enabled: Boolean)
    suspend fun setShowBanter(enabled: Boolean)
    suspend fun setRouletteVariant(variant: RouletteVariant)
    suspend fun setHoldemVariant(variant: HoldemVariant)
    suspend fun recordHostOutcome(host: RivalId, outcome: MatchOutcome)
}
