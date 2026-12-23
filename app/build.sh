#!/usr/bin/env bash
# needs: aapt android-sdk-platform-23 apksigner zipalign dalvik-exchange and a JDK
set -e
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf build
mkdir -p build/classes
javac -source 8 -target 8 -bootclasspath "$JAR" -d build/classes src/local/adbsend/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
aapt package -f -M AndroidManifest.xml -I "$JAR" --min-sdk-version 30 --target-sdk-version 31 -F build/unsigned.apk
(cd build && aapt add unsigned.apk classes.dex)
zipalign -f 4 build/unsigned.apk build/aligned.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass android -keypass android -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname CN=adbsend
apksigner sign --ks key.jks --ks-pass pass:android --out adbsend.apk build/aligned.apk
