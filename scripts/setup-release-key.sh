#!/usr/bin/env bash
set -euo pipefail

# Private, PC-free helper for generating the release signing key inside GitHub Codespaces (or Termux/Linux).
# All sensitive files are written ONLY under /tmp/travel-planner-release-key (outside the git repository).

if ! command -v keytool >/dev/null 2>&1; then
  echo "エラー: keytool が見つかりません。JDK 21 をインストールしてから再実行してください。"
  exit 1
fi

OUT_DIR="/tmp/travel-planner-release-key"
mkdir -p "$OUT_DIR"
chmod 700 "$OUT_DIR"

KEYSTORE_FILE="$OUT_DIR/my-upload-key.jks"
BASE64_FILE="$OUT_DIR/keystore.base64.txt"
PASSWORD_FILE="$OUT_DIR/password.txt"
FINGERPRINT_FILE="$OUT_DIR/firebase-fingerprints.txt"

if [ -f "$KEYSTORE_FILE" ]; then
  echo "既に $KEYSTORE_FILE が存在します。上書きを防ぐため終了します。"
  echo "作り直す場合のみ rm -rf $OUT_DIR を実行してからやり直してください。"
  exit 1
fi

AUTO_PASS="$(openssl rand -base64 24 | tr -dc 'A-Za-z0-9' | head -c 24)"
echo "=== 家族お出かけ・旅行プランナー リリース署名鍵セットアップ ==="
read -r -s -p "キーストアのパスワードを入力（空欄でEnterすると安全な24文字を自動生成）: " USER_PASS
echo ""
PASS="${USER_PASS:-$AUTO_PASS}"

if [ "${#PASS}" -lt 8 ]; then
  echo "エラー: パスワードは8文字以上にしてください。"
  exit 1
fi

keytool -genkeypair \
  -keystore "$KEYSTORE_FILE" \
  -storetype PKCS12 \
  -storepass "$PASS" \
  -alias upload \
  -keypass "$PASS" \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=FamilyTravelPlanner, OU=Release, O=Personal, L=Tokyo, ST=Tokyo, C=JP"

chmod 600 "$KEYSTORE_FILE"
base64 -w 0 "$KEYSTORE_FILE" > "$BASE64_FILE" 2>/dev/null || base64 -i "$KEYSTORE_FILE" | tr -d '\n' > "$BASE64_FILE"
chmod 600 "$BASE64_FILE"
printf '%s' "$PASS" > "$PASSWORD_FILE"
chmod 600 "$PASSWORD_FILE"

keytool -list -v -keystore "$KEYSTORE_FILE" -storepass "$PASS" -alias upload \
  | grep -E "SHA1:|SHA256:" > "$FINGERPRINT_FILE"

echo ""
echo "=== 1. Firebase Console に登録するフィンガープリント ==="
cat "$FINGERPRINT_FILE"
echo ""

echo "=== 2. GitHub Actions Secrets への自動登録を試行します ==="
if command -v gh >/dev/null 2>&1; then
  if gh secret set KEYSTORE_BASE64 < "$BASE64_FILE" \
    && printf '%s' "$PASS" | gh secret set STORE_PASSWORD \
    && printf '%s' "$PASS" | gh secret set KEY_PASSWORD; then
    echo "成功: KEYSTORE_BASE64 / STORE_PASSWORD / KEY_PASSWORD を GitHub Secrets に登録しました！"
  else
    echo "注意: Codespacesのデフォルト権限では自動登録できない場合があります。"
    echo "以下のコマンドでログイン後に再登録するか、GitHub画面から手動登録してください:"
    echo "  gh auth login -s repo"
    echo "  gh secret set KEYSTORE_BASE64 < $BASE64_FILE"
    echo "  gh secret set STORE_PASSWORD < $PASSWORD_FILE"
    echo "  gh secret set KEY_PASSWORD < $PASSWORD_FILE"
  fi
else
  echo "gh コマンドが見つかりません。以下ファイルを参考に GitHub Secrets へ手動登録してください:"
  echo "  KEYSTORE_BASE64 : $BASE64_FILE"
  echo "  STORE_PASSWORD / KEY_PASSWORD : $PASSWORD_FILE"
fi

echo ""
echo "=== 3. バックアップ必須（最重要） ==="
echo "鍵ファイル: $KEYSTORE_FILE"
echo "パスワード: $PASSWORD_FILE"
echo "※ この2つは必ず自分のGoogleドライブやパスワード管理アプリへ保存してから Codespace を削除してください。"
echo "※ リポジトリ内には保存していないため git push されても外部に漏れません。"
