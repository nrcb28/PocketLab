# Android compatibility

minSdk 29 (Android 10); no maxSdkVersion; compileSdk and targetSdk 35. Android 11 and newer are included. Android 10 is intentionally supported as an additional baseline. No Google Play Services or network permission. No native ABI-specific libraries authored.

| Android | API | Test status |
|---|---:|---|
| 10 | 29 | Pending |
| 11 | 30 | Pending |
| 12 | 31 | Pending |
| 12L | 32 | Pending |
| 13 | 33 | Pending |
| 14 | 34 | Pending |
| 15 | 35 | Pending |
| 16 | 36 | Pending |
| Newer | 37+ | Not certified |

Run the manual GitHub Actions compatibility matrix or run connectedDebugAndroidTest on the target device. Emulator tests verify discovery and optional feature declarations, not physical accuracy. Test stock Android and OEM variants with missing hardware, microphone denial, airplane mode, rotation, backgrounding, pause/resume, low storage and SAF export. Android versions newer than the target may install the app; behavioral changes must be tested. No claim of support for every custom ROM, form factor or device.
