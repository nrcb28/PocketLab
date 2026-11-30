#!/usr/bin/env bash
# Standalone C++ HWASan harness. Requires physical ARM64 Android 14+.
set -euo pipefail
cd "$(dirname "$0")/.."
serial="${1:?Usage: bash scripts/run_hwasan_arm64.sh DEVICE_SERIAL}"
ndk="${ANDROID_HOME:?}/ndk/27.2.12479018"
toolchain="$(find "$ndk/toolchains/llvm/prebuilt" -mindepth 1 -maxdepth 1 -type d | head -n 1)"
adbdev(){ adb -s "$serial" "$@"; }
[[ "$(adbdev get-state)" == device && "$serial" != emulator-* ]]
[[ "$(adbdev shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]
[[ "$(adbdev shell getprop ro.product.cpu.abi | tr -d '\r')" == arm64-v8a ]]
api="$(adbdev shell getprop ro.build.version.sdk | tr -d '\r')"
[[ "$api" =~ ^[0-9]+$ ]] && (( api >= 34 ))
out=build/hwasan-arm64
mkdir -p "$out"
"$toolchain/bin/aarch64-linux-android34-clang++" -std=c++17 -O1 -g -pthread -fsanitize=hwaddress -fno-omit-frame-pointer -fno-sanitize-recover=all -static-libstdc++ -Iapp/src/main/cpp app/src/main/cpp/tests/memory_budget_test.cpp -o "$out/stress"
runtime="$(find "$toolchain/lib/clang" -name libclang_rt.hwasan-aarch64-android.so -print -quit)"
test -f "$runtime"
remote="/data/local/tmp/pocketlab-hwasan-$$"
adbdev shell mkdir "$remote"
trap 'adbdev shell rm -rf "$remote" >/dev/null 2>&1 || true' EXIT
adbdev push "$out/stress" "$remote/stress"
adbdev push "$runtime" "$remote/libclang_rt.hwasan-aarch64-android.so"
adbdev shell chmod 700 "$remote/stress"
adbdev shell "cd $remote && LD_LIBRARY_PATH=$remote HWASAN_OPTIONS=halt_on_error=1 ./stress" 2>&1 | tee "$out/run.log"
if grep -E 'ERROR: HWAddressSanitizer|tag-mismatch' "$out/run.log"; then exit 1; fi
echo 'C++ harness completed; Rust and app JNI are not HWASan-instrumented.'
