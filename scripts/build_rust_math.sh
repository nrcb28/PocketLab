#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ndk="${ANDROID_HOME:?}/ndk/27.2.12479018"
test -d "$ndk"
for pair in "aarch64-linux-android:arm64-v8a" "armv7-linux-androideabi:armeabi-v7a" "x86_64-linux-android:x86_64"; do
  target="${pair%%:*}"; abi="${pair##*:}"
  rustup target add "$target"
  cargo build --manifest-path native/rust-math/Cargo.toml --release --target "$target"
  mkdir -p "app/src/main/cpp/rust-libs/$abi"
  cp "native/rust-math/target/$target/release/libpocketlab_rust.a" "app/src/main/cpp/rust-libs/$abi/"
done
