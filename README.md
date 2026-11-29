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
