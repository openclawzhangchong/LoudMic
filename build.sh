#!/usr/bin/env bash
# 命令行构建 APK：aapt2 -> javac -> d8 -> zipalign -> apksigner（无需 Gradle / Android Studio）
#
# 环境要求：
#   - JDK 17（javac、keytool 在 PATH 中）
#   - Android SDK Platform 34 与 Build-Tools 35.0.0
#   - Python 3（把 classes.dex 写入 APK）
# 可用环境变量覆盖：ANDROID_HOME / ANDROID_SDK_ROOT、BUILD_TOOLS、ANDROID_JAR
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
ROOT_M="$(cygpath -m "$ROOT" 2>/dev/null || echo "$ROOT")"

SDK_IN="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$LOCALAPPDATA/Android/Sdk}}"
SDK="$(cygpath -m "$SDK_IN" 2>/dev/null || echo "$SDK_IN")"

BT="${BUILD_TOOLS:-$SDK/build-tools/35.0.0}"
ANDROID_JAR="${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}"
SRC="$ROOT_M/app/src/main"
OUT="$ROOT_M/out"
BUILD="$ROOT_M/build"
APK="$OUT/LoudMic-v1.0.apk"

[ -f "$ANDROID_JAR" ] || { echo "找不到 $ANDROID_JAR（请设置 ANDROID_HOME 或 ANDROID_JAR）"; exit 1; }
AAPT2="$BT/aapt2.exe"; [ -x "$AAPT2" ] || AAPT2="$BT/aapt2"
[ -x "$AAPT2" ] || { echo "找不到 aapt2：$BT（请设置 BUILD_TOOLS）"; exit 1; }
ZIPALIGN="$BT/zipalign.exe"; [ -x "$ZIPALIGN" ] || ZIPALIGN="$BT/zipalign"
APKSIGNER="$BT/apksigner.bat"; [ -f "$APKSIGNER" ] || APKSIGNER="$BT/apksigner"
AAPT="$BT/aapt.exe"; [ -x "$AAPT" ] || AAPT="$BT/aapt"

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$OUT"

echo "[1/7] aapt2 compile"
"$AAPT2" compile --dir "$SRC/res" -o "$BUILD/res.zip"

echo "[2/7] aapt2 link"
"$AAPT2" link -o "$BUILD/base.apk" -I "$ANDROID_JAR" \
  --manifest "$SRC/AndroidManifest.xml" -R "$BUILD/res.zip" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --java "$BUILD/gen" --auto-add-overlay

echo "[3/7] javac"
find "$SRC/java" "$BUILD/gen" -name "*.java" > "$BUILD/sources.txt"
javac -encoding UTF-8 --release 11 -classpath "$ANDROID_JAR" -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "[4/7] d8"
find "$BUILD/classes" -name "*.class" > "$BUILD/classes.txt"
"$BT/d8.bat" --release --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" @"$BUILD/classes.txt"

echo "[5/7] package + zipalign"
cp "$BUILD/base.apk" "$BUILD/unsigned.apk"
python "$ROOT_M/tools/add_dex.py" "$BUILD/unsigned.apk" "$BUILD/dex/classes.dex"
"$ZIPALIGN" -f -p 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

echo "[6/7] sign"
KS="$ROOT/keystore/loudmic-release.keystore"
if [ ! -f "$KS" ]; then
  mkdir -p "$ROOT/keystore"
  keytool -genkeypair -keystore "$KS" -storepass loudmic2026 -keypass loudmic2026 \
    -alias loudmic -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=LoudMic, OU=Personal, O=LoudMic, L=Shenzhen, ST=Guangdong, C=CN"
fi
"$APKSIGNER" sign --ks "$KS" --ks-pass pass:loudmic2026 --key-pass pass:loudmic2026 \
  --out "$APK" "$BUILD/aligned.apk"

echo "[7/7] verify"
"$APKSIGNER" verify --print-certs "$APK" | head -3
"$AAPT" dump badging "$APK" > "$BUILD/badging.txt" 2>&1 || true
python "$ROOT_M/tools/verify.py" "$APK"
ls -la "$OUT"
