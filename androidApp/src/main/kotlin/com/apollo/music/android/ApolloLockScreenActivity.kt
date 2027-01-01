package com.apollo.music.android

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.apollo.music.android.audio.ApolloPlaybackHub
import com.apollo.music.ui.screens.LockScreenPlayerContent

/**
 * Full-Screen Lock Screen Player standing cleanly over Android's lock screen
 * (PIN/pattern/fingerprint remains enforced; press Back or Open Apollo to unlock).
 */
class ApolloLockScreenActivity : ComponentActivity() {
    private var torchEnabled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        val keepAwake = intent.getBooleanExtra("keep_awake", false)
        if (keepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val largeClock = intent.getBooleanExtra("large_clock", true)
        val tallArt = intent.getBooleanExtra("tall_art", true)

        val engine = ApolloPlaybackHub.getOrCreateEngine(applicationContext)

        setContent {
            val state by engine.state.collectAsState()
            LockScreenPlayerContent(
                state = state,
                largeClock = largeClock,
                tallArt = tallArt,
                onTogglePlay = engine::togglePlayPause,
                onSkipPrevious = engine::skipPrevious,
                onSkipNext = engine::skipNext,
                onToggleFlashlight = ::toggleFlashlight,
                onOpenApollo = {
                    startActivity(
                        Intent(this@ApolloLockScreenActivity, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    )
                    finish()
                }
            )
        }
    }

    private fun toggleFlashlight(): Boolean {
        return runCatching {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            torchEnabled = !torchEnabled
            cm.setTorchMode(camId, torchEnabled)
            torchEnabled
        }.getOrDefault(false)
    }
}
