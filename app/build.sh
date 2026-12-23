#!/usr/bin/env bash
# needs: a JDK and an Android SDK (one platform + build-tools), with ANDROID_HOME pointing at it
set -euo pipefail  # -u: an unset variable stops the script and names itself
cd "$(dirname "$0")"
JAR=$ANDROID_JAR
TOOLS=$BUILD_TOOLS
[ -f "$JAR" ] || { echo "no android.jar at '$JAR'" >&2; exit 1; }
rm -rf build
mkdir -p build/classes
javac -Xlint:-options -source 8 -target 8 -bootclasspath "$JAR" -d build/classes src/local/adbsend/*.java
"$TOOLS/d8" --lib "$JAR" --min-api 30 --output build build/classes/local/adbsend/*.class
"$TOOLS/aapt" package -f -M AndroidManifest.xml -I "$JAR" --min-sdk-version 30 --target-sdk-version 31 -F build/unsigned.apk
(cd build && "$TOOLS/aapt" add unsigned.apk classes.dex)
"$TOOLS/zipalign" -f 4 build/unsigned.apk build/aligned.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass android -keypass android -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname CN=adbsend
"$TOOLS/apksigner" sign --ks key.jks --ks-pass pass:android --out adbsend.apk build/aligned.apk
adb install -r adbsend.apk
