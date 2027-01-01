package com.apollo.music.android.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import com.apollo.music.core.model.OutputDeviceInfo
import com.apollo.music.core.model.OutputDeviceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hardware-aware Android output device detector & Android 14+ Bit-Perfect USB DAC router.
 * Reads real product names (e.g., USB-C Sabre DACs, Bluetooth IEMs/headphones), supported
 * sample rates (up to 768 kHz), bit depths (16/24/32-bit), and requests OS Bit-Perfect USB
 * mixer attributes automatically on Android 14+ when a USB DAC is attached.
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
            val name = dev.productName?.toString()?.trim()?.ifBlank { "USB-C Hi-Res DAC" } ?: "USB-C Hi-Res DAC"
            val rates = dev.sampleRates.filter { it > 0 }.sorted()
            val maxRate = rates.maxOrNull() ?: 384000
            val maxBit = resolveMaxBitDepth(dev.encodings, defaultBits = 32)
            val bitPerfect = tryEnableBitPerfectUsb(dev)
            val dsdCapable = maxRate >= 176400 || name.contains("sabre", ignoreCase = true) ||
                name.contains("dac", ignoreCase = true) || name.contains("es90", ignoreCase = true)
            return OutputDeviceInfo(
                key = "usb:${name.lowercase()}",
                name = name,
                type = OutputDeviceType.USB_DAC,
                maxSampleRateHz = maxRate,
                maxBitDepth = maxBit,
                supportedSampleRates = rates,
                supportsBitPerfectUsb = bitPerfect,
                supportsDsd = dsdCapable
            )
        }

        outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }?.let { dev ->
            val name = dev.productName?.toString()?.trim()?.ifBlank { "Bluetooth Audio" } ?: "Bluetooth Audio"
            val rates = dev.sampleRates.filter { it > 0 }.sorted()
            val maxRate = rates.maxOrNull() ?: 96000
            val maxBit = resolveMaxBitDepth(dev.encodings, defaultBits = 24)
            return OutputDeviceInfo(
                key = "bt:${name.lowercase()}",
                name = name,
                type = OutputDeviceType.BLUETOOTH,
                maxSampleRateHz = maxRate,
                maxBitDepth = maxBit,
                supportedSampleRates = rates
            )
        }

        outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }?.let { dev ->
            val name = dev.productName?.toString()?.trim()?.takeIf { it.isNotBlank() && !it.equals(Build.MODEL, true) }
                ?: "Wired Headphones"
            val rates = dev.sampleRates.filter { it > 0 }.sorted()
            val maxRate = rates.maxOrNull() ?: 192000
            val maxBit = resolveMaxBitDepth(dev.encodings, defaultBits = 24)
            return OutputDeviceInfo(
                key = "wired:${name.lowercase()}",
                name = name,
                type = OutputDeviceType.WIRED_HEADSET,
                maxSampleRateHz = maxRate,
                maxBitDepth = maxBit,
                supportedSampleRates = rates
            )
        }

        val speaker = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        val spkRates = speaker?.sampleRates?.filter { it > 0 }?.sorted().orEmpty()
        return OutputDeviceInfo(
            key = "builtin:speaker",
            name = "Phone Speaker",
            type = OutputDeviceType.SPEAKER,
            maxSampleRateHz = spkRates.maxOrNull() ?: 48000,
            maxBitDepth = resolveMaxBitDepth(speaker?.encodings, defaultBits = 16),
            supportedSampleRates = spkRates
        )
    }

    private fun resolveMaxBitDepth(encodings: IntArray?, defaultBits: Int): Int {
        if (encodings == null || encodings.isEmpty()) return defaultBits
        var bits = 16
        for (enc in encodings) {
            if (enc == AudioFormat.ENCODING_PCM_FLOAT) bits = maxOf(bits, 32)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enc == AudioFormat.ENCODING_PCM_32BIT) bits = maxOf(bits, 32)
                if (enc == AudioFormat.ENCODING_PCM_24BIT_PACKED) bits = maxOf(bits, 24)
            }
        }
        return bits
    }

    private fun tryEnableBitPerfectUsb(device: AudioDeviceInfo): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return runCatching {
            val supported = audioManager.getSupportedMixerAttributes(device)
            val best = supported
                .filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
                .maxByOrNull { it.format.sampleRate }
                ?: return false
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            audioManager.setPreferredMixerAttributes(attrs, device, best)
        }.getOrDefault(false)
    }

    fun release() {
        runCatching { audioManager.unregisterAudioDeviceCallback(callback) }
    }
}
