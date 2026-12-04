# Family Travel Planner (`家族お出かけ・旅行プランナー`)

[![Keep Android Open](https://img.shields.io/badge/Keep_Android_Open-keepandroidopen.org-10B981?style=for-the-badge&logo=android&logoColor=white)](https://keepandroidopen.org)
[![Latest Release](https://img.shields.io/github/v/release/chi20253032/travel-planner?style=for-the-badge&label=GitHub%20Releases&color=4F46E5)](https://github.com/chi20253032/travel-planner/releases/latest)
[![Android CI](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml)
[![Windows CI](https://github.com/chi20253032/travel-planner/actions/workflows/windows-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/windows-ci.yml)

A modern, family-first **Android & Windows Desktop** travel planning suite—bringing itinerary design, live trip readiness analytics, split-expense settlement, printable travel booklets ("Shiori"), multi-turn Gemini AI assistance, bidirectional Wi-Fi LAN sync, and Shizuku power tools together in one cohesive ecosystem.

- **Latest Signed Android APK**: [`travel-planner.apk` on GitHub Releases (`v6.1.0`)](https://github.com/chi20253032/travel-planner/releases/latest)
- **Latest Windows Installer**: [`FamilyTravelPlanner-Setup.exe` & Portable ZIP on GitHub Releases (`v6.1.0`)](https://github.com/chi20253032/travel-planner/releases/latest)
- **Platforms**: Android 13–16 QPR2 (`minSdk 33`, `targetSdk 36`) & Windows 10/11 64-bit (standalone installer with bundled runtime)
- **Open Distribution**: Proud supporter of [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org)

---

## Keep Android Open

> **Android must remain an open platform where device owners are free to install software of their choice.**
>
> Supporting independent APK sideloading, GitHub Releases, Obtainium, and Shizuku workflows via [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org). `#KeepAndroidOpen`

---

## What's New in v6.1.0

### Android v6.1.0 (`versionCode = 9`) — Reliability, UI & Shizuku Upgrades
- **Shizuku 1-Tap Full Tune-Up**: Combines Runtime Permission Grant + Doze Battery Whitelist + Standby Bucket Active Pin + ART `speed-profile` Compilation in a single button inside `ShizukuUiKit`, while preserving active UI language across Shizuku binder listeners.
- **Pre-Download Storage Safety & Localized Updater**: Verifies free device space (`StatFs >= APK + 20 MB`) before downloading release APKs and propagates active display language through every update status dialog.
- **Smarter LAN Server & Windows Companion Bridge**: Scores network interfaces to prefer active Wi-Fi/Ethernet IPv4 over cellular tunnels, adds CORS & `OPTIONS` preflight support, and exposes `/api/desktop-snapshot` JSON for instant Windows Desktop sync.
- **Home Readiness Pulse Strip**: Compact Liquid Glass progress strip (`ExpressiveTripProgressStrip`) displaying Readiness Grade (`S`–`D`), packing percentage, active alerts, and a **1-Tap AI Quick Fix** action that injects live budget/packing/alert telemetry into Gemini.
- **Multilingual Split Settlement & AI Resilience**: Supports all 9 languages (`All`, `Everyone`, `全員`, `全部`, `전체`, `Todos`, `Tous`, `Alle`) in shared-expense splitting, normalizes AI-proposed dining/wish/expense categories, and emits localized error recovery bubbles if AI streaming drops.

### Windows Desktop Edition (`v6.1.0`) — Standalone `.exe` Installer
- **Liquid Glass Desktop UI**: Matches all 7 Android color palettes + Light/Dark glass modes, HiDPI typography, and **9-language + System Auto** switching (`System Default`, `English`, `日本語`, `简体中文`, `繁體中文`, `한국어`, `Español`, `Français`, `Deutsch`, `Português`).
- **Full Offline Itinerary Suite**: Dashboard with Readiness Ring & 30-step Undo/Redo, Chronological Timeline sorter & conflict checker, Packing Checklist & Dining/Wish Spots, Planned Budget vs. Actual Expense Split Settlement, Family Members & Sticky Notes, and Atomic UTF-8 local persistence (`%APPDATA%\FamilyTravelPlanner\trips.json`).
- **Bidirectional Android LAN Sync**: Pull live trips/budgets/expenses/health from your phone via `/api/desktop-snapshot`, push desktop edits straight back via `/api/import-sharecode` (`SHIORI3:` / `SHIORI_MULTI3:`), or relay prompts to Android Gemini AI over local Wi-Fi.
- **Print-Ready HTML5 Booklet ("Shiori") & GitHub Updater**: Generate printable A4 booklets opened directly in your default browser for Print-to-PDF, and check GitHub Releases for new `.exe` / `.apk` releases.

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

### Windows Desktop (`/desktop`, JDK 21)
- **Linux / CI self-test & JAR build**:
  ```bash
  python3 desktop/scripts/generate_ico.py
  bash desktop/scripts/build-jar.sh
  ```
- **Windows standalone `.exe` Installer build** *(requires JDK 21 + built-in Windows .NET 4 `csc.exe`, zero Inno Setup required)*:
  ```powershell
  .\desktop\scripts\build-windows-installer.ps1 -Version "6.1.0"
  ```
  Outputs `dist\FamilyTravelPlanner-Setup.exe`, `dist\FamilyTravelPlanner-Windows-Portable.zip`, and `.sha256` checksums.

### GitHub Actions Workflows
- **`android-ci.yml`**: Builds Android debug APK and runs JVM unit tests on every push/PR to `main`.
- **`windows-ci.yml`**: Generates the desktop icon, runs `DesktopSelfTest` + `--smoke-test`, and packages `FamilyTravelPlanner-Setup.exe` & Portable ZIP on `windows-latest`.
- **`android-release.yml`**: Multi-platform release pipeline building and attaching both **Android (`travel-planner.apk`)** and **Windows (`FamilyTravelPlanner-Setup.exe` & Portable ZIP)** artifacts + SHA-256 checksums to GitHub Releases.

---

## License

No explicit open-source license is currently specified for this repository. Until a license file is added, please do not redistribute, modify, or use the source code commercially without explicit permission from the repository owner.
