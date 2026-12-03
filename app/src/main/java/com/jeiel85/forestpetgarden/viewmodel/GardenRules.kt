package com.jeiel85.forestpetgarden.viewmodel

import com.jeiel85.forestpetgarden.data.GardenSpecs
import com.jeiel85.forestpetgarden.data.PetSlotEntity

/**
 * Pure game-rule helpers extracted from [GardenViewModel] so the edge cases
 * (wall-clock changes, invalid slots) can be verified with plain JVM tests.
 * Balance values are unchanged from the original inline logic.
 */
internal object GardenRules {

    /** Offline progress is capped at 12 hours to prevent starving pets. */
    const val OFFLINE_CAP_SECONDS = 43_200L

    /**
     * Seconds elapsed since [lastVisitMillis]. A missing/invalid timestamp or a wall clock
     * that moved backwards (now < lastVisit) yields 0 instead of a negative duration.
     */
    fun offlineElapsedSeconds(lastVisitMillis: Long?, nowMillis: Long): Long {
        if (lastVisitMillis == null || lastVisitMillis <= 0L) return 0L
        val diff = nowMillis - lastVisitMillis
        return if (diff <= 0L) 0L else diff / 1000L
    }

    fun cappedOfflineSeconds(elapsedSeconds: Long): Long =
        elapsedSeconds.coerceIn(0L, OFFLINE_CAP_SECONDS)

    /**
     * An exploration can never legitimately end later than `now + area duration`. If it does,
     * the wall clock was moved backwards after the pet left; clamp the end time so the pet is
     * not stuck "exploring" for hours/days until the clock catches up.
     */
    fun sanitizeExplorationEnd(slot: PetSlotEntity, nowMillis: Long): PetSlotEntity {
        if (slot.activityStatus != 1 || slot.activityEndTime <= 0L) return slot
        val area = GardenSpecs.getAreaById(slot.activityAreaId ?: 1) ?: GardenSpecs.areas[0]
        val maxDurationMillis = area.explorationSeconds * 1000L
        return if (slot.activityEndTime - nowMillis > maxDurationMillis) {
            slot.copy(activityEndTime = nowMillis + maxDurationMillis)
        } else {
            slot
        }
    }

    /** A pet may only be adopted into an existing, unlocked, empty basket. */
    fun canAdoptInto(slot: PetSlotEntity?, slotUnlocked: Boolean): Boolean =
        slot != null && slot.petTypeId == null && slotUnlocked
}
