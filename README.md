# 流量核对 (NetTally) — 团队内部流量总监控

区分 **用户 APP / 系统 APP**、同时覆盖 **移动数据 + Wi-Fi** 的 Android 本地流量核对工具。

## 核心功能
1. **首页总览**：今日移动数据 & Wi-Fi 收发卡片、用户APP vs 系统APP vs 系统总计差额核对、本周7天双柱状图。
2. **应用明细**：按时间（今日/昨日/本月/上月/今年/全部）、网络（移动/Wi-Fi/双网）、应用类型（全部/仅用户/仅系统）筛选，支持一键导出 CSV。
3. **设置**：一键授权、预警开关、每日重置时间、排除指定包名。
4. **诊断（增量快照）**：记录基线快照后隔段时间对比，精确计算区间内每个用户/系统 APP 的净消耗流量。

## 为什么下次升级不用卸载？
- 包名固定为 `com.internal.nettally`
- GitHub Actions 每次构建自动用 `github.run_number` 递增 `versionCode`
- 配合一次性的固定签名 Secret（`KEYSTORE_BASE64`），后续每次下载 `NetTally-latest.apk` 均可直接覆盖安装，保留数据和设置。

## 使用方法

### 方式 A：资源管理器直接拖进 GitHub
1. 解压本压缩包。
2. 在 GitHub 新建仓库，把解压出来的**全部文件和文件夹**（包含隐藏文件夹 `.github`）拖进网页上传并 Commit。
3. GitHub Actions 会自动编译并在 `Releases -> latest` 发布 `NetTally-latest.apk`。

### 方式 B：终端一行命令直接完成（推荐，自动配置免卸载固定签名）
在解压后的目录打开终端运行：

- **Windows PowerShell**：
  ```powershell
  powershell -ExecutionPolicy Bypass -File .\setup_and_push.ps1 -RepoName nettally-android
  ```
- **macOS / Linux / Git Bash**：
  ```bash
  bash ./setup_and_push.sh nettally-android
  ```

### 以后每次一键覆盖安装最新 APK
- **Windows PowerShell**：
  ```powershell
  gh release download latest --repo <你的用户名>/nettally-android -p "*.apk" -O NetTally-latest.apk --clobber; adb install -r NetTally-latest.apk
  ```
- **macOS / Linux**：
  ```bash
  gh release download latest --repo <你的用户名>/nettally-android -p "*.apk" -O NetTally-latest.apk --clobber && adb install -r NetTally-latest.apk
  ```
