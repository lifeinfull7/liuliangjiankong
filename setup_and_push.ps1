param(
    [Parameter(Mandatory=$true)][string]$RepoName,
    [string]$Visibility = "private"
)
$ErrorActionPreference = "Stop"

Write-Host "==> 1. 生成固定 Release 签名密钥 (以后覆盖安装不用卸载)..."
if (-not (Test-Path "release.jks")) {
    keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 `
        -alias nettally -storepass nettally123 -keypass nettally123 `
        -dname "CN=NetTally, OU=Internal, O=Team, L=Local, S=Local, C=CN"
}
$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path "release.jks")))

Write-Host "==> 2. 初始化 Git 并创建 GitHub 仓库 ($RepoName)..."
if (-not (Test-Path ".git")) { git init -b main }
git add .
git commit -m "init NetTally traffic audit app" 2>$null
gh repo create $RepoName --$Visibility --source=. --remote=origin

Write-Host "==> 3. 写入 GitHub Actions 固定签名 Secrets (先写密钥再推送)..."
$b64 | gh secret set KEYSTORE_BASE64
"nettally123" | gh secret set KEYSTORE_PASSWORD
"nettally" | gh secret set KEY_ALIAS
"nettally123" | gh secret set KEY_PASSWORD

Write-Host "==> 4. 推送代码并自动触发 Release APK 构建..."
git push -u origin main
Write-Host "完成！约 2~3 分钟后即可在 GitHub Releases 下载 NetTally-latest.apk，或运行 install_latest.ps1 一键覆盖安装。"
