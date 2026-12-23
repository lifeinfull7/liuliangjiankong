#!/usr/bin/env bash
set -e
REPO_NAME="${1:?用法: ./setup_and_push.sh <仓库名> [private|public]}"
VISIBILITY="${2:-private}"

echo "==> 1. 生成固定 Release 签名密钥 (以后覆盖安装不用卸载)..."
if [ ! -f release.jks ]; then
  keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000     -alias nettally -storepass nettally123 -keypass nettally123     -dname "CN=NetTally, OU=Internal, O=Team, L=Local, S=Local, C=CN"
fi
B64=$(base64 < release.jks | tr -d '\n')

echo "==> 2. 初始化 Git 并创建 GitHub 仓库..."
[ -d .git ] || git init -b main
git add .
git commit -m "init NetTally traffic audit app" || true
gh repo create "$REPO_NAME" --"$VISIBILITY" --source=. --remote=origin

echo "==> 3. 写入固定签名 Secrets (先写密钥再推送)..."
printf "%s" "$B64" | gh secret set KEYSTORE_BASE64
printf "nettally123" | gh secret set KEYSTORE_PASSWORD
printf "nettally" | gh secret set KEY_ALIAS
printf "nettally123" | gh secret set KEY_PASSWORD

echo "==> 4. 推送代码并自动触发 Release APK 构建..."
git push -u origin main
echo "完成！2~3分钟后可运行 ./install_latest.sh 一键拉取并覆盖安装。"
