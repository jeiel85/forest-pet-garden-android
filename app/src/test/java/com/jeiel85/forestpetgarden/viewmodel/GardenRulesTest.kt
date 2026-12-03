package com.jeiel85.forestpetgarden.viewmodel

import com.jeiel85.forestpetgarden.data.GardenSpecs
import com.jeiel85.forestpetgarden.data.PetSlotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM tests for the edge cases guarded by [GardenRules]. */
class GardenRulesTest {

    private val now = 1_800_000_000_000L

    private fun slot(
        petTypeId: Int? = 1,
        activityStatus: Int = 0,
        activityEndTime: Long = 0L,
        activityAreaId: Int? = null
    ) = PetSlotEntity(
        id = 0,
        petTypeId = petTypeId,
        petName = "아라",
        growthPercent = 0f,
        hungerPercent = 1f,
        happinessPercent = 1f,
        level = 1,
        activityStatus = activityStatus,
        activityEndTime = activityEndTime,
        activityAreaId = activityAreaId,
        lastUpdatedAt = now
    )

    @Test
    fun offlineElapsed_normalGap_isWholeSeconds() {
        assertEquals(90L, GardenRules.offlineElapsedSeconds(now - 90_500L, now))
    }

    @Test
    fun offlineElapsed_clockMovedBackwards_isZeroNotNegative() {
        assertEquals(0L, GardenRules.offlineElapsedSeconds(now + 3_600_000L, now))
    }

    @Test
    fun offlineElapsed_missingOrInvalidTimestamp_isZero() {
        assertEquals(0L, GardenRules.offlineElapsedSeconds(null, now))
        assertEquals(0L, GardenRules.offlineElapsedSeconds(0L, now))
        assertEquals(0L, GardenRules.offlineElapsedSeconds(Long.MIN_VALUE, now))
    }

    @Test
    fun cappedOffline_neverExceedsTwelveHours() {
        assertEquals(43_200L, GardenRules.cappedOfflineSeconds(10L * 24 * 3600))
        assertEquals(43_200L, GardenRules.cappedOfflineSeconds(Long.MAX_VALUE))
        assertEquals(100L, GardenRules.cappedOfflineSeconds(100L))
        assertEquals(0L, GardenRules.cappedOfflineSeconds(-5L))
    }

    @Test
    fun sanitizeExploration_endTimeBeyondAreaDuration_isClamped() {
        // Pet left for area 1 (20 s), then the clock was moved back by a day.
        val stuck = slot(activityStatus = 1, activityEndTime = now + 86_400_000L, activityAreaId = 1)
        val fixed = GardenRules.sanitizeExplorationEnd(stuck, now)
        val maxMillis = GardenSpecs.getAreaById(1)!!.explorationSeconds * 1000L
        assertEquals(now + maxMillis, fixed.activityEndTime)
        assertEquals(1, fixed.activityStatus)
    }

    @Test
    fun sanitizeExploration_normalRemainingTime_isUntouched() {
        val exploring = slot(activityStatus = 1, activityEndTime = now + 5_000L, activityAreaId = 1)
        assertSame(exploring, GardenRules.sanitizeExplorationEnd(exploring, now))
        val finished = slot(activityStatus = 1, activityEndTime = now - 5_000L, activityAreaId = 5)
        assertSame(finished, GardenRules.sanitizeExplorationEnd(finished, now))
    }

    @Test
    fun sanitizeExploration_idleOrUnknownArea() {
        val idle = slot(activityStatus = 0, activityEndTime = now + 86_400_000L)
        assertSame(idle, GardenRules.sanitizeExplorationEnd(idle, now))
        // Unknown area id falls back to the first area's duration instead of crashing.
        val unknownArea = slot(activityStatus = 1, activityEndTime = now + 86_400_000L, activityAreaId = 99)
        val maxMillis = GardenSpecs.areas[0].explorationSeconds * 1000L
        assertEquals(now + maxMillis, GardenRules.sanitizeExplorationEnd(unknownArea, now).activityEndTime)
    }

    @Test
    fun canAdoptInto_onlyEmptyUnlockedExistingSlot() {
        assertTrue(GardenRules.canAdoptInto(slot(petTypeId = null), slotUnlocked = true))
        assertFalse(GardenRules.canAdoptInto(slot(petTypeId = 3), slotUnlocked = true))
        assertFalse(GardenRules.canAdoptInto(slot(petTypeId = null), slotUnlocked = false))
        assertFalse(GardenRules.canAdoptInto(null, slotUnlocked = true))
    }
}
