<div align="center">

<img src="assets/euphonia-banner.svg" alt="Euphonia Banner" width="100%" />

<h1>Euphonia</h1>

**Simple Android YouTube Music client with Material UI, Liquid Glass, Bit-Perfect playback, Automix, Lossless addons & advanced audiophile features.**

<br/>

<p align="center">
  <a href="https://github.com/nur12islam/Euphonia/releases/download/latest-build/Euphonia.apk">
    <img src="https://img.shields.io/badge/Download-Euphonia%20APK-C9FB00?style=for-the-badge&logo=android&logoColor=0B1220" alt="Download Euphonia APK" height="48" />
  </a>
  &nbsp;
  <a href="https://github.com/nur12islam/Euphonia/releases/download/latest-build/Euphonia-vivo.apk">
    <img src="https://img.shields.io/badge/Download-vivo%20APK%20(OriginOS)-00A3E0?style=for-the-badge&logo=vivo&logoColor=FFFFFF" alt="Download vivo APK" height="48" />
  </a>
  &nbsp;
  <a href="https://github.com/nur12islam/Euphonia/releases">
    <img src="https://img.shields.io/badge/All%20Releases-GitHub-181717?style=for-the-badge&logo=github" alt="All releases" height="48" />
  </a>
</p>

<p align="center">
  <a href="https://github.com/nur12islam/Euphonia/actions/workflows/build.yml">
    <img src="https://github.com/nur12islam/Euphonia/actions/workflows/build.yml/badge.svg" alt="Build APK" />
  </a>
</p>

<p align="center">
  <a href="https://trendshift.io/repositories/197973?utm_source=trendshift-badge&amp;utm_medium=badge&amp;utm_campaign=badge-trendshift-197973" target="_blank" rel="noopener noreferrer">
    <img src="https://trendshift.io/api/badge/trendshift/repositories/197973/daily?language=Kotlin" alt="nur12islam%2FEuphonia | Trendshift" width="250" height="55" />
  </a>
  &nbsp;
  <a href="https://trendshift.io/repositories/197973?utm_source=trendshift-badge&amp;utm_medium=badge&amp;utm_campaign=badge-trendshift-197973" target="_blank" rel="noopener noreferrer">
    <img src="https://trendshift.io/api/badge/trendshift/repositories/197973/weekly?language=Kotlin" alt="nur12islam%2FEuphonia | Trendshift" width="250" height="55" />
  </a>
  &nbsp;
  <a href="https://fmhy.net/mobile#youtube-music" target="_blank" rel="noopener noreferrer">
    <img src="https://cdn.jsdelivr.net/gh/JMcrafter26/badges@main/src/assets/available/fmhy/cozy.svg" alt="nur12islam%2FEuphonia | FMHY" height="55" />
  </a>
</p>
</div>

---




## Overview

Euphonia is a fast, native YouTube Music client for Android that looks great and sounds even better. Built with Material 3 Expressive and Liquid Glass UI, it gives you a clean, fluid design that adapts to your music.

For audio lovers, Euphonia packs Bit-Perfect USB DAC output, Lossless FLAC addon support, AutoEQ headphone presets with parametric EQ, smooth Automix transitions, Spotify Canvas & integration, and real-time synced lyrics, all in a lightweight app.

---


## Features

<table>
  <tr>
    <td width="50%" valign="top">

#### Playback
- Stream any track or video from YouTube Music
- Background playback with lockscreen & Android Auto controls
- High-res audio downloads with embedded tags & `.lrc` lyrics
- Download & cache for offline listening
- Skip silence & sleep timer

</td>
    <td width="50%" valign="top">

#### Audio
- Bit-Perfect USB DAC output (direct hardware bypass)
- Lossless FLAC addon support (up to 24-bit Hi-Res)
- 15-band Parametric Equalizer & AutoEQ headphone presets
- Smart Automix transitions & smooth crossfade
- Audio normalization (ReplayGain / LUFS)
- Real-time tempo & pitch control

</td>
  </tr>
  <tr>
    <td width="50%" valign="top">

#### Lyrics & Discovery
- Live millisecond-synchronized lyrics (LRCLIB)
- Lyrics romanization for non-Latin scripts (Japanese, Korean, etc.)
- Multi-language lyrics translation
- Spotify Canvas & animated video backgrounds (Apple Music & Tidal)
- Personalized quick picks, mood radios & genre discovery
- Search songs, albums, artists, videos, and playlists

</td>
    <td width="50%" valign="top">

#### Library & Account
- Full library management & offline cached library
- Spotify Integration (Account login, Liked Songs sync & deep links)
- Import public playlists from Spotify & Apple Music
- YouTube Music account login & bidirectional sync
- Local & cloud playlists with custom reordering
- Custom audio tag editing & cover art selection

</td>
  </tr>
  <tr>
    <td width="50%" valign="top">

#### Social
- Listen together with friends in real-time
- Built-in Last.fm scrobbler with background tracking
- Safe Discord Rich Presence with live album art
- Export and share lyrics as aesthetic quote cards

</td>
    <td width="50%" valign="top">

#### Interface
- Material 3 Expressive & Liquid Glass UI
- Real-time backdrop refraction shaders
- Dynamic Monet theming + 19 preset color palettes
- Light, Dark, Pure Black (AMOLED), and Dynamic modes
- Interactive home screen widgets & fluid tactile haptics

</td>
  </tr>
</table>

---



## Getting Started

### Installation

