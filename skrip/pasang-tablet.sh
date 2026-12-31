#!/bin/sh
# Bangun lalu pasang aplikasi tablet lewat kabel USB (aktifkan USB debugging di tablet dulu).
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
./gradlew --offline -q :tablet:assembleRelease
adb -d install -r tablet/build/outputs/apk/release/tablet-release.apk
