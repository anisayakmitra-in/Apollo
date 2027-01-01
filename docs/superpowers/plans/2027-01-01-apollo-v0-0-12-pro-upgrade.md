# Apollo v0.0.12 Pro Listening Upgrade Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Upgrade Apollo `v0.0.12` (alongside the Max Refresh Rate Lock) with four high-impact listening features: Sleep Timer & Playback Speed controls in Now Playing, Play Next / Add to Queue management, background next-track online stream pre-resolution, and a Bit-Exact-Safe Bass Boost & Spatial Room DSP stage.

**Architecture:** All core audio logic lives in `:shared:core` (`DspChain`, `AudioEngine`, `Models`), online stream pre-fetching lives in `:shared:ui`'s `ApolloController` + `:shared:data`'s `OnlineCatalogService`, and UI controls integrate cleanly into `NowPlayingAndLyrics.kt`, `HomeScreen.kt`, and `EqualizerScreen.kt` using `LocalApolloTokens` (`Solar Noir` Dark/Light). Every task is verified via JUnit/kotlin.test before moving to the next.

**Tech Stack:** Kotlin Multiplatform (`2.1.10`), Compose Multiplatform, Media3 ExoPlayer (`:androidApp` & `:wearApp`), JVM PCM Engine (`:desktopApp`), Gradle `8.11.1`.

**Spec:** User request (`v0.0.12` Pro Upgrade + Max Refresh Rate Lock, keeping `Solar Noir` as the sole Appearance theme).

## Global Constraints

- Strictly target **Android, Wear OS, Windows, and Linux** — NO macOS or iOS targets.
- Licensed under **Apache License 2.0**; 100% original Apollo branding with zero references to third-party players or UIs.
- Keep **Solar Noir** (`ApolloAppearance.SOLAR_NOIR`) + **Dark / Light / System** `ThemeMode` — do not re-add removed themes.
- Preserve **bit-exact bypass** in `DspChain` whenever EQ, ReplayGain, Stereo Width (100%), Balance (0), Bass Boost (0 dB), and Spatial Room (off) are neutral.
- All `ExoPlayer` interactions in `AndroidDualDeckEngine` must execute on `Dispatchers.Main.immediate`.

## Review Focus

- Calling `playNext` / `addToQueue` when the queue is currently empty must start playback cleanly instead of throwing `IndexOutOfBoundsException`.
- Enabling Bass Boost or Spatial Room must flip `isBitExactBypass` to `false`; setting them back to neutral (`0f` / `false`) must restore `isBitExactBypass == true` with zero sample drift.
- Pre-resolving the next online track must never crash or block playback if the network is offline or returns `null`.
- Selecting a Sleep Timer preset while another timer is active must cancel the previous timer job cleanly without double-pausing.
- Removing the currently playing item from the queue must clamp `currentIndex` safely without crashing UI or audio decks.

---

### Task 1: Bass Boost & Spatial Room DSP Stage (Bit-Exact Safe)

**Files:**
- Modify: `shared/core/src/commonMain/kotlin/com/apollo/music/core/model/Models.kt`
- Modify: `shared/core/src/commonMain/kotlin/com/apollo/music/core/dsp/DspChain.kt`
- Test: `shared/core/src/commonTest/kotlin/com/apollo/music/core/dsp/DspChainTest.kt`

**Interfaces:**
- Produces:
  - `EqProfile.bassBoostDb: Float = 0f` (range `0f..12f`)
  - `EqProfile.spatialRoomEnabled: Boolean = false`
  - `DspChain.isBitExactBypass: Boolean` (true only when `bassBoostDb == 0f` and `!spatialRoomEnabled` along with existing neutral checks)

- [ ] **Step 1: Write failing tests in `DspChainTest.kt`**

