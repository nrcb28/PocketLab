# Alpha11 validation candidate

## Executed locally
AudioTiming.kt was compiled using kotlinc and a standalone harness. Seven deterministic assertions and 100,000 sequential fallback timestamps passed. Git blob hash of the locally compiled file: 78d020f26948e8611c8f2da5ee32fb3ff42fdcf2. This tests the pure timing selector, not actual AudioRecord synchronization.

## Code hardening
- Reject stale/future/nonmonotonic audio window timestamps; use explicitly marked fallback only if valid. Invalid windows are skipped and sequence increments; observed gaps may include discarded windows.
- Stop stalled microphone reads after five seconds with no data; discard pre-segment samples after pause/resume.
- Guard stale writer failure callbacks by channel identity, and handle writer closure during resume.
- Bound manifest reading to 1 MiB and restrict ZIP entries to session data files under the canonical directory.
- Explicit backup and device-transfer exclusions (platform behavior still requires device checks).

## Added validation, not yet executed
Android integration test uses synthetic samples in a temporary directory, tests storage, ZIP entries, PDF header, path traversal rejection, incomplete recovery and deletion. Source manifest policy and translations run before Android CI. Debug APK signature verification and SHA256 are required for artifacts. PR compatibility matrix covers API 29–36; actual results must be inspected. No physical 60-minute recording, external audit, release signing or Play publication has been performed.

The release branch should not be merged until CI is satisfactory. If Actions do not start from the PR, open Actions > Android CI > Run workflow and select the validation branch; repeat for Android compatibility matrix. For the release APK use the signed workflow only after the owner configures private signing secrets. Never publish the debug key as production.

## Alpha12
The active monotonic clock excludes pauses and preparation. A configured duration is a foreground stop target, not a hard real-time cutoff; delayed scheduling or resource contention may overshoot. Wall timeline retains pause gaps. Active duration is unknown for interrupted sessions without final metadata; do not infer it from wall duration. Added experiment description and tags, persisted in JSON and presented in detail/PDF. Verify stop at target, pause/resume, permission flow and rotation on device. JVM unit tests authored; Android tests pending.

### Observed CI failure and correction
Android CI run 46273285800 and compatibility run 46273285789 failed before compilation in setup-android@v3. The build job log explicitly reports `Warning: Failed to find package 'tools'` and SDK manager exit code 1. Replaced that action in all three workflows with the hosted runner's installed sdkmanager and explicit platform-tools, Android 35 platform and build-tools packages. New CI result pending. Local ExperimentClock source matches Git blob 1bc90a3a76f109cfabdaf58ab62527246c65e59f; standalone Kotlin test passed 13 assertions including 10,000 pause/resume cycles. All 170 translation keys match across eight locales.

### Further stabilization
The SDK setup correction passed on Android CI run 46273434090; Gradle was still running when inspected. Partial permission denial now offers an explicit confirmation to proceed only with granted instruments. MeasurementGate rejects invalid dimensions, nonfinite values, negative sequences and duplicate/out-of-order samples per instrument before storage. Sequence gaps remain observable after rejected samples; no synthetic measurements are inserted. Regression tests added, Android execution pending.

### Recording checkpoint and absent streams
The writer receives a best-effort checkpoint every second, including during pauses; the existing flush/manifest/storage checks run even when no samples arrive. The 512-command bounded queue may delay or drop a checkpoint under load; no hard durability guarantee is claimed. Incomplete session active time is a recorded lower bound, not final. Selected instrument IDs are persisted, with missing streams reported in the detail and PDF. For duplicate CSV/PLB names the analysis prefers PLB. Android integration assertions extended; execution pending.

## Alpha13
Alpha12 commit e3367964b6bb66a3651c8ae58a5b91ad860a3c27 passed Android CI run 46273995710 and compatibility matrix 46273995722. Alpha13 adds local diagnostics. Verify Wi-Fi scan with denied location, disabled Wi-Fi, throttled scans and cache age; BLE scan with permissions denied, Bluetooth off, empty results and activity background. Paired classic/LE inventory is separate; no generic unpaired classic Bluetooth discovery, speed test, packet capture or port scanning. Verify signed prerelease only with owner-managed secrets.

RadioChannels standalone Kotlin harness passed 10 frequency/channel checks. Initial alpha13 resource check confirmed 189 matching keys per locale; paired-device and validated-link labels added subsequently. Physical radio tests pending.

