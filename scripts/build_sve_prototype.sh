#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ndk="${ANDROID_HOME:?}/ndk/27.2.12479018"
toolchain="$(find "$ndk/toolchains/llvm/prebuilt" -mindepth 1 -maxdepth 1 -type d | head -n 1)"
cxx="$toolchain/bin/aarch64-linux-android29-clang++"
out=build/sve-prototype
mkdir -p "$out"
"$cxx" -std=c++17 -O2 -march=armv8-a+sve -ffp-contract=off -c app/src/main/cpp/prototypes/sve_axpy.cpp -o "$out/sve.o"
"$cxx" -std=c++17 -O2 -static-libstdc++ app/src/main/cpp/prototypes/sve_test.cpp "$out/sve.o" -o "$out/sve-test"
echo "Prototype cross-compiled; run only on ARM64 Android with SVE HWCAP."
