# Apollo v2 (TypeScript Frontend + C/C++20 Backend Complete Rewrite) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rewrite Apollo from scratch with a **100% TypeScript + React 19 frontend** (`web/`) and a **100% native C/C++20 audio, DSP, online streaming, and LAN Mesh Surround backend** (`core/` built with CMake), targeting **Android, Windows, and Linux** ONLY (NO macOS/iOS, ZERO Rust, ZERO Electron).

**Architecture:** All performance-critical audio decoding (`miniaudio` + `dr_flac`/`dr_wav`/`dr_mp3` up to **32-bit / 768 kHz** + DSD/DoP + optional `libusb` UAC2 direct USB-C DAC), dual-deck equal-power crossfade, real-time `float` Cytomic SVF DSP (15-band EQ, 75 Hz Bass Boost, Spatial Room Haas Crossfeed, Stereo Width, Balance, Peak Limiter, Bit-Exact Bypass), online streaming (JioSaavn DES-ECB 320 kbps + YouTube Innertube + LRCLIB via `libcurl` + OpenSSL), SQLite3 persistence, and offline LAN Mesh Surround + Monarch Control (POSIX/Winsock TCP) live in a clean modular **C/C++20 CMake workspace (`core/`)**. The UI is a strictly typed **TypeScript + React 19 + Tailwind CSS v4** app (`web/`) hosted inside a lightweight native **C++20 WebView shell** (WebView2 on Windows, WebKitGTK on Linux, Android WebView + NDK `libapollo_core.so` JNI on Android) communicating over a typed JSON-RPC bridge.

**Tech Stack:** C/C++20 (`CMake`, `g++`/`clang++`, `miniaudio`, `nlohmann/json`, `sqlite3`, `libcurl`, `OpenSSL`, `GoogleTest`/`CTest`), TypeScript (`5.7`), React `19`, Vite `6`, Tailwind CSS `4`, `qrcode`, Vitest, Android NDK (`libapollo_core.so`).

**Spec:** User request — complete rewrite off Kotlin into **TypeScript Frontend + C/C++20 Backend (ZERO Rust)**, preserving every Apollo v0.0.14 feature under **Apache License 2.0** with 100% original Apollo branding.

## Global Constraints

- Strictly target **Android, Windows, and Linux** — **NO macOS or iOS targets**, and **ZERO Rust**.
- Licensed under **Apache License 2.0**; 100% original Apollo branding with zero references to third-party players or UIs.
- Keep **Solar Noir** (Pure OLED `#000000` Dark + Crisp Light + System) as the sole signature theme; **NO skeuomorphic textures** (modern spatial-3D luminous glass UI only).
- Guarantee **true Bit-Exact Bypass** in C++20 `DspChain` whenever EQ, ReplayGain, Bass Boost (`0.0f`), Spatial Room (`false`), Stereo Width (`100.0f`), and Balance (`0.0f`) are neutral — zero sample drift (`output == input` bit-for-bit).
- Keep the existing Kotlin `v0.0.14` codebase untouched on `main` until v2 reaches parity — develop the v2 rewrite inside `apollo-v2/` so existing releases never break mid-migration.

## Review Focus

- `DspChain::process` receiving `NaN`/`Inf` samples or zero-frame buffers must never crash, UB, or poison filter state (`ic1eq`/`ic2eq`).
- Online stream resolvers (JioSaavn / YouTube Innertube) failing with HTTP 403, timeout, or offline network must return a clean typed error JSON over the bridge without crashing the C++ audio thread.
- `QueueOps::remove_at` removing the currently playing index or the final track must clamp `current_index` safely to `-1` when empty and never read out of bounds.
- `ApolloMeshServer` receiving malformed JSON or abrupt peer disconnects must close only that socket cleanly without stalling the Monarch or remaining synced peers.
- JSON-RPC schema mismatches between C++20 `nlohmann::json` serializers and TypeScript `web/src/types/apollo.ts` interfaces must be caught by automated contract tests.

---

## File Structure

