package com.apollo.music.data.prefs

import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.PreferredCodec
import com.apollo.music.core.model.TargetSampleRate
import com.apollo.music.core.model.ThemeMode
import com.apollo.music.data.source.RemoteSourceType
import com.apollo.music.data.source.SavedSourceConfig
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ApolloPreferencesStoreTest {
    @Test
    fun persistsAndRestoresPreferencesAndBackupBundle() {
        val tmp = File.createTempFile("apollo_prefs_test", ".json")
        tmp.deleteOnExit()
        val store = ApolloPreferencesStore(tmp)

        val prefs = ApolloUserPreferences(
            themeMode = ThemeMode.LIGHT,
            outputConfig = AudioOutputConfig(
                preferredCodec = PreferredCodec.FLAC,
                targetSampleRate = TargetSampleRate.HZ_96000
            ),
            trackLengthToleranceSec = 7
        )
        store.save(prefs)
        val loaded = store.load()
        assertEquals(ThemeMode.LIGHT, loaded.themeMode)
        assertEquals(PreferredCodec.FLAC, loaded.outputConfig.preferredCodec)
        assertEquals(7, loaded.trackLengthToleranceSec)

        val sources = listOf(
            SavedSourceConfig(id = "s1", name = "Home NAS", type = RemoteSourceType.SMB, baseUrl = "smb://192.168.1.50/Music")
        )
        val exported = store.exportBackupJson(prefs, sources)
        val parsed = store.parseBackupJson(exported)
        assertNotNull(parsed)
        assertEquals(1, parsed.savedSources.size)
        assertEquals("Home NAS", parsed.savedSources.first().name)
    }
}
