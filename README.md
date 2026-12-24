# PrivaXI

A lightweight, login-free Android browser built with Kotlin, Jetpack Compose, and Android WebView.

## Features

- **Manual URL Bar**: Edit, paste, or enter any URL (`http://` / `https://`) or search query directly.
- **Local Bookmarks**: Star the current page or manually add/manage bookmarks stored locally on the device.
- **No Login Required**: 100% local, zero accounts, zero cloud sync.
- **Redirect Lock Toggle (防跳 / 锁定域名)**:
  - Default **OFF**; toggle manually from the top bar at any time.
  - When enabled, locks navigation to the current site's main domain (e.g. `a.com` and `*.a.com`), blocking cross-domain ad redirects, `target="_blank"` / `window.open()` ad popups, and external app deep links (`intent://`, `market://`, etc.) while keeping embedded video players working.
- **Fullscreen Video Playback**: Full HTML5 `<video>` fullscreen support with immersive system bars hiding, landscape orientation lock, keep-screen-on, and back-button exit.

## Build

Open the project in Android Studio or run:

```powershell
.\gradlew.bat assembleDebug
```

The debug APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.
