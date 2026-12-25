<p align="center">
  <strong>English</strong> | <a href="./README.zh-CN.md">简体中文</a>
</p>

# PrivaXI

A lightweight (~1.3 MB), login-free Android browser built with Kotlin, Jetpack Compose, and Android WebView — designed for distraction-free browsing, anti-redirect protection, and fullscreen video playback.

## Download

Download the latest signed APK directly from the [GitHub Releases](https://github.com/Kxi723/locksite-browser/releases) page and install it on your Android device (Android 7.0+).

## Features

- **Compact URL Bar & Expanded Editor**: Shortened top URL display bar with Back/Forward navigation; tap the URL bar to open a full-width multi-line URL editor for easy reading, pasting, or searching.
- **Redirect Lock Toggle (Domain Lock)**:
  - Located in the bottom bar and **OFF** by default.
  - When enabled, locks navigation to the current site's main domain (e.g., `a.com` and `*.a.com`), blocking cross-domain ad redirects, `target="_blank"` / `window.open()` popups, external app deep links (`intent://`, `market://`, etc.), and unauthorized cross-domain downloads — while keeping embedded video players working.
- **Local Bookmarks (No Login Required)**: 100% local on-device storage with zero accounts or cloud sync. Star the current page from the bottom bar, or open the Bookmarks drawer from the top-right to manage and manually add URLs.
- **Fullscreen Video Playback**: Full HTML5 `<video>` fullscreen support with immersive system bars hiding, automatic landscape orientation, keep-screen-on, and back-button exit.
- **Safe File Downloads**: Integrated with Android's system `DownloadManager` with a confirmation dialog before downloading (showing filename, size, and source URL) to prevent silent ad APK downloads.
- **Edge-to-Edge Dark UI**: Seamless dark theme (`#111621` & `#4E6FA3`) that blends cleanly with the system status and navigation bars.

## Build from Source

<details>
<summary>For developers who want to compile the APK locally</summary>

1. Open the project in **Android Studio**, or run via Gradle Wrapper:

```powershell
# Debug APK
.\gradlew.bat assembleDebug

# Signed Release APK (requires local keystore.properties)
.\gradlew.bat assembleRelease
```

2. Outputs:
   - Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
   - Release APK: `app/build/outputs/apk/release/app-release.apk`

</details>
