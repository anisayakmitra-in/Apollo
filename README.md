<div align="center">
  <img src="assets/apollo_icon.png" alt="Apollo Icon" width="144" />

  # Apollo

  **Precision cross-platform music player and audio studio for Android, Windows, and Linux.**

  [![License](https://img.shields.io/badge/License-Apache_2.0-F5A623.svg?style=for-the-badge)](LICENSE)
  [![Version](https://img.shields.io/badge/Version-v0.0.7-111118.svg?style=for-the-badge)](https://github.com/anisayakmitra-in/Apollo/releases)
  [![Kotlin](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF.svg?style=for-the-badge&logo=kotlin)](#architecture)
</div>

---

## Overview

**Apollo** is an open-source, high-precision music player engineered in **100% Kotlin** using Kotlin Multiplatform and Compose Multiplatform. It pairs platform-native audio playback engines with a shared Float32 digital signal processing (DSP) pipeline and an adaptive interface tailored specifically for **Android, Windows, and Linux**.

---

## Key Capabilities

### Audio Engine & Precision DSP
- **Dual-Deck Playback & Equal-Power Crossfade:** Seamless `sin`/`cos` equal-power transitions (`0–12 s`) with automatic gapless preservation for consecutive album tracks.
- **15-Band ISO Graphic & Arbitrary Parametric EQ:** Built on a zero-allocation Float32 Cytomic trapezoidal State-Variable Filter (SVF) engine supporting up to 32 bands (`Peaking`, `Low Shelf`, `High Shelf`, `Low Pass`, `High Pass`), adjustable Q factor, preamp, Mid/Side **Stereo Width (`0%–200%`)**, **L/R Balance**, **ReplayGain**, and a transparent **Soft-Knee Peak Limiter**.
- **Verified Bit-Exact Bypass:** When DSP stages are neutral, raw PCM passes through byte-identically without floating-point conversion.
- **Per-Device Output Profiles:** Automatically detects output hardware (speaker, wired headset, Bluetooth A2DP/LE, USB DAC, desktop mixers) and restores the saved EQ profile for each device.
- **Developer Audio & Codec Controls:** Granular selection for preferred playback codec (`Auto`, `FLAC`, `ALAC`, `WAV`, `Opus`, `AAC`, `MP3`, `Bluetooth Hi-Res LDAC`), target sample rate (`Native`, `44.1`, `48`, `96`, `192 kHz`), and audio pipeline mode.
- **Live Audio Pipeline Inspector:** Real-time signal-path breakdown from track container and decoder through DSP to the active output device.
- **Universal EQ Preset Sharing:** Export and import presets via compact **Apollo Share Codes** (`apollo://eq/...`), standard **Parametric JSON**, and **AutoEQ / Squiglink** text files, plus a built-in AutoEQ headphone bank.

### Built-In Audio Converter
- **Ad-Free Local Conversion:** Convert tracks directly between **FLAC**, **WAV** (16-bit / 24-bit PCM), **MP3**, **M4A**, and **Opus** at selectable bitrates (`128 / 192 / 320 kbps` or lossless) and play converted output immediately.

### Unified Multi-Source Library
- **Priority Source Waterfall:** Configure and reorder sources—local device storage, **SMB2/3 NAS & Windows shares**, **WebDAV**, **OpenSubsonic / Navidrome**, **YouTube Music (Innertube)**, opt-in **JioSaavn**, and custom **HTTP JSON addons**.
- **Lossless Stream Matching:** Configurable **Track Length Tolerance (`1s–15s`)** automatically upgrades lossy tracks when a higher-priority lossless match is available.
- **Smart Mixes & Synced Lyrics:** Dynamic rule-based mixes (*Solar Favorites*, *Hi-Res & Lossless*, *Heavy Rotation*, *Recently Added*, *Unplayed Gems*) alongside word- and line-synced lyrics (embedded tags + LRCLIB with offline SQLite caching).

### Adaptive Interface & Switchable Themes
- **Platform-Adaptive Layout:** Automatically adapts between a single-hand mobile layout (morphing translucent navigation bar, floating circular progress orb, swipe-to-skip mini-player, full-bleed Now Playing) and a desktop layout (sidebar navigation, persistent bottom dock, docked Lyrics/Queue inspector, keyboard shortcuts).
- **Live Appearance Engine:** Switch instantly between **Obsidian Glass**, **Dot Matrix**, and **Material Dynamic** visual themes.

---

## Architecture

| Module | Responsibility |
| :--- | :--- |
| `:shared:core` | Domain models, Float32 `DspChain` (15-band & arbitrary Parametric SVF, Stereo Width, Balance, Limiter), `EqPresetCodec`, `CrossfadeMath`, `LrcParser` |
| `:shared:data` | Room KMP (`BundledSQLiteDriver`), `SourceResolver`, local scanners, `SmbMusicSource`, `WebDavMusicSource`, `SubsonicMusicSource`, `YouTubeMusicSource`, `AudioConverter`, `SmartMixEngine`, `LyricsRepository` |
| `:shared:ui` | Compose Multiplatform adaptive shell, Appearance Engine (`Obsidian Glass` / `Dot Matrix` / `Material Dynamic`), `AudioPipelineModal`, `SourcesScreen`, `EqualizerScreen`, `SyncedLyricsPanel` |
| `:androidApp` | Native Android Media3 dual-deck `ExoPlayer`, `PrecisionAudioProcessor`, `ApolloPlaybackService` (`MediaLibraryService`), `AudioDeviceCallback` routing |
| `:desktopApp` | Native Windows & Linux JVM dual-deck PCM playback engine, mixer device routing, `.msi`/`.exe`/`.deb`/`.AppImage` packaging |

---

## Building from Source

### Prerequisites
- **JDK 21** (JVM 17 bytecode target)
- **Android SDK 35** (for `:androidApp`)
- Optional: `ffmpeg` on `PATH` for compressed transcoding in the Audio Converter

### Commands

```bash
# Run shared KMP unit tests (DSP, presets, lyrics, source resolver, converter)
./gradlew :shared:core:jvmTest :shared:data:jvmTest

# Build Android debug APK
./gradlew :androidApp:assembleDebug

# Run Desktop app on Windows or Linux
./gradlew :desktopApp:run

# Package native installers
./gradlew :desktopApp:packageMsi   # Windows
./gradlew :desktopApp:packageDeb   # Linux
```

---

## License

Copyright 2027 Apollo Contributors. Licensed under the [Apache License 2.0](LICENSE).
