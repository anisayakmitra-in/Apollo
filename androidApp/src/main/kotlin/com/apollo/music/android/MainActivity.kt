package com.apollo.music.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.apollo.music.android.audio.AndroidDualDeckEngine
import com.apollo.music.data.db.createAndroidDatabase
import com.apollo.music.data.lyrics.LyricsRepository
import com.apollo.music.data.repository.LibraryRepository
import com.apollo.music.data.source.AndroidLocalMediaSource
import com.apollo.music.data.source.MusicSourceRegistry
import com.apollo.music.ui.ApolloApp
import com.apollo.music.ui.state.ApolloController

class MainActivity : ComponentActivity() {
    private lateinit var engine: AndroidDualDeckEngine
    private lateinit var controller: ApolloController

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            controller.rescanLibrary()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        requestMaxRefreshRate()

        com.apollo.music.ui.visuals.AndroidArtworkPaletteContext.appContext = applicationContext
        val db = createAndroidDatabase(applicationContext)
        val registry = MusicSourceRegistry().apply {
            register(AndroidLocalMediaSource(applicationContext))
        }
        val libraryRepo = LibraryRepository(db, registry)
        val lyricsRepo = LyricsRepository(db.lyricsCacheDao(), registry)
        engine = AndroidDualDeckEngine(applicationContext)
        com.apollo.music.android.audio.ApolloPlaybackHub.engine = engine
        controller = ApolloController(
            engine = engine,
            library = libraryRepo,
            lyricsRepository = lyricsRepo,
            onOpenUrl = { url ->
                runCatching {
                    val intent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(url)
                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(intent)
                }
            },
            preferencesStore = com.apollo.music.data.prefs.ApolloPreferencesStore(
                java.io.File(filesDir, "apollo_preferences.json")
            ),
            downloadManager = com.apollo.music.data.download.OfflineDownloadManager(
                java.io.File(getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC) ?: filesDir, "Apollo_Downloads")
            )
        )

        requestAudioPermissionIfNeeded()

        setContent {
            ApolloApp(controller = controller)
        }
    }

    private fun requestAudioPermissionIfNeeded() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            audioPermissionLauncher.launch(permission)
        }
    }

    private fun requestMaxRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val currentMode = activeDisplay?.mode ?: return
            val bestMode = activeDisplay.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
                ?: activeDisplay.supportedModes.maxByOrNull { it.refreshRate }
                ?: return
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = bestMode.modeId
                preferredRefreshRate = bestMode.refreshRate
            }
        }
    }

    override fun onDestroy() {
        engine.release()
        super.onDestroy()
    }
}
