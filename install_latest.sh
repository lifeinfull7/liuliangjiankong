#!/usr/bin/env bash
set -e
REPO="$1"
if [ -z "$REPO" ]; then
  gh release download latest -p "NetTally-latest.apk" -O NetTally-latest.apk --clobber
else
  gh release download latest --repo "$REPO" -p "NetTally-latest.apk" -O NetTally-latest.apk --clobber
fi
adb install -r NetTally-latest.apk
echo "覆盖安装完成（未卸载，本地配置与历史快照已保留）。"
