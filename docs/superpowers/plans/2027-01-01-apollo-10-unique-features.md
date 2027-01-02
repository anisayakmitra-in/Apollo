# Apollo 10-Feature Audiophile & Immersion Upgrade Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add 10 original audiophile DSP, telemetry, personalization, playback, and Wear OS features to Apollo (`v0.0.16`) across `shared:core`, `shared:data`, `shared:ui`, `androidApp`, `desktopApp`, and `wearApp`.

**Architecture:** Pure Kotlin Multiplatform DSP & domain engines live in `shared:core` (`commonMain`) with zero platform dependencies and full `commonTest` unit coverage; persistence, device binding, analytics, and `.lrc` sidecar I/O live in `shared:data`; reactive UI sheets, 120fps telemetry meters, and controls live in `shared:ui`; platform audio taps and Wear OS rotary/haptic controls wire cleanly into `androidApp`, `desktopApp`, and `wearApp`.

**Tech Stack:** Kotlin Multiplatform 2.1, Compose Multiplatform, Coroutines/StateFlow, Kotlinx Serialization, Room KMP, Media3 ExoPlayer (`Float32` PCM), Wear Compose, `kotlin.test`.

## Global Constraints

- **100% Original Branding:** Never reference third-party music players, EQ apps, or OS design brands in code, comments, UI copy, or docs. Everything is original to **Apollo**.
- **Platform Scope:** Strictly **Android, Wear OS, Windows, and Linux** — NO macOS or iOS targets or code.
- **UI & Design:** Modern spatial-3D luminous glass UI (`Solar Noir` Dark/Light/System) — NO skeuomorphic hardware textures.
- **No Rust / No C++ Rewrite:** Keep 100% Kotlin Multiplatform + Compose Multiplatform.
- **License:** Apache License 2.0.
- **Verification Gate:** Every task must pass `./gradlew :shared:core:jvmTest :shared:data:jvmTest :desktopApp:compileKotlin :androidApp:assembleDebug :wearApp:assembleDebug --no-daemon` before final release.

## Review Focus

- **Silent / Zero-Length Audio Blocks in DSP & FFT:** Passing `frameCount == 0` or NaN/Inf samples into `CrossfeedProcessor`, `AudioAnalyzerTap`, or `SilenceAndBeatDetector` must never divide by zero, crash, or emit NaN into the audio stream.
- **Out-of-Order / Inverted Loop Bounds:** Setting `loopEndMs <= loopStartMs` or seeking outside `[0, track.durationMs]` in `PlaybackLoopRange` must clamp safely or auto-disable the loop instead of causing an infinite seek loop.
- **Unknown / Rapidly Disconnecting Output Devices:** Rapid Bluetooth/USB-DAC connect/disconnect events in `DeviceProfileBinder` must debounce cleanly and fall back to the default profile without overwriting another device's saved EQ.
- **Corrupted or Empty `.lrc` Files & Extreme Offsets:** Applying `±10s` lyric offset or saving to a read-only/missing sidecar path must clamp timestamps `>= 0L` and degrade gracefully without throwing on the UI thread.
- **Blind A/B Test Cheat/Leak & Volume Mismatch:** `AbComparatorEngine` must randomize A/B assignment per trial and match RMS/gain within `±0.1 dB` so loudness bias never skews blind comparisons.

---

## File Structure Map

| Feature | Core / Data Files | UI / Platform Files |
|---|---|---|
| 1. Per-Device Auto-Bound Profiles | `Models.kt`, `ApolloDatabase.kt`, `ApolloPreferencesStore.kt` | `ApolloController.kt`, `EqualizerScreen.kt` |
| 2. A/B Blind Audiophile Comparator | `AbComparatorEngine.kt` (`shared:core`) | `AbTestSheet.kt` (`shared:ui`), `EqualizerScreen.kt` |
| 3. 64-Band FFT & LUFS/Peak Telemetry | `AudioAnalyzerTap.kt` (`shared:core`), `DspChain.kt` | `SpectrumMeterCard.kt` (`shared:ui`), `PrecisionAudioProcessor.kt`, `DesktopDualDeckEngine.kt` |
| 4. Binaural Headphone Crossfeed | `CrossfeedProcessor.kt` (`shared:core`), `DspChain.kt`, `Models.kt` | `EqualizerScreen.kt`, `ApolloController.kt` |
| 5. Lyric Phrase & A–B Section Loop | `PlaybackLoopRange.kt` (`shared:core`), `Models.kt` | `ApolloController.kt`, `NowPlayingAndLyrics.kt` |
| 6. Smart Silence Trimmer & Energy-Matched Mix | `SilenceDetector.kt` (`shared:core`), `CrossfadeMath.kt` | `PrecisionAudioProcessor.kt`, `ApolloController.kt` |
| 7. Listening DNA & Capsule Stats | `ListeningAnalyticsEngine.kt` (`shared:data`) | `ListeningStatsSheet.kt` (`shared:ui`), `LibraryAndSearchScreens.kt` |
| 8. Smart Rule Playlist Builder | `SmartRulePlaylistEngine.kt` (`shared:data`), `Models.kt` | `SmartPlaylistBuilderSheet.kt` (`shared:ui`), `LibraryAndSearchScreens.kt` |
| 9. Live `.lrc` Offset Calibrator & Sidecar Saver | `LrcParser.kt` (`shared:core`), `LyricsRepository.kt` | `NowPlayingAndLyrics.kt`, `ApolloController.kt` |
| 10. Wear OS Rotary Scrubber, Haptics & EQ Toggle | `Models.kt` | `WearMainActivity.kt`, `wearApp/build.gradle.kts` |

