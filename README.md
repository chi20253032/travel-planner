# 家族お出かけ・旅行プランナー

家族のお出かけ・旅行計画をまとめる Android アプリです。

> 現在のリポジトリはソースコード公開用です。一般ユーザー向けの署名済み APK は、GitHub Releases で正式公開するまで配布していません。

## 現在のアプリ情報

| 項目 | 設定 |
|---|---|
| Version name | 5.0.0 |
| Version code | 5 |
| Android applicationId | `com.aistudio.familytravelplanner.pvmkyb` |
| Android namespace | `com.example` |
| minSdk | 36 (Android 16) |
| targetSdk | 36 |
| compileSdk | Android 16 / API 36 (minor API level 1) |
| UI | Kotlin / Jetpack Compose |

アプリ名・Application ID・namespace は公開前に最終確認してください。特に Application ID は公開後に変更すると、既存インストールへの通常のアップデートとして配信できなくなります。

## 主な構成

- Kotlin / Jetpack Compose
- Firebase Authentication / Cloud Firestore / Firebase AI Logic / App Check
- Room
- AndroidX Car App Library
- OkHttp / Moshi
- DataStore

Firebase を利用する機能を有効にするには、Firebase プロジェクトに対応する `google-services.json` などのローカル設定が必要です。秘密鍵・サービスアカウント JSON・署名鍵・パスワードはリポジトリへコミットしないでください。

## ビルド

1. Android Studio と対応する JDK / Android SDK を用意します。
2. Firebase を利用する場合は、Firebase Console から対象アプリ用の `google-services.json` を取得し、`app/` に配置します。
3. Android Studio でこのプロジェクトを開き、Gradle Sync を実行します。
4. debug ビルドで動作確認します。

Release ビルドでは署名設定が必要です。現在の Gradle 設定は次の環境変数を参照します。

- `KEYSTORE_PATH` (省略時はプロジェクトルートの `my-upload-key.jks`)
- `STORE_PASSWORD`
- `KEY_PASSWORD`

鍵ファイルとパスワードは安全な場所にバックアップし、GitHub にはアップロードしないでください。

## 配布方針

- 公式配布: GitHub Releases
- 追加配布先: Uptodown、APKPure、公式配布ページ等を検討
- F-Droid: 対応・配布対象外

配布する APK は同一の Application ID と署名鍵を維持してビルドしてください。配布先ごとに署名鍵を変えると、同じアプリとしての更新に支障が出ます。

## 今後のアップデート計画

初回公開後のアップデート候補:

1. Android 16 の Live Updates (進行状況を表示する通知) 対応
2. アプリ内の更新確認・新バージョン案内・ダウンロード導線

アプリ内更新は配布元に応じて更新情報の取得先を切り替えます。APK のインストール自体は Android のユーザー確認・許可フローに従います。

## 公開前チェック

- [ ] アプリ名・Application ID・namespace の最終確定
- [ ] Firebase Authentication / Firestore の本番用セキュリティルール確認
- [ ] App Check の本番プロバイダ・登録設定確認
- [ ] 個人情報・位置情報・AI 機能・外部通信についてプライバシーポリシーを用意
- [ ] アプリ内の権限要求とデータ収集内容を確認
- [ ] Release 署名鍵を作成・安全にバックアップ
- [ ] Release APK をクリーン環境でビルド・インストール・テスト
- [ ] 端末・Android バージョン別の動作確認
- [ ] GitHub Releases に署名済み APK と変更履歴を掲載
- [ ] 各外部配布サイトの提出要件を確認

## ライセンス

ライセンスはまだ指定されていません。明示的なライセンスが追加されるまでは、第三者による再配布・改変・商用利用の許諾があるものとして扱わないでください。

## GitHub Actions による APK ビルド・公開

このリポジトリには `.github/workflows/android-release.yml` があり、次の動作をします。

- `v*` 形式のタグ（例: `v5.0.1`）を push すると Release APK をビルド
- 署名済み APK と SHA-256 チェックサムを GitHub Release に添付
- `workflow_dispatch` から手動実行した場合は debug APK を Actions Artifact として保存（GitHub Release は作成しない。公開・Obtainium 配布には使用しない）

### 初回だけ必要な GitHub Secrets

リポジトリの **Settings → Secrets and variables → Actions → New repository secret** で登録します。

| Secret 名 | 内容 |
|---|---|
| `KEYSTORE_BASE64` | リリース署名鍵（JKS/PKCS12）の Base64 文字列 |
| `STORE_PASSWORD` | キーストアのパスワード |
| `KEY_PASSWORD` | alias `upload` の鍵パスワード |

現在の Gradle 設定では alias は `upload` 固定です。既存アプリを更新する場合は、必ず初回公開時と同じ署名鍵・alias を使用してください。署名鍵を紛失すると通常のアプリ更新ができなくなります。秘密情報はチャットやリポジトリに貼らず、GitHub Secrets にだけ登録してください。

### リリース手順

1. `app/build.gradle.kts` の `versionName` と `versionCode` を更新する（versionCode は過去の公開値より大きくする）。
2. 変更を main に push する。
3. 対応するタグを作成して push する。例: `git tag v5.0.1 && git push origin v5.0.1`
4. GitHub Actions の成功後、GitHub Releases に APK とチェックサムが公開される。

> 手動実行（Actions → Android Release → Run workflow）は debug APK のビルド検証用なので署名 Secrets は不要です。正式な署名済み APK の公開には、上記3つの Secrets と Firebase の本番設定を整えたうえで `v*` タグを push してください。現在リポジトリに Gradle Wrapper と `google-services.json` は含まれていません。ワークフローは AGP 9.1.1 に対応する Gradle 9.3.1 と Android SDK Platform 36.1 をセットアップして実行します。Firebase を使う機能の実機動作確認は、ビルド成功だけでは完了しません。

## Obtainium での更新追跡

GitHub Releases を配布元として Obtainium から更新を追跡できます。

1. Obtainium で **Add App** を選択。
2. App Source URL に `https://github.com/chi20253032/travel-planner` を指定。
3. リリースに添付される `travel-planner.apk` を APK として認識する設定にする（通常は GitHub Releases の APK アセットを検出）。
4. 初回インストール後は、同じ GitHub リポジトリの Releases に新しいバージョンが公開されると Obtainium が更新を確認できます。

Obtainium 経由の更新でも Android のインストール確認が必要です。アプリ内の独自アップデート機能とは別の仕組みです。GitHub Release の APK は常に同じ Application ID と署名鍵で署名してください。


## 自動ビルド・テスト

`.github/workflows/android-ci.yml` により、`main` への push、Pull Request、または Actions からの手動実行時に次を自動検証します。

- Android 16 QPR2 SDK を使った debug APK のビルド
- `testDebugUnitTest` によるユニットテスト

この CI は一時的な debug 署名鍵を GitHub Actions 上で生成します。鍵はリポジトリへ保存せず、正式リリース用の署名鍵とも共有しません。CI の成功は、実機での Firebase 接続・権限・画面動作の確認や、正式な Release APK の署名検証を代替するものではありません。
