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

## Alpha10
Theme modes (light/dark/system), persisted favorites and descriptive two-session comparison. Test each theme in all locales and at large font scale. Comparisons only match instrument identity and units, not equivalence of calibration or conditions; axes are independent. Shared SensorManager callback thread per active group of hardware sensor subscriptions; UI updates coalesced every 80 ms. Verify effective rates and loss during multisensor acquisition. PLB scanner validates full blocks before callbacks, without retaining record arrays for an entire block. Regression tests cover invalid records with valid CRC and invalid dimensions. Full Android build, on-device stress, independent security audit and signed release are not certified.

## Beta01 candidate gate
- [x] Feature implementation: optical preview capture, shared-axis overlay, network PDF, eight guided experiments, uncertainty and regression.
- [ ] Latest commit build/lint/unit tests and Android 29–36 matrix pass.
- [ ] Physical camera calibration, cancel/permission, same lens/zoom, rotation and memory tests. Camera preview is low-resolution and transient; camera app behavior varies.
- [ ] Physical 60-minute recordings and baseline-vs-candidate CPU, memory, battery and sample-loss comparison. Display snapshot threshold 100 ms and publication 100 ms; raw data rate unchanged. No measured battery improvement claimed.
- [ ] PDF export, RTL, large text, lifecycle and recovery tests on physical phones.
- [ ] Owner key configured; signed release and checksum verified. No automatic release or merge. Version label beta01 is a candidate, not certification.

### Evidence available at candidate publication
Alpha19 commit 050a744 passed Android CI run 46278731443 and all eight Android API 29–36 emulator jobs in run 46278731434. Beta01 domain source MeasurementStatistics.kt matched Git blob 5755771317cad172615e9b9ef3e6dc760f599f72 when compiled locally using Kotlin. A standalone harness passed 934 checks, including 231 linear datasets (100 points each), exact slopes/intercepts, negative/positive correlations, constant-y cases, uncertainty and rejection of invalid input. Beta01 localization audit: 330 unique matching resource keys in eight locales, no missing references in new/modified UI files. Full Android CI remains required. Camera capture target selection survives activity recreation; preview bitmaps deliberately remain transient.

## Beta02 camera lab
- Test synthetic black/white/red images, histogram conservation, invalid geometry and rectangular aspect ratio. Luma is a weighted encoded RGB value, not physical luminance or illuminance. Dark/bright fractions use luma <=5 and >=250, not sensor clipping.
- Preview analysis bounded to 512 px longest edge, 262144 pixels, background dispatcher. Original preview used for geometry; calibrate in same image plane, no perspective correction. System camera preview resolution and behavior vary. Test cancellation, permission denial, rotation, missing camera and large images on real phones.
- JSON exports numeric summaries without image. No facial recognition, background camera or automatic capture. Beta02 CI and physical accuracy pending.

## Beta03 optical inspection
Sobel magnitude map, variance of discrete Laplacian for relative focus (content/scale/noise dependent), 4-connected threshold region count with minimum area, absolute grayscale difference at matching pixel positions (fixed threshold 20), and triangle area in pixels or calibrated mm². Digital crop 1–8× is not true optical microscopy. Test synthetic flat/edge/region/difference images, invalid dimensions, touching objects, fixed camera framing and lighting. No automatic image registration, semantic counting, video tracking, QR reader, spectroscopy or flicker detection in this revision. Processing bounded to 512×512 and background dispatcher; digital crop preview generated on UI only when zoom changes. No real-device performance or accuracy claims. Beta03 is a candidate, not an official release.

## Beta04 audit and acceptance
Beta03 Android CI 46280645602 succeeded; compatibility 46280645612 failed (investigate job logs). Beta04 is not a validated release. New video path decodes first 120 frames of a user-selected file with bounded dimensions, frame count and duration, retains 160px grayscale frames, estimates timestamps from container duration/frame count (not presentation timestamps; variable frame rate inaccurate). Tracks threshold-mask centroid, not semantic objects. Apparent flicker frequency is limited by sampling and aliases; no mains-frequency claim. Polygon area rejects crossed boundaries; scale is resized-image mm/px. QR text displayed only, no automatic actions. Spectral profile needs external grating and two known lines, interpolation only. Camera2 controls request values, not verified capture metadata. Test permission denial, lifecycle, slow decoding/cancellation, unusual codecs, rotation, fixed-focus and manual-capability hardware, PDF pagination, QR payloads and physical calibration. Added ZXing and CameraX view dependencies; dependency integrity and actual Android build pending. Recovery now rejects symlink/noncanonical folders and streams and marks empty interrupted sessions; legacy CSV preserved. HTTPS comparison uses separate manual probes with existing cooldown, TLS verification, no automatic requests; comparison does not certify target integrity. Virtual fault scenarios retain no network operations, adjustable recovery 1–30 s and separate PDF. Audit is scoped, not full security certification.

Beta03 compatibility failure confirmed API 32 Maven Central HTTP 429; seven other jobs passed. Matrix max-parallel limited to 2 to reduce concurrent dependency requests (not a guarantee against rate limits). Video centroid and flicker computation moved off main thread with 150 ms threshold debounce, decode cancellation on background, and missing-frame gaps no longer joined by a path line. Session listing now uses same canonical UUID folder guard as recovery. Beta04 resource audit: 379 keys × 8 languages, no duplicates or missing references in reviewed UI. Full CI, QR dependency verification, physical camera/energy/accuracy testing and production signing pending.

## Beta05 integrity and reports
Verify ZIP SHA256SUMS against every other entry including generated CSV. This is an unsigned checksum list, not authentication or a substitute for backups. Reject symlink entries. Video tracking now requires exactly one substantial four-connected region; ambiguous frames are missing, not interpolated. CSV timestamp is estimated, not measured PTS, and coordinates refer to resized frame. Optical and network reports paginate on text layout line boundaries; maximum 65536 characters and 100 pages. Added regression and instrumentation assertions. CI and physical tests remain required.

Beta04 Android CI 46281696944 failed compiling CameraControlsPanel.kt:79 because IntArray? does not provide orEmpty(); use ?: intArrayOf(). Corrected in beta05, fresh CI required. Manual HTTPS response history keeps up to 20 successful transport responses (including HTTP error status codes), clears on IP change, no automatic requests and no additional traffic. CSV includes response status and elapsed time, not identifiers or certificates. Failed attempts are excluded and history does not estimate uptime or network RTT. CI now exports resolved release runtime dependency report; this is an inventory, not vulnerability scanning or cryptographic dependency verification.