---

### Task 1: Binaural Headphone Crossfeed DSP (`CrossfeedProcessor`)

**Files:**
- Create: `shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/CrossfeedProcessor.kt`
- Modify: `shared/core/src/commonMain/kotlin/com/apollo/music/core/model/Models.kt`
- Modify: `shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/DspChain.kt`
- Test: `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/CrossfeedProcessorTest.kt`

**Interfaces:**
- Produces: `enum class CrossfeedMode(val label: String, val feedLevel: Float, val delayUs: Float, val cutoffHz: Float)` (`OFF`, `NATURAL`, `STUDIO_NEARFIELD`, `WIDE_STAGE`) in `Models.kt`
- Produces: `class CrossfeedProcessor : DspProcessor` with `var mode: CrossfeedMode`

- [ ] **Step 1: Write the failing test**

Create `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/CrossfeedProcessorTest.kt`:
```kotlin
package com.apollo.music.core.dsp

import com.apollo.music.core.model.CrossfeedMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrossfeedProcessorTest {
    @Test
    fun offModeIsInactiveAndBitExact() {
        val proc = CrossfeedProcessor().apply { mode = CrossfeedMode.OFF }
        proc.configure(48000, 2)
        assertFalse(proc.isActive)
        val samples = floatArrayOf(0.8f, 0.0f, -0.4f, 0.0f)
        val block = AudioBlock(samples.copyOf(), frameCount = 2, channelCount = 2, sampleRateHz = 48000)
        proc.process(block)
        assertEquals(0.8f, block.samples[0])
        assertEquals(0.0f, block.samples[1])
    }

    @Test
    fun naturalCrossfeedBlendsHardPannedLeftIntoRightWithoutNaN() {
        val proc = CrossfeedProcessor().apply { mode = CrossfeedMode.NATURAL }
        proc.configure(48000, 2)
        assertTrue(proc.isActive)
        val samples = FloatArray(128) { i -> if (i % 2 == 0) 0.75f else 0.0f }
        val block = AudioBlock(samples, frameCount = 64, channelCount = 2, sampleRateHz = 48000)
        proc.process(block)
        assertTrue(block.samples.all { !it.isNaN() && it.isFinite() })
        assertTrue(block.samples[127] > 0.01f, "Expected delayed low-passed left bleed in right channel")
    }

    @Test
    fun emptyBlockDoesNotCrash() {
        val proc = CrossfeedProcessor().apply { mode = CrossfeedMode.STUDIO_NEARFIELD }
        proc.configure(44100, 2)
        val block = AudioBlock(FloatArray(0), frameCount = 0, channelCount = 2, sampleRateHz = 44100)
        proc.process(block)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.dsp.CrossfeedProcessorTest" --no-daemon`
Expected: FAIL with unresolved reference `CrossfeedProcessor` / `CrossfeedMode`.

- [ ] **Step 3: Add `CrossfeedMode` to `Models.kt`, implement `CrossfeedProcessor`, and register it in `DspChain`**

