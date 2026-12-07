# Family Travel Planner (`家族お出かけ・旅行プランナー`)

[![Keep Android Open](https://img.shields.io/badge/Keep_Android_Open-keepandroidopen.org-10B981?style=for-the-badge&logo=android&logoColor=white)](https://keepandroidopen.org)
[![Latest Release](https://img.shields.io/github/v/release/chi20253032/travel-planner?style=for-the-badge&label=GitHub%20Releases&color=4F46E5)](https://github.com/chi20253032/travel-planner/releases/latest)
[![Android CI](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml)
[![Windows CI](https://github.com/chi20253032/travel-planner/actions/workflows/windows-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/windows-ci.yml)

A modern, family-first **Android & Windows Desktop** travel planning suite—bringing itinerary design, live trip readiness analytics, split-expense settlement, printable travel booklets ("Shiori"), multi-turn Gemini AI assistance, bidirectional Wi-Fi LAN sync, and Shizuku power tools together in one cohesive ecosystem.

- **Latest Signed Android APK**: [`travel-planner.apk` on GitHub Releases (`v6.3.0`)](https://github.com/chi20253032/travel-planner/releases/latest)
- **Latest Windows Installer**: [`FamilyTravelPlanner-Setup.exe` & Portable ZIP on GitHub Releases (`v6.3.0`)](https://github.com/chi20253032/travel-planner/releases/latest)
- **Platforms**: Android 13–16 QPR2 (`minSdk 33`, `targetSdk 36`) & Windows 10/11 64-bit (standalone installer with bundled runtime)
- **Open Distribution**: Proud supporter of [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org)

---

## Keep Android Open

> **Android must remain an open platform where device owners are free to install software of their choice.**
>
> Supporting independent APK sideloading, GitHub Releases, Obtainium, and Shizuku workflows via [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org). `#KeepAndroidOpen`

---

## What's New in v6.3.0

### Unified Kotlin & Compose Multiplatform (`v6.3.0`, `versionCode = 12`)
- **Identical UI & Feature Parity on Android and Windows Desktop**: Replaced the legacy Swing desktop frontend with a shared `:shared` (`commonMain`, `androidMain`, `desktopMain`) + `:desktopApp` Compose Multiplatform architecture—running the exact same Material 3 Expressive (`MotionScheme.expressive()`) + custom Liquid Glass UI kit, screens, dialogs, mini-games, and multi-language packs on both phone and PC.
- **Full Material 3 Expressive + Liquid Glass Refactor**: Standardized every screen, modal, and setup wizard across Android and Desktop on `FamilyTravelExpressiveTheme`, `AuroraFlowBackground`, `LiquidGlassCard`, and expressive controls.
- **CMP Windows Installer & Setup Wizard**: Rebuilt the Windows Setup/Uninstall wizard in Compose Multiplatform with 9-language switching, theme customization, per-user installation, and bundled runtime via `jpackage` + single-file SFX `.exe`.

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

### Android (Kotlin + Jetpack Compose)
- **Requirements**: JDK 21, Android SDK (`platforms;android-36.1`, `build-tools;36.1.0`), Gradle 9.3.1, Firebase `app/google-services.json`.
- **Commands** *(use `gradle`, not `./gradlew`)*:
  ```bash
  gradle :app:assembleDebug
  gradle :app:testDebugUnitTest --tests "com.example.CoreFoundationUnitTest" --tests "com.example.ShioriPureUnitTest"
  ```

### Windows Desktop (`/desktopApp`, Kotlin / Compose Multiplatform + JDK 21)
- **Linux / CI test & CMP UberJar build**:
  ```bash
  gradle --no-daemon :shared:desktopTest :desktopApp:test :desktopApp:packageUberJarForCurrentOS
  bash desktop/scripts/build-jar.sh
  ```
- **Windows standalone `.exe` Installer build** *(requires JDK 21 + Gradle 9.3.1 + built-in Windows .NET 4 `csc.exe`, zero Inno Setup required)*:
  ```powershell
  .\desktop\scripts\build-windows-installer.ps1 -Version "6.3.0"
  ```
  Outputs `dist\FamilyTravelPlanner-Setup.exe`, `dist\FamilyTravelPlanner-Windows-Portable.zip`, and `.sha256` checksums.

### GitHub Actions Workflows
- **`android-ci.yml`**: Builds Android debug APK and runs JVM unit tests on every push/PR to `main`.
- **`windows-ci.yml`**: Generates the desktop icon, runs `:shared:desktopTest`, `:desktopApp:test`, `--smoke-test`, and packages `FamilyTravelPlanner-Setup.exe` & Portable ZIP on `windows-latest`.
- **`android-release.yml`**: Multi-platform release pipeline building and attaching both **Android (`travel-planner.apk`)** and **Windows (`FamilyTravelPlanner-Setup.exe` & Portable ZIP)** artifacts + SHA-256 checksums to GitHub Releases.

---

## License

No explicit open-source license is currently specified for this repository. Until a license file is added, please do not redistribute, modify, or use the source code commercially without explicit permission from the repository owner.
