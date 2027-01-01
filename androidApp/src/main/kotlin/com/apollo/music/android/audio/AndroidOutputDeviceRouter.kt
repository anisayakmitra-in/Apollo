package com.apollo.music.android.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.apollo.music.core.model.OutputDeviceInfo
import com.apollo.music.core.model.OutputDeviceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Poweramp-style per-device output detector.
 * Automatically tracks speaker, wired headset, Bluetooth A2DP/LE, and USB DAC connections.
 */
class AndroidOutputDeviceRouter(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _activeDevice = MutableStateFlow(detectCurrentDevice())
    val activeDevice: StateFlow<OutputDeviceInfo> = _activeDevice.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            _activeDevice.value = detectCurrentDevice()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            _activeDevice.value = detectCurrentDevice()
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(callback, null)
    }

    private fun detectCurrentDevice(): OutputDeviceInfo {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }?.let { dev ->
            val name = dev.productName?.toString()?.ifBlank { "USB DAC" } ?: "USB DAC"
            return OutputDeviceInfo("usb:${name.lowercase()}", name, OutputDeviceType.USB_DAC)
        }

        outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }?.let { dev ->
            val name = dev.productName?.toString()?.ifBlank { "Bluetooth Audio" } ?: "Bluetooth Audio"
            return OutputDeviceInfo("bt:${name.lowercase()}", name, OutputDeviceType.BLUETOOTH)
        }

        outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }?.let {
            return OutputDeviceInfo("wired:headset", "Wired Headphones", OutputDeviceType.WIRED_HEADSET)
        }

        return OutputDeviceInfo("builtin:speaker", "Phone Speaker", OutputDeviceType.SPEAKER)
    }

    fun release() {
        runCatching { audioManager.unregisterAudioDeviceCallback(callback) }
    }
}
