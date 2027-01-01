package com.apollo.music.core.dsp

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Base64

@Serializable
enum class EqFilterType {
    PEAKING,
    LOW_SHELF,
    HIGH_SHELF,
    LOW_PASS,
    HIGH_PASS
}

@Serializable
data class ParametricBand(
    val freqHz: Float,
    val gainDb: Float = 0f,
    val qFactor: Float = 1.41f,
    val filterType: EqFilterType = EqFilterType.PEAKING,
    val enabled: Boolean = true,
    val colorHex: String = "#F5A623"
)

@Serializable
data class ShareableEqPreset(
    val name: String,
    val author: String = "Apollo Community",
    val targetDevice: String = "Universal",
    val parametric: Boolean = true,
    val preampDb: Float = 0f,
    val bassBoostPct: Float = 0f,
    val trebleBoostPct: Float = 0f,
    val balance: Float = 0f, // -1.0 (L) .. +1.0 (R)
    val limiterEnabled: Boolean = true,
    val bands: List<ParametricBand> = emptyList()
)

@Serializable
private data class PowerampBandDto(
    val type: Int = 3, // 3 = Peaking, 4 = Low Shelf, 5 = High Shelf, 0 = Low Pass, 1 = High Pass
    val channels: Int = 0,
    val frequency: Float = 1000f,
    val q: Float = 1.41f,
    val gain: Float = 0f,
    val color: Int = 0
)

@Serializable
private data class PowerampPresetDto(
    val name: String = "Imported Preset",
    val preamp: Float = 0f,
    val parametric: Boolean = true,
    val bands: List<PowerampBandDto> = emptyList()
)

/**
 * Universal EQ sharing & import/export codec supporting:
 * 1. Compact Apollo Share Codes (`apollo://eq/<base64url>`) for 1-tap community sharing
 * 2. Poweramp Equalizer native JSON format (`[{ name, preamp, parametric, bands }]`)
 * 3. AutoEQ / Squiglink / Crinacle Parametric EQ text (`Preamp: ...`, `Filter 1: ON PK Fc ...`)
 */
object EqPresetCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    const val SHARE_PREFIX = "apollo://eq/"

    fun encodeShareCode(preset: ShareableEqPreset): String {
        val raw = json.encodeToString(preset).toByteArray(Charsets.UTF_8)
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
        return "$SHARE_PREFIX$b64"
    }

    fun decodeShareCode(code: String): ShareableEqPreset? = runCatching {
        val trimmed = code.trim()
        if (!trimmed.startsWith(SHARE_PREFIX)) return@runCatching null
        val payload = trimmed.removePrefix(SHARE_PREFIX)
        val bytes = Base64.getUrlDecoder().decode(payload)
        json.decodeFromString<ShareableEqPreset>(String(bytes, Charsets.UTF_8))
    }.getOrNull()

    fun exportPowerampJson(preset: ShareableEqPreset): String {
        val dto = PowerampPresetDto(
            name = preset.name,
            preamp = preset.preampDb,
            parametric = preset.parametric,
            bands = preset.bands.map { b ->
                PowerampBandDto(
                    type = when (b.filterType) {
                        EqFilterType.LOW_PASS -> 0
                        EqFilterType.HIGH_PASS -> 1
                        EqFilterType.PEAKING -> 3
                        EqFilterType.LOW_SHELF -> 4
                        EqFilterType.HIGH_SHELF -> 5
                    },
                    frequency = b.freqHz,
                    q = b.qFactor,
                    gain = b.gainDb
                )
            }
        )
        return json.encodeToString(listOf(dto))
    }

    fun importPowerampJson(rawJson: String): List<ShareableEqPreset> = runCatching {
        val trimmed = rawJson.trim()
        val list = if (trimmed.startsWith("[")) {
            json.decodeFromString<List<PowerampPresetDto>>(trimmed)
        } else {
            listOf(json.decodeFromString<PowerampPresetDto>(trimmed))
        }
        list.map { dto ->
            ShareableEqPreset(
                name = dto.name,
                author = "Poweramp Import",
                parametric = dto.parametric,
                preampDb = dto.preamp,
                bands = dto.bands.map { b ->
                    ParametricBand(
                        freqHz = b.frequency.coerceIn(20f, 20000f),
                        gainDb = b.gain.coerceIn(-15f, 15f),
                        qFactor = b.q.coerceIn(0.1f, 12f),
                        filterType = when (b.type) {
                            0 -> EqFilterType.LOW_PASS
                            1 -> EqFilterType.HIGH_PASS
                            4 -> EqFilterType.LOW_SHELF
                            5 -> EqFilterType.HIGH_SHELF
                            else -> EqFilterType.PEAKING
                        }
                    )
                }
            )
        }
    }.getOrDefault(emptyList())

    private val autoEqPreampRegex = Regex("""Preamp:\s*([+-]?\d+(?:\.\d+)?)\s*dB""", RegexOption.IGNORE_CASE)
    private val autoEqFilterRegex = Regex(
        """Filter\s+\d+:\s+(ON|OFF)\s+(PK|LSC|HSC|LP|HP)\s+Fc\s+(\d+(?:\.\d+)?)\s*Hz\s+Gain\s+([+-]?\d+(?:\.\d+)?)\s*dB\s+Q\s+(\d+(?:\.\d+)?)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Parses AutoEQ / Squiglink / EqualizerAPO ParametricEQ.txt format.
     */
    fun importAutoEqText(rawText: String, presetName: String = "AutoEQ Profile"): ShareableEqPreset? {
        var preamp = 0f
        val bands = mutableListOf<ParametricBand>()

        for (line in rawText.lines()) {
            val trimmed = line.trim()
            autoEqPreampRegex.find(trimmed)?.let { m ->
                preamp = m.groupValues[1].toFloatOrNull() ?: 0f
            }
            autoEqFilterRegex.find(trimmed)?.let { m ->
                val isOn = m.groupValues[1].equals("ON", ignoreCase = true)
                val type = when (m.groupValues[2].uppercase()) {
                    "LSC" -> EqFilterType.LOW_SHELF
                    "HSC" -> EqFilterType.HIGH_SHELF
                    "LP" -> EqFilterType.LOW_PASS
                    "HP" -> EqFilterType.HIGH_PASS
                    else -> EqFilterType.PEAKING
                }
                val freq = m.groupValues[3].toFloatOrNull() ?: return@let
                val gain = m.groupValues[4].toFloatOrNull() ?: 0f
                val q = m.groupValues[5].toFloatOrNull() ?: 1.41f
                bands += ParametricBand(freqHz = freq, gainDb = gain, qFactor = q, filterType = type, enabled = isOn)
            }
        }

        if (bands.isEmpty()) return null
        return ShareableEqPreset(
            name = presetName,
            author = "AutoEQ / Squiglink",
            parametric = true,
            preampDb = preamp,
            bands = bands
        )
    }

    /** Auto-detects Apollo Share Code, Poweramp JSON, or AutoEQ text. */
    fun importAny(raw: String, fallbackName: String = "Shared Preset"): ShareableEqPreset? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        decodeShareCode(trimmed)?.let { return it }
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            importPowerampJson(trimmed).firstOrNull()?.let { return it }
        }
        return importAutoEqText(trimmed, fallbackName)
    }

    /** Built-in AutoEQ & community starter bank (IEMs, headphones, and signature curves). */
    val AUTO_EQ_BANK: List<ShareableEqPreset> = listOf(
        ShareableEqPreset(
            name = "Moondrop Space Travel 2 Ultra",
            author = "AutoEQ · ToneDeafMonk",
            targetDevice = "Bluetooth IEM",
            preampDb = -4.2f,
            bands = listOf(
                ParametricBand(62f, 3.2f, 0.7f, EqFilterType.LOW_SHELF, colorHex = "#22C55E"),
                ParametricBand(180f, -1.8f, 1.2f, EqFilterType.PEAKING, colorHex = "#3B82F6"),
                ParametricBand(1100f, 1.5f, 1.4f, EqFilterType.PEAKING, colorHex = "#F5A623"),
                ParametricBand(3200f, -2.4f, 2.2f, EqFilterType.PEAKING, colorHex = "#EC4899"),
                ParametricBand(8000f, 2.6f, 0.8f, EqFilterType.HIGH_SHELF, colorHex = "#A855F7")
            )
        ),
        ShareableEqPreset(
            name = "KZ ZA12 (Harman Balanced)",
            author = "AutoEQ · Crinacle",
            targetDevice = "Wired IEM",
            preampDb = -5.1f,
            bands = listOf(
                ParametricBand(105f, 4.8f, 0.70f, EqFilterType.LOW_SHELF, colorHex = "#22C55E"),
                ParametricBand(260f, -2.2f, 1.10f, EqFilterType.PEAKING, colorHex = "#3B82F6"),
                ParametricBand(2800f, 2.5f, 1.80f, EqFilterType.PEAKING, colorHex = "#F5A623"),
                ParametricBand(6400f, -3.4f, 3.20f, EqFilterType.PEAKING, colorHex = "#EC4899"),
                ParametricBand(12000f, 1.8f, 0.75f, EqFilterType.HIGH_SHELF, colorHex = "#A855F7")
            )
        ),
        ShareableEqPreset(
            name = "Sony WH-1000XM5 (Clean Studio)",
            author = "AutoEQ · Oratory1990",
            targetDevice = "Bluetooth Over-Ear",
            preampDb = -3.8f,
            bands = listOf(
                ParametricBand(95f, -4.2f, 0.75f, EqFilterType.LOW_SHELF, colorHex = "#22C55E"),
                ParametricBand(220f, -3.0f, 1.0f, EqFilterType.PEAKING, colorHex = "#3B82F6"),
                ParametricBand(1600f, 2.8f, 1.5f, EqFilterType.PEAKING, colorHex = "#F5A623"),
                ParametricBand(4200f, 3.5f, 2.0f, EqFilterType.PEAKING, colorHex = "#EC4899"),
                ParametricBand(10000f, 2.0f, 0.7f, EqFilterType.HIGH_SHELF, colorHex = "#A855F7")
            )
        ),
        ShareableEqPreset(
            name = "Sennheiser HD 650 (Sub-Bass Lift)",
            author = "AutoEQ · Oratory1990",
            targetDevice = "Open-Back Reference",
            preampDb = -5.5f,
            bands = listOf(
                ParametricBand(80f, 5.5f, 0.71f, EqFilterType.LOW_SHELF, colorHex = "#22C55E"),
                ParametricBand(210f, -1.6f, 1.1f, EqFilterType.PEAKING, colorHex = "#3B82F6"),
                ParametricBand(3500f, 1.8f, 1.8f, EqFilterType.PEAKING, colorHex = "#F5A623"),
                ParametricBand(11000f, 2.2f, 0.7f, EqFilterType.HIGH_SHELF, colorHex = "#A855F7")
            )
        )
    )
}
