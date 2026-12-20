package com.example

import com.example.engine.BaccaratEngine
import com.example.engine.BlackjackEngine
import com.example.model.Difficulty
import com.example.model.RivalId
import com.example.model.TableStakes
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class HostTierAndShuffleTest {

    @Test
    fun eachHostOwnsOneStakesAndAiTier() {
        assertEquals(TableStakes.PARLOR, RivalId.CAPTAIN.stakes)
        assertEquals(Difficulty.NOVICE, RivalId.CAPTAIN.defaultDifficulty)
        assertEquals(TableStakes.SALON, RivalId.DUCHESS.stakes)
        assertEquals(Difficulty.CLUB, RivalId.DUCHESS.defaultDifficulty)
        assertEquals(TableStakes.HIGH_ROLLER, RivalId.PROFESSOR.stakes)
        assertEquals(Difficulty.MASTER, RivalId.PROFESSOR.defaultDifficulty)
    }

    @Test
    fun blackjackShuffleIdAdvancesOnlyWhenShoeIsReshuffled() {
        val start = BlackjackEngine.initialState(random = Random(1))
        val normal = BlackjackEngine.deal(start, 25, Random(2)).state
        assertEquals(start.shuffleId, normal.shuffleId)

        val lowShoe = start.copy(shoe = start.shoe.take(10))
        val reshuffled = BlackjackEngine.deal(lowShoe, 25, Random(3)).state
        assertEquals(start.shuffleId + 1, reshuffled.shuffleId)
    }

    @Test
    fun baccaratShuffleIdAdvancesOnlyWhenShoeIsReshuffled() {
        val start = BaccaratEngine.initialState(random = Random(4))
        val normal = BaccaratEngine.dealRound(start, start.selectedSide, 25, Random(5)).state
        assertEquals(start.shuffleId, normal.shuffleId)

        val lowShoe = start.copy(shoe = start.shoe.take(8))
        val reshuffled = BaccaratEngine.dealRound(lowShoe, start.selectedSide, 25, Random(6)).state
        assertEquals(start.shuffleId + 1, reshuffled.shuffleId)
    }
}
