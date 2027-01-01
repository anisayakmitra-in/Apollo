package com.apollo.music.android

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.apollo.music.android.audio.AndroidDualDeckEngine
import com.apollo.music.android.audio.ApolloPlaybackHub
import com.apollo.music.android.audio.ApolloPlaybackService
import com.apollo.music.data.db.createAndroidDatabase
import com.apollo.music.data.lyrics.LyricsRepository
import com.apollo.music.data.repository.LibraryRepository
import com.apollo.music.data.source.AndroidLocalMediaSource
import com.apollo.music.data.source.MusicSourceRegistry
import com.apollo.music.ui.ApolloApp
import com.apollo.music.ui.state.ApolloController
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {
    private lateinit var engine: AndroidDualDeckEngine
    private lateinit var controller: ApolloController
    private var mediaControllerFuture: ListenableFuture<MediaController>? = null

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (grants[audioPerm] == true) {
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
        engine = ApolloPlaybackHub.getOrCreateEngine(applicationContext)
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
            onApplyAppIcon = { icon ->
                ApolloAppIconSwitcher.applyIcon(applicationContext, icon)
            },
            onOpenBluetoothSettings = {
                runCatching {
                    startActivity(
                        android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onPreviewLockScreen = { cfg ->
                runCatching {
                    val intent = android.content.Intent(this, ApolloLockScreenActivity::class.java).apply {
                        putExtra("large_clock", cfg.lockScreenLargeClock)
                        putExtra("tall_art", cfg.lockScreenTallArtwork)
                        putExtra("keep_awake", cfg.lockScreenKeepAwake)
                    }
                    startActivity(intent)
                }
            },
            onKeepScreenOnChanged = { keep ->
                runOnUiThread {
                    if (keep) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            },
            preferencesStore = com.apollo.music.data.prefs.ApolloPreferencesStore(
                java.io.File(filesDir, "apollo_preferences.json")
            ),
            downloadManager = com.apollo.music.data.download.OfflineDownloadManager(
                java.io.File(getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC) ?: filesDir, "Apollo_Downloads")
            )
        )

        requestRuntimePermissionsIfNeeded()

        setContent {
            ApolloApp(controller = controller)
        }
    }

    override fun onStart() {
        super.onStart()
        val sessionToken = SessionToken(this, ComponentName(this, ApolloPlaybackService::class.java))
        mediaControllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
    }

    override fun onStop() {
        mediaControllerFuture?.let { MediaController.releaseFuture(it) }
        mediaControllerFuture = null
        super.onStop()
    }

    private fun requestRuntimePermissionsIfNeeded() {
        val needed = mutableListOf<String>()
        val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, audioPermission) != PackageManager.PERMISSION_GRANTED) {
            needed += audioPermission
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            permissionsLauncher.launch(needed.toTypedArray())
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
}
