# 家族お出かけ・旅行プランナー

家族旅行の計画づくりから当日の行動ナビ、予算精算、印刷用の旅のしおり製本、AIコンシェルジュまでをひとつにまとめた Android アプリです。

- **最新リリース（署名済み APK）**: [GitHub Releases (`v5.0.0`)](https://github.com/chi20253032/travel-planner/releases/latest)
- **対応OS**: Android 16 (`minSdk 36`) 以降 ※今後のアップデートで下限引き下げ予定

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
- **お出かけ当日サポート**
  - 予算管理とメンバー別の割り勘・自動精算
  - 現在地の天気・測位、進行中旅程の通知バー表示、家族ケアアラート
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

---

## 現在のアプリ情報

| 項目 | 設定 |
|---|---|
| 最新バージョン | `v5.0.0` (`versionCode = 5`) |
| Application ID | `com.aistudio.familytravelplanner.pvmkyb` |
| Namespace | `com.example` |
| minSdk / targetSdk | `36` / `36` |
| compileSdk | Android 16 QPR2 (`36`, minor API level `1`) |
| UI / 言語 | Kotlin / Jetpack Compose (Material 3 Expressive) |
| AI エンジン | Gemini 4 Hydrogen (Firebase AI Logic + App Check) |
| ローカル / クラウド DB | Room / Cloud Firestore + Firebase Auth (Google Sign-In) |
| 車載連携 | AndroidX Car App Library (Android Auto) |

---

## 配布方針

- **公式配布**: GitHub Releases（Obtainium 対応）
- **追加配布検討先**: 外部 APK 配布サイト・公式配布ページ等
- **F-Droid 公式リポジトリ**: Firebase / Google Play Services 依存を含むため対象外

※ すべての配布先で同一の Application ID とリリース署名鍵を維持してビルド・配布します。

---

## 今後のアップデート予定（v5.1.0〜）

1. **`minSdk` の引き下げ**による対応 Android 端末の拡大
2. **Android 16 本格 Live Updates**（`ProgressStyle`・昇格進行中通知）の OS バージョン分岐実装
3. **アプリ内の更新確認・新バージョン案内導線**の追加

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
  - `v*` タグの push、または Actions の **Android Release → Run workflow** で `release_tag`（例: `v5.1.0`）を指定して実行すると、署名済み Release APK をビルドし `apksigner verify` 検証後に GitHub Release へ `travel-planner.apk` と `travel-planner.apk.sha256` を自動公開します。
  - `release_tag` を空欄で手動実行した場合は debug APK の検証ビルドのみ行い、GitHub Release は作成しません。

#### リリースに必要な GitHub Actions Secrets

| Secret 名 | 内容 |
|---|---|
| `KEYSTORE_BASE64` | リリース署名鍵（PKCS12 / JKS, alias `upload`）の Base64 文字列 |
| `STORE_PASSWORD` | キーストアのパスワード |
| `KEY_PASSWORD` | 鍵のパスワード |
| `GOOGLE_SERVICES_JSON_BASE64` | Firebase `google-services.json` の Base64 文字列（リポジトリに直置きしない場合） |

#### 次回リリースの手順
1. `app/build.gradle.kts` の `versionName` と `versionCode` を更新する（`versionCode` は必ず前回より大きくする）。
2. 変更を `main` に push する。
3. Actions の **Android Release → Run workflow** で `release_tag` に新タグ（例: `v5.1.0`）を指定して実行するか、`git tag v5.1.0 && git push origin v5.1.0` を実行する。

---

## ライセンス

現在、明示的なオープンソースライセンスは設定されていません。ライセンスが明記されるまでは、第三者による再配布・改変・商用利用の許諾があるものとして扱わないでください。
