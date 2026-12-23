param([string]$Repo = "")
$ErrorActionPreference = "Stop"
if ([string]::IsNullOrEmpty($Repo)) {
    gh release download latest -p "NetTally-latest.apk" -O NetTally-latest.apk --clobber
} else {
    gh release download latest --repo $Repo -p "NetTally-latest.apk" -O NetTally-latest.apk --clobber
}
adb install -r NetTally-latest.apk
Write-Host "覆盖安装完成（未卸载，本地配置与历史快照已保留）。"
