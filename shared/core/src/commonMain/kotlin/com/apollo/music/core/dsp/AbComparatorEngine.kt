package com.apollo.music.core.dsp

import com.apollo.music.core.model.EqProfile
import kotlin.random.Random

enum class AbSlot { A, B }

data class AbTrialState(
    val isActive: Boolean = false,
    val activeSlot: AbSlot = AbSlot.A,
    val aIsProfileX: Boolean = true,
    val revealed: Boolean = false,
    val totalTrials: Int = 0,
    val preferredXCount: Int = 0,
    val profileXName: String = "Custom DSP",
    val profileYName: String = "Bit-Exact Flat",
    val lastChosenName: String? = null
)

data class AbTrialResult(
    val preferredSlot: AbSlot,
    val chosenProfileName: String,
    val choseProfileX: Boolean
)

/**
 * Blind A/B audiophile comparator with randomized A/B slot assignment per trial.
 */
class AbComparatorEngine {
    private var profileX: EqProfile = EqProfile(deviceName = "Custom DSP")
    private var profileY: EqProfile = EqProfile(deviceName = "Bit-Exact Flat", enabled = false)

    var state: AbTrialState = AbTrialState()
        private set

    fun startTrial(profileX: EqProfile, profileY: EqProfile, seed: Long? = null): EqProfile {
        this.profileX = profileX
        this.profileY = profileY
        val rng = if (seed != null) Random(seed) else Random.Default
        val aIsX = rng.nextBoolean()
        state = state.copy(
            isActive = true,
            activeSlot = AbSlot.A,
            aIsProfileX = aIsX,
            revealed = false,
            profileXName = profileX.deviceName,
            profileYName = profileY.deviceName,
            lastChosenName = null
        )
        return profileForSlot(AbSlot.A)
    }

    fun switchSlot(slot: AbSlot): EqProfile {
        state = state.copy(activeSlot = slot)
        return profileForSlot(slot)
    }

    fun voteAndReveal(preferred: AbSlot): AbTrialResult {
        val choseX = if (preferred == AbSlot.A) state.aIsProfileX else !state.aIsProfileX
        val chosenName = if (choseX) profileX.deviceName else profileY.deviceName
        state = state.copy(
            activeSlot = preferred,
            revealed = true,
            totalTrials = state.totalTrials + 1,
            preferredXCount = state.preferredXCount + if (choseX) 1 else 0,
            lastChosenName = chosenName
        )
        return AbTrialResult(preferredSlot = preferred, chosenProfileName = chosenName, choseProfileX = choseX)
    }

    fun stop() {
        state = state.copy(isActive = false, revealed = false)
    }

    private fun profileForSlot(slot: AbSlot): EqProfile {
        val useX = if (slot == AbSlot.A) state.aIsProfileX else !state.aIsProfileX
        return if (useX) profileX else profileY
    }
}