```text
apollo-v2/
├── CMakeLists.txt                       # Root C++20 CMake workspace + CTest
├── core/
│   ├── include/apollo/
│   │   ├── models.hpp                   # Track, EqProfile, PlaybackState, OutputDeviceInfo, PlayerCustomizationConfig
│   │   ├── dsp_chain.hpp                # Cytomic SVF 15-band EQ, 75 Hz Bass Boost, Spatial Room, Limiter, Bit-Exact Bypass
│   │   ├── preset_codec.hpp             # apollo://eq/... Base64URL + AutoEQ + JSON import/export
│   │   ├── queue_ops.hpp                # Pure deterministic QueueOps (insert_next, append, remove_at, move)
│   │   ├── dual_deck_engine.hpp         # Dual-Deck A/B playback engine (32-bit/768 kHz miniaudio + equal-power crossfade)
│   │   ├── online_sources.hpp           # JioSaavn DES-ECB 320 kbps, YouTube Innertube, LRCLIB synced lyrics
│   │   ├── mesh_sync.hpp                # Offline LAN TCP Mesh Surround, Monarch Control, Pass Monarchy, Sync Offset
│   │   └── rpc_bridge.hpp               # Typed JSON-RPC dispatcher for Desktop C++ WebView & Android JNI
│   ├── src/
│   │   ├── dsp_chain.cpp
│   │   ├── preset_codec.cpp
│   │   ├── queue_ops.cpp
│   │   ├── dual_deck_engine.cpp
│   │   ├── online_sources.cpp
│   │   ├── mesh_sync.cpp
│   │   └── rpc_bridge.cpp
│   └── tests/
│       ├── test_dsp_chain.cpp           # Bit-exact bypass, Bass Boost, Spatial Room, NaN safety, preset codec
│       ├── test_queue_and_engine.cpp    # QueueOps clamping, equal-power crossfade unity energy
│       ├── test_sources_and_mesh.cpp    # needs_stream_resolution, LRC parser, Mesh URI & malformed packet safety
│       └── test_rpc_contract.cpp        # C++ <-> TypeScript JSON-RPC schema round-trip tests
├── shells/
│   ├── desktop/
│   │   └── main.cpp                     # Native C++20 WebView2 (Windows) / WebKitGTK (Linux) shell (~3 MB)
│   └── android/
│       └── jni_bridge.cpp               # Android NDK JNI bridge exposing libapollo_core.so to WebView + MediaSession
└── web/                                 # 100% TypeScript + React 19 + Tailwind CSS v4 Frontend
    ├── package.json
    ├── tsconfig.json
    ├── vite.config.ts
    └── src/
        ├── types/apollo.ts              # Strictly typed TS contracts mirroring core/include/apollo/models.hpp
        ├── bridge/apolloBridge.ts       # Typed JSON-RPC client (C++ WebView / Android JNI / browser fallback)
        ├── store/useApolloStore.ts      # Reactive state store
        ├── components/
        │   ├── AudioPipelineModal.tsx   # 4-Card Audiophile Pipeline Inspector + Dual-Deck A/B + 768 kHz LED
        │   ├── PlayerSkins.tsx          # 5 120fps skins (Full-Bleed, Modern/Classic Vinyl, CD Deck, Cassette)
        │   ├── SpatialRotaryDial.tsx    # Non-skeuomorphic spatial-3D luminous drag dial + haptic detents
        │   ├── QrCodeModal.tsx          # My QR + Scan QR modal (EQ presets & Mesh Surround)
        │   └── AmbientOledOverlay.tsx   # Pure #000000 anti-burn-in OLED StandBy clock mode
        └── screens/
            ├── HomeScreen.tsx
            ├── ExploreScreen.tsx
            ├── LibraryScreen.tsx
            ├── SearchScreen.tsx
            ├── NowPlayingOverlay.tsx    # Full-bleed + 5 Skins + 5 Lyrics Styles + Blur + Floating Glass Queue
            ├── AudioLabScreen.tsx       # 3-Tab Lab (EQ · Dynamics & DAC · AutoEQ & QR Share)
            └── SettingsScreen.tsx       # Skins, 4 App Icons, Lock Screen, Mesh Surround + Monarch, Updater
```

---

