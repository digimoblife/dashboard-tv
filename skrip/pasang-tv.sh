#!/bin/sh
# Bangun lalu pasang aplikasi TV lewat Wi-Fi. Alamat lain: TV=192.168.0.20 skrip/pasang-tv.sh
# Tambahkan --buka untuk langsung menampilkannya (menghentikan tontonan yang sedang berjalan).
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
ALAMAT="${TV:-192.168.0.159}:5555"
./gradlew --offline -q :tv:assembleRelease
adb connect "$ALAMAT"
adb -s "$ALAMAT" install -r tv/build/outputs/apk/release/tv-release.apk
# Izin "tampil di atas aplikasi lain", supaya pengingat terlihat saat menonton YouTube.
adb -s "$ALAMAT" shell appops set id.rumah.dasbor.tv SYSTEM_ALERT_WINDOW allow
[ "$1" != "--buka" ] || adb -s "$ALAMAT" shell am start -n id.rumah.dasbor.tv/.MainActivity