Add two test methods:
1. `bassBoostAndSpatialDisableBitExactBypassAndModifyAudio()` — configures `DspChain(48000, 2)`, applies `EqProfile(enabled = false, bassBoostDb = 6f)`, asserts `assertFalse(chain.isBitExactBypass)`, processes a 60 Hz stereo sine `AudioBlock`, asserts RMS energy increases vs input; then applies `EqProfile(enabled = false, bassBoostDb = 0f, spatialRoomEnabled = false)` and asserts `assertTrue(chain.isBitExactBypass)` and bit-exact sample equality.
2. `spatialRoomProducesCrossfeedAndDisablesBypass()` — applies `EqProfile(enabled = false, spatialRoomEnabled = true)`, asserts `assertFalse(chain.isBitExactBypass)`, processes a hard-left-only impulse block (`left = 0.5f, right = 0f`), asserts `right` channel receives subtle delayed/attenuated room energy (`> 0.001f`).

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:core:jvmTest`
Expected: FAIL (compilation error: `bassBoostDb` and `spatialRoomEnabled` unresolved on `EqProfile`).

- [ ] **Step 3: Add `bassBoostDb` and `spatialRoomEnabled` to `EqProfile` and implement `BassBoost` low-shelf + `SpatialRoomProcessor` crossfeed in `DspChain.kt`**

In `Models.kt`, add `val bassBoostDb: Float = 0f` and `val spatialRoomEnabled: Boolean = false` to `EqProfile`.
In `DspChain.kt`, update `isBitExactBypass` to require `abs(profile.bassBoostDb) < 0.05f && !profile.spatialRoomEnabled`. Add a 75 Hz `LOW_SHELF` biquad stage for `bassBoostDb` and a lightweight stereo crossfeed + short Haas room delay (`SpatialRoomProcessor`, ~0.18 crossfeed blend) when `spatialRoomEnabled` is true.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:core:jvmTest`
Expected: PASS (`BUILD SUCCESSFUL`).

- [ ] **Step 5: Commit**

```bash
git add shared/core
git commit -m "feat(dsp): add bit-exact-safe Bass Boost and Spatial Room DSP stages"
```

---

### Task 2: Queue Management (`playNext`, `addToQueue`, `removeQueueItem`)

**Files:**
- Modify: `shared/core/src/commonMain/kotlin/com/apollo/music/core/model/Models.kt`
- Modify: `androidApp/src/main/kotlin/com/apollo/music/android/audio/AndroidDualDeckEngine.kt`
- Modify: `desktopApp/src/main/kotlin/com/apollo/music/desktop/audio/DesktopDualDeckEngine.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt`
- Test: `shared/core/src/commonTest/kotlin/com/apollo/music/core/model/QueueOperationsTest.kt`

**Interfaces:**
- Produces:
  - `object QueueOps`: pure functions `insertNext(queue, currentIndex, track)`, `append(queue, track)`, `removeAt(queue, currentIndex, removeIndex)` -> `Pair<List<Track>, Int>`
  - `ApolloController.playNext(track: Track)`
  - `ApolloController.addToQueue(track: Track)`
  - `ApolloController.removeFromQueue(index: Int)`

- [ ] **Step 1: Write failing tests in `QueueOperationsTest.kt`**

Test `QueueOps.insertNext` on empty queue (returns list of 1, index 0) and mid-queue (inserts at `currentIndex + 1`), `QueueOps.append` (adds to end), and `QueueOps.removeAt` when removing before, at, and after `currentIndex` (clamps safely to valid index or `-1` when empty).

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:core:jvmTest`
Expected: FAIL (`Unresolved reference 'QueueOps'`).

- [ ] **Step 3: Implement `QueueOps` in `:shared:core` and wire `playNext`, `addToQueue`, `removeFromQueue` into `AudioEngine`, `AndroidDualDeckEngine`, `DesktopDualDeckEngine`, and `ApolloController`**

Add default/interface methods `enqueueNext(track: Track)`, `enqueueLast(track: Track)`, and `removeQueueItem(index: Int)` to `AudioEngine` backed by `QueueOps`, and expose them on `ApolloController` (resolving online stream URLs asynchronously before enqueueing!).

- [ ] **Step 4: Run tests and compile Desktop + Android**

Run: `./gradlew :shared:core:jvmTest :desktopApp:compileKotlin :androidApp:compileDebugKotlin`
Expected: PASS (`BUILD SUCCESSFUL`).

- [ ] **Step 5: Commit**

```bash
git add shared/core shared/ui androidApp desktopApp
git commit -m "feat(queue): add Play Next, Add to Queue, and safe queue item removal"
```

---

### Task 3: Background Next-Track Online Stream Pre-Resolution

**Files:**
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/state/ApolloController.kt`
- Test: `shared/data/src/commonTest/kotlin/com/apollo/music/data/source/OnlineCatalogServiceTest.kt`

