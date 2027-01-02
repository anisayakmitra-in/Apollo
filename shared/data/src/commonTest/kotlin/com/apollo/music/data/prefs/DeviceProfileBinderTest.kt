package com.apollo.music.data.prefs

import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.AudioPipelineMode
import com.apollo.music.core.model.EqProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeviceProfileBinderTest {
    @Test
    fun bindsAndResolvesDistinctProfilesPerDeviceKey() {
        val binder = DeviceProfileBinder()
        val dacEq = EqProfile(enabled = true, bassBoostDb = 4f)
        val dacCfg = AudioOutputConfig(pipelineMode = AudioPipelineMode.USB_DAC_BIT_PERFECT)
        val btEq = EqProfile(enabled = true, bassBoostDb = 8f)
        val btCfg = AudioOutputConfig(pipelineMode = AudioPipelineMode.FLOAT32_DSP)

        binder.bind("usb:fiio_ka13", "FiiO KA13", dacEq, dacCfg)
        binder.bind("bt:xm5", "WH-1000XM5", btEq, btCfg)

        assertEquals(4f, binder.resolveForDevice("usb:fiio_ka13")?.eqProfile?.bassBoostDb)
        assertEquals(AudioPipelineMode.USB_DAC_BIT_PERFECT, binder.resolveForDevice("usb:fiio_ka13")?.outputConfig?.pipelineMode)
        assertEquals(8f, binder.resolveForDevice("bt:xm5")?.eqProfile?.bassBoostDb)
        assertNull(binder.resolveForDevice("speaker:internal"))
    }
}