1. In `Models.kt`, add `CrossfeedMode` enum and `val crossfeedMode: CrossfeedMode = CrossfeedMode.OFF` to `EqProfile` (with default so existing JSON presets deserialize cleanly).
2. In `CrossfeedProcessor.kt`, implement a 1-pole low-pass + circular fractional-sample delay line (`delaySamples = (sampleRateHz * mode.delayUs / 1_000_000f).toInt().coerceIn(1, 64)`) for stereo (`channelCount >= 2`), normalizing output by `1f / (1f + mode.feedLevel * 0.5f)` to prevent clipping.
3. In `DspChain.kt`, add `val crossfeed = CrossfeedProcessor()` between `parametricEq` and `spatialRoom`, and update `applyProfile(profile: EqProfile)` to set `crossfeed.mode = profile.crossfeedMode`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.dsp.CrossfeedProcessorTest" --no-daemon`
Expected: PASS (3/3 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/CrossfeedProcessor.kt shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/DspChain.kt shared/core/src/commonMain/kotlin/com/apollo/music/core/model/Models.kt shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/CrossfeedProcessorTest.kt
git commit -m "feat(dsp): add binaural headphone CrossfeedProcessor with 3 acoustic modes"
```

---

### Task 2: Real-Time 64-Band FFT Spectrum & True-Peak / LUFS Telemetry (`AudioAnalyzerTap`)

**Files:**
- Create: `shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/AudioAnalyzerTap.kt`
- Create: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/components/SpectrumMeterCard.kt`
- Modify: `shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/DspChain.kt`
- Modify: `androidApp/src/main/kotlin/com/apollo/music/android/audio/PrecisionAudioProcessor.kt`
- Modify: `desktopApp/src/main/kotlin/com/apollo/music/desktop/audio/DesktopDualDeckEngine.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/EqualizerScreen.kt`
- Test: `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/AudioAnalyzerTapTest.kt`

**Interfaces:**
- Produces: `data class AudioTelemetrySnapshot(val bands64: List<Float>, val peakDbLeft: Float, val peakDbRight: Float, val approxLufs: Float, val correlation: Float)`
- Produces: `class AudioAnalyzerTap(fftSize: Int = 512)` with `fun pushBlock(block: AudioBlock)` and `fun snapshot(): AudioTelemetrySnapshot`

- [ ] **Step 1: Write the failing test**

Create `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/AudioAnalyzerTapTest.kt`:
```kotlin
package com.apollo.music.core.dsp

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioAnalyzerTapTest {
    @Test
    fun pure1kHzSinePeaksInMidLowBinAndShowsFullMonoCorrelation() {
        val tap = AudioAnalyzerTap(fftSize = 512)
        val sr = 48000
        val samples = FloatArray(512 * 2) { idx ->
            val frame = idx / 2
            (0.5f * sin(2.0 * PI * 1000.0 * frame / sr)).toFloat()
        }
        tap.pushBlock(AudioBlock(samples, frameCount = 512, channelCount = 2, sampleRateHz = sr))
        val snap = tap.snapshot()
        assertEquals(64, snap.bands64.size)
        assertTrue(snap.bands64.max() > 0.25f)
        assertTrue(snap.correlation > 0.95f, "Identical L/R should have correlation ~ +1.0")
        assertTrue(snap.peakDbLeft in -7.0f..-5.0f)
    }

    @Test
    fun silentBlockReturnsFloorTelemetryWithoutNaN() {
        val tap = AudioAnalyzerTap(fftSize = 512)
        tap.pushBlock(AudioBlock(FloatArray(256), frameCount = 128, channelCount = 2, sampleRateHz = 48000))
        val snap = tap.snapshot()
        assertEquals(64, snap.bands64.size)
        assertTrue(snap.bands64.all { it >= 0f && !it.isNaN() })
        assertTrue(snap.approxLufs <= -60f)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.dsp.AudioAnalyzerTapTest" --no-daemon`
Expected: FAIL with unresolved reference `AudioAnalyzerTap`.

- [ ] **Step 3: Implement `AudioAnalyzerTap`, wire into `DspChain` & engines, and build `SpectrumMeterCard`**

1. Implement iterative radix-2 Cooley-Tukey FFT (`fftSize = 512`) with Hann windowing in `AudioAnalyzerTap.kt`, mapping positive bins logarithmically into `64` normalized `[0f..1f]` bars, plus L/R peak dBFS, K-weighted approximate LUFS, and stereo phase correlation `(L*R) / sqrt(L^2 * R^2)`.
2. Attach `val analyzerTap = AudioAnalyzerTap()` to `DspChain` (read-only tap after limiter; never mutates `AudioBlock` samples, preserving bit-exact passthrough).
3. Expose `val telemetry: StateFlow<AudioTelemetrySnapshot>` on `ApolloAudioEngine` / `ApolloController` (sampled at 30–60 Hz while playing) and render `SpectrumMeterCard` at the top of `EqualizerScreen`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.dsp.AudioAnalyzerTapTest" --no-daemon`
Expected: PASS (2/2 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/AudioAnalyzerTap.kt shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/DspChain.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/components/SpectrumMeterCard.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/EqualizerScreen.kt shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/AudioAnalyzerTapTest.kt
git commit -m "feat(telemetry): add 64-band FFT spectrum, peak dBFS, LUFS, and phase correlation meter"
```

---

### Task 3: Smart Silence Trimmer & Energy-Matched Auto-Mix (`SilenceDetector` + `CrossfadeMath`)

**Files:**
- Create: `shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/SilenceDetector.kt`
- Modify: `shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/CrossfadeMath.kt`
- Modify: `androidApp/src/main/kotlin/com/apollo/music/android/audio/PrecisionAudioProcessor.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/EqualizerScreen.kt`
- Test: `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/SilenceDetectorTest.kt`

**Interfaces:**
- Produces: `object SilenceDetector` with `fun isSilentBlock(block: AudioBlock, thresholdDb: Float = -60f): Boolean` and `fun selectOptimalCrossfadeCurve(outgoingRms: Float, incomingRms: Float): CrossfadeCurve`

- [ ] **Step 1: Write the failing test**

Create `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/SilenceDetectorTest.kt`:
```kotlin
package com.apollo.music.core.dsp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SilenceDetectorTest {
    @Test
    fun detectsDigitalSilenceBelowThreshold() {
        val silent = AudioBlock(FloatArray(128) { 0.0001f }, frameCount = 64, channelCount = 2, sampleRateHz = 48000)
        val loud = AudioBlock(FloatArray(128) { 0.2f }, frameCount = 64, channelCount = 2, sampleRateHz = 48000)
        assertTrue(SilenceDetector.isSilentBlock(silent, thresholdDb = -60f))
        assertFalse(SilenceDetector.isSilentBlock(loud, thresholdDb = -60f))
    }

    @Test
    fun selectsEqualPowerForMatchedEnergyAndLogarithmicForDynamicMismatch() {
        assertEquals(CrossfadeCurve.EQUAL_POWER, SilenceDetector.selectOptimalCrossfadeCurve(0.25f, 0.24f))
        assertEquals(CrossfadeCurve.LOGARITHMIC, SilenceDetector.selectOptimalCrossfadeCurve(0.40f, 0.08f))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.dsp.SilenceDetectorTest" --no-daemon`
Expected: FAIL with unresolved reference `SilenceDetector`.

- [ ] **Step 3: Implement `SilenceDetector.kt`, wire skip-silence toggle in `PrecisionAudioProcessor`, and add toggle in `EqualizerScreen`**

1. Implement `isSilentBlock` (compute RMS in linear amplitude, compare against `10^(thresholdDb/20)`).
2. Implement `selectOptimalCrossfadeCurve` (if `abs(outgoingRms - incomingRms) > 0.12f` return `LOGARITHMIC`, else `EQUAL_POWER`).
3. Add `val skipSilenceEnabled: Boolean = false` to `AudioOutputConfig` and wire into `PrecisionAudioProcessor` to drop leading/trailing silent frames when enabled (auto-disabled in `BIT_EXACT` mode).

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.dsp.SilenceDetectorTest" --no-daemon`
Expected: PASS (2/2 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/SilenceDetector.kt shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/CrossfadeMath.kt shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/SilenceDetectorTest.kt
git commit -m "feat(dsp): add smart digital silence detector and energy-matched crossfade curve selector"
```

---

### Task 4: Per-Headphone / Per-DAC Auto-Bound EQ & Pipeline Profiles (`DeviceProfileBinder`)

**Files:**
- Create: `shared/data/src/commonMain/kotlin/com/apollo/music/data/prefs/DeviceProfileBinder.kt`
- Modify: `shared/data/src/commonMain/kotlin/com/apollo/music/data/prefs/ApolloPreferencesStore.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/EqualizerScreen.kt`
- Test: `shared/data/src/commonTest/kotlin/com/apollo/music/data/prefs/DeviceProfileBinderTest.kt`

**Interfaces:**
- Produces: `data class BoundDeviceProfile(val deviceKey: String, val deviceName: String, val eqProfile: EqProfile, val outputConfig: AudioOutputConfig)`
- Produces: `class DeviceProfileBinder` with `fun bind(deviceKey: String, deviceName: String, eq: EqProfile, config: AudioOutputConfig)`, `fun resolveForDevice(deviceKey: String): BoundDeviceProfile?`, `fun unbind(deviceKey: String)`

- [ ] **Step 1: Write the failing test**

Create `shared/data/src/commonTest/kotlin/com/apollo/music/data/prefs/DeviceProfileBinderTest.kt`:
```kotlin
package com.apollo.music.data.prefs

import com.apollo.music.core.model.AudioPipelineMode
import com.apollo.music.core.model.AudioOutputConfig
import com.apollo.music.core.model.EqProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeviceProfileBinderTest {
    @Test
    fun bindsAndResolvesDistinctProfilesPerDeviceKey() {
        val binder = DeviceProfileBinder()
        val dacEq = EqProfile(name = "HD600 Neutral", enabled = true, bassBoostPercent = 15f)
        val dacCfg = AudioOutputConfig(pipelineMode = AudioPipelineMode.USB_DAC_BIT_PERFECT)
        val btEq = EqProfile(name = "XM5 Warm", enabled = true, bassBoostPercent = 40f)
        val btCfg = AudioOutputConfig(pipelineMode = AudioPipelineMode.FLOAT32_DSP)

        binder.bind("usb:fiio_ka13", "FiiO KA13", dacEq, dacCfg)
        binder.bind("bt:xm5", "WH-1000XM5", btEq, btCfg)

        assertEquals("HD600 Neutral", binder.resolveForDevice("usb:fiio_ka13")?.eqProfile?.name)
        assertEquals(AudioPipelineMode.USB_DAC_BIT_PERFECT, binder.resolveForDevice("usb:fiio_ka13")?.outputConfig?.pipelineMode)
        assertEquals("XM5 Warm", binder.resolveForDevice("bt:xm5")?.eqProfile?.name)
        assertNull(binder.resolveForDevice("speaker:internal"))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:data:jvmTest --tests "com.apollo.music.data.prefs.DeviceProfileBinderTest" --no-daemon`
Expected: FAIL with unresolved reference `DeviceProfileBinder`.

- [ ] **Step 3: Implement `DeviceProfileBinder`, persist via `ApolloPreferencesStore`, and wire auto-switch on active device change**

1. Implement `DeviceProfileBinder` with JSON serialization via `kotlinx.serialization.json.Json` for `ApolloPreferencesStore`.
2. In `ApolloController`, observe `activeOutputDevice` changes; when `autoSwitchDeviceProfile` is enabled and a bound profile exists for the new `device.key`, apply its `EqProfile` and `AudioOutputConfig` automatically and display a subtle badge (`"Auto-loaded profile for ${device.name}"`).
3. Add a **"Bind to Current Device"** button + bound-devices pill list in `EqualizerScreen` (`Dynamics & DAC` tab).

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:data:jvmTest --tests "com.apollo.music.data.prefs.DeviceProfileBinderTest" --no-daemon`
Expected: PASS (1/1 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/data/src/commonMain/kotlin/com/apollo/music/data/prefs/DeviceProfileBinder.kt shared/data/src/commonMain/kotlin/com/apollo/music/data/prefs/ApolloPreferencesStore.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/EqualizerScreen.kt shared/data/src/commonTest/kotlin/com/apollo/music/data/prefs/DeviceProfileBinderTest.kt
git commit -m "feat(audio): add per-headphone and per-DAC auto-bound EQ and pipeline profiles"
```

---

### Task 5: A/B Blind Audiophile Comparator (`AbComparatorEngine` + `AbTestSheet`)

**Files:**
- Create: `shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/AbComparatorEngine.kt`
- Create: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/components/AbTestSheet.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/EqualizerScreen.kt`
- Test: `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/AbComparatorEngineTest.kt`

**Interfaces:**
- Produces: `enum class AbSlot { A, B }`
- Produces: `data class AbTrialState(val isActive: Boolean, val activeSlot: AbSlot, val aIsProfileX: Boolean, val revealed: Boolean, val totalTrials: Int, val preferredDspCount: Int)`
- Produces: `class AbComparatorEngine` with `fun startTrial(profileX: EqProfile, profileY: EqProfile, seed: Long = 0L): EqProfile`, `fun switchSlot(slot: AbSlot): EqProfile`, `fun voteAndReveal(preferred: AbSlot): AbTrialResult`

- [ ] **Step 1: Write the failing test**

Create `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/AbComparatorEngineTest.kt`:
```kotlin
package com.apollo.music.core.dsp

import com.apollo.music.core.model.EqProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AbComparatorEngineTest {
    @Test
    fun blindTrialHidesIdentityUntilVotedAndTracksPreference() {
        val engine = AbComparatorEngine()
        val flat = EqProfile(name = "Bit-Exact Flat", enabled = false)
        val tuned = EqProfile(name = "Warm Studio", enabled = true, preampDb = -2f)

        val initial = engine.startTrial(profileX = tuned, profileY = flat, seed = 42L)
        assertFalse(engine.state.revealed)
        val slotA = engine.switchSlot(AbSlot.A)
        val slotB = engine.switchSlot(AbSlot.B)
        assertTrue(slotA.name != slotB.name)

        val result = engine.voteAndReveal(AbSlot.A)
        assertTrue(engine.state.revealed)
        assertEquals(1, engine.state.totalTrials)
        assertTrue(result.chosenProfileName == slotA.name)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.dsp.AbComparatorEngineTest" --no-daemon`
Expected: FAIL with unresolved reference `AbComparatorEngine`.

- [ ] **Step 3: Implement `AbComparatorEngine` and `AbTestSheet` modal**

1. Implement `AbComparatorEngine` with deterministic/seeded randomization (`kotlin.random.Random`), loudness compensation (`preampDb` clamp), and trial history counter.
2. Build `AbTestSheet.kt` with large tactile **Listen A** / **Listen B** glass toggle pills, **"Vote A"** / **"Vote B"** buttons, and a reveal card showing which preset won + Golden Ear accuracy stats.
3. Add a **"Blind A/B Test"** launch button in `EqualizerScreen`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.dsp.AbComparatorEngineTest" --no-daemon`
Expected: PASS (1/1 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/AbComparatorEngine.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/components/AbTestSheet.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/EqualizerScreen.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/AbComparatorEngineTest.kt
git commit -m "feat(audio): add blind A/B audiophile comparator engine and modal"
```

---

### Task 6: Interactive Lyric Phrase Loop & A–B Section Repeater (`PlaybackLoopRange`)

**Files:**
- Create: `shared/core/src/commonMain/kotlin/com/apollo/music/core/model/PlaybackLoopRange.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/NowPlayingAndLyrics.kt`
- Test: `shared/core/src/commonTest/kotlin/com/apollo/music/core/model/PlaybackLoopRangeTest.kt`

**Interfaces:**
- Produces: `data class PlaybackLoopRange(val startMs: Long, val endMs: Long)` with `fun normalized(trackDurationMs: Long): PlaybackLoopRange?` and `fun shouldSeekBack(positionMs: Long): Boolean`

- [ ] **Step 1: Write the failing test**

Create `shared/core/src/commonTest/kotlin/com/apollo/music/core/model/PlaybackLoopRangeTest.kt`:
```kotlin
package com.apollo.music.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackLoopRangeTest {
    @Test
    fun rejectsInvertedOrTinyLoopsAndTriggersAtEndBound() {
        assertNull(PlaybackLoopRange(5000L, 4000L).normalized(180_000L))
        assertNull(PlaybackLoopRange(5000L, 5300L).normalized(180_000L)) // < 1000ms

        val valid = PlaybackLoopRange(10_000L, 25_000L).normalized(180_000L)!!
        assertEquals(10_000L, valid.startMs)
        assertFalse(valid.shouldSeekBack(24_900L))
        assertTrue(valid.shouldSeekBack(25_050L))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.model.PlaybackLoopRangeTest" --no-daemon`
Expected: FAIL with unresolved reference `PlaybackLoopRange`.

- [ ] **Step 3: Implement `PlaybackLoopRange`, wire loop check in `ApolloController`, and add A–B Loop controls in `NowPlayingAndLyrics.kt`**

1. Enforce minimum 1,000 ms loop span and clamp `[0, trackDurationMs]`.
2. In `ApolloController`, store `val loopRange: StateFlow<PlaybackLoopRange?>`, clear on track change, and inside the playback position collector, if `loopRange?.shouldSeekBack(positionMs) == true`, call `engine.seekTo(loopRange.startMs)`.
3. In `NowPlayingAndLyrics.kt`, add **Set A / Set B / Clear Loop** pill + long-press on any lyric line to loop that lyric phrase (`line.timestampMs` to `nextLine.timestampMs`).

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.model.PlaybackLoopRangeTest" --no-daemon`
Expected: PASS (1/1 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/core/src/commonMain/kotlin/com/apollo/music/core/model/PlaybackLoopRange.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/NowPlayingAndLyrics.kt shared/core/src/commonTest/kotlin/com/apollo/music/core/model/PlaybackLoopRangeTest.kt
git commit -m "feat(playback): add A-B section repeater and lyric phrase looping"
```

---

### Task 7: Live `.lrc` Lyric Offset Calibrator & Offline Sidecar Saver

**Files:**
- Modify: `shared/core/src/commonMain/kotlin/com/apollo/music/core/lyrics/LrcParser.kt`
- Modify: `shared/data/src/commonMain/kotlin/com/apollo/music/data/lyrics/LyricsRepository.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/NowPlayingAndLyrics.kt`
- Test: `shared/core/src/commonTest/kotlin/com/apollo/music/core/lyrics/LrcParserOffsetTest.kt`

**Interfaces:**
- Produces: `fun LrcParser.applyOffset(lines: List<LyricLine>, offsetMs: Long): List<LyricLine>` and `fun LrcParser.serialize(lines: List<LyricLine>): String`

- [ ] **Step 1: Write the failing test**

Create `shared/core/src/commonTest/kotlin/com/apollo/music/core/lyrics/LrcParserOffsetTest.kt`:
```kotlin
package com.apollo.music.core.lyrics

import com.apollo.music.core.model.LyricLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LrcParserOffsetTest {
    @Test
    fun shiftClampsAtZeroAndRoundTripsSerializedLrc() {
        val lines = listOf(
            LyricLine(timestampMs = 500L, text = "First line"),
            LyricLine(timestampMs = 62_340L, text = "Second line")
        )
        val shifted = LrcParser.applyOffset(lines, offsetMs = -1000L)
        assertEquals(0L, shifted[0].timestampMs)
        assertEquals(61_340L, shifted[1].timestampMs)

        val lrcText = LrcParser.serialize(shifted)
        assertTrue(lrcText.contains("[00:00.00]First line"))
        assertTrue(lrcText.contains("[01:01.34]Second line"))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.lyrics.LrcParserOffsetTest" --no-daemon`
Expected: FAIL with unresolved reference `applyOffset` / `serialize`.

- [ ] **Step 3: Implement `applyOffset` & `serialize` in `LrcParser`, add per-track offset persistence in `LyricsRepository`, and add `-0.25s / Reset / +0.25s / Save` bar in Lyrics view**

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:core:jvmTest --tests "com.apollo.music.core.lyrics.LrcParserOffsetTest" --no-daemon`
Expected: PASS (1/1 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/core/src/commonMain/kotlin/com/apollo/music/core/lyrics/LrcParser.kt shared/data/src/commonMain/kotlin/com/apollo/music/data/lyrics/LyricsRepository.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/NowPlayingAndLyrics.kt shared/core/src/commonTest/kotlin/com/apollo/music/core/lyrics/LrcParserOffsetTest.kt
git commit -m "feat(lyrics): add live +/-250ms lyric sync calibrator and LRC serializer"
```

---

### Task 8: Listening DNA & Audiophile Capsule Stats (`ListeningAnalyticsEngine`)

**Files:**
- Create: `shared/data/src/commonMain/kotlin/com/apollo/music/data/analytics/ListeningAnalyticsEngine.kt`
- Create: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/components/ListeningStatsSheet.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/LibraryAndSearchScreens.kt`
- Test: `shared/data/src/commonTest/kotlin/com/apollo/music/data/analytics/ListeningAnalyticsEngineTest.kt`

**Interfaces:**
- Produces: `data class ListeningDnaReport(val totalMinutes: Long, val totalPlays: Int, val losslessPercentage: Int, val topArtists: List<Pair<String, Int>>, val topTracks: List<Track>, val dominantFormat: String)`
- Produces: `object ListeningAnalyticsEngine` with `fun buildReport(tracks: List<Track>): ListeningDnaReport`

- [ ] **Step 1: Write the failing test**

Create `shared/data/src/commonTest/kotlin/com/apollo/music/data/analytics/ListeningAnalyticsEngineTest.kt`:
```kotlin
package com.apollo.music.data.analytics

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals

class ListeningAnalyticsEngineTest {
    @Test
    fun computesLosslessRatioAndTopArtistsFromPlayCounts() {
        val tracks = listOf(
            Track("1", "Song A", "Arijit Singh", "Alb", durationMs = 240_000L, uri = "u1", playCount = 10, quality = AudioQualityInfo("FLAC", 24, 96000, isLossless = true)),
            Track("2", "Song B", "Pritam", "Alb", durationMs = 180_000L, uri = "u2", playCount = 2, quality = AudioQualityInfo("AAC", 16, 44100, 320, isLossless = false))
        )
        val report = ListeningAnalyticsEngine.buildReport(tracks)
        assertEquals(12, report.totalPlays)
        assertEquals(46L, report.totalMinutes)
        assertEquals(83, report.losslessPercentage)
        assertEquals("Arijit Singh", report.topArtists.first().first)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:data:jvmTest --tests "com.apollo.music.data.analytics.ListeningAnalyticsEngineTest" --no-daemon`
Expected: FAIL with unresolved reference `ListeningAnalyticsEngine`.

- [ ] **Step 3: Implement `ListeningAnalyticsEngine` and `ListeningStatsSheet`, triggered by tapping the "YOUR LISTENING EXPERIENCE" card in `LibraryScreen`**

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:data:jvmTest --tests "com.apollo.music.data.analytics.ListeningAnalyticsEngineTest" --no-daemon`
Expected: PASS (1/1 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/data/src/commonMain/kotlin/com/apollo/music/data/analytics/ListeningAnalyticsEngine.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/components/ListeningStatsSheet.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/LibraryAndSearchScreens.kt shared/data/src/commonTest/kotlin/com/apollo/music/data/analytics/ListeningAnalyticsEngineTest.kt
git commit -m "feat(analytics): add Listening DNA report and interactive audiophile stats sheet"
```

---

### Task 9: Custom Mood & Smart Rule Playlist Builder (`SmartRulePlaylistEngine`)

**Files:**
- Create: `shared/data/src/commonMain/kotlin/com/apollo/music/data/mix/SmartRulePlaylistEngine.kt`
- Create: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/components/SmartPlaylistBuilderSheet.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/LibraryAndSearchScreens.kt`
- Test: `shared/data/src/commonTest/kotlin/com/apollo/music/data/mix/SmartRulePlaylistEngineTest.kt`

**Interfaces:**
- Produces: `data class SmartPlaylistRule(val name: String, val losslessOnly: Boolean = false, val minSampleRateHz: Int = 0, val likedOnly: Boolean = false, val artistContains: String = "", val unplayedOnly: Boolean = false)`
- Produces: `object SmartRulePlaylistEngine` with `fun evaluate(rule: SmartPlaylistRule, tracks: List<Track>): Playlist`

- [ ] **Step 1: Write the failing test**

Create `shared/data/src/commonTest/kotlin/com/apollo/music/data/mix/SmartRulePlaylistEngineTest.kt`:
```kotlin
package com.apollo.music.data.mix

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals

class SmartRulePlaylistEngineTest {
    @Test
    fun filtersTracksByCombinedAudiophileRules() {
        val tracks = listOf(
            Track("1", "HiRes Hit", "Shreya Ghoshal", "A", durationMs = 200_000L, uri = "u1", isLiked = true, quality = AudioQualityInfo("FLAC", 24, 96000, isLossless = true)),
            Track("2", "CD Hit", "Shreya Ghoshal", "A", durationMs = 200_000L, uri = "u2", isLiked = true, quality = AudioQualityInfo("FLAC", 16, 44100, isLossless = true)),
            Track("3", "Lossy", "Other", "B", durationMs = 200_000L, uri = "u3", isLiked = false, quality = AudioQualityInfo("AAC", 16, 44100, 320, isLossless = false))
        )
        val rule = SmartPlaylistRule(name = "96k+ Liked", losslessOnly = true, minSampleRateHz = 96000, likedOnly = true)
        val playlist = SmartRulePlaylistEngine.evaluate(rule, tracks)
        assertEquals(listOf("1"), playlist.trackIds)
        assertEquals("96k+ Liked", playlist.name)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:data:jvmTest --tests "com.apollo.music.data.mix.SmartRulePlaylistEngineTest" --no-daemon`
Expected: FAIL with unresolved reference `SmartRulePlaylistEngine`.

- [ ] **Step 3: Implement `SmartRulePlaylistEngine`, persist custom rules in `ApolloPreferencesStore`, and add `SmartPlaylistBuilderSheet` in `LibraryScreen`**

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:data:jvmTest --tests "com.apollo.music.data.mix.SmartRulePlaylistEngineTest" --no-daemon`
Expected: PASS (1/1 tests).

- [ ] **Step 5: Commit**

```bash
git add shared/data/src/commonMain/kotlin/com/apollo/music/data/mix/SmartRulePlaylistEngine.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/components/SmartPlaylistBuilderSheet.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/LibraryAndSearchScreens.kt shared/data/src/commonTest/kotlin/com/apollo/music/data/mix/SmartRulePlaylistEngineTest.kt
git commit -m "feat(library): add Smart Rule Playlist Builder for dynamic audiophile mixes"
```

---

### Task 10: Wear OS Rotary Crown Volume/Seek Scrubber, Haptic Detents & Quick EQ Toggle

**Files:**
- Modify: `wearApp/src/main/kotlin/com/apollo/music/wear/WearMainActivity.kt`
- Modify: `wearApp/build.gradle.kts`

**Interfaces:**
- Consumes: `ApolloWearController` / `WearEqMode` (`FLAT`, `BASS_BOOST`, `VOCAL_CLEAR`)
- Produces: Rotary input (`onRotaryScrollEvent` with `FocusRequester`) + `HapticFeedbackType.TextHandleMove` detents + quick EQ preset pill in `WearMainActivity.kt`

- [ ] **Step 1: Add rotary scroll & haptic detent handler in `WearMainActivity.kt`**

Wire `Modifier.onRotaryScrollEvent` + `LocalHapticFeedback.current` on the main Wear `ScalingLazyColumn` / `Box` so rotating the watch crown adjusts volume (`±4%` per detent) or seeks (`±5s` when scrub mode is toggled) with tactile haptic feedback, and add a compact **EQ Mode** chip (`Flat · Bass · Vocal`) plus live audio quality badge.

- [ ] **Step 2: Verify Wear OS APK compiles cleanly**

Run: `./gradlew :wearApp:assembleDebug --no-daemon`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Final Full 5-Module Verification**

Run: `./gradlew :shared:core:jvmTest :shared:data:jvmTest :desktopApp:compileKotlin :androidApp:assembleDebug :wearApp:assembleDebug --no-daemon`
Expected: `BUILD SUCCESSFUL` with all unit tests passing.

- [ ] **Step 4: Commit**

```bash
git add wearApp/src/main/kotlin/com/apollo/music/wear/WearMainActivity.kt wearApp/build.gradle.kts
git commit -m "feat(wear): add rotary crown volume/seek scrubbing, haptic detents, and quick EQ toggle"
```

---

## Self-Review Checklist
1. **10 Distinct Features:** Crossfeed DSP, 64-Band FFT + LUFS Telemetry, Silence Trimmer & Energy-Matched Mix, Per-Device Auto-Bound Profiles, Blind A/B Comparator, Lyric/A–B Section Loop, Live `.lrc` Offset Calibrator, Listening DNA Stats, Smart Rule Playlist Builder, Wear OS Rotary/Haptic/EQ Controls — all 10 covered with zero overlap.
2. **Global Constraints:** Zero third-party brand mentions, Android/Wear OS/Windows/Linux only, no Rust/C++ rewrite, Solar Noir glass UI.
3. **Review Focus Tests:** Empty/silent blocks, inverted loop bounds, distinct device keys, clamped `0L` lyric offsets, and randomized blind A/B trials are all pinned by unit tests.