### Passive selected Wi-Fi stability
Select a scanned BSSID, connect manually using Android settings, run 30/60/120 s foreground observation. Counts samples every ~2 s; unknown status and other BSSID are not assumed disconnected. RSSI and negotiated link rate only summarize matching BSSID. Same-channel and 2.4 GHz overlap counts are based on cached scan observations, not airtime utilization; no network traffic is generated. Test with roaming, permission denial, Wi-Fi disabled, stale scan and hidden BSSID. No load or outage testing.

## Alpha14 offline simulation
The simulator is independent of selected access points. It models scripted virtual service availability for a user-selected 1–300 s scenario, plus 5 s each for baseline and recovery. A local immutable test fixture is hashed before/after; this is a demonstration of data integrity, not a check of router configuration or actual network integrity. No sockets, traffic generation or network interference. Test phase boundaries, duration limits, cancellation/background and resource parity. Real network observations remain in the separate passive stability panel.

## Alpha15
Virtual outage/degradation/data-fault scenarios, early stop with five-second virtual recovery, local fixture integrity and virtual downtime. Separate real HTTPS health check: manual single HEAD, fixed /health and default 443, canonical RFC1918 literal, no redirects, no public target, one in flight, global 30-second cooldown, 3-second connect/read timeout, platform TLS trust, Wi-Fi route. No load or attack traffic, no real target interference. Cancellation prevents UI result but an in-flight request may complete within transport timeout. INTERNET is now intentional for this feature only. Added domain tests; on-device TLS, cancellation, permissions and CI pending.

## Alpha16 educational guide
All 18 instrument guides explain measurement, typical use and important limitations. Hardware availability does not imply permission granted or readiness of external devices. Requested frequency is not measured rate; FFT value count follows the configured size. Catalog guides remain readable on devices without the corresponding sensor. Presets intersect their instrument sets with detected availability, replace current selection and set a suggested duration, without starting acquisition. Unit tests added for intersection and plan validity. Test all guides and presets across locales, absent hardware and large font. Android CI and physical verification pending.

Alpha15 CI run 46276381542 failed at compileDebugKotlin (ResiliencePanel.kt:81) because ButtonDefaults.buttonColors accepts contentColor, not onContainerColor. Corrected in alpha16; fresh CI required. Alpha16 localization audit: 260 unique matching keys in eight locales; all 18 guide keys and all InstrumentGuide resource references present.

## Alpha17 scientific tools
Calculator uses explicitly selected unary/binary operations, degrees for trig, finite results, no expression evaluator. Conversion uses SI affine transforms and checks absolute zero; incompatible units rejected. Formula inputs carry units. Stopwatch monotonic and pauses on background; laps are transient, limited to 100. Metronome uses short low-volume system tones at 40–180 BPM, stops on background/disposal and when acquisition is active; not certified timing. Test numeric boundaries, round trips, lifecycle, large fonts and RTL. Seven SI formulas, 32 conversion units, 11 operations. Domain tests authored, CI pending. Camera distance and calibrated tone generation not included; need physical validation.

## Alpha18
Audio signal generation uses 48 kHz mono PCM16, sine and truncated odd harmonics, fixed 0.08 digital amplitude and 10 ms fades. Frequency 100–2000 Hz; playback 1–5 s, cancellation/background cleanup. Digital amplitude is not calibrated SPL; physical audio behavior not verified. Event markers require an active saved recording, are limited to 100 and 80 non-control characters; UI count means queued, not persisted. The writer flushes sample buffers and updates the manifest atomically when consuming each marker. Pending queue entries can be lost on abrupt termination. Marker times use session-relative monotonic wall timeline, not active elapsed time. Old manifests without markers are supported. Live chart window is sample-count based, not elapsed time; scale may include zero; raw recording unchanged. Clipboard copy is explicit; no file export for calculator results yet. Added waveform/marker tests and Android integration assertions. No physical or CI pass claimed for this revision. Camera distance and network report export remain pending.

## Alpha19
Optical distance estimates d=d_ref*w_ref/w_target for the same object under fixed camera settings and geometry. Pixel widths are entered manually from photos; no camera capture or automatic detection. Test positive finite values, division by zero and physical calibration. Hardware inventory uses Android's nominal SensorManager properties, instantaneous RAM and storage; not measured power or guaranteed precision. TXT export snapshots inputs/result before the document picker; passive Wi-Fi JSON excludes SSID, BSSID and IP and distinguishes incomplete observations. TLS metadata is obtained from the existing single verified HTTPS health check; no new requests or relaxed certificate checks. Mean difference B-A uses matching instrument and unit, not calibrated comparability. Domain tests authored; CI and physical tests pending. No PDF network report or overlay yet.
