#!/usr/bin/env bash
# Read-only ADB diagnostics. Start and stop the actual recording manually on a test device.
set -euo pipefail
duration="${1:-3600}"
interval="${2:-60}"
[[ "$duration" =~ ^[0-9]+$ && "$interval" =~ ^[0-9]+$ ]] || exit 2
((duration > 0 && interval > 0)) || exit 2
pkg=com.pocketlab.android
adb get-state >/dev/null
out="pocketlab-profile-$(date -u +%Y%m%dT%H%M%SZ).txt"
start=$SECONDS
{
  adb shell getprop ro.product.model
  adb shell getprop ro.build.version.sdk
  while (( SECONDS-start < duration )); do
    date -u +%FT%TZ
    adb shell dumpsys meminfo "$pkg"
    adb shell dumpsys cpuinfo | grep -F "$pkg" || true
    adb shell dumpsys battery | grep -E 'level:|temperature:|status:' || true
    adb shell dumpsys thermalservice | head -n 35 || true
    remaining=$((duration-(SECONDS-start)))
    if (( remaining <= 0 )); then break; fi
    if (( remaining < interval )); then sleep "$remaining"; else sleep "$interval"; fi
  done
} > "$out"
printf 'Profile saved to %s\n' "$out"