### Task 1: C++20 Audio DSP & Preset Codec Library (`core/src/dsp_chain.cpp`, `preset_codec.cpp`)

**Files:**
- Create: `apollo-v2/CMakeLists.txt`
- Create: `apollo-v2/core/include/apollo/models.hpp`
- Create: `apollo-v2/core/include/apollo/dsp_chain.hpp`
- Create: `apollo-v2/core/include/apollo/preset_codec.hpp`
- Create: `apollo-v2/core/src/dsp_chain.cpp`
- Create: `apollo-v2/core/src/preset_codec.cpp`
- Test: `apollo-v2/core/tests/test_dsp_chain.cpp`

**Interfaces:**
- Produces:
  - `struct apollo::EqProfile` (`enabled`, `preamp_db`, `band_gains_db[15]`, `bass_boost_db`, `spatial_room_enabled`, `stereo_width_pct`, `balance`, `limiter_enabled`, `replay_gain_enabled`)
  - `class apollo::DspChain` (`bool is_bit_exact_bypass() const`, `void configure(int sample_rate_hz, int channels)`, `void apply_profile(const EqProfile&, float track_replay_gain_db = 0.0f)`, `void process(float* interleaved, size_t frame_count, int channels, int sample_rate_hz)`, `void reset()`)
  - `apollo::encode_share_code(const ShareableEqPreset&) -> std::string` & `apollo::import_any_preset(std::string_view) -> std::optional<ShareableEqPreset>`

- [ ] **Step 1: Scaffold CMake + CTest and write failing tests in `test_dsp_chain.cpp`**

Tests to assert:
- `bit_exact_bypass_leaves_samples_identical`: neutral profile -> `is_bit_exact_bypass() == true` and `memcmp(out, in) == 0`.
- `bass_boost_and_spatial_disable_bypass_and_modify_audio`: `bass_boost_db = 6.0f` boosts 60 Hz RMS by > 20%; `spatial_room_enabled = true` sends crossfeed energy (`> 0.001f`) to right channel from left-only impulse; resetting restores `is_bit_exact_bypass() == true`.
- `nan_and_zero_frames_never_crash_or_poison_state` (Review Focus).
- `preset_share_code_and_autoeq_round_trip`.

- [ ] **Step 2: Run CMake + CTest to verify FAIL**

Run: `cmake -S apollo-v2 -B apollo-v2/build && cmake --build apollo-v2/build && ctest --test-dir apollo-v2/build --output-on-failure`
Expected: FAIL.

- [ ] **Step 3: Implement `dsp_chain.cpp` (Cytomic SVF 15-band EQ, 75 Hz Bass Boost, Haas Spatial Room, Stereo Width, Balance, Soft-Knee Limiter) and `preset_codec.cpp`**

- [ ] **Step 4: Run CTest to verify PASS**

Run: `cmake --build apollo-v2/build && ctest --test-dir apollo-v2/build --output-on-failure`
Expected: `100% tests passed`.

- [ ] **Step 5: Commit**

```bash
git add apollo-v2
git commit -m "feat(v2-cpp): add C++20 bit-exact-safe Float32 DSP chain and EQ preset codec"
```

---

### Task 2: C++20 QueueOps & Dual-Deck 32-bit/768 kHz Audio Engine (`core/src/queue_ops.cpp`, `dual_deck_engine.cpp`)

**Files:**
- Create: `apollo-v2/core/include/apollo/queue_ops.hpp`
- Create: `apollo-v2/core/include/apollo/dual_deck_engine.hpp`
- Create: `apollo-v2/core/src/queue_ops.cpp`
- Create: `apollo-v2/core/src/dual_deck_engine.cpp`
- Test: `apollo-v2/core/tests/test_queue_and_engine.cpp`

**Interfaces:**
- Consumes: `apollo::DspChain`, `apollo::EqProfile`, `apollo::Track`
- Produces:
  - `apollo::QueueOps` (`insert_next`, `append`, `remove_at`, `move_item`)
  - `apollo::CrossfadeMath::equal_power(float progress)`
  - `class apollo::DualDeckEngine` (`play_queue`, `enqueue_next`, `enqueue_last`, `remove_queue_item`, `toggle_play_pause`, `skip_next`, `skip_previous`, `seek_to`, `set_volume`, `set_playback_speed`, `set_sleep_timer`, `apply_eq_profile`, `snapshot_state()`)

