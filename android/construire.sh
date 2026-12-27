#!/bin/bash
# Builds and signs the app. Needs: aapt, zipalign, apksigner, dalvik-exchange, android-framework-res and a JDK 17;
# LIBS holds the Kotlin compiler with its libraries and ProGuard (all from Maven Central), ANDROID_JAR is android-all of Robolectric.
set -euo pipefail
cd "$(dirname "$0")"
LIBS="${LIBS:-/home/claude/libs/kt}"; ANDROID="${ANDROID_JAR:-/home/claude/libs/android-all.jar}"; KEY="${KEY_DIR:-../cheie}"; OUT="${OUT:-/tmp/pistonel-out}"
JDK="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")/jmods/java.base.jmod" # java.* itself is not in android-all; without it ProGuard drops compare(), run() and the like.
STD="$LIBS/run/kotlin-stdlib-2.0.21.jar" # What goes into the app; the later ones are themselves full of lambdas Android can't run without D8.
ORT="$LIBS/run/onnxruntime-android-1.20.0.aar" # The last ones are made for Java 17, which needs D8.
TOOLS=$(printf '%s:' "$LIBS"/*.jar)
[ -d "$OUT" ] && find "$OUT" -mindepth 1 -delete; mkdir -p "$OUT/gen" "$OUT/cls" "$OUT/small" "$OUT/ort"
unzip -q "$ORT" -d "$OUT/ort"
aapt package -f -m -J "$OUT/gen" -M AndroidManifest.xml -S res -A assets -I /usr/share/android-framework-res/framework-res.apk -F "$OUT/a.apk" -0 bin -0 webp -0 jpg -0 ttf
javac -nowarn -Xlint:-options --release 8 -d "$OUT/cls" "$OUT"/gen/ro/pistonel/app/R.java
java -Xmx2g -cp "$TOOLS" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 1.8 -api-version 2.0 -Xno-param-assertions -Xno-call-assertions -Xlambdas=class -Xsam-conversions=class -Xstring-concat=inline \
  -cp "$OUT/cls:$OUT/ort/classes.jar:$STD:$ANDROID" -d "$OUT/cls" kotlin/ro/pistonel/app
[ "${1:-}" = "--compile" ] && exit 0
# The few lambdas of ONNX Runtime become classes.
java -cp "$TOOLS" proguard.ProGuard -target 1.7 -dontshrink -dontobfuscate -dontoptimize -dontwarn -dontnote -keepattributes '*' -injars "$OUT/ort/classes.jar" -libraryjars "$JDK(!**.jar;!module-info.class)" -outjars "$OUT/ort/ort.jar"
java -Xmx2g -cp "$TOOLS" proguard.ProGuard @proguard.txt -injars "$OUT/cls" -injars "$OUT/ort/ort.jar(!META-INF/**)" -injars "$STD(!META-INF/**,!**.kotlin_builtins)" -libraryjars "$JDK(!**.jar;!module-info.class)" -libraryjars "$ANDROID(!META-INF/**)" -outjars "$OUT/small"
(cd "$OUT/small" && dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/classes.dex" .)
# Android has no LambdaMetafactory: a lambda made that way would close the app at once.
if grep -aqE "LambdaMetafactory|StringConcatFactory" "$OUT/classes.dex"; then echo "classes.dex calls for LambdaMetafactory" >&2; exit 1; fi
# Phones have ARM processors, of 64 or, the older ones, of 32 bits.
for a in arm64-v8a armeabi-v7a; do mkdir -p "$OUT/lib/$a"; cp "$OUT/ort/jni/$a/"*.so "$OUT/lib/$a/"; done
(cd "$OUT" && aapt add a.apk classes.dex lib/*/*.so > /dev/null)
zipalign -f 4 "$OUT/a.apk" "$OUT/b.apk"
apksigner sign --ks "$KEY/pistonel.p12" --ks-type PKCS12 --ks-key-alias pistonel --ks-pass "file:$KEY/parola.txt" --min-sdk-version 26 --out "$OUT/Pistonel.apk" "$OUT/b.apk"
apksigner verify --min-sdk-version 26 --print-certs "$OUT/Pistonel.apk"
