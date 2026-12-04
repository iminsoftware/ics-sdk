# iCS SDK Sample

An Android app that shows how to integrate and call every feature of iCS SDK. Each page matches a section of the [Integration Guide](../docs/iCS-SDK-Guide-en.md) ([中文](../docs/iCS-SDK-Guide.md)), and comments in the code reference the section numbers, for example `Guide §7.2`.

## Try the Prebuilt APK

Install [ics-sdk-sample-1.0.0.apk](ics-sdk-sample-1.0.0.apk) on an iMin device running Android 13 or later to try every feature without building the project:

```bash
adb install -r ics-sdk-sample-1.0.0.apk
```

The APK is debug-signed and intended for evaluation only.

## Build and Run

Requirements: JDK 11 and an Android SDK with API 34.

1. Open the `sample` directory in Android Studio, or build from the command line:

   ```bash
   ./gradlew assembleDebug
   ```

2. Install `app/build/outputs/apk/debug/app-debug.apk` on an iMin device.

The SDK is pulled from JitPack (`com.github.iminsoftware:ics-sdk:1.0.0`), so the build machine needs network access.

## Where to Look

| File | Guide section |
| --- | --- |
| `SampleApp.kt` | §3 Initialization and release |
| `BaseDemoActivity.kt` | §4 Results and error handling |
| `feature/DeviceInfoActivity.kt` | §5 Device information |
| `feature/DeviceSettingsActivity.kt` | §6.1–§6.8 Common device settings |
| `feature/AppManagementActivity.kt` | §6.9–§6.19 App and system management |
| `feature/ReceiptPrintActivity.kt` | §7 Receipt printing |
| `feature/LabelPrintActivity.kt` | §8 Label printing |
| `feature/PrinterQueryActivity.kt` | §9 Printer query and settings |
| `feature/CashDrawerActivity.kt` | §10 Cash drawer |
| `feature/ScannerActivity.kt` | §11 Scanner configuration |
| `feature/ScaleActivity.kt` | §12 Electronic scale |
| `feature/LightActivity.kt` | §13 Status indicator light |
| `feature/PsamActivity.kt` | §14 PSAM |
| `feature/GlowEdgeActivity.kt` | §15 GlowEdge light strip |

Source files are under `app/src/main/java/com/imin/ics/sample/`. The UI is available in English, Simplified Chinese and Traditional Chinese.

Buttons on the device settings and app management pages change real device settings. The app management page restores hidden system bars when you close it.