**Current stable:** [v5.4.1](https://github.com/nur12islam/Euphonia/releases/tag/v5.4.1) · versionCode 36 · Android 10+ (API 29+)

| Channel | Source | Notes |
|:---|:---|:---|
| **Stable Release** | [v5.4.1](https://github.com/nur12islam/Euphonia/releases/tag/v5.4.1) | Signed universal APK • Android 10+ (API 29+) |
| **Latest Development** | [Euphonia.apk](https://github.com/nur12islam/Euphonia/releases/download/latest-build/Euphonia.apk) | Automated signed build • Android 10+ (API 29+) |
| **vivo / iQOO (OriginOS)** | [Euphonia-vivo.apk](https://github.com/nur12islam/Euphonia/releases/download/latest-build/Euphonia-vivo.apk) | `com.tencent.qqmusic` package for Origin Island music card; installs separately, cannot coexist with real QQ Music |
| **All Releases** | [GitHub Releases](https://github.com/nur12islam/Euphonia/releases) • [SHA256SUMS](https://github.com/nur12islam/Euphonia/releases/download/latest-build/SHA256SUMS.txt) | Stable & development builds |
| **Build from Source** | [Instructions](#building-from-source) | JDK 17 + Android SDK 37 + NDK |

> [!NOTE]
> The **Latest Development** link always points to the newest automated build from `main`. A legacy Android 7+ (API 24+) APK can be built with `./gradlew assembleDebug -PminSdk=24`.
>
> **vivo / iQOO Build:** OriginOS only shows its media card and Origin Island for packages on vivo's own allowlist. The vivo build uses `com.tencent.qqmusic` so it installs beside the standard app with its own data. It cannot coexist with the real QQ Music app.

> [!IMPORTANT]
> **Installing outside Google Play.** Euphonia is distributed directly from GitHub, so Android and Play Protect show a warning before installing any sideloaded APK. That prompt is expected for every app installed outside the Play Store and does not mean the APK was modified. Release builds are signed, non-debuggable, and request no accessibility, SMS, or device-admin access. If your device shows **Unsafe app blocked**, tap **More details → Install anyway**; if Play Protect offers a scan, allow the scan and then install.
>
> **Verify your download.** Compare the APK hash with the release's `SHA256SUMS.txt` ([latest](https://github.com/nur12islam/Euphonia/releases/latest/download/SHA256SUMS.txt)) using `certutil -hashfile Euphonia.apk SHA256` on Windows or `sha256sum Euphonia.apk` on Linux/macOS. Every release is signed with the project certificate `1c056e0a73684e103c0e747549d1efce105c52140dd1436b89293cfc8ac3de59` (SHA-256).

### Quick Setup

1. Install the APK on your Android device.
2. *(Optional)* Navigate to **Settings → Audio** to configure:
   - **Bit-Perfect Output:** Enable exclusive USB DAC mode for bit-perfect audio.
   - **AutoEQ Presets:** Search for your headphones/IEMs to apply calibrated parametric EQ curves.
   - **Lossless Addons:** Enable the modular addon service for 24-bit Hi-Res FLAC playback.
3. Start streaming music, listening to customized radios, and enjoying synced lyrics!

---

## Building from Source

### Prerequisites
- **JDK:** OpenJDK 17 or higher
- **Android SDK:** API 37 (compileSdk) with CMake and the Android NDK installed for the native audio engine and USB driver

### Build Instructions

```bash
# Clone the repository
git clone https://github.com/nur12islam/Euphonia.git
cd Euphonia

# Build a debug APK (no signing setup required). For a legacy Android 7+ APK,
# append -PminSdk=24.
./gradlew assembleDebug

# The generated APK will be at:
# app/build/outputs/apk/debug/app-debug.apk

# A signed release build needs SIGNING_KEY (base64-encoded keystore) plus
# RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS and RELEASE_KEY_PASSWORD.
./gradlew assembleRelease
```

> [!TIP]
> For local development, install directly to a connected device with `./gradlew installDebug`.

---

## Acknowledgements

Euphonia is made possible thanks to these open-source projects:

- **[Metrolist](https://github.com/MetrolistGroup/Metrolist)** — InnerTubeX & stream resolving
- **[SimpMusic](https://github.com/maxrave-dev/SimpMusic)** — Canvas extraction & Liquid Glass inspiration
- **[InnerTune](https://github.com/z-huang/InnerTune)** — InnerTube extraction architecture
- **[Decent USB Audio Driver](https://github.com/silva96/decent-usb-audio-driver)** — Bit-perfect direct USB DAC audio engine
- **[AutoEQ](https://github.com/jaakkopasanen/AutoEq)** — Headphone & IEM frequency-response calibration targets
- **[NewPipe](https://github.com/TeamNewPipe/NewPipeExtractor)** — Stream extraction & media URL resolving
- **[SponsorBlock](https://sponsor.ajay.app/)** — Video segment detection for music video intro skit synchronization
- **[LRCLIB](https://lrclib.net/)** — Real-time millisecond-synchronized lyrics database
- **[Kyant](https://github.com/kyant0)** — Jetpack Compose backdrop refraction & shape shaders

---




## Disclaimer

Euphonia is an open-source, non-commercial application developed strictly for educational and research purposes.

- **No Affiliation:** This project is not affiliated with, funded, authorized, endorsed by, or in any way associated with Google LLC, YouTube, YouTube Music, Spotify, Apple Inc., Last.fm, or any of their subsidiaries.
- **Content Delivery:** Euphonia does not host, store on private servers, or distribute copyrighted media. All playback streams and metadata are resolved directly from public endpoints.
- **Trademarks:** All product names, logos, trademarks, and registered trademarks belong to their respective owners.
