#!/bin/bash
# Builds and signs the app. Needs: aapt, zipalign, apksigner, dalvik-exchange, android-framework-res, a JDK and android-all.jar (org.robolectric).
set -euo pipefail
cd "$(dirname "$0")"
LIB="${ANDROID_JAR:-/home/claude/libs/android-all.jar}"; KEY="${KEY_DIR:-../cheie}"; OUT="${OUT:-/tmp/pistonel-out}"
[ -d "$OUT" ] && find "$OUT" -mindepth 1 -delete; mkdir -p "$OUT/gen" "$OUT/cls"
aapt package -f -m -J "$OUT/gen" -M AndroidManifest.xml -S res -A assets -I /usr/share/android-framework-res/framework-res.apk -F "$OUT/a.apk" -0 bin
javac -nowarn -Xlint:-options -encoding UTF-8 --release 8 -cp "$LIB" -d "$OUT/cls" "$OUT"/gen/ro/pistonel/app/R.java java/ro/pistonel/app/*.java
dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/classes.dex" "$OUT/cls"
(cd "$OUT" && aapt add a.apk classes.dex > /dev/null)
zipalign -f 4 "$OUT/a.apk" "$OUT/b.apk"
apksigner sign --ks "$KEY/pistonel.p12" --ks-type PKCS12 --ks-key-alias pistonel --ks-pass "file:$KEY/parola.txt" --min-sdk-version 26 --out "$OUT/Pistonel.apk" "$OUT/b.apk"
apksigner verify --min-sdk-version 26 --print-certs "$OUT/Pistonel.apk"
