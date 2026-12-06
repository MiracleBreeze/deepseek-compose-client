#!/usr/bin/env bash
# 一键构建。用 ./gradlew（推荐）或系统 gradle 均可。
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

if [ -x ./gradlew ]; then
  GRADLE=./gradlew
elif command -v gradle >/dev/null 2>&1; then
  GRADLE=gradle
else
  echo "找不到 gradlew 也找不到 gradle，装一个 Gradle 8.9+ 或直接用 Android Studio 打开本目录"
  exit 1
fi

[ -f local.properties ] || {
  echo "缺少 local.properties，先写一行：sdk.dir=/path/to/Android/Sdk"
  exit 1
}

# 有些环境（沙箱 / 只读系统盘）不让 Kotlin 编译器写系统 temp，
# 把 TMP/TEMP 指到工程内可绕开；正常机器上设了也无害。
mkdir -p .tmp
export TMP="$(cd .tmp && pwd)"
export TEMP="$TMP"

echo "==> assembleDebug"
$GRADLE assembleDebug --console=plain

APK="app/build/outputs/apk/debug/app-debug.apk"
[ -f "$APK" ] || { echo "构建产物缺失: $APK"; exit 1; }

cp "$APK" "./deepseek-compose-client.apk"
echo "==> 产物: $ROOT/deepseek-compose-client.apk"
ls -lh "./deepseek-compose-client.apk"
