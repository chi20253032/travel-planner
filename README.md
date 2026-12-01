# Family Travel Planner (`家族お出かけ・旅行プランナー`)

[![Keep Android Open](https://img.shields.io/badge/Keep_Android_Open-keepandroidopen.org-10B981?style=for-the-badge&logo=android&logoColor=white)](https://keepandroidopen.org)
[![Latest Release](https://img.shields.io/github/v/release/chi20253032/travel-planner?style=for-the-badge&label=GitHub%20Releases&color=4F46E5)](https://github.com/chi20253032/travel-planner/releases/latest)
[![Android CI](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml)

A modern, family-first Android travel planning suite built with Kotlin and Jetpack Compose—bringing itinerary design, live trip navigation, split-expense settlement, printable travel booklets ("Shiori"), multi-turn AI assistance, offline LAN/Bluetooth family sharing, and Shizuku power tools together in one unified app.

- **Latest Signed APK**: [GitHub Releases (`v6.0.0`)](https://github.com/chi20253032/travel-planner/releases/latest)
- **OS Support**: Android 13 (`minSdk 33`) through Android 16 QPR2 (`targetSdk 36`, native Live Updates promoted notifications on Android 16)
- **Open Distribution**: Proud supporter of [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org) — open APK sideloading, GitHub Releases, Obtainium, and Shizuku workflows.

---

## Keep Android Open

> **Android must remain an open platform where device owners are free to install software of their choice.**
>
> Opposing restrictive developer registration gates and centralized chokepoints that threaten independent APK distribution (sideloading, GitHub Releases, Obtainium, and Shizuku), Family Travel Planner actively spreads the [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org) initiative across its home dashboard, tools hub, settings, local Web Shiori SPA, and this repository. `#KeepAndroidOpen`

---

## Key Features (v6.0.0)

### 1. Unified UI Kit (`Liquid Glass × Material 3 Expressive`)
- Consolidated design system under `com.example.core.uikit` blending **translucent specular Liquid Glass surfaces** (`LiquidGlassCard`, `DynamicLiquidTopIsland`, `LiquidGlassBottomDock`, `LiquidGlassSectionHeader`) with **Material 3 Expressive (M3E) spring-physics controls** (`ExpressiveGradientButton`, `ExpressiveTonalButton`, `ExpressiveBadgeChip`, `ExpressiveNavigationRail`, `ExpressiveFab`, `ExpressiveSegmentedControl`).
- Adaptive **Compact / Medium / Expanded** layouts for phones, foldables, and tablets (bottom floating Liquid Glass dock on handheld screens; vertical Expressive Navigation Rail on wide screens) with 7 curated color themes and full Light/Dark Liquid Glass switching.

### 2. Global Multi-Language Support (9 Languages + System Auto)
- Instant language switching persisted in DataStore and synced with Android 13+ per-app `LocaleManager`:
  **System Default**, **English**, **日本語**, **简体中文**, **繁體中文**, **한국어**, **Español**, **Français**, **Deutsch**, and **Português**.
- Localized UI Chrome, Onboarding (`UnifiedOnboardingScreen`), Settings, Shizuku Power Suite, Keep Android Open share messages, Android `strings.xml` / `locales_config.xml`, and AI concierge response language.

### 3. Multi-Turn AI Travel Concierge (`Gemini 4 Hydrogen`)
- Powered by **Firebase AI Logic (`Firebase.ai`) + App Check** with no manual API key setup required.
- Multi-turn conversational memory (`startChat(history)`) with real-time token streaming, photo/vision attachment analysis, long-term family memory storage, 6 one-tap workflow chips (Rainy Day Plan, Packing Check, Kid-Friendly Dining, Buffer Tune, Cost Estimator, Local Phrases), Reset Chat, and **per-item or batch database action proposals** (timeline stops, checklist items, meals, wish spots, expense estimates, and memories).

### 4. Printable Travel Booklet ("Shiori") & Offline LAN Web Companion
- 6 book-binding templates (A4 / A5 booklet, ink-saver mode) plus **AI-coded HTML5 / CSS3 / inline-SVG travel booklets** with export to PDF/Print/HTML.
- Built-in **local Wi-Fi HTTP Web Shiori server** so every family member can view and co-edit the itinerary from any browser on the same network with live server data sync.
- **Bluetooth P2P offline sync** and **Cloud Firestore + Google Sign-In (Credential Manager)** cloud family sync & full backup/restore.

### 5. Shizuku v13.1.5 Power Suite & Gated In-App Updater
- Mutex-serialized `IShizukuUpdaterService` AIDL `UserService` running with ADB (`UID 2000`) or Root (`UID 0`) privileges:
  - **Shizuku-Gated In-App Updater**: Queries GitHub Releases, downloads `travel-planner.apk` + `.sha256` with progress feedback, verifies SHA-256 checksum & package ID, installs silently via `PackageInstaller`, translates `INSTALL_FAILED_*` errors, and supports an optional session-once **Auto-Check Updates** toggle.
  - **1-Tap Runtime Permission Grant**: Automatically grants notifications, location, and Bluetooth permissions.
  - **Doze Battery Whitelist**: Exempts the app from background restrictions to keep the LAN Web Shiori server and Live Updates reliable.
  - **ART Speed-Profile AOT Optimization**: Runs `cmd package compile -m speed-profile -f` for smoother Compose & Liquid Glass scrolling.
  - **Standby Bucket Active Pin (`am set-standby-bucket active`)** & **System Cache Trim (`pm trim-caches`)** before large updates.
  - **Live Privileged Diagnostics & Clipboard Report**: Inspects UID, SELinux mode, permission count, battery whitelist state, standby bucket, DEX status, and installer package with 1-tap report export.

### 6. Live Day-Of Companion & Android Auto
- Expense tracking with per-member split settlement calculations.
- **Android 16 Live Updates** (`Notification.ProgressStyle`, promoted status-bar chip, and quick unpin action) with graceful fallback on Android 13–15.
- **Android Auto** trip companion via AndroidX Car App Library.

---

## Installation

### 1. Direct Download from GitHub Releases
1. Download **`travel-planner.apk`** from the [Latest Release](https://github.com/chi20253032/travel-planner/releases/latest).
2. Open the APK on your Android 13+ device and allow installation from your browser/file manager.
3. Optionally verify integrity against **`travel-planner.apk.sha256`**:
   ```bash
   sha256sum -c travel-planner.apk.sha256
   ```

### 2. Automatic Tracking with Obtainium (Recommended)
1. Open **Obtainium** and tap **Add App**.
2. Set the App Source URL to:
   `https://github.com/chi20253032/travel-planner`
3. Obtainium tracks new signed releases (`travel-planner.apk`) automatically.

### 3. Silent In-App Updates via Shizuku
1. Start **Shizuku** (Wireless Debugging or Root) on your device and grant permission inside the app's **Tools / Settings** screen.
2. Once connected, use **Check GitHub Releases** (or enable **Auto-Check on Connect**) to download, SHA-256 verify, and silently install updates directly inside the app.

---

## Technical Specifications

| Specification | Value |
|---|---|
| Latest Version | `v6.0.0` (`versionCode = 8`) |
| Application ID | `com.aistudio.familytravelplanner.pvmkyb` |
| Namespace | `com.example` |
| `minSdk` / `targetSdk` | `33` (Android 13) / `36` (Android 16) |
| `compileSdk` | Android 16 QPR2 (`36`, minor API level `1`) |
| UI & Architecture | Kotlin 2 + Jetpack Compose (`com.example.core.uikit`: Liquid Glass × Material 3 Expressive) |
| AI Backend | Gemini 4 Hydrogen (`Firebase.ai` + Firebase App Check) |
| Persistence & Sync | Room (local), DataStore (prefs), Cloud Firestore + Firebase Auth (Google Sign-In), LAN HTTP & Bluetooth P2P |
| Privileged & Automotive | Shizuku v13.1.5 (`UserService` AIDL) & AndroidX Car App Library (Android Auto) |

---

## Release History

### v6.0.0 (`versionCode = 8`)
- **Unified UI Kit (`com.example.core.uikit`)**: Consolidated Liquid Glass surfaces, M3 Expressive spring controls, navigation chrome (`DynamicLiquidTopIsland`, `LiquidGlassBottomDock`, `ExpressiveNavigationRail`), `KeepAndroidOpenUiKit`, and `ShizukuUiKit` into a single cohesive UI Kit.
- **Global Multi-Language Support**: Added 9 full languages + System Auto across Android `locales_config.xml`, Compose `AppLocalization`, `LocaleManager` sync, onboarding, settings, and AI prompts.
- **AI Concierge Upgrade**: Added multi-turn `startChat(history)`, language-aware responses, `ADD_EXPENSE` structured actions, 6 quick workflow chips, chat reset, and per-item proposal apply.
- **Shizuku Power Suite Expansion**: Added `setAppStandbyBucketActive`, `trimSystemCachesForUpdate`, standby bucket diagnostics, 1-tap diagnostics clipboard export, and session-once auto-check updates toggle.
- **GitHub DevOps & English Localization**: Upgraded CI/Release summaries, added Dependabot + PR/Issue templates, and standardized release workflows and repository documentation in English.

### v5.2.0 (`versionCode = 7`)
- Expanded Shizuku Power Suite (1-tap permission grant, Doze battery whitelist, AOT `speed-profile` compilation, privileged diagnostics, mutex-serialized `UserService`, Japanese install-error translation).
- Integrated Keep Android Open advocacy banners/cards and share sheets across the app and Web Companion SPA.
- Fixed Android 16 promoted notification resume state sync, Shizuku `Broken pipe` error capture, APK cache cleanup, and fractional APK size formatting.

### v5.1.0 (`versionCode = 6`)
- Lowered `minSdk` from 36 to 33 (Android 13+).
- Implemented Android 16 Live Updates (`Notification.ProgressStyle`) and Shizuku-gated in-app GitHub Releases updater.

---

## Development & Build

### Local Build Requirements
1. Install **JDK 21**, **Android SDK** (`platforms;android-36.1`, `build-tools;36.1.0`, `platform-tools`), and **Gradle 9.3.1**.
2. Place your Firebase `google-services.json` at `app/google-services.json`.
3. For local release signing, export the following environment variables (never commit keystores or passwords):
   - `KEYSTORE_PATH` (defaults to `./my-upload-key.jks`)
   - `STORE_PASSWORD`
   - `KEY_PASSWORD` (key alias is fixed to `upload`)
4. Run `gradle :app:assembleDebug` or `gradle :app:testDebugUnitTest`. *(Use `gradle`, not `./gradlew`.)*

### GitHub Actions Automation
- **Android CI (`.github/workflows/android-ci.yml`)**: Runs on `push`/`pull_request` to `main` and manual dispatch; builds the debug APK, executes `:app:testDebugUnitTest`, uploads APK + unit test report artifacts, and posts a Markdown job summary.
- **Android Release (`.github/workflows/android-release.yml`)**:
  - **Automatic on `main` push**: Reads `versionName` from `app/build.gradle.kts` (`v<versionName>`). If that tag/release does not yet exist, it builds and signs `travel-planner.apk`, verifies signatures via `apksigner verify`, generates `.sha256`, and publishes a GitHub Release automatically.
  - **Tag push (`v*`) & Manual dispatch**: Supports explicit `v*` tag pushes or `workflow_dispatch` (with `release_tag`, or blank for a debug validation build).

#### Required GitHub Actions Secrets for Releases

| Secret Name | Purpose |
|---|---|
| `KEYSTORE_BASE64` | Base64-encoded release keystore (`PKCS12` / `JKS`, alias `upload`) |
| `STORE_PASSWORD` | Release keystore password |
| `KEY_PASSWORD` | Signing key password |
| `GOOGLE_SERVICES_JSON_BASE64` | Base64-encoded `app/google-services.json` (if not committed in repo) |

---

## License

No explicit open-source license is currently specified for this repository. Until a license file is added, please do not redistribute, modify, or use the source code commercially without explicit permission from the repository owner.
