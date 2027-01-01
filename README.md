<div align="center">
  <img src="assets/apollo_icon.png" alt="Apollo Icon" width="140" />

  # Apollo

  **Zero-tradeoff, self-adapting music player for Android, Windows, and Linux.**

  [![License](https://img.shields.io/badge/License-Apache_2.0-F5A623.svg?style=for-the-badge)](LICENSE)
  [![Version](https://img.shields.io/badge/Version-v0.0.1-111118.svg?style=for-the-badge)](#)
  [![Kotlin](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF.svg?style=for-the-badge&logo=kotlin)](#)
</div>

---

## Architecture & Highlights

Built from scratch in **100% Kotlin** (Kotlin Multiplatform + Compose Multiplatform) with **zero macOS/iOS compromises** and **no monolithic god files**:

- **Self-Adapting UI (`:shared:ui`):**
  - **Android (Compact / Touch):** Floating Liquid Glass bottom bar, Spotify-style swipe-to-skip mini-player, full-bleed artwork-tinted Now Playing sheet, Apple Music–style **Pins** & synced lyrics.
  - **Windows & Linux (Expanded / Desktop):** Translucent left sidebar, persistent bottom player dock with volume/scrubber, docked right-hand **Synced Lyrics / Up Next** inspector, and keyboard shortcuts (`Space`, `Ctrl+←/→`, `Ctrl+K`).
- **Zero-Tradeoff Native Audio (`:shared:core`, `:androidApp`, `:desktopApp`):**
  - Shared Float32 **`DspChain`** (10-band Cytomic SVF parametric EQ, ReplayGain, soft-knee peak limiter, equal-power `sin`/`cos` crossfade) with **true bit-exact bypass** when DSP is off.
  - **Android:** Dual-deck Media3 `ExoPlayer` + `PrecisionAudioProcessor` + `MediaLibraryService` + Poweramp-style per-device `AudioDeviceCallback` EQ auto-switching.
  - **Windows & Linux:** Native JVM dual-deck PCM engine (WAV/FLAC/MP3/AIFF) feeding the exact same Float32 `DspChain` + hardware mixer device routing.
- **Unified Library (`:shared:data`):**
  - Room KMP (`BundledSQLiteDriver`) shared across Android, Windows, and Linux.
  - Symfonium-style pluggable `MusicSource` abstraction (`AndroidLocalMediaSource` + `DesktopLocalMediaSource` on Day 1) + dynamic **Smart Mixes** + offline-cached **LRCLIB & embedded synced lyrics**.

## Modules

| Module | Responsibility |
| :--- | :--- |
| `:shared:core` | Domain models, Float32 `DspChain`, 10-band SVF EQ, `CrossfadeMath`, `LrcParser` |
| `:shared:data` | Room KMP database, `MusicSource` registry, local scanners, `SmartMixEngine`, `LyricsRepository` |
| `:shared:ui` | Self-adapting Compose Multiplatform UI, `FluidMeshBackdrop`, screens & controller |
| `:androidApp` | Native Android app (Media3 dual-deck engine, `MediaLibraryService`, per-device EQ) |
| `:desktopApp` | Native Windows & Linux Desktop app (JVM PCM engine, `.msi`/`.exe`/`.deb`/`.AppImage`) |

## Build & Verify

```bash
# Run shared KMP unit tests (DSP, bit-exact bypass, LRC parser, Smart Mixes)
./gradlew :shared:core:jvmTest :shared:data:jvmTest

# Build Android debug APK
./gradlew :androidApp:assembleDebug

# Run Desktop app on Windows or Linux
./gradlew :desktopApp:run
```

## License

Licensed under the [Apache License 2.0](LICENSE).
