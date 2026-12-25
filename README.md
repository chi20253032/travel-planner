# Family Travel Planner (`家族お出かけ・旅行プランナー`)

[![Keep Android Open](https://img.shields.io/badge/Keep_Android_Open-keepandroidopen.org-10B981?style=for-the-badge&logo=android&logoColor=white)](https://keepandroidopen.org)
[![Latest Release](https://img.shields.io/github/v/release/chi20253032/travel-planner?style=for-the-badge&label=GitHub%20Releases&color=4F46E5)](https://github.com/chi20253032/travel-planner/releases/latest)
[![Android CI](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml)
[![Windows CI](https://github.com/chi20253032/travel-planner/actions/workflows/windows-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/windows-ci.yml)

A modern, family-first **Android & Windows Desktop** travel planning suite—bringing itinerary design, live trip readiness analytics, split-expense settlement, printable travel booklets ("Shiori"), multi-turn Gemini AI assistance, bidirectional Wi-Fi LAN sync, and Shizuku power tools together in one cohesive ecosystem.

- **Latest Signed Android APK**: [`travel-planner.apk` on GitHub Releases](https://github.com/chi20253032/travel-planner/releases/latest)
- **Latest Windows Installer**: [`FamilyTravelPlanner-Setup.exe` & Portable ZIP on GitHub Releases](https://github.com/chi20253032/travel-planner/releases/latest)
- **Platforms**: Android 13–17 (`minSdk 33`, `targetSdk 37`) & Windows 10/11 64-bit (standalone installer with bundled runtime)
- **Open Distribution**: Proud supporter of [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org)

---

## Keep Android Open

> **Android must remain an open platform where device owners are free to install software of their choice.**
>
> Supporting independent APK sideloading, GitHub Releases, Obtainium, and Shizuku workflows via [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org). `#KeepAndroidOpen`

---

## What's New in v14.0.0

### Major Cross-Platform Feature Release (`v14.0.0`, `versionCode = 14`)
- **AI Streaming, Failover & Structured Planning**: Upgraded Gemini concierge to `gemini-helium` (default, switchable back to `gemini-4-hydrogen`) with automatic Helium/Hydrogen transient failover streaming, transparent error/retry banners, structured JSON itinerary generation, multimodal receipt OCR, and sandboxed AI plan script execution & verification.
- **Drag-Reorder Itinerary, Delay Shift & Route Map**: Added long-press drag reorder, arrow controls, `+15m`/`+30m` delay shifting, interactive OSM zoom/pan map with ordered route overlay, and POI quick-add.
- **Live Family Check-Ins, Notifications & 3-Way Merge**: Real-time family check-in statuses (`Safe`, `Moving`, `Resting`, `Arrived`, `Need Help`), live alerts feed + native Android/Tray alerts, and non-destructive 3-way conflict merge.
- **PC Desktop Pro Suite**: Detachable multi-window Mode (Route Map, Shiori Preview, Family Chat), SystemTray menu & notifications, AWT file drag-and-drop (`.json`/`.ics`/images), and native HTML/ICS/JSON dialogs.

---

## Installation

### Windows Desktop (`.exe` Installer or Portable)
1. Download **`FamilyTravelPlanner-Setup.exe`** from [GitHub Releases](https://github.com/chi20253032/travel-planner/releases/latest) (no external Java installation required—runtime bundled inside).
2. Run our custom **Liquid Glass × M3 Expressive** Setup wizard (supports 9 languages, 7 color themes, Light/Dark preview, live progress ring, per-user install without UAC, and matching Liquid Glass uninstaller in Windows Installed Apps).
3. Or extract **`FamilyTravelPlanner-Windows-Portable.zip`** anywhere and launch `FamilyTravelPlanner.exe`.

### Android (`.apk`, Obtainium, or Shizuku)
1. Download **`travel-planner.apk`** from [GitHub Releases](https://github.com/chi20253032/travel-planner/releases/latest).
2. Optionally verify integrity against `travel-planner.apk.sha256` (`sha256sum -c travel-planner.apk.sha256`).
3. Or add `https://github.com/chi20253032/travel-planner` to **Obtainium**, or update directly inside **Tools / Settings -> Shizuku Power Suite**.

---

## Development & Local Build

### Checks
```bash
scripts/check.sh            # all tests of Android and the desktop, and the release build
scripts/check.sh tests      # only the tests
scripts/check-updates.py    # libraries, plugins and Gradle versions that have a newer stable release
```

### Android (Kotlin + Jetpack Compose)
- **Requirements**: JDK 25, Android SDK (`platforms;android-37.2`, `build-tools;37.0.0`), Gradle 9.9.4, Firebase `app/google-services.json`.
- **Commands** *(use `gradle`, not `./gradlew`)*:
  ```bash
  gradle :app:assembleDebug
  gradle :app:testDebugUnitTest --tests "com.example.CoreFoundationUnitTest" --tests "com.example.ShioriPureUnitTest"
  ```

### Windows Desktop (`/desktopApp`, Kotlin / Compose Multiplatform + JDK 25)
- **Linux / CI test & CMP UberJar build**:
  ```bash
  gradle --no-daemon :shared:desktopTest :desktopApp:test :desktopApp:packageUberJarForCurrentOS
  bash desktop/scripts/build-jar.sh
  ```
- **Windows standalone `.exe` Installer build** *(requires JDK 25 + Gradle 9.9.4 + built-in Windows .NET 4 `csc.exe`, zero Inno Setup required)*:
  ```powershell
  .\desktop\scripts\build-windows-installer.ps1 -Version "19.0.0"
  ```
  Outputs `dist\FamilyTravelPlanner-Setup.exe`, `dist\FamilyTravelPlanner-Windows-Portable.zip`, and `.sha256` checksums.

### GitHub Actions Workflows
- **`android-ci.yml`**: Builds Android debug APK and runs JVM unit tests on every push/PR to `main`.
- **`windows-ci.yml`**: Generates the desktop icon, runs `:shared:desktopTest`, `:desktopApp:test`, `--smoke-test`, and packages `FamilyTravelPlanner-Setup.exe` & Portable ZIP on `windows-latest`.
- **`android-release.yml`**: Multi-platform release pipeline building and attaching both **Android (`travel-planner.apk`)** and **Windows (`FamilyTravelPlanner-Setup.exe` & Portable ZIP)** artifacts + SHA-256 checksums to GitHub Releases.

---

## License

No explicit open-source license is currently specified for this repository. Until a license file is added, please do not redistribute, modify, or use the source code commercially without explicit permission from the repository owner.

## Open-source notices

- The Liquid Glass style uses [AndroidLiquidGlass (backdrop)](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant, licensed under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).
