# Alpha10 local JVM verification

Actual execution in the local environment using kotlinc-jvm 1.9.0 / JRE 21. The three copied domain files were verified against Git blob hashes: Plb.kt 48b5e306728842e496772a373ea32661def031be, Timeline.kt e15bf453e8f078c5bae1127921d47816c9ee9d7b, Model.kt fb95a5c0018196995fd0375a0342ad034b2b9664. A standalone Kotlin harness exercised the same assertions as the regression tests (not a Gradle/JUnit execution).

Observed results:
- 360,000 synthetic records with sequence/timestamp preserved; 10,473,770 bytes; 141 summary buckets (limit 256).
- 512 malformed binary inputs handled.
- Invalid numeric value despite correct CRC: entire block rejected, no callbacks.
- Oversized dimensions rejected.
- 1,024 single-bit mutations of a valid block: rejected.
- 475 truncated block lengths: rejected, no callbacks.

The resource comparison found 165 unique translation keys in each of 8 locales with matching key sets, and no missing resource references in MainActivity.

These tests do not represent a full Android build, a physical 60-minute acquisition, a security certification or an energy benchmark. The available GitHub Actions query only returns PR-triggered runs, not all push-triggered runs. Consult the Actions tab for the actual CI results. There was no local Android SDK, Gradle installation or test device available. Release signing credentials were not provided.
