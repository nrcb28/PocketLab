# Beta validation gate

Alpha09 adds live process CPU (100% = one logical core, may exceed 100%), used Java heap and observed peak, and battery percentage-point change, sampled about every five seconds during acquisition. These are not total RAM, calibrated energy or a continuous peak. Battery delta includes pauses and system activity. No performance target is claimed.

## Reproducible tests
- `gradle :core:domain:test`: synthetic 360,000-record storage test (one-hour-equivalent at 100 Hz, not a real-time hour), malformed input and metric regression.
- `gradle :app:lintDebug :app:assembleDebug`: compile and lint gate.
- `gradle :app:connectedDebugAndroidTest`: Android device/emulator tests.
- On a connected authorized test phone, start a real recording, then run `bash scripts/device_profile.sh 3600 60`. Stop the recording manually and export the session. Script captures device model, SDK, process memory/CPU, battery and thermal information locally. Compare source sequence gaps, duration and integrity. Repeat for 1024 and 8192 FFT, and multisensor use.

## Security and accessibility
Reject malformed PLB, test permission denial/revocation, BLE disconnect, low disk, interrupted export, rotation and foreground transitions. Test TalkBack chart descriptions, 200% font scale, all eight locales and Arabic RTL. Test PDF output on device. No penetration test or physical benchmark has been performed.

## Release gates
Require passing build, lint, JVM and emulator tests, real-device measurements and owner-provided signing key before calling this beta distributable. GitHub Actions run status was unavailable during authoring. Debug and signed workflows already exist; do not claim APK is generated until artifact exists.
