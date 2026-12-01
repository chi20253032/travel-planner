# 家族お出かけ・旅行プランナー

[![Keep Android Open](https://img.shields.io/badge/Keep_Android_Open-keepandroidopen.org-10B981?style=for-the-badge&logo=android&logoColor=white)](https://keepandroidopen.org)
[![Latest Release](https://img.shields.io/github/v/release/chi20253032/travel-planner?style=for-the-badge&label=GitHub%20Releases&color=4F46E5)](https://github.com/chi20253032/travel-planner/releases/latest)

家族旅行の計画づくりから当日の行動ナビ、予算精算、印刷用の旅のしおり製本、AIコンシェルジュまでをひとつにまとめた Android アプリです。

- **最新リリース（署名済み APK）**: [GitHub Releases (`v5.2.0`)](https://github.com/chi20253032/travel-planner/releases/latest)
- **対応OS**: Android 13 (`minSdk 33`) 以降（Android 16 端末では本格的な Live Updates 昇格通知に対応）
- **オープンな配布への賛同**: 本アプリは [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org) に賛同し、GitHub Releases / Obtainium / Shizuku 経由での自由な APK 配布を継続します。

---

## Keep Android Open への賛同

> **Android はユーザーが選んだアプリを自由にインストールできるオープンなプラットフォームであり続けるべきです。**
>
> 強制的な開発者登録・中央審査によってサイドロードや GitHub Releases・Obtainium・Shizuku などの独立した配布エコシステムが制限される動きに反対し、本アプリはアプリ内・Web しおり・リポジトリを通じて [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org) を応援・拡散しています。`#KeepAndroidOpen`

---

## 主な機能

- **行程・持ち物・旅行診断**
  - 日別タイムライン、行き先リスト、食事計画、温泉カウント、部屋割り、持ち物チェックリストを一元管理
  - 移動の無理や未設定項目を自動検出する旅行準備スコア＆診断、アプリ全体横断のスマート検索
- **AI旅行コンシェルジュ（Gemini 4 Hydrogen）**
  - Firebase AI Logic により API キーの手動設定不要で旅程相談・スポット提案が可能
  - AI の提案をワンタップでタイムラインや持ち物リストへ反映
- **印刷対応・旅のしおりスタジオ**
  - 6種類の製本テンプレート（A4・A5冊子・省インク対応）で印刷用しおりを生成
  - AI による HTML5 / CSS3 / SVG しおりコード生成・リファイン、PDF書き出し・印刷・HTML共有に対応
- **家族共有・オフライン同期**
  - Google サインインによるクラウド同期＆フルバックアップ復元（Cloud Firestore）
  - 同一 Wi-Fi 内のブラウザから家族全員で閲覧・共同編集できるローカル Web しおりサーバー
  - 電波の届かない場所でも端末間でやり取りできる Bluetooth オフライン P2P 同期
- **お出かけ当日サポート・Shizuku パワースイート**
  - 予算管理とメンバー別の割り勘・自動精算
  - 現在地の天気・測位、**Android 16 Live Updates（`ProgressStyle`＋ステータスバー昇格チップ＋固定解除アクション）**、Android 13〜15 向け互換進行中通知
  - **Shizuku v13.1.5 超強化パワースイート（`UserService` / AIDL）**:
    - **Shizuku 連携時限定のアプリ内アップデート**（GitHub Releases 監視・進捗付きダウンロード・SHA-256 検証・パッケージID検証・サイレント導入・エラー日本語診断）
    - **権限ワンタップ一括自動付与**（通知・位置情報・Bluetooth 権限を Shizuku 経由で一括許可）
    - **バッテリー最適化の自動除外（Doze ホワイトリスト）**（ローカル Web しおりサーバーや Live Updates の常駐安定化）
    - **AOT コンパイル高速化 (`cmd package compile -m speed-profile -f`)** による Compose / Liquid Glass 描画の最適化
    - **Shizuku 実機特権診断**（UID / SELinux / 権限付与数 / 省電力除外状態 / DEX最適化状態 / 導入元パッケージを可視化）
  - **Keep Android Open 拡散ハブ**（ホーム・旅ラボ・設定・ローカル Web しおりから公式サイト閲覧・SNS 共有シート・拡散文コピーをワンタップ実行）
  - Android Auto 対応、Material 3 Expressive × Liquid Glass の7種類カラーテーマ＆ダークモード

---

## インストール方法

### 1. GitHub Releases から直接インストール（公式）
1. [Releases ページ](https://github.com/chi20253032/travel-planner/releases/latest) から **`travel-planner.apk`** をダウンロードします。
2. Android 端末で APK を開き、「不明なアプリのインストール」を許可してインストールします。
3. 必要に応じて **`travel-planner.apk.sha256`** でファイルの整合性（SHA-256 ハッシュ）を検証できます。

### 2. Obtainium で自動アップデート追跡（おすすめ）
1. Obtainium で **Add App** を開きます。
2. App Source URL に `https://github.com/chi20253032/travel-planner` を入力して追加します。
3. 以降は GitHub Releases に新バージョンが公開されると自動で更新通知・アップデートできます。

### 3. Shizuku 連携時のアプリ内アップデート
1. 端末で **Shizuku**（ワイヤレスデバッグまたは Root）を起動し、本アプリの「旅ラボ＆設定」または「設定」画面から Shizuku 権限を連携します。
2. 連携完了後、「GitHub Releases で更新を確認」から直接ダウンロード・SHA-256 検証・サイレントインストールを実行できます。

---

## 現在のアプリ情報

| 項目 | 設定 |
|---|---|
| 最新バージョン | `v5.2.0` (`versionCode = 7`) |
| Application ID | `com.aistudio.familytravelplanner.pvmkyb` |
| Namespace | `com.example` |
| minSdk / targetSdk | `33` (Android 13) / `36` (Android 16) |
| compileSdk | Android 16 QPR2 (`36`, minor API level `1`) |
| UI / 言語 | Kotlin / Jetpack Compose (Material 3 Expressive) |
| AI エンジン | Gemini 4 Hydrogen (Firebase AI Logic + App Check) |
| ローカル / クラウド DB | Room / Cloud Firestore + Firebase Auth (Google Sign-In) |
| 権限 / 車載連携 | Shizuku v13.1.5 Power Suite (`UserService`) / AndroidX Car App Library (Android Auto) |

---

## 配布方針

- **公式配布**: GitHub Releases（Obtainium 対応・アプリ内 Shizuku アップデート対応）
- **オープン配布の原則**: [Keep Android Open (`https://keepandroidopen.org`)](https://keepandroidopen.org) に賛同し、同一の Application ID・リリース署名鍵・SHA-256 検証ハッシュを継続提供します。
- **F-Droid 公式リポジトリ**: Firebase / Google Play Services 依存を含むため対象外

---

## 更新履歴

### v5.2.0 (`versionCode = 7`)
1. **Shizuku 連携の超強化（Shizuku パワースイート）**
   - AIDL `IShizukuUpdaterService` を拡張し、**主要権限のワンタップ一括自動付与**・**バッテリー最適化除外（Doze ホワイトリスト）**・**AOT 高速化 (`speed-profile`)**・**実機特権診断（UID / SELinux / DEX状態 / 導入元）**を実装
   - `ShizukuManager` の `UserService` 実行を `Mutex` で直列化し、複数特権コマンドの競合を防止
   - `INSTALL_FAILED_*` パッケージマネージャエラーの日本語ガイド変換を追加
2. **Keep Android Open (`https://keepandroidopen.org`) の拡散対応**
   - ホーム画面・旅ラボ＆設定・設定モーダル・ローカル Web しおり SPA・README へキャンペーンカードとワンタップ共有シート／拡散文コピー機能を実装
3. **バグ修正**
   - Android 16 昇格通知の許可状態がシステム設定から復帰しても即時反映されなかった不具合を修正（`StateFlow` 化＋`onResume` 自動再同期＆ライブ通知自動再昇格）
   - Shizuku APK インストール時に `Broken pipe` 発生で `Failure [INSTALL_FAILED_...]` の詳細原因が失われる不具合を修正
   - アプリ内アップデート完了後にキャッシュ APK が残留していた不具合を `finally` 自動削除で修正
   - 更新カード上の APK サイズ表記が整数切り捨て（`0MB` 等）になっていた表示を小数1桁 `MB` / `KB` 表記へ改善

### v5.1.0 (`versionCode = 6`)
- `minSdk` を 36 → 33（Android 13 以降）へ引き下げ
- Android 16 本格 Live Updates (`Notification.ProgressStyle`) 実装
- Shizuku v13.1.5 連携＆Shizuku 連携時限定のアプリ内アップデート実装

---

## 開発・ビルド方法

### ローカルビルド
1. JDK 21、Android SDK（`platforms;android-36.1` / `build-tools;36.1.0`）、Gradle 9.3.1 に対応する Android Studio を用意します。
2. Firebase 機能を有効にするには、対象プロジェクトの `google-services.json` を `app/google-services.json` に配置します。
3. Release ビルドを行う場合は以下の環境変数を設定します（署名鍵とパスワードはリポジトリへコミットしないでください）：
   - `KEYSTORE_PATH`（省略時はプロジェクトルートの `my-upload-key.jks`）
   - `STORE_PASSWORD`
   - `KEY_PASSWORD`（alias は `upload` 固定）

### GitHub Actions（CI / 自動リリース）

- **CI (`.github/workflows/android-ci.yml`)**
  - `main` への push / Pull Request / 手動実行時に JDK 21・Android 16 QPR2 SDK・Gradle 9.3.1 で debug APK ビルドと `testDebugUnitTest` を自動実行します。
- **リリース (`.github/workflows/android-release.yml`)**
  - **`main` へ push するだけ（全自動）**: `app/build.gradle.kts` の `versionName`（例: `5.2.0` → タグ `v5.2.0`）を自動検出し、そのタグの Release がまだ存在しない場合は**自動で署名済み Release APK をビルドし、`apksigner verify` 検証後に GitHub Release へ `travel-planner.apk` と `travel-planner.apk.sha256` を公開**します（既に同バージョンの Release がある場合はスキップします）。
  - `v*` タグの push や Actions からの手動実行（`release_tag` 指定）にも対応しています。`release_tag` 空欄で手動実行した場合は debug APK の検証ビルドのみ行います。

#### リリースに必要な GitHub Actions Secrets

| Secret 名 | 内容 |
|---|---|
| `KEYSTORE_BASE64` | リリース署名鍵（PKCS12 / JKS, alias `upload`）の Base64 文字列 |
| `STORE_PASSWORD` | キーストアのパスワード |
| `KEY_PASSWORD` | 鍵のパスワード |
| `GOOGLE_SERVICES_JSON_BASE64` | Firebase `google-services.json` の Base64 文字列（リポジトリに直置きしない場合） |

---

## ライセンス

現在、明示的なオープンソースライセンスは設定されていません。ライセンスが明記されるまでは、第三者による再配布・改変・商用利用の許諾があるものとして扱わないでください。
