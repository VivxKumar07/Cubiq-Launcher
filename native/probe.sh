#!/bin/bash
set -eu
tools="$ANDROID_HOME/build-tools/35.0.0"
lib=lib/arm64-v8a
mkdir -p "$lib"
cp libhorizon_android.so "$lib/"
cp "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib/aarch64-linux-android/libc++_shared.so" "$lib/"
llvm-strip --strip-debug "$lib"/*.so
"$tools/aapt2" link -I "$ANDROID_HOME/platforms/android-35/android.jar" --manifest native/AndroidManifest.xml -o unsigned.apk
zip -q unsigned.apk "$lib"/*.so
"$tools/zipalign" -f -p 4 unsigned.apk aligned.apk
keytool -genkeypair -keystore "$RUNNER_TEMP/probe.jks" -storepass android -keypass android -alias probe -keyalg RSA -keysize 2048 -validity 30 -dname "CN=Cubiq Experimental"
"$tools/apksigner" sign --ks "$RUNNER_TEMP/probe.jks" --ks-pass pass:android --out probe.apk aligned.apk
"$tools/apksigner" verify probe.apk
