#!/usr/bin/env bash
# Capture a same-process native heap profile on a supported, debuggable Android device.
# Launch PocketLab and open the math laboratory before invoking. During capture, use
# large matrix products repeatedly. Do not treat a trace with no allocations as proof.
set -euo pipefail
serial="${1:?Usage: bash scripts/profile_perfetto_native.sh DEVICE_SERIAL [SECONDS]}"
seconds="${2:-45}"
[[ "$seconds" =~ ^[0-9]{1,3}$ ]] && (( 10#$seconds>=10 && 10#$seconds<=120 )) || exit 2
seconds=$((10#$seconds))
adbdev(){ adb -s "$serial" "$@"; }
[[ "$(adbdev get-state)" == device ]]
adbdev shell pidof com.pocketlab.android | grep -Eq '[0-9]'
out="build/perfetto/$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p "$out"
remote="/data/misc/perfetto-traces/pocketlab-$$.pftrace"
trap 'adbdev shell rm -f "$remote" >/dev/null 2>&1 || true' EXIT
cat > "$out/config.pbtxt" <<EOF
buffers { size_kb: 32768 fill_policy: RING_BUFFER }
duration_ms: $((seconds*1000))
data_sources {
  config {
    name: "android.heapprofd"
    heapprofd_config {
      sampling_interval_bytes: 4096
      process_cmdline: "com.pocketlab.android"
      continuous_dump_config { dump_phase_ms: 0 dump_interval_ms: 5000 }
    }
  }
}
EOF
adbdev shell perfetto --txt -c - -o "$remote" < "$out/config.pbtxt"
adbdev pull "$remote" "$out/heap.pftrace"
test -s "$out/heap.pftrace"
adbdev shell dumpsys meminfo com.pocketlab.android > "$out/meminfo.txt" || true
echo "Open $out/heap.pftrace in Perfetto UI; verify process and allocation events are present."
