package com.apollo.music.core.dsp

import com.apollo.music.core.model.EqProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AbComparatorEngineTest {
    @Test
    fun blindTrialHidesIdentityUntilVotedAndTracksPreference() {
        val engine = AbComparatorEngine()
        val flat = EqProfile(deviceName = "Bit-Exact Flat", enabled = false)
        val tuned = EqProfile(deviceName = "Warm Studio", enabled = true, preampDb = -2f)

        engine.startTrial(profileX = tuned, profileY = flat, seed = 42L)
        assertFalse(engine.state.revealed)
        val slotA = engine.switchSlot(AbSlot.A)
        val slotB = engine.switchSlot(AbSlot.B)
        assertTrue(slotA.deviceName != slotB.deviceName)

        val result = engine.voteAndReveal(AbSlot.A)
        assertTrue(engine.state.revealed)
        assertEquals(1, engine.state.totalTrials)
        assertEquals(slotA.deviceName, result.chosenProfileName)
    }
}