- [ ] **Step 1: Write failing tests in `test_queue_and_engine.cpp`**

Tests to assert:
- `insert_next` on empty and mid-queue
- `remove_at` before/at/after `current_index`, empty queue returns `-1`, out-of-bounds is no-op (Review Focus)
- `equal_power` preserves `out^2 + in^2 == 1.0f` across `[0..1]`

- [ ] **Step 2: Build & run CTest to verify FAIL**

- [ ] **Step 3: Implement `queue_ops.cpp` and `dual_deck_engine.cpp` (supporting up to 32-bit/768 kHz PCM & DSD metadata + hardware output descriptor)**

- [ ] **Step 4: Build & run CTest to verify PASS**

- [ ] **Step 5: Commit**

```bash
git add apollo-v2/core
git commit -m "feat(v2-cpp): implement QueueOps and C++20 DualDeckEngine"
```

---

### Task 3: C++20 Online Sources, Synced Lyrics & LAN Mesh Surround (`online_sources.cpp`, `mesh_sync.cpp`, `rpc_bridge.cpp`)

**Files:**
- Create: `apollo-v2/core/include/apollo/online_sources.hpp`
- Create: `apollo-v2/core/include/apollo/mesh_sync.hpp`
- Create: `apollo-v2/core/include/apollo/rpc_bridge.hpp`
- Create: `apollo-v2/core/src/online_sources.cpp`
- Create: `apollo-v2/core/src/mesh_sync.cpp`
- Create: `apollo-v2/core/src/rpc_bridge.cpp`
- Test: `apollo-v2/core/tests/test_sources_and_mesh.cpp`
- Test: `apollo-v2/core/tests/test_rpc_contract.cpp`

**Interfaces:**
- Produces:
  - `apollo::needs_stream_resolution(const Track&) -> bool`
  - `apollo::parse_lrc(std::string_view) -> ParsedLyrics`
  - `class apollo::MeshSyncServer` (`start_host`, `join_host`, `stop`, `set_sync_offset`, `pass_monarchy_to`, `parse_mesh_target`)
  - `class apollo::RpcBridge` (`std::string handle_json_rpc(std::string_view request_json)`)

- [ ] **Step 1: Write failing tests for `needs_stream_resolution`, LRC parsing, `parse_mesh_target`, `pass_monarchy_to`, malformed Mesh packet isolation, and JSON-RPC round-trip contracts (Review Focus)**

- [ ] **Step 2: Build & run CTest to verify FAIL**

- [ ] **Step 3: Implement `online_sources.cpp`, `mesh_sync.cpp` (POSIX/Winsock TCP), and `rpc_bridge.cpp`**

- [ ] **Step 4: Build & run CTest to verify PASS**

- [ ] **Step 5: Commit**

```bash
git add apollo-v2/core
git commit -m "feat(v2-cpp): add C++20 online sources, LRC parser, LAN Mesh Surround + Monarch, and JSON-RPC bridge"
```

---

### Task 4: TypeScript + React 19 Core Shell, Now Playing, 5 Player Skins & 4-Card Audio Pipeline (`apollo-v2/web`)

**Files:**
- Create: `apollo-v2/web/package.json`
- Create: `apollo-v2/web/tsconfig.json`
- Create: `apollo-v2/web/vite.config.ts`
- Create: `apollo-v2/web/src/types/apollo.ts`
- Create: `apollo-v2/web/src/bridge/apolloBridge.ts`
- Create: `apollo-v2/web/src/store/useApolloStore.ts`
- Create: `apollo-v2/web/src/components/PlayerSkins.tsx`
- Create: `apollo-v2/web/src/components/AudioPipelineModal.tsx`
- Create: `apollo-v2/web/src/components/AmbientOledOverlay.tsx`
- Create: `apollo-v2/web/src/screens/NowPlayingOverlay.tsx`
- Test: `apollo-v2/web/src/__tests__/apolloStore.test.ts`

