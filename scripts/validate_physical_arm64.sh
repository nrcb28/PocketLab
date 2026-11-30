#!/usr/bin/env bash
# Run from an Android SDK/NDK + Rust + Gradle 8.13 environment.
# Installs/replaces the debug app and test APK on the explicitly selected device.
set -euo pipefail
cd "$(dirname "$0")/.."
serial="${1:?Usage: bash scripts/validate_physical_arm64.sh DEVICE_SERIAL [REPETITIONS]}"
repeats="${2:-3}"
[[ "$repeats" =~ ^([1-9]|10)$ ]] || { echo "Repetitions must be 1..10" >&2; exit 2; }
command -v adb >/dev/null; command -v gradle >/dev/null; command -v git >/dev/null
adbdev(){ adb -s "$serial" "$@"; }
prop(){ adbdev shell getprop "$1" | tr -d '\r'; }
[[ "$(adbdev get-state)" == device ]] || exit 2
[[ "$serial" != emulator-* && "$(prop ro.kernel.qemu)" != 1 && "$(prop ro.boot.qemu)" != 1 ]] || { echo "Physical device required" >&2; exit 2; }
[[ "$(prop ro.product.cpu.abi)" == arm64-v8a ]] || { echo "ARM64 primary ABI required" >&2; exit 2; }
api="$(prop ro.build.version.sdk)"
[[ "$api" =~ ^[0-9]+$ ]] && (( api >= 29 )) || { echo "Android API >=29 required" >&2; exit 2; }
out="build/physical-arm64/$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p "$out"
git rev-parse HEAD > "$out/commit.txt"
git status --porcelain > "$out/git-status.txt"
printf "model=%s\napi=%s\nabi=%s\n" "$(prop ro.product.model)" "$api" "$(prop ro.product.cpu.abi)" > "$out/device.txt"
bash scripts/build_rust_math.sh
gradle -PpocketlabNativeMath=true -PpocketlabRustMath=true -PpocketlabLocalAi=true :app:assembleDebug :app:assembleDebugAndroidTest --stacktrace | tee "$out/build.log"
app="app/build/outputs/apk/debug/app-debug.apk"
testapk="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
test -f "$app"; test -f "$testapk"
sha256sum "$app" "$testapk" > "$out/apk-sha256.txt"
adbdev install -r "$app" | tee "$out/install-app.txt"
adbdev install -r "$testapk" | tee "$out/install-test.txt"
adbdev shell dumpsys package com.pocketlab.android | grep -E "primaryCpuAbi=|secondaryCpuAbi=" > "$out/package-abi.txt"
grep -q "primaryCpuAbi=arm64-v8a" "$out/package-abi.txt" || { echo "Installed app is not ARM64" >&2; exit 1; }
snapshot(){
  adbdev shell dumpsys thermalservice > "$out/thermal-$1.txt" 2>&1 || true
  adbdev shell dumpsys battery > "$out/battery-$1.txt" 2>&1 || true
}
snapshot before
for ((i=1;i<=repeats;i++)); do
  start="$(date +%s)"
  adbdev shell am instrument -w -r -e class com.pocketlab.android.NativeMathIntegrationTest com.pocketlab.android.test/androidx.test.runner.AndroidJUnitRunner | tr -d '\r' | tee "$out/instrumentation-$i.txt"
  grep -Eq "^OK \\(9 tests\\)" "$out/instrumentation-$i.txt" || { echo "Expected nine passing tests; inspect log" >&2; exit 1; }
  if grep -Eq "FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|shortMsg=" "$out/instrumentation-$i.txt"; then exit 1; fi
  printf "%s,%s\n" "$i" "$(( $(date +%s) - start ))" >> "$out/elapsed-seconds.csv"
  snapshot "after-$i"
done
echo "ARM64 JNI regression checks passed: $repeats runs x 9 tests."
echo "Evidence: $out"
echo "Thermal/battery snapshots are diagnostic only; not a calibrated energy or NEON benchmark."
