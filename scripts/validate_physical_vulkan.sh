#!/usr/bin/env bash
# Builds and installs matching native debug APKs on the explicitly selected physical ARM64 device.
# Requires Android SDK/NDK, Rust, Gradle 8.13 and adb. No app data or battery statistics are reset.
set -euo pipefail
cd "$(dirname "$0")/.."
serial="${1:?Usage: bash scripts/validate_physical_vulkan.sh DEVICE_SERIAL [REPETITIONS]}"
repeats="${2:-3}"
[[ "$repeats" =~ ^([1-9]|10)$ ]] || { echo "Repetitions must be 1..10" >&2; exit 2; }
for cmd in adb gradle git sha256sum; do command -v "$cmd" >/dev/null; done
adbdev(){ adb -s "$serial" "$@"; }
prop(){ adbdev shell getprop "$1" | tr -d '\r'; }
[[ "$(adbdev get-state)" == device ]]
[[ "$serial" != emulator-* && "$(prop ro.kernel.qemu)" != 1 && "$(prop ro.boot.qemu)" != 1 ]] || { echo "Physical device required" >&2; exit 2; }
[[ "$(prop ro.product.cpu.abi)" == arm64-v8a ]] || { echo "ARM64 primary ABI required" >&2; exit 2; }
api="$(prop ro.build.version.sdk)"
[[ "$api" =~ ^[0-9]+$ ]] && (( api >= 29 )) || { echo "Android API >=29 required" >&2; exit 2; }
out="build/physical-vulkan/$(date -u +%Y%m%dT%H%M%SZ)-$$"
mkdir -p "$out"
git rev-parse HEAD > "$out/commit.txt"
git status --porcelain > "$out/git-status.txt"
printf 'model=%s\napi=%s\nabi=%s\n' "$(prop ro.product.model)" "$api" "$(prop ro.product.cpu.abi)" > "$out/device.txt"
adbdev shell getconf PAGE_SIZE > "$out/page-size.txt"
bash scripts/build_rust_math.sh
gradle -PpocketlabNativeMath=true -PpocketlabRustMath=true -PpocketlabLocalAi=true :app:assembleDebug :app:assembleDebugAndroidTest --stacktrace 2>&1 | tee "$out/build.log"
app="app/build/outputs/apk/debug/app-debug.apk"
testapk="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
test -f "$app"; test -f "$testapk"
sha256sum "$app" "$testapk" > "$out/apk-sha256.txt"
adbdev install -r "$app" | tee "$out/install-app.txt"
adbdev install -r "$testapk" | tee "$out/install-test.txt"
adbdev shell dumpsys package com.pocketlab.android | grep -E 'primaryCpuAbi=|secondaryCpuAbi=' > "$out/package-abi.txt"
grep -q 'primaryCpuAbi=arm64-v8a' "$out/package-abi.txt"
snapshot(){
  adbdev shell dumpsys thermalservice > "$out/thermal-$1.txt" 2>&1 || true
  adbdev shell dumpsys battery > "$out/battery-$1.txt" 2>&1 || true
}
snapshot before
printf 'run,elapsed_seconds\n' > "$out/elapsed-seconds.csv"
for ((i=1;i<=repeats;i++)); do
  start=$SECONDS
  adbdev shell am instrument -w -r -e requireVulkan true -e class com.pocketlab.android.VulkanFractalTest com.pocketlab.android.test/androidx.test.runner.AndroidJUnitRunner | tr -d '\r' | tee "$out/vulkan-$i.txt"
  grep -Eq '^OK \(4 tests\)' "$out/vulkan-$i.txt" || { echo "Vulkan validation failed or did not run all four tests" >&2; exit 1; }
  if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|shortMsg=|ASSUMPTION_FAILURE' "$out/vulkan-$i.txt"; then exit 1; fi
  printf '%s,%s\n' "$i" "$((SECONDS-start))" >> "$out/elapsed-seconds.csv"
  adbdev logcat -d -s PocketLabVulkan:I '*:S' > "$out/vulkan-logcat-$i.txt" || true
  snapshot "after-$i"
done
echo "Physical Vulkan checks passed; results: $out"
echo "Logcat is a diagnostic snapshot and can contain earlier samples. Thermal and battery snapshots are not calibrated energy measurements."
