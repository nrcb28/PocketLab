#!/usr/bin/env bash
# Use the Android command-line tools already present on GitHub hosted Ubuntu runners.
set -euo pipefail
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
if [[ -x "$sdk/cmdline-tools/latest/bin/sdkmanager" ]]; then
    manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
else
    manager="$(find "$sdk/cmdline-tools" -type f -name sdkmanager -print | sort -V | tail -n 1)"
fi
test -n "$manager" && test -x "$manager"
export ANDROID_HOME="$sdk" ANDROID_SDK_ROOT="$sdk"
# Disable pipefail only for the license stream: yes may receive SIGPIPE.
set +o pipefail
yes | "$manager" --sdk_root="$sdk" --licenses > /dev/null
set -o pipefail
"$manager" --sdk_root="$sdk" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
test -f "$sdk/platforms/android-35/android.jar"
test -x "$sdk/build-tools/35.0.0/apksigner"
if [[ -n "${GITHUB_ENV:-}" ]]; then
    printf 'ANDROID_HOME=%s\nANDROID_SDK_ROOT=%s\n' "$sdk" "$sdk" >> "$GITHUB_ENV"
fi
if [[ -n "${GITHUB_PATH:-}" ]]; then
    printf '%s\n%s\n' "$(dirname "$manager")" "$sdk/platform-tools" >> "$GITHUB_PATH"
fi