**Interfaces:**
- Consumes: C++20 JSON-RPC contract from Task 3 (`apolloBridge.invoke(...)`) with browser demo fallback
- Produces: Strictly typed `useApolloStore`, `NowPlayingOverlay` (Full-Bleed + 5 Skins + 5 Lyrics Styles + Blur + Floating Glass Queue + OLED Ambient), and 4-Card `AudioPipelineModal`.

- [ ] **Step 1: Scaffold Vite + React 19 + TypeScript + Tailwind CSS v4 + Vitest and write failing store & JSON-RPC contract tests**

- [ ] **Step 2: Run `npm --prefix apollo-v2/web test` to verify FAIL**

- [ ] **Step 3: Implement `types/apollo.ts`, `apolloBridge.ts`, `useApolloStore.ts`, `PlayerSkins.tsx`, `AudioPipelineModal.tsx`, `AmbientOledOverlay.tsx`, and `NowPlayingOverlay.tsx`**

- [ ] **Step 4: Run `npm --prefix apollo-v2/web test && npm --prefix apollo-v2/web run build` to verify PASS**

- [ ] **Step 5: Commit**

```bash
git add apollo-v2/web
git commit -m "feat(v2-ts): build TypeScript React 19 Now Playing, 5 Player Skins, and 4-Card Audio Pipeline"
```

---

### Task 5: TypeScript 3-Tab Spatial-3D Audio Lab, QR Sharing, Mesh Surround & Native C++ Shells (`apollo-v2/web`, `apollo-v2/shells`)

**Files:**
- Create: `apollo-v2/web/src/components/SpatialRotaryDial.tsx`
- Create: `apollo-v2/web/src/components/QrCodeModal.tsx`
- Create: `apollo-v2/web/src/screens/HomeScreen.tsx`
- Create: `apollo-v2/web/src/screens/ExploreScreen.tsx`
- Create: `apollo-v2/web/src/screens/LibraryScreen.tsx`
- Create: `apollo-v2/web/src/screens/SearchScreen.tsx`
- Create: `apollo-v2/web/src/screens/AudioLabScreen.tsx`
- Create: `apollo-v2/web/src/screens/SettingsScreen.tsx`
- Create: `apollo-v2/web/src/App.tsx`
- Create: `apollo-v2/shells/desktop/main.cpp`
- Create: `apollo-v2/shells/android/jni_bridge.cpp`
- Test: `apollo-v2/web/src/__tests__/audioLab.test.ts`

**Interfaces:**
- Consumes: `useApolloStore`, `NowPlayingOverlay`, `AudioPipelineModal`, `apollo::RpcBridge`
- Produces: Complete Apollo v2 TypeScript UI (3-Tab Audio Lab with non-skeuomorphic spatial-3D luminous rotary dials + haptics, scannable `My QR` + `Scan QR`, First-Launch Welcome Name Prompt, Mesh Surround + Monarch Control + Pass Monarchy, 4 App Icons, Lock Screen settings) + C++20 Desktop WebView & Android NDK JNI bridge.

- [ ] **Step 1: Write failing Vitest tests for 3-Tab Audio Lab, AutoEQ search filter, QR payload encoding, and Monarch transfer**

- [ ] **Step 2: Run `npm --prefix apollo-v2/web test` to verify FAIL**

- [ ] **Step 3: Implement `SpatialRotaryDial.tsx`, `QrCodeModal.tsx`, all screens, `App.tsx`, and C++20 `desktop/main.cpp` + `android/jni_bridge.cpp`**

- [ ] **Step 4: Run full C++20 CTest + TypeScript Vitest + Vite production build**

Run: `cmake --build apollo-v2/build && ctest --test-dir apollo-v2/build --output-on-failure && npm --prefix apollo-v2/web test && npm --prefix apollo-v2/web run build`
Expected: `100% tests passed` (C++20 CTest + TypeScript Vitest) and clean TypeScript production bundle.

- [ ] **Step 5: Commit**

```bash
git add apollo-v2
git commit -m "feat(v2): complete TypeScript 3-tab Spatial-3D Audio Lab, QR sharing, Mesh Monarch UI, and C++20 shells"
```
