package com.apollo.music.core.dsp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class EqPresetCodecTest {

    @Test
    fun roundTripsApolloShareCode() {
        val original = EqPresetCodec.AUTO_EQ_BANK.first()
        val code = EqPresetCodec.encodeShareCode(original)
        assertTrue(code.startsWith(EqPresetCodec.SHARE_PREFIX))

        val decoded = EqPresetCodec.decodeShareCode(code)
        assertNotNull(decoded)
        assertEquals(original.name, decoded.name)
        assertEquals(original.preampDb, decoded.preampDb)
        assertEquals(original.bands.size, decoded.bands.size)
        assertEquals(original.bands[0].filterType, decoded.bands[0].filterType)
    }

    @Test
    fun roundTripsPowerampEqualizerJson() {
        val preset = EqPresetCodec.AUTO_EQ_BANK[1]
        val json = EqPresetCodec.exportPowerampJson(preset)
        val imported = EqPresetCodec.importPowerampJson(json)

        assertEquals(1, imported.size)
        assertEquals(preset.name, imported[0].name)
        assertEquals(preset.bands.size, imported[0].bands.size)
        assertEquals(EqFilterType.LOW_SHELF, imported[0].bands[0].filterType)
        assertEquals(105f, imported[0].bands[0].freqHz)
    }

    @Test
    fun importsAutoEqSquiglinkParametricText() {
        val txt = """
            Preamp: -4.6 dB
            Filter 1: ON LSC Fc 105 Hz Gain 4.5 dB Q 0.70
            Filter 2: ON PK Fc 2800 Hz Gain -2.2 dB Q 2.10
            Filter 3: ON HSC Fc 9500 Hz Gain 2.0 dB Q 0.75
        """.trimIndent()

        val parsed = EqPresetCodec.importAny(txt, "My IEM Target")
        assertNotNull(parsed)
        assertEquals("My IEM Target", parsed.name)
        assertEquals(-4.6f, parsed.preampDb)
        assertEquals(3, parsed.bands.size)
        assertEquals(EqFilterType.LOW_SHELF, parsed.bands[0].filterType)
        assertEquals(EqFilterType.PEAKING, parsed.bands[1].filterType)
        assertEquals(EqFilterType.HIGH_SHELF, parsed.bands[2].filterType)
    }
}
