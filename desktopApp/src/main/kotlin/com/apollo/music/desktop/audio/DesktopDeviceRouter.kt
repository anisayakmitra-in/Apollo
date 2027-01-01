package com.apollo.music.desktop.audio

import com.apollo.music.core.model.OutputDeviceInfo
import com.apollo.music.core.model.OutputDeviceType
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine

/**
 * Detects available Windows / Linux audio output mixers so Apollo can save
 * Poweramp-style per-device EQ profiles on desktop too.
 */
object DesktopDeviceRouter {
    fun listOutputDevices(): List<OutputDeviceInfo> {
        val mixers = runCatching { AudioSystem.getMixerInfo() }.getOrDefault(emptyArray())
        val lineInfo = javax.sound.sampled.Line.Info(SourceDataLine::class.java)
        val devices = mixers.mapNotNull { info ->
            val supportsPlayback = runCatching {
                AudioSystem.getMixer(info).isLineSupported(lineInfo)
            }.getOrDefault(false)
            if (!supportsPlayback) return@mapNotNull null
            val name = info.name.ifBlank { "System Audio" }
            val type = when {
                name.contains("usb", ignoreCase = true) || name.contains("dac", ignoreCase = true) -> OutputDeviceType.USB_DAC
                name.contains("bluetooth", ignoreCase = true) || name.contains("bluez", ignoreCase = true) -> OutputDeviceType.BLUETOOTH
                name.contains("headphone", ignoreCase = true) -> OutputDeviceType.WIRED_HEADSET
                else -> OutputDeviceType.DESKTOP_LINE
            }
            OutputDeviceInfo(
                key = "desktop:${name.lowercase().replace(' ', '_')}",
                name = name,
                type = type
            )
        }
        return devices.ifEmpty {
            listOf(OutputDeviceInfo("desktop:default", "Desktop Audio Output", OutputDeviceType.DESKTOP_LINE))
        }
    }

    fun defaultDevice(): OutputDeviceInfo = listOutputDevices().first()
}
