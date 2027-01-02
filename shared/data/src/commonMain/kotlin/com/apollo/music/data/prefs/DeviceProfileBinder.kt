package com.apollo.music.data.prefs

import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.EqProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BoundDeviceProfile(
    val deviceKey: String,
    val deviceName: String,
    val eqProfile: EqProfile,
    val outputConfig: AudioOutputConfig
)

/**
 * Stores and resolves per-headphone / per-DAC EQ + Audio Pipeline configurations.
 */
class DeviceProfileBinder(
    initial: Map<String, BoundDeviceProfile> = emptyMap()
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val profiles = LinkedHashMap<String, BoundDeviceProfile>(initial)

    fun bind(deviceKey: String, deviceName: String, eqProfile: EqProfile, outputConfig: AudioOutputConfig) {
        if (deviceKey.isBlank()) return
        profiles[deviceKey] = BoundDeviceProfile(
            deviceKey = deviceKey,
            deviceName = deviceName,
            eqProfile = eqProfile.copy(deviceKey = deviceKey, deviceName = deviceName),
            outputConfig = outputConfig
        )
    }

    fun resolveForDevice(deviceKey: String): BoundDeviceProfile? = profiles[deviceKey]

    fun unbind(deviceKey: String) {
        profiles.remove(deviceKey)
    }

    fun allBound(): List<BoundDeviceProfile> = profiles.values.toList()

    fun serializeAll(): String = json.encodeToString(profiles.values.toList())

    fun loadFromJson(raw: String?) {
        if (raw.isNullOrBlank()) return
        runCatching {
            val list = json.decodeFromString<List<BoundDeviceProfile>>(raw)
            profiles.clear()
            list.forEach { profiles[it.deviceKey] = it }
        }
    }
}
