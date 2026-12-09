#!/usr/bin/env bash
set -euo pipefail

# Compila K22 Turbo v1.0 sin Gradle usando JDK + Android SDK build-tools (API 29 / Android 10)
ROOT="$(cd "$(dirname "$0")" && pwd)"
BUILD="$ROOT/build"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="${ANDROID_BUILD_TOOLS:-$(ls -d "$SDK"/build-tools/* | sort -V | tail -n 1)}"
PLATFORM="${ANDROID_PLATFORM_JAR:-$(ls "$SDK"/platforms/android-*/android.jar | sort -V | tail -n 1)}"
KEYSTORE="${K22TURBO_KEYSTORE:-$HOME/.lg-k22-turbo-release.keystore}"
KEY_PASS="${K22TURBO_KEY_PASS:-lgk22turbo}"

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/obj" "$BUILD/res_compiled" "$BUILD/dex"

"$BT/aapt2" compile --dir "$ROOT/res" -o "$BUILD/res_compiled/resources.zip"
"$BT/aapt2" link \
  -I "$PLATFORM" \
  --manifest "$ROOT/AndroidManifest.xml" \
  --java "$BUILD/gen" \
  --min-sdk-version 29 \
  --target-sdk-version 29 \
  -o "$BUILD/app-unaligned.apk" \
  "$BUILD/res_compiled/resources.zip"

javac -source 1.8 -target 1.8 \
  -classpath "$PLATFORM" \
  -d "$BUILD/obj" \
  "$BUILD/gen/com/lgk22/turbo/R.java" \
  "$ROOT/src/com/lgk22/turbo/K22Engine.java" \
  "$ROOT/src/com/lgk22/turbo/K22TileService.java" \
  "$ROOT/src/com/lgk22/turbo/MainActivity.java"

(cd "$BUILD/obj" && "$BT/d8" --min-api 29 --lib "$PLATFORM" --output "$BUILD/dex" com/lgk22/turbo/*.class)
(cd "$BUILD/dex" && zip -u "$BUILD/app-unaligned.apk" classes.dex >/dev/null)
"$BT/zipalign" -f 4 "$BUILD/app-unaligned.apk" "$BUILD/app-aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -keystore "$KEYSTORE" -alias k22turbo -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KEY_PASS" -keypass "$KEY_PASS" -dname "CN=K22Turbo, OU=OSS, O=Community, C=AR" >/dev/null 2>&1
fi

mkdir -p "$ROOT/../docs/downloads"
OUT_APK="$ROOT/../docs/downloads/K22Turbo-v1.0.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias k22turbo \
  --ks-pass "pass:$KEY_PASS" --key-pass "pass:$KEY_PASS" \
  --out "$OUT_APK" "$BUILD/app-aligned.apk"
rm -f "$OUT_APK.idsig"

"$BT/apksigner" verify "$OUT_APK"
ls -lh "$OUT_APK"

