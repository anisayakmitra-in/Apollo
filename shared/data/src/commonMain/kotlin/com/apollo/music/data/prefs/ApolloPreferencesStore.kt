package com.apollo.music.data.prefs

import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.CrossfadeConfig
import com.apollo.music.core.model.PlayerCustomizationConfig
import com.apollo.music.core.model.ThemeMode
import com.apollo.music.data.source.SavedSourceConfig
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ApolloUserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val outputConfig: AudioOutputConfig = AudioOutputConfig(),
    val crossfadeConfig: CrossfadeConfig = CrossfadeConfig(),
    val trackLengthToleranceSec: Int = 5,
    val customization: PlayerCustomizationConfig = PlayerCustomizationConfig()
)

@Serializable
data class ApolloBackupBundle(
    val version: Int = 1,
    val preferences: ApolloUserPreferences = ApolloUserPreferences(),
    val savedSources: List<SavedSourceConfig> = emptyList()
)

/**
 * Lightweight, zero-dependency JSON persistence for Apollo settings and Backup/Restore bundles.
 */
class ApolloPreferencesStore(
    private val file: File = defaultPrefsFile()
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): ApolloUserPreferences = runCatching {
        if (!file.exists()) return@runCatching ApolloUserPreferences()
        json.decodeFromString<ApolloUserPreferences>(file.readText())
    }.getOrDefault(ApolloUserPreferences())

    fun save(prefs: ApolloUserPreferences) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(prefs))
        }
    }

    fun exportBackupJson(prefs: ApolloUserPreferences, sources: List<SavedSourceConfig>): String =
        json.encodeToString(ApolloBackupBundle(preferences = prefs, savedSources = sources))

    fun parseBackupJson(raw: String): ApolloBackupBundle? = runCatching {
        json.decodeFromString<ApolloBackupBundle>(raw)
    }.getOrNull()

    fun saveBackupToFile(prefs: ApolloUserPreferences, sources: List<SavedSourceConfig>): File? = runCatching {
        val out = File(file.parentFile ?: File("."), "apollo_backup.json")
        out.parentFile?.mkdirs()
        out.writeText(exportBackupJson(prefs, sources))
        out
    }.getOrNull()

    companion object {
        fun defaultPrefsFile(): File {
            val home = System.getProperty("user.home").orEmpty()
            return if (home.isNotBlank()) File(home, ".apollo/preferences.json") else File("apollo_preferences.json")
        }
    }
}
