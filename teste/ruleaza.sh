#!/bin/bash
# ruleaza.sh date | capturi [zi|noapte] [390 844] | miscari | widget | apk : runs one kind of test on what android/construire.sh has just built in OUT.
# SDK=26 to 35 (34 if not given) is the Android it runs on; dep/ needs that version's android-all.
# LIBS as in construire.sh; ROBO holds lib/ (the jars from pom.xml) and dep/ (android-all 14 and 15, org.robolectric), both from Maven Central,
# and ort/ (the Linux libraries out of onnxruntime-1.20.0.jar, for the reading of the certificate).
set -euo pipefail
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
cd "$(dirname "$0")"
LIBS="${LIBS:-/home/claude/libs/kt}"; ROBO="${ROBO:-/tmp/x/rt}"; OUT="${OUT:-/tmp/pistonel-out}"; W="${WORK:-/tmp/pistonel-teste}"; SDK="${SDK:-34}"
STD="$LIBS/run/kotlin-stdlib-2.0.21.jar"; ANDROID=$(ls "$ROBO"/dep/android-all-14-*.jar); JARS=$(printf '%s:' "$ROBO"/lib/*.jar)
mkdir -p "$W/cls" "$W/cfg/com/android/tools"
printf '%s\n' "android_merged_manifest=$PWD/../android/AndroidManifest.xml" "android_merged_assets=$PWD/../android/assets" "android_resource_apk=$OUT/a.apk" android_custom_package=ro.pistonel.app > "$W/cfg/com/android/tools/test_config.properties"
kind="${1:-date}"; code="$OUT/cls:$OUT/ort/ort.jar"; src=kotlin; more=()
case $kind in
  date) test=ro.pistonel.app.Real;;
  capturi) test=ro.pistonel.app.Shots; more=(-Dnight=$([ "${2:-zi}" = noapte ] && echo 1 || echo 0) -Dw="${3:-390}" -Dh="${4:-844}" -Dkind=full -Dout="$W/capturi-${2:-zi}");;
  miscari) test=ro.pistonel.app.Film;;
  widget) test=ro.pistonel.app.Widgets; more=(-Dout="$W/widget");;
  apk) test=Smoke; code="$OUT/small:$OUT/small/ort.jar"; src=apk; more=(-XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote);; # What ProGuard left, as it is in the APK.
esac
javac -nowarn -d "$W/cls" -cp "$JARS$ANDROID" $(find stub -name '*.java') 2>&1 | grep -v "^Note" || true
java -Xmx2g -cp "$(printf '%s:' "$LIBS"/*.jar)" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -nowarn -no-stdlib -no-reflect -jvm-target 1.8 -Xfriend-paths="$OUT/cls" -cp "$OUT/cls:$W/cls:$STD:$JARS$ANDROID" -d "$W/cls" $src
open=(); for p in lang util io net nio; do open+=(--add-opens=java.base/java.$p=ALL-UNNAMED); done
java -Xmx1500m "${more[@]}" -Drobolectric.enabledSdks="$SDK" -Drobolectric.usePreinstrumentedJars=false -Drobolectric.offline=true -Drobolectric.dependency.dir="$ROBO/dep" "${open[@]}" \
  -cp "$W/cls:$code:$W/cfg:$JARS$ANDROID:$STD:$ROBO/ort" org.junit.runner.JUnitCore $test
