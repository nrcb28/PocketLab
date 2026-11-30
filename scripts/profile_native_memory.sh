#!/usr/bin/env bash
# Profiles the installed matching debug app and Android instrumentation APK.
# No app data is cleared. The test process may restart between repetitions.
set -euo pipefail
serial="${1:?Usage: bash scripts/profile_native_memory.sh DEVICE_SERIAL [RUNS]}"
runs="${2:-20}"
[[ "$runs" =~ ^[0-9]{1,2}$ ]] && (( 10#$runs >= 1 && 10#$runs <= 60 )) || exit 2
runs=$((10#$runs))
adbdev(){ adb -s "$serial" "$@"; }
[[ "$(adbdev get-state)" == device ]]
out="build/native-profile/$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p "$out"
adbdev shell getconf PAGE_SIZE > "$out/page-size.txt"
adbdev shell getprop ro.product.cpu.abi > "$out/abi.txt"
adbdev shell dumpsys package com.pocketlab.android | grep -E 'versionName=|versionCode=|primaryCpuAbi=' > "$out/package.txt"
printf 'run,elapsed_seconds\n' > "$out/times.csv"
for ((i=1;i<=runs;i++)); do
    start=$SECONDS
    adbdev shell am instrument -w -r -e class 'com.pocketlab.android.NativeMathIntegrationTest#sustainedNativeMemoryProfile' com.pocketlab.android.test/androidx.test.runner.AndroidJUnitRunner | tr -d '\r' | tee "$out/run-$i.log"
    grep -Eq '^OK \(1 test\)' "$out/run-$i.log" || exit 1
    printf '%s,%s\n' "$i" "$((SECONDS-start))" >> "$out/times.csv"
    adbdev logcat -d -s PocketLabMemory:I "*:S" > "$out/counters-$i.txt" || true
    adbdev shell dumpsys meminfo com.pocketlab.android > "$out/meminfo-$i.txt" || true
    adbdev shell dumpsys thermalservice > "$out/thermal-$i.txt" || true
done
echo "Evidence saved to $out; missing process snapshots are not zero memory."