**Interfaces:**
- Consumes: `OnlineCatalogService.resolvePlayableTrack(track: Track)`
- Produces: Automatic background pre-resolution of `queue[currentIndex + 1]` in `ApolloController` whenever `currentTrack` changes or a queue starts, so skipping to the next online song plays with zero resolution delay.

- [ ] **Step 1: Write failing test in `OnlineCatalogServiceTest.kt`**

Verify `OnlineCatalogService.needsStreamResolution(track)` returns `true` for raw `jiosaavn://` and `https://music.youtube.com/watch?v=...` URIs, and `false` for already-resolved `aac.saavncdn.com`, `.mp4`, `file://`, and `content://` URIs.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:data:jvmTest`
Expected: FAIL (`Unresolved reference 'needsStreamResolution'`).

- [ ] **Step 3: Add `needsStreamResolution(track)` to `OnlineCatalogService` and trigger background pre-resolution for `index + 1` inside `ApolloController.playTrackFromList`**

Launch a non-blocking coroutine to resolve `list.getOrNull(index + 1)` silently and warm the cache; ignore failures gracefully so offline/bad URLs never crash.

- [ ] **Step 4: Run tests**

Run: `./gradlew :shared:data:jvmTest :shared:ui:compileKotlinJvm`
Expected: PASS (`BUILD SUCCESSFUL`).

- [ ] **Step 5: Commit**

```bash
git add shared/data shared/ui
git commit -m "perf(online): pre-resolve next online track stream URL in background"
```

---

### Task 4: Sleep Timer, Playback Speed & Spatial/Bass UI Controls

**Files:**
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/NowPlayingAndLyrics.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/screens/EqualizerScreen.kt`
- Modify: `shared/ui/src/commonMain/kotlin/com/apollo/music/ui/ApolloApp.kt`

**Interfaces:**
- Consumes:
  - `AudioEngine.setSleepTimer(durationMs: Long?)`
  - `AudioEngine.setPlaybackSpeed(speed: Float)`
  - `ApolloController.removeFromQueue(index: Int)`
  - `EqProfile.bassBoostDb` & `EqProfile.spatialRoomEnabled`

- [ ] **Step 1: Add Sleep Timer (`15m`, `30m`, `45m`, `60m`, `Off`) and Speed (`0.75x`, `1.0x`, `1.25x`, `1.5x`, `2.0x`) pills + queue remove button in `NowPlayingAndLyrics.kt`**

Keep the Now Playing screen clean by putting Sleep Timer (with live countdown badge when active) and Speed chips in a compact utility row below the transport controls, and a small remove `×` icon on non-active rows in `QueuePanel`.

- [ ] **Step 2: Add Bass Boost slider (`0–12 dB`) and Spatial Room toggle in `EqualizerScreen.kt`**

Wire both directly to `onUpdateEq(profile.copy(...))` and remove any unused multi-theme chip references if still present.

- [ ] **Step 3: Wire new callbacks in `ApolloApp.kt` and run full multi-platform verification**

Run: `./gradlew :shared:core:jvmTest :shared:data:jvmTest :desktopApp:compileKotlin :androidApp:assembleDebug :wearApp:assembleDebug`
Expected: `BUILD SUCCESSFUL` across all 5 modules.

- [ ] **Step 4: Commit & update `v0.0.12` release**

```bash
git add shared/ui
git commit -m "feat(ui): add Sleep Timer, Playback Speed, Queue Remove, and Bass/Spatial DSP controls"
```
