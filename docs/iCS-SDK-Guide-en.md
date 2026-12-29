# iCS SDK Integration Guide

> Applies to: iCS SDK 1.0.x  
> Minimum OS: Android 13 (API 33)  
> Last updated: 2026-12-09

[中文](iCS-SDK-Guide.md)

## 1. Feature Overview

Apps access every feature through `ICS`. Supported features vary by device, so check support before calling hardware features.

| Feature | Entry point | Main methods | Section |
| --- | --- | --- | --- |
| Initialization and release | `ICS` | `init`, `release`, `getVersion` | 3 |
| Device information | `ICS.admin()` | `getDeviceInfoAsyn` | 5 |
| Device settings and app management | `ICS.admin()` | `setBTName`, `screenBrightness`, `setHideStatusBar`, `installApp`, `setPermissionGrantState`, `sendAMCommandAsyn`, etc. | 6 |
| Receipt printing | `ICS.printer().lineApi()` | `initLine`, `printText`, `printBarCode`, `printQrCode`, `printBitmap`, `autoOut`, etc. | 7 |
| Label printing | `ICS.printer().canvasApi()` | `initCanvas`, `renderText`, `renderBarCode`, `printCanvas`, etc. | 8 |
| Printer query and settings | `ICS.printer().queryApi()` | `getStatus`, `getInfo`, `setConfig` | 9 |
| Cash drawer | `ICS.printer().cashDrawerApi()` | `isSupported`, `open`, `isOpen`, `setVoltage` | 10 |
| Scanner configuration | `ICS.scanner()` | `applyConfig`, `setOutputMode`, `setSuffix`, etc. | 11 |
| Electronic scale | `ICS.scale()` | `registerListener`, `start`, `tare`, `zero`, `stop`, etc. | 12 |
| Status indicator light | `ICS.light()` | `connect`, `turnOnGreen`, `turnOnRed`, `turnOff`, `close` | 13 |
| PSAM | `ICS.psam()` | `open`, `command`, `close` | 14 |
| GlowEdge light strip | `ICS.glowEdge()` | `connect`, `setBrightness`, `setCustomColor`, etc. | 15 |

## 2. Add the SDK

### 2.1 Remote Dependency

```groovy
// settings.gradle
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}

// app/build.gradle
implementation 'com.github.iminsoftware:ics-sdk:1.0.1'
```

### 2.2 Local AAR

Put `releases/1.0.1/ics-sdk-1.0.1.aar` in the app module's `libs` directory. A local AAR does not bring in its dependencies, so declare them yourself:

```groovy
dependencies {
    implementation files('libs/ics-sdk-1.0.1.aar')
    implementation 'org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.6.10'
    runtimeOnly 'com.github.iminsoftware:IminPrinterLibrary:V2.0.0.19'
}
```

### 2.3 Using IminLibs or the Scale SDK Together

The iCS SDK bundles the following classes for device management and the electronic scale:

| Bundled package | Origin |
| --- | --- |
| `com.device.manager.server.aidl` | Device service interface from IminLibs (`com.github.iminsoftware:IminDeviceLibrary`) |
| `com.imin.scalelibrary` | iMin electronic scale SDK |

If the app also depends on IminLibs or the scale SDK, the build fails with `Duplicate class` errors. These classes are packed inside the iCS SDK AAR, so Gradle `exclude` cannot remove them. To resolve:

- The iCS SDK already provides device management (`ICS.admin()`, Sections 5 and 6) and the electronic scale (`ICS.scale()`, Section 12). Migrate to the iCS SDK and remove the IminLibs and scale SDK dependencies.
- If you cannot remove them yet, contact iMin technical support.

## 3. Initialization and Release

### 3.1 Initialize the SDK

| Property | Description |
| --- | --- |
| Method | `fun init(context: Context, config: IcsConfig = IcsConfig.Builder().build(), callback: IcsInitCallback? = null)` |
| Function | Connects to the device service and initializes all feature APIs. Call it in `Application.onCreate()`. |
| Parameter | `context`: Context. The SDK uses its `applicationContext`<br>`config`: initialization options, see 3.2. Optional<br>`callback`: initialization result callback. Optional |
| Return Parameter | No return value. `IcsInitCallback` reports the result on the main thread:<br>`onConnected()`: the service is connected and device features are ready<br>`onDisconnected()`: the service disconnected; calls now return `1002`<br>`onFailed(code, message)`: initialization failed, see 4.2 for `code` |
| Exception | When the version check is on, `IcsNegotiationException` is thrown if the version or required APIs are not satisfied (`1010` / `1011`) |

Example:

```kotlin
class App : Application() {
    override fun onCreate() {
        super.onCreate()

        val config = IcsConfig.Builder()
            .requireMinVersion("1.0.0")
            .requireApis(setOf("printer.print", "scanner.config"))
            .allowPreview(false)
            .build()

        ICS.init(this, config, object : IcsInitCallback {
            override fun onConnected() {
                // The SDK is ready. Device features can be called.
            }

            override fun onDisconnected() {
                // The connection was lost. Pause device operations.
            }

            override fun onFailed(code: Int, message: String) {
                // Handle the initialization failure by error code.
            }
        })
    }
}
```

### 3.2 Initialization Options `IcsConfig.Builder`

| Method | Default | Description |
| --- | --- | --- |
| `requireMinVersion(v: String)` | `"1.0.0"` | Minimum iCS SDK version required by the app. If not met, `init` throws `1010`. |
| `requireApis(apis: Set<String>)` | Empty set | Features required by the app. If any is unavailable, `init` throws `1011`. |
| `allowPreview(enabled: Boolean)` | `false` | Whether preview APIs may be called. When off, preview APIs return `1012`. Keep it off in production apps. |
| `enableNegotiation(enabled: Boolean)` | `true` | Whether `init` checks the version and required APIs. When off, `init` skips these checks. |
| `build()` | - | Builds the `IcsConfig`. |

### 3.3 Get the SDK Version

| Property | Description |
| --- | --- |
| Method | `fun getVersion(): String` |
| Function | Returns the version of the integrated iCS SDK. No need to wait for initialization. |
| Parameter | None |
| Return Parameter | `String`: version, for example `1.0.0` |

Example:

```kotlin
val version = ICS.getVersion()
```

### 3.4 Release the SDK

| Property | Description |
| --- | --- |
| Method | `fun release()` |
| Function | Disconnects from the device service and releases all feature APIs. |
| Parameter | None |
| Return Parameter | None |
| Note | After this call, any feature API throws `IllegalStateException` until `ICS.init()` is called again. |

Example:

```kotlin
ICS.release()
```

## 4. Results and Error Handling

### 4.1 `IIcsCallback`

Printing, scanner, device information and settings, cash drawer, indicator light, PSAM and GlowEdge APIs use `IIcsCallback`. The result is a JSON string:

```json
{"code":0,"message":"success","data":{}}
```

| Field | Type | Description |
| --- | --- | --- |
| `code` | int | Result code. `0` means success; see 4.2 for other values. |
| `message` | String | Result description, for logs only. |
| `data` | Object / Array / String / null | Returned data. See each method's "Return Parameter" for its `data`. |

`IIcsCallback` runs on a Binder thread. Switch to the main thread before updating the UI. Base your logic on `code`, not on the `message` text.

In this guide, `callback` in the examples refers to this generic callback:

```kotlin
val callback = object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val json = JSONObject(result ?: "{}")
        val code = json.optInt("code", IcsErrorCode.ICS_SYSTEM_ERROR)
        if (code == IcsErrorCode.ICS_OK) {
            val data = json.opt("data")
        } else {
            val message = json.optString("message")
        }
    }
}
```

### 4.2 Error Codes

| code | Constant | Meaning and recommended action |
| ---: | --- | --- |
| `0` | `ICS_OK` | Success. |
| `1001` | `ICS_NOT_SUPPORTED` | The device does not support this feature. Hide the feature entry. |
| `1002` | `ICS_SERVICE_NOT_READY` | The device service is not connected. Retry after `onConnected()`. |
| `1003` | `ICS_PERMISSION_DENIED` | The app lacks the required permission. |
| `1004` | `ICS_DOMAIN_EXCLUSIVE` | Another app is using this feature exclusively. |
| `1005` | `ICS_PERIPHERAL_DISCONNECTED` | The peripheral is not connected. Check the connection. |
| `1006` | `ICS_PROTOCOL_ERROR` | Invalid parameter format or value. Check the input. |
| `1007` | `ICS_TIMEOUT` | The operation timed out. Retry a limited number of times if needed. |
| `1008` | `ICS_BUSY_RETRY_LATER` | The service is busy. Retry later. |
| `1009` | `ICS_SYSTEM_ERROR` | System error. Log the details and contact technical support. |
| `1010` | `ICS_VERSION_MISMATCH` | The SDK version is lower than `requireMinVersion`. |
| `1011` | `ICS_API_UNAVAILABLE` | An API in `requireApis` is not available on this device. |
| `1012` | `ICS_PREVIEW_NOT_ENABLED` | A preview API was called without `allowPreview`. |
| `1101` | `ICS_RUNTIME_UNAVAILABLE` | The device runtime service is temporarily unavailable. Retry later. |
| `2000` | `ICS_CLEAR_APP_FAIL` | Clearing app data failed. Check the package name. |
| `3001` | `ICS_PRINTER_DISCONNECT` | Printer not connected. |
| `3002` | `ICS_PRINTER_UNUSUAL` | Printer error. |
| `3003` | `ICS_PRINTER_UNCAP` | Printer cover open. |
| `3004` | `ICS_PRINTER_LOWER_POWER` | Printer voltage low. |
| `3005` | `ICS_PRINTER_OVER_HEAT` | Print head overheated. |
| `3006` | `ICS_PRINTER_CUTTING_ERROR` | Cutter jammed. |
| `3007` | `ICS_PRINTER_PAPER_OUT` | Out of paper. |
| `3009` | `ICS_PRINTER_READ_TIMEOUT` | Printer read timed out. |
| `3012` | `ICS_PRINTER_NO_LABEL_DETECTED` | No label paper detected. |
| `3020` | `ICS_PRINTER_NOT_CONNECTED` | Print service not connected. |
| `3021` | `ICS_PRINTER_BUSY` | Printer busy. |
| `3022` | `ICS_PRINTER_ERROR` | Printing failed. |
| `4002` | `ICS_SCANNER_CONFIG_FAILED` | Scanner configuration failed. |
| `4003` | `ICS_SCANNER_NOT_DETECTED` | No scanner detected. |
| `4004` | `ICS_SCANNER_INVALID_PARAM` | Invalid scanner configuration parameter. |
| `7001` | `ICS_SCALE_NOT_CONNECTED` | Scale not connected. |
| `7002` | `ICS_SCALE_TARE_FAILED` | Tare failed. |
| `7003` | `ICS_SCALE_ZERO_FAILED` | Zero failed. |
| `8001` | `ICS_GLOWEDGE_INVALID_ARGUMENT` | Invalid light strip parameter. |
| `8002` | `ICS_GLOWEDGE_UNSUPPORTED_DEVICE` | The device does not support the light strip. |
| `8003` | `ICS_GLOWEDGE_KC_CONTROLLED` | Light strip settings are controlled by the device management platform. Do not retry. |
| `8004` | `ICS_GLOWEDGE_SERVICE_UNAVAILABLE` | Light strip service unavailable or not connected. Call `connect()` again. |
| `8005` | `ICS_GLOWEDGE_UNSUPPORTED_EXTENSION` | Light strip extension not supported. |
| `8006` | `ICS_GLOWEDGE_INTERNAL_ERROR` | Light strip service internal error. |

Helper methods:

| Method | Description |
| --- | --- |
| `IcsErrorCode.isRetryable(code: Int): Boolean` | Whether a retry is recommended, `true` for `1007`, `1008`, and `1101`. |
| `IcsErrorMessages.getMessage(code: Int): String` | Returns a localized description of the error code. |

## 5. Device Information

All device information is queried with `getDeviceInfoAsyn(name, cb)`. `name` decides what is returned. Results may vary by model and OS version, so handle missing or empty fields. Field descriptions of returned objects are in Section 17.

### 5.1 Get Device Model

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets the device model |
| Parameter | `name`: `DEVICE_INFO_GET_MODEL`<br>`cb`: result callback |
| Return Parameter | `data`: String, device model (`Build.MODEL`) |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_MODEL", object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val model = JSONObject(result ?: "{}").optString("data")
    }
})
```

### 5.2 Get Hardware Platform

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets the device hardware platform |
| Parameter | `name`: `DEVICE_INFO_GET_PLATFORM`<br>`cb`: result callback |
| Return Parameter | `data`: String, hardware platform name (`Build.HARDWARE`) |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_PLATFORM", callback)
```

### 5.3 Get Device Brand

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets the device brand |
| Parameter | `name`: `DEVICE_INFO_GET_BRAND`<br>`cb`: result callback |
| Return Parameter | `data`: String, device brand (`Build.BRAND`) |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_BRAND", callback)
```

### 5.4 Check Whether the Device Has Two Screens

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Checks whether the device has a secondary screen |
| Parameter | `name`: `DEVICE_INFO_GET_DUALSCREEN`<br>`cb`: result callback |
| Return Parameter | `data`: String<br>`"true"`: dual-screen device<br>`"false"`: single-screen device |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_DUALSCREEN", object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val isDual = JSONObject(result ?: "{}").optString("data") == "true"
    }
})
```

### 5.5 Get Display Information

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets the size, resolution and refresh rate of each screen |
| Parameter | `name`: `DEVICE_INFO_DISPLAY_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Array, one element per screen. Fields are in 17.1 `DisplayInfo` |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_DISPLAY_INFO", object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val displays = JSONObject(result ?: "{}").optJSONArray("data")
        val main = displays?.optJSONObject(0)
        val width = main?.optInt("width")
    }
})
```

### 5.6 Get Total Memory and Storage

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets total and available memory and internal storage |
| Parameter | `name`: `DEVICE_INFO_MEMORY_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Object. Fields are in 17.2 `MemoryInfo` |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_MEMORY_INFO", callback)
```

### 5.7 Get Memory Details

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets memory usage details |
| Parameter | `name`: `DEVICE_INFO_MEMORY_DETIAL_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Object. Fields are in 17.3 `MemoryDetail` |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_MEMORY_DETIAL_INFO", callback)
```

### 5.8 Get Storage Details

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets storage capacity, usage and volume information |
| Parameter | `name`: `DEVICE_INFO_STORAGE_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Object. Fields are in 17.4 `StorageDetail` |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_STORAGE_INFO", callback)
```

### 5.9 Get CPU Information

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets CPU architecture, core count and the frequency of each core |
| Parameter | `name`: `DEVICE_INFO_CPU_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Object. Fields are in 17.5 `CPUDetail` |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_CPU_INFO", callback)
```

### 5.10 Get Battery Information

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets battery status, level and health |
| Parameter | `name`: `DEVICE_INFO_BATTERY_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Object. Fields are in 17.6 `BatteryDetail`. Desktop models without a battery do not return `batteryLevel` |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_BATTERY_INFO", callback)
```

### 5.11 Get Software Information

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets software information such as Android version, security patch and kernel version |
| Parameter | `name`: `DEVICE_INFO_SW_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Object. Fields are in 17.7 `SoftwareInfo` |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_SW_INFO", callback)
```

### 5.12 Get Serial Number

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets the device serial number |
| Parameter | `name`: `DEVICE_INFO_GET_SN`<br>`cb`: result callback |
| Return Parameter | `data`: String, device serial number |
| Note | The serial number uniquely identifies the device. Treat it as sensitive and do not write it to logs |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_SN", object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val sn = JSONObject(result ?: "{}").optString("data")
    }
})
```

### 5.13 Get Hardware Information

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets hardware information such as brand, model, device name, hardware platform and serial number |
| Parameter | `name`: `DEVICE_INFO_HW_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Object. Fields are in 17.8 `HardwareInfo` |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_HW_INFO", callback)
```

### 5.14 Get Network Information

| Property | Description |
| --- | --- |
| Method | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| Function | Gets the IMEI, Wi-Fi IP, MAC addresses and SIM card information |
| Parameter | `name`: `DEVICE_INFO_NETWORK_INFO`<br>`cb`: result callback |
| Return Parameter | `data`: Object. Fields are in 17.9 `NetworkInfo` |
| Note | The result contains sensitive data such as the IMEI and MAC addresses. Do not write it to logs |

Example:

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_NETWORK_INFO", callback)
```

## 6. Device Settings and App Management

All of the following APIs are called through `ICS.admin()`. Except for commands sent through `sendAMCommandAsyn` (result format in 6.19), they return `code=0` with no business data in `data` on success. An invalid value returns `1006` and `message` explains why. If the device does not support the feature, the call returns `1001`; if the system fails to apply it, the call returns `1009`.

### 6.1 Set Bluetooth Name

| Property | Description |
| --- | --- |
| Method | `fun setBTName(name: String, cb: IIcsCallback)` |
| Function | Sets the device Bluetooth name |
| Parameter | `name`: String, Bluetooth name, must not be empty<br>`cb`: result callback |
| Return Parameter | `code=0` means the name was set |

Example:

```kotlin
ICS.admin().setBTName("Store POS", callback)
```

### 6.2 Set Virtual Bluetooth Name

| Property | Description |
| --- | --- |
| Method | `fun setDeviceVirtualBluetoothName(name: String, cb: IIcsCallback)` |
| Function | Sets the virtual Bluetooth name |
| Parameter | `name`: String, virtual Bluetooth name, must not be empty<br>`cb`: result callback |
| Return Parameter | `code=0` means the name was set |

Example:

```kotlin
ICS.admin().setDeviceVirtualBluetoothName("Store POS", callback)
```

### 6.3 Set Screen Timeout

| Property | Description |
| --- | --- |
| Method | `fun screenTimeout(value: Int, cb: IIcsCallback)` |
| Function | Sets how long the screen stays on without user activity |
| Parameter | `value`: Int, in seconds, must not be negative. Pass `Int.MAX_VALUE` to keep the screen on<br>`cb`: result callback |
| Return Parameter | `code=0` means the timeout was set |

Example:

```kotlin
ICS.admin().screenTimeout(30, callback)
```

### 6.4 Set Main Screen Brightness

| Property | Description |
| --- | --- |
| Method | `fun screenBrightness(value: Int, cb: IIcsCallback)` |
| Function | Sets the main screen brightness |
| Parameter | `value`: Int, `0..255`. A higher value is brighter<br>`cb`: result callback |
| Return Parameter | `code=0` means the brightness was set |

Example:

```kotlin
ICS.admin().screenBrightness(128, callback)
```

### 6.5 Set Secondary Screen Brightness

| Property | Description |
| --- | --- |
| Method | `fun subScreenBrightness(value: Int, cb: IIcsCallback)` |
| Function | Sets the secondary screen brightness. Dual-screen devices only |
| Parameter | `value`: Int, `0..255`<br>`cb`: result callback |
| Return Parameter | `code=0` means the brightness was set |

Example:

```kotlin
ICS.admin().subScreenBrightness(128, callback)
```

### 6.6 Set Wi-Fi State

| Property | Description |
| --- | --- |
| Method | `fun wifiEnable(state: String, cb: IIcsCallback)` |
| Function | Turns Wi-Fi on or off, or hands control back to the user |
| Parameter | `state`: String<br>`AdminApi.STATE_ENABLED`: on<br>`AdminApi.STATE_DISABLED`: off<br>`AdminApi.STATE_USER_CHOICE`: no restriction; the user can switch it<br>`cb`: result callback |
| Return Parameter | `code=0` means the state was set. A `state` outside these values returns `1006` |

Example:

```kotlin
ICS.admin().wifiEnable(AdminApi.STATE_ENABLED, callback)
```

### 6.7 Set Bluetooth State

| Property | Description |
| --- | --- |
| Method | `fun bluetoothEnable(state: String, cb: IIcsCallback)` |
| Function | Turns Bluetooth on or off, or hands control back to the user |
| Parameter | `state`: String, same values as 6.6<br>`cb`: result callback |
| Return Parameter | `code=0` means the state was set |

Example:

```kotlin
ICS.admin().bluetoothEnable(AdminApi.STATE_DISABLED, callback)
```

### 6.8 Set System Volume

| Property | Description |
| --- | --- |
| Method | `fun setVolume(streamType: Int, level: Int, cb: IIcsCallback)` |
| Function | Sets the volume of an audio stream |
| Parameter | `streamType`: Int, audio stream, one of `AudioManager.STREAM_*`, for example `AudioManager.STREAM_MUSIC`<br>`level`: Int, volume from `0` to the stream's maximum (`AudioManager.getStreamMaxVolume()`)<br>`cb`: result callback |
| Return Parameter | `code=0` means the volume was set. An invalid stream or level returns `1006` |

Example:

```kotlin
ICS.admin().setVolume(AudioManager.STREAM_MUSIC, 8, callback)
```

### 6.9 Set Floating Window Permission

| Property | Description |
| --- | --- |
| Method | `fun setAppsHaveAlertWindowPermiss(packageName: String, enabled: Boolean, cb: IIcsCallback)` |
| Function | Allows or revokes floating windows for an app |
| Parameter | `packageName`: String, app package name, must not be empty<br>`enabled`: Boolean, `true` allow, `false` revoke<br>`cb`: result callback |
| Return Parameter | `code=0` means the permission was set. An empty package name returns `1006` |

Example:

```kotlin
ICS.admin().setAppsHaveAlertWindowPermiss("com.example.app", true, callback)
```

### 6.10 Show or Hide the Status Bar

| Property | Description |
| --- | --- |
| Method | `fun setHideStatusBar(isHide: Boolean, cb: IIcsCallback)` |
| Function | Hides or shows the system status bar |
| Parameter | `isHide`: Boolean, `true` hide, `false` show<br>`cb`: result callback |
| Return Parameter | `code=0` means the setting was applied |
| Note | The setting applies to the whole device and stays after the app exits |

Example:

```kotlin
ICS.admin().setHideStatusBar(true, callback)
```

### 6.11 Show or Hide the Navigation Bar

| Property | Description |
| --- | --- |
| Method | `fun setHideNavigationBar(isHide: Boolean, cb: IIcsCallback)` |
| Function | Hides or shows the system navigation bar |
| Parameter | `isHide`: Boolean, `true` hide, `false` show<br>`cb`: result callback |
| Return Parameter | `code=0` means the setting was applied |
| Note | The setting applies to the whole device and stays after the app exits |

Example:

```kotlin
ICS.admin().setHideNavigationBar(true, callback)
```

### 6.12 Set System Time and Time Zone

| Property | Description |
| --- | --- |
| Method | `fun setTime(value: Long, cb: IIcsCallback)`<br>`fun sendAMCommandAsyn(json: String, cb: IIcsCallback)` |
| Function | `setTime`: sets the system time<br>`sendAMCommandAsyn`: sets the time zone with the JSON below |
| Parameter | `value`: Long, timestamp in milliseconds<br>`json`: `{"oemConfig":{"setTimeZone":"Asia/Shanghai"}}`. `setTimeZone` must be one of `TimeZone.getAvailableIDs()`<br>`cb`: result callback |
| Return Parameter | `setTime`: `code=0` means the time was set<br>`sendAMCommandAsyn`: see 6.19 for the format. An invalid time zone ID gives `data.setTimeZone.code` = `3` with the reason in `msg` |
| Note | Currently `data.setTimeZone.code` is `1` even when the time zone is set, so it cannot be used to confirm success. Treat a value other than `3` together with the changed device time zone as success |

Example:

```kotlin
val admin = ICS.admin()
admin.setTime(System.currentTimeMillis(), callback)

val json = JSONObject().put("oemConfig", JSONObject().put("setTimeZone", "Asia/Shanghai"))
admin.sendAMCommandAsyn(json.toString(), callback)
```

### 6.13 Install an APK Silently

| Property | Description |
| --- | --- |
| Method | `fun installApp(traceId: String, apkUri: String, installApkPackage: String, isLaunchAfterInstallation: Boolean, cb: IIcsCallback)`<br>`fun sendAMCommandAsyn(json: String, cb: IIcsCallback)` |
| Function | Installs an APK file on the device without a confirmation screen. Use `sendAMCommandAsyn` when the APK must be deleted after install |
| Parameter | `installApp`:<br>`traceId`: String, request ID echoed back as `traceId` in the result, used to match requests and results<br>`apkUri`: String, APK path on the device, for example `/sdcard/Download/app.apk`<br>`installApkPackage`: String, package name of the APK<br>`isLaunchAfterInstallation`: Boolean, whether to launch the app after install<br>`json` for `sendAMCommandAsyn`:<br>`{"oemConfig":{"installApkPath":"/sdcard/Download/app.apk","installApkPackage":"com.example.app","isLaunchAfterInstallation":true,"isDeleteAfterInstallation":true}}`<br>`isDeleteAfterInstallation`: Boolean, whether to delete the APK file after install<br>The other fields mean the same as in `installApp` |
| Return Parameter | See 6.19 for the format. The install result is in `data.installApk`<br>`data.installApk.code=0` only means the request was handed to the system, and it is also `0` when the file does not exist. To confirm the install, check with `PackageManager` that the package is installed or its version changed |
| Note | The APK must be signed. Unsigned APKs cannot be installed |

Example:

```kotlin
// Install only
ICS.admin().installApp(
    UUID.randomUUID().toString(),
    "/sdcard/Download/app.apk",
    "com.example.app",
    false,
    callback
)

// Install and delete the APK
val oemConfig = JSONObject()
    .put("installApkPath", "/sdcard/Download/app.apk")
    .put("installApkPackage", "com.example.app")
    .put("isLaunchAfterInstallation", false)
    .put("isDeleteAfterInstallation", true)
ICS.admin().sendAMCommandAsyn(JSONObject().put("oemConfig", oemConfig).toString(), callback)
```

### 6.14 Clear App Data

| Property | Description |
| --- | --- |
| Method | `fun clearAppData(packageName: String, cb: IIcsCallback)` |
| Function | Clears all data of an app, the same as clearing storage in system settings |
| Parameter | `packageName`: String, app package name<br>`cb`: result callback |
| Return Parameter | `code=0` means the data was cleared. Returns `2000` if clearing failed or the app does not exist |
| Note | The target app is force-stopped. Do not pass the caller's own package name, or the caller will be stopped |

Example:

```kotlin
ICS.admin().clearAppData("com.example.app", callback)
```

### 6.15 Start an App on Boot

| Property | Description |
| --- | --- |
| Method | `fun setAppStartOnBoot(packageName: String, value: Boolean, cb: IIcsCallback)` |
| Function | Sets whether an app starts automatically after the device boots |
| Parameter | `packageName`: String, app package name<br>`value`: Boolean, `true` start on boot, `false` do not<br>`cb`: result callback |
| Return Parameter | See 6.19 for the format. The result is in `data.<packageName>.setAppStartOnBoot.code`; `0` means success |

Example:

```kotlin
ICS.admin().setAppStartOnBoot("com.example.app", true, callback)
```

### 6.16 Grant or Deny One Permission

| Property | Description |
| --- | --- |
| Method | `fun setPermissionGrantState(packageName: String, permission: String, permissionPolicyType: String, cb: IIcsCallback)` |
| Function | Sets the grant state of one runtime permission for an app. Users cannot change it in system settings |
| Parameter | `packageName`: String, app package name<br>`permission`: String, permission name, for example `Manifest.permission.CAMERA`. It must be declared in the target app's manifest<br>`permissionPolicyType`: String<br>`AdminApi.PERMISSION_GRANT`: grant<br>`AdminApi.PERMISSION_DENY`: deny<br>`AdminApi.PERMISSION_PROMPT`: back to default; the user decides<br>`cb`: result callback |
| Return Parameter | `code=0` means the request was applied |

Example:

```kotlin
ICS.admin().setPermissionGrantState(
    "com.example.app",
    Manifest.permission.CAMERA,
    AdminApi.PERMISSION_GRANT,
    callback
)
```

### 6.17 Grant or Deny All Declared Permissions

| Property | Description |
| --- | --- |
| Method | `fun setPermissionPolicy(packageName: String, permissionPolicyType: String, cb: IIcsCallback)` |
| Function | Sets the same grant state for every dangerous permission declared in an app's manifest |
| Parameter | `packageName`: String, app package name<br>`permissionPolicyType`: String, same values as 6.16<br>`cb`: result callback |
| Return Parameter | `code=0` means the request was applied. Returns `1009` if the app does not exist |
| Note | `0` is also returned when some permissions could not be changed. To confirm, check with `ContextCompat.checkSelfPermission()` inside the target app |

Example:

```kotlin
ICS.admin().setPermissionPolicy("com.example.app", AdminApi.PERMISSION_GRANT, callback)
```

### 6.18 Grant a List of Permissions

| Property | Description |
| --- | --- |
| Method | `fun sendAMCommandAsyn(json: String, cb: IIcsCallback)` |
| Function | Sets several permissions for one or more apps in one call |
| Parameter | `json`:<br>`{"applications":[{"packageName":"com.example.app","permissionGrants":[{"permission":"android.permission.CAMERA","policy":"GRANT"},{"permission":"android.permission.RECORD_AUDIO","policy":"GRANT"}]}]}`<br>`applications`: Array, one item per app<br>`packageName`: String, app package name<br>`permissionGrants`: Array. Each item has `permission`, the permission name, and `policy` (`GRANT`, `DENY`, or `PROMPT` for default)<br>`cb`: result callback |
| Return Parameter | See 6.19 for the format. The result is in `data.<packageName>.permissionGrants.code`; `0` means success |
| Note | Permissions granted this way are locked by the system and cannot be revoked later with 6.16 or 6.17 |

Example:

```kotlin
val grants = JSONArray()
    .put(JSONObject().put("permission", Manifest.permission.CAMERA).put("policy", "GRANT"))
    .put(JSONObject().put("permission", Manifest.permission.RECORD_AUDIO).put("policy", "GRANT"))
val app = JSONObject().put("packageName", "com.example.app").put("permissionGrants", grants)
val json = JSONObject().put("applications", JSONArray().put(app))
ICS.admin().sendAMCommandAsyn(json.toString(), callback)
```

### 6.19 Result Format of the JSON Command Channel

Commands sent through `sendAMCommandAsyn` in 6.12, 6.13, 6.15 and 6.18 (`installApp` and `setAppStartOnBoot` also use this channel internally) return a format different from 4.1:

```json
{"code":0,"traceId":"...","data":{"<command>":{"code":0,"msg":"true"}}}
```

| Field | Description |
| --- | --- |
| `code` | Whether the command was accepted. `0` accepted, `1` invalid value, `2` not supported, `3` system error. |
| `traceId` | Echoed back when the request contains `traceId`. |
| `data` | Result of each command, keyed by command name. Per-app commands (6.15, 6.18) add a package name level. |
| `data.<command>.code` | Result of that command: `0` success, `1` invalid value, `2` not supported, `3` system error. |
| `data.<command>.msg` | Result description or error message. |

### 6.20 Skip the USB Authorization Dialog for an App

| Property | Description |
| --- | --- |
| Method | `fun sendAdmin(key: String, params: Map<String, Any>, cb: IIcsCallback)`<br>`fun sendAdmin(key: String, jsonParams: String, cb: IIcsCallback)` |
| Function | Adds an app to the device's USB authorization allowlist. After this call, the system no longer shows the authorization dialog when the app opens a USB device with `UsbManager.openDevice()` |
| Parameter | `key`: String, fixed to `"enableUSBPermission"`<br>`params`: Map, `{"packageName": "<app package name>"}`. `jsonParams` takes the same content as a JSON string<br>`cb`: result callback |
| Return Parameter | `code=0` means the app is in the allowlist. It is also `0` if the app was already in it. Returns `1006` if `packageName` is empty or the system setting could not be written; see `message` |
| Note | This is not a global switch. Call it once for every package name. Apps that are not in the allowlist still get the authorization dialog. Pass `packageName` only. Do not pass a Boolean `value` |

Example:

```kotlin
ICS.admin().sendAdmin(
    "enableUSBPermission",
    mapOf("packageName" to "com.example.app"),
    callback
)
```

### 6.21 Restore the USB Authorization Dialog for an App

| Property | Description |
| --- | --- |
| Method | `fun sendAdmin(key: String, params: Map<String, Any>, cb: IIcsCallback)`<br>`fun sendAdmin(key: String, jsonParams: String, cb: IIcsCallback)` |
| Function | Removes an app from the USB authorization allowlist set in 6.20. The system shows the authorization dialog for the app again |
| Parameter | `key`: String, fixed to `"disableUSBPermission"`<br>`params`: Map, `{"packageName": "<app package name>"}`. Same as 6.20<br>`cb`: result callback |
| Return Parameter | `code=0` means the app is no longer in the allowlist. It is also `0` if the app was not in it. Returns `1006` if `packageName` is empty or the system setting could not be written; see `message` |
| Note | Not supported on devices that run Android 13 or below with an earlier device service. The call returns `1001`. 6.20 is not affected |

Example:

```kotlin
ICS.admin().sendAdmin(
    "disableUSBPermission",
    mapOf("packageName" to "com.example.app"),
    callback
)
```

## 7. Receipt Printing

Receipt printing is available through `ICS.printer().lineApi()`. A typical flow is `initLine()` → several `printText()` / `printBarCode()` / `printQrCode()` calls → `printAndFeedPaper()` to feed paper → `autoOut()` to cut.

After each print call, `code` reflects the live printer status: `0` is normal; `3003` cover open, `3007` out of paper and others are in 4.2. Style class fields are in Section 18.

### 7.1 Initialize Print Style

| Property | Description |
| --- | --- |
| Method | `fun initLine(style: BaseStyle, cb: IIcsCallback)` |
| Function | Clears the previous style settings and applies the base style. Call it before each receipt. |
| Parameter | `style`: `BaseStyle`, base width, height, alignment and left offset, see 18.1<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
val line = ICS.printer().lineApi()
line.initLine(BaseStyle(align = Align.CENTER), callback)
```

### 7.2 Print Text

| Property | Description |
| --- | --- |
| Method | `fun printText(text: String, style: TextStyle, cb: IIcsCallback)` |
| Function | Prints text and starts a new line |
| Parameter | `text`: String, text content. A line break is added at the end<br>`style`: `TextStyle`, font size, bold, alignment, etc., see 18.2<br>`cb`: result callback |
| Return Parameter | `code=0` means success; other values are printer status codes |

Example:

```kotlin
line.printText(
    "iMin iCS SDK",
    TextStyle(textSize = 28, bold = true, align = Align.CENTER),
    callback
)
```

### 7.3 Append Text on the Same Line

| Property | Description |
| --- | --- |
| Method | `fun addText(text: String, style: TextStyle, cb: IIcsCallback)` |
| Function | Appends text to the current line without a line break. Use it to combine text in different styles on one line. |
| Parameter | `text`: String, text content<br>`style`: `TextStyle`, see 18.2<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.addText("Total: ", TextStyle(), callback)
line.printText("12.50", TextStyle(bold = true), callback)
```

### 7.4 Print Columns

| Property | Description |
| --- | --- |
| Method | `fun printTexts(texts: Array<String>, widths: IntArray, styles: Array<TextStyle>, cb: IIcsCallback)` |
| Function | Prints several columns on one line by width ratio, typically item name, quantity and amount |
| Parameter | `texts`: text of each column<br>`widths`: width ratio of each column, for example `intArrayOf(2, 1, 1)`<br>`styles`: text style of each column<br>The three arrays must have the same length<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printTexts(
    arrayOf("Coffee", "x2", "9.00"),
    intArrayOf(2, 1, 1),
    arrayOf(TextStyle(), TextStyle(align = Align.CENTER), TextStyle(align = Align.RIGHT)),
    callback
)
```

### 7.5 Print Barcode

| Property | Description |
| --- | --- |
| Method | `fun printBarCode(code: String, style: BarcodeStyle, cb: IIcsCallback)` |
| Function | Prints a 1D barcode |
| Parameter | `code`: String, barcode content. It must follow the rules of the selected symbology<br>`style`: `BarcodeStyle`, symbology, module width, height and readable text position, see 18.3<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printBarCode(
    "1234567890",
    BarcodeStyle(symbology = Symbology.CODE128, barHeight = 80, readable = HumanReadable.POS_ONE),
    callback
)
```

### 7.6 Print QR Code

| Property | Description |
| --- | --- |
| Method | `fun printQrCode(code: String, style: QrStyle, cb: IIcsCallback)` |
| Function | Prints a QR code. `style.symbology` is ignored and fixed to QR. |
| Parameter | `code`: String, QR content, for example a URL<br>`style`: `QrStyle`, usually `dot`, `errorLevel` and `align`, see 18.4<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printQrCode("https://www.imin.sg", QrStyle(dot = 6, align = Align.CENTER), callback)
```

### 7.7 Print Other 2D Codes

| Property | Description |
| --- | --- |
| Method | `fun print2DCode(data: String, style: QrStyle, cb: IIcsCallback)` |
| Function | Prints QR, PDF417, DataMatrix, Aztec or MaxiCode |
| Parameter | `data`: String, code content<br>`style`: `QrStyle`. `symbology` selects the type (`TwoDSymbology.QR` / `PDF417` / `DATA_MATRIX` / `AZTEC` / `MAXI_CODE`); other fields apply by type, see 18.4<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.print2DCode("iMin", QrStyle(symbology = TwoDSymbology.PDF417, columns = 4), callback)
```

### 7.8 Print Two QR Codes

| Property | Description |
| --- | --- |
| Method | `fun printDoubleQR(qr1Data: String, qr2Data: String, style: DoubleQrStyle, cb: IIcsCallback)` |
| Function | Prints two QR codes side by side on one line |
| Parameter | `qr1Data`: left QR content<br>`qr2Data`: right QR content<br>`style`: `DoubleQrStyle`, size, left margins, error correction levels and versions, see 18.5<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printDoubleQR("https://a.example", "https://b.example", DoubleQrStyle(size = 4), callback)
```

### 7.9 Print Image

| Property | Description |
| --- | --- |
| Method | `fun printBitmap(bitmap: Bitmap, style: BitmapStyle, cb: IIcsCallback)` |
| Function | Prints one image |
| Parameter | `bitmap`: Bitmap. Keep its width within the paper width (about 384 dots for 58 mm, 576 dots for 80 mm)<br>`style`: `BitmapStyle`, black-and-white conversion, threshold, alignment and scaling, see 18.6<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printBitmap(logo, BitmapStyle(align = Align.CENTER), callback)
```

### 7.10 Print Multiple Images

| Property | Description |
| --- | --- |
| Method | `fun printMultiBitmap(bitmaps: List<Bitmap>, align: Int, cb: IIcsCallback)` |
| Function | Prints several images in order |
| Parameter | `bitmaps`: image list<br>`align`: Int, alignment, `0` left, `1` center, `2` right. You can pass `Align.CENTER.value`<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printMultiBitmap(listOf(header, footer), Align.CENTER.value, callback)
```

### 7.11 Print Color Image

| Property | Description |
| --- | --- |
| Method | `fun printBitmapColorChart(bitmap: Bitmap, align: Int, cb: IIcsCallback)` |
| Function | Prints color images, gradients or photos with dithering, which keeps more gray levels than binarization |
| Parameter | `bitmap`: Bitmap<br>`align`: Int, `0` left, `1` center, `2` right<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printBitmapColorChart(photo, Align.CENTER.value, callback)
```

### 7.12 Print Divider

| Property | Description |
| --- | --- |
| Method | `fun printDividingLine(style: DividingLine, offset: Int, cb: IIcsCallback)` |
| Function | Prints a divider line |
| Parameter | `style`: `DividingLine`<br>`EMPTY`: blank line<br>`SOLID`: solid line<br>`DOTTED`: dotted line<br>`offset`: Int, offset from the left margin, in dots<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printDividingLine(DividingLine.DOTTED, 0, callback)
```

### 7.13 Feed Paper

| Property | Description |
| --- | --- |
| Method | `fun printAndFeedPaper(length: Int, cb: IIcsCallback)`<br>`fun printAndLineFeed(cb: IIcsCallback)` |
| Function | `printAndFeedPaper`: prints the buffer and feeds the given length without cutting<br>`printAndLineFeed`: prints the buffer and feeds one line |
| Parameter | `length`: Int, feed length, in dots<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printAndFeedPaper(100, callback)
```

### 7.14 Cut Paper

| Property | Description |
| --- | --- |
| Method | `fun autoOut(cb: IIcsCallback)`<br>`fun partialCutAndFeedPaper(length: Int, cb: IIcsCallback)`<br>`fun fullCutAndFeedPaper(length: Int, cb: IIcsCallback)` |
| Function | `autoOut`: cuts the paper (partial cut) without feeding<br>`partialCutAndFeedPaper`: feeds the given length, then partial cut<br>`fullCutAndFeedPaper`: feeds the given length, then full cut |
| Parameter | `length`: Int, feed length, in dots<br>`cb`: result callback |
| Return Parameter | `code=0` means success |
| Restriction | Models with a cutter only. `partialCutAndFeedPaper` and `fullCutAndFeedPaper` are supported only on 80 mm models with a cutter |

Example:

```kotlin
line.printAndFeedPaper(100, callback)
line.autoOut(callback)
```

### 7.15 Retract Paper

| Property | Description |
| --- | --- |
| Method | `fun printAndQuitPaper(length: Int, cb: IIcsCallback)` |
| Function | Prints and retracts the paper. Used in label mode to pull the label back to the tear-off position |
| Parameter | `length`: Int, retract length, in dots<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
line.printAndQuitPaper(50, callback)
```

### 7.16 Transaction Printing

| Property | Description |
| --- | --- |
| Method | `fun enableTransMode(enable: Boolean, cb: IIcsCallback)`<br>`fun printTrans(cb: IIcsCallback)` |
| Function | `enableTransMode(true)`: enters transaction mode; later print commands are buffered in the printer<br>`printTrans`: submits the buffered commands at once and reports the print result<br>`enableTransMode(false)`: leaves transaction mode without printing |
| Parameter | `enable`: Boolean, `true` enter, `false` leave<br>`cb`: result callback |
| Return Parameter | `printTrans`: `code=0` means the whole job finished; other values are printer status codes |
| Restriction | Only some printer firmware reports print completion. On other models a callback after submission is not guaranteed |

Example:

```kotlin
line.enableTransMode(true, callback)
line.printText("Order #1001", TextStyle(), callback)
line.autoOut(callback)
line.printTrans(callback)
// Leave transaction mode before the page closes
line.enableTransMode(false, callback)
```

## 8. Label Printing

Label printing is available through `ICS.printer().canvasApi()` on devices that support labels. Call order:

1. Switch to label mode with `setConfig(PrinterConfigKey.MODE, "1", cb)` (see 9.4).
2. Call `initCanvas()` to initialize the canvas.
3. Call one or more `render*()` methods to add content.
4. Call `printCanvas()` to print.

Coordinates and sizes are in dots and must fit the print width of the label paper. Style fields are in 18.7.

### 8.1 Initialize Canvas

| Property | Description |
| --- | --- |
| Method | `fun initCanvas(style: LabelStyle, cb: IIcsCallback)` |
| Function | Initializes the canvas for the label size. Call it before each label. |
| Parameter | `style`: `LabelStyle`. `width` / `height` canvas size, `posX` / `posY` start offset, `enableReverse` reverse printing, `enableMirror` mirror printing<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
val canvas = ICS.printer().canvasApi()
canvas.initCanvas(LabelStyle(width = 400, height = 240), callback)
```

### 8.2 Draw Text

| Property | Description |
| --- | --- |
| Method | `fun renderText(text: String, style: LabelTextStyle, cb: IIcsCallback)` |
| Function | Draws text at the given position on the canvas |
| Parameter | `text`: String, text content<br>`style`: `LabelTextStyle`, position, font size, alignment, rotation, bold, etc.<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
canvas.renderText("Product Name", LabelTextStyle(posX = 20, posY = 20, textSize = 28, bold = true), callback)
```

### 8.3 Draw Barcode

| Property | Description |
| --- | --- |
| Method | `fun renderBarCode(code: String, style: LabelBarcodeStyle, cb: IIcsCallback)` |
| Function | Draws a 1D barcode at the given position on the canvas |
| Parameter | `code`: String, barcode content<br>`style`: `LabelBarcodeStyle`, position, symbology, module width, bar height, readable text and rotation<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
canvas.renderBarCode("1234567890", LabelBarcodeStyle(posX = 20, posY = 80, barHeight = 80), callback)
```

### 8.4 Draw QR Code

| Property | Description |
| --- | --- |
| Method | `fun renderQrCode(code: String, style: LabelQrStyle, cb: IIcsCallback)` |
| Function | Draws a QR code at the given position on the canvas. Labels support QR codes only. |
| Parameter | `code`: String, QR content<br>`style`: `LabelQrStyle`, position, module size, error correction level and rotation<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
canvas.renderQrCode("https://www.imin.sg", LabelQrStyle(posX = 280, posY = 20, dot = 4), callback)
```

### 8.5 Draw Image

| Property | Description |
| --- | --- |
| Method | `fun renderBitmap(bitmap: Bitmap, style: LabelBitmapStyle, cb: IIcsCallback)` |
| Function | Draws an image at the given position on the canvas |
| Parameter | `bitmap`: Bitmap<br>`style`: `LabelBitmapStyle`, position, black-and-white conversion, threshold and size<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
canvas.renderBitmap(logo, LabelBitmapStyle(posX = 20, posY = 160), callback)
```

### 8.6 Draw Shape

| Property | Description |
| --- | --- |
| Method | `fun renderArea(style: AreaStyle, cb: IIcsCallback)` |
| Function | Draws a rectangle, circle, oval or line on the canvas |
| Parameter | `style`: `AreaStyle`<br>`shape`: `RECT_FILL` filled rectangle, `RECT_WHITE` white rectangle, `RECT_REVERSE` inverted rectangle, `BOX` rectangle outline, `CIRCLE` circle, `OVAL` oval, `PATH` line<br>Rectangles, circles and ovals use `posX` / `posY` + `width` / `height`<br>Lines use `posX` / `posY` as the start and `endX` / `endY` as the end<br>`thick`: line width<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
canvas.renderArea(AreaStyle(shape = Shape.BOX, posX = 0, posY = 0, width = 400, height = 240, thick = 2), callback)
```

### 8.7 Print Canvas

| Property | Description |
| --- | --- |
| Method | `fun printCanvas(count: Int, cb: IIcsCallback)` |
| Function | Prints the current canvas |
| Parameter | `count`: Int, number of copies<br>`cb`: result callback |
| Return Parameter | `code=0` means success. `3012` means no label paper detected |

Example:

```kotlin
canvas.printCanvas(1, callback)
```

## 9. Printer Query and Settings

Query and settings APIs are available through `ICS.printer().queryApi()`.

### 9.1 Get Printer Status

| Property | Description |
| --- | --- |
| Method | `fun getStatus(cb: IIcsCallback)` |
| Function | Gets the current printer status |
| Parameter | `cb`: result callback |
| Return Parameter | `data.status`: int<br>`0`: normal<br>`3001`: not connected<br>`3002`: error<br>`3003`: cover open<br>`3004`: low voltage<br>`3005`: overheated<br>`3006`: cutter jammed<br>`3007`: out of paper<br>`3012`: no label paper detected |

Example:

```kotlin
ICS.printer().queryApi().getStatus(object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val status = JSONObject(result ?: "{}").optJSONObject("data")?.optInt("status")
        if (status == IcsErrorCode.ICS_PRINTER_PAPER_OUT) {
            // Ask the user to load paper.
        }
    }
})
```

### 9.2 Get Printer Information

| Property | Description |
| --- | --- |
| Method | `fun getInfo(key: String, cb: IIcsCallback)` |
| Function | Gets a specific item of printer information |
| Parameter | `key`: String, a `PrinterInfoKey` constant, see the table below<br>`cb`: result callback |
| Return Parameter | `data.value`: query result. Its type depends on `key` |

| `PrinterInfoKey` | `data.value` content |
| --- | --- |
| `MODEL_NAME` | Printer model. |
| `SERIAL_NUMBER` | Printer serial number. |
| `FIRMWARE_VERSION` | Firmware version. |
| `HARDWARE_VERSION` | Hardware version. |
| `SERVICE_VERSION` | Print service version. |
| `THERMAL_HEAD` | Thermal head information. |
| `PAPER_TYPE` | Current paper width, `80` or `58`. |
| `PRINT_MODE` | Current print mode, `0` receipt, `1` label. |
| `DENSITY` | Current print density. |
| `SPEED` | Current print speed. |
| `PRINT_DISTANCE` | Printed distance, in cm. |
| `CUT_TIMES` | Cutter count. |
| `DENSITY_LIST` | Available densities. |
| `SPEED_LIST` | Available speeds. |
| `PAPER_TYPE_LIST` | Available paper types. |
| `PATTERN_LIST` | Available modes. |
| `FONT_CODEPAGE` | Available code pages. |
| `USB_VID_PID` | VID/PID of the USB printer. |
| `USB_DEVICE_NAME` | USB device name. |
| `USB_PORT` | USB print port switch, `"1"` on, `"0"` off. |
| `STATUS_ALARM` | Status pop-up and sound switch, `"1"` on, `"0"` off. |
| `BOOT_DISTURB` | Do-not-disturb at boot, `"1"` on, `"0"` off. |

Example:

```kotlin
ICS.printer().queryApi().getInfo(PrinterInfoKey.MODEL_NAME, object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val model = JSONObject(result ?: "{}").optJSONObject("data")?.optString("value")
    }
})
```

### 9.3 Get Supported Printer Models

| Property | Description |
| --- | --- |
| Method | `fun getInstalledPrinterModels(cb: IIcsCallback)` |
| Function | Gets the list of printer models. The current version returns only the name of the connected printer |
| Parameter | `cb`: result callback |
| Return Parameter | `data.models`: Array, list of printer models |

Example:

```kotlin
ICS.printer().queryApi().getInstalledPrinterModels(callback)
```

### 9.4 Set Printer Parameters

| Property | Description |
| --- | --- |
| Method | `fun setConfig(key: String, value: String, cb: IIcsCallback)` |
| Function | Sets a printer parameter |
| Parameter | `key`: String, a `PrinterConfigKey` constant, see the table below<br>`value`: String. Allowed values depend on `key`<br>`cb`: result callback |
| Return Parameter | `code=0` means the parameter was set. Returns `1001` if the device does not support it |

| `PrinterConfigKey` | `value` |
| --- | --- |
| `DENSITY` | Query `DENSITY_LIST` first and pass a value from the list, for example `"150"`. |
| `SPEED` | `"0"` low, `"1"` medium, `"2"` high. `PrinterSpeed` constants are available. |
| `MODE` | `"0"` receipt, `"1"` label. |
| `PAGE_FORMAT` | `"58"` or `"80"`. |
| `ENCODE` | `"0"` default, `"1"` GB18030. |
| `CODEPAGE` | Query `FONT_CODEPAGE` first and pass an index from the list, for example `"0"`. |
| `CHARACTER_ENCODE` | `"GB18030"`, `"BIG-5"` or `"UTF-8"`. |
| `USB_PORT` | USB print port switch, `"1"` on, `"0"` off. Reconnect USB after switching. |
| `STATUS_ALARM` | Status pop-up and sound switch, `"1"` on, `"0"` off. |
| `BOOT_DISTURB` | Do-not-disturb at boot, `"1"` on, `"0"` off. Takes effect only when `STATUS_ALARM` is on. |

Example:

```kotlin
val query = ICS.printer().queryApi()
query.setConfig(PrinterConfigKey.DENSITY, "150", callback)
query.setConfig(PrinterConfigKey.SPEED, PrinterSpeed.MEDIUM.toString(), callback)
query.setConfig(PrinterConfigKey.CHARACTER_ENCODE, "UTF-8", callback)
```

## 10. Cash Drawer

Cash drawer APIs are available through `ICS.printer().cashDrawerApi()` on models with a cash drawer port.

### 10.1 Check Cash Drawer Support

| Property | Description |
| --- | --- |
| Method | `fun isSupported(cb: IIcsCallback)` |
| Function | Checks whether the device supports a cash drawer |
| Parameter | `cb`: result callback |
| Return Parameter | `data.supported`: Boolean, `true` supported, `false` not supported |

Example:

```kotlin
ICS.printer().cashDrawerApi().isSupported(object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val supported = JSONObject(result ?: "{}").optJSONObject("data")?.optBoolean("supported") == true
    }
})
```

### 10.2 Open Cash Drawer

| Property | Description |
| --- | --- |
| Method | `fun open(cb: IIcsCallback)` |
| Function | Opens the cash drawer. Confirm support with `isSupported()` first. |
| Parameter | `cb`: result callback |
| Return Parameter | `code=0` means the open command was sent. `data` is `null` |

Example:

```kotlin
ICS.printer().cashDrawerApi().open(callback)
```

### 10.3 Get Cash Drawer State

| Property | Description |
| --- | --- |
| Method | `fun isOpen(cb: IIcsCallback)` |
| Function | Checks whether the cash drawer is open |
| Parameter | `cb`: result callback |
| Return Parameter | `data.isOpen`: Boolean, `true` open, `false` closed |

Example:

```kotlin
ICS.printer().cashDrawerApi().isOpen(callback)
```

### 10.4 Set Cash Drawer Voltage

| Property | Description |
| --- | --- |
| Method | `fun setVoltage(level: Int, cb: IIcsCallback)` |
| Function | Sets the drive voltage level for the cash drawer. It must match the connected drawer |
| Parameter | `level`: Int, voltage level `1`, `2` or `3`. The voltage of each level depends on the model<br>`cb`: result callback |
| Return Parameter | `code=0` means the level was set. Returns `1006` if `level` is not in `1..3` |

Example:

```kotlin
ICS.printer().cashDrawerApi().setVoltage(2, callback)
```

## 11. Scanner Configuration

Scanner APIs are available through `ICS.scanner()`. For every setting API, `code=0` only means the configuration request was sent. Confirm the result with a real scan. Invalid parameters return `4004`, and `4003` means no scanner was detected.

Scan results are delivered by a system broadcast:

- Action: `com.imin.scanner.api.RESULT_ACTION`
- String extra: `decode_data_str`
- Byte array extra: `decode_data`

### 11.1 Apply a Complete Configuration

| Property | Description |
| --- | --- |
| Method | `fun applyConfig(config: ScannerConfig, cb: IIcsCallback)` |
| Function | Sends a full set of scanner output settings at once. Only non-`null` fields are sent. Prefer this method. |
| Parameter | `config`: `ScannerConfig`, fields in the table below<br>`cb`: result callback |
| Return Parameter | `code=0` means the configuration request was sent |

| Field | Type | Values |
| --- | --- | --- |
| `outputMode` | Int? | `0` no output, `1` keyboard emulation, `2` fill the input field directly. |
| `suffix` | String? | `0` TAB, `1` Enter, `2` space, `3` overwrite. Values can be combined, such as `"012"`. |
| `broadcastEnabled` | Boolean? | Whether to send the scan result broadcast. |
| `broadcastAction` | String? | Broadcast action. Default: `com.imin.scanner.api.RESULT_ACTION`. |
| `broadcastExtraStr` | String? | String result extra key. Default: `decode_data_str`. |
| `broadcastExtraByte` | String? | Byte array result extra key. Default: `decode_data`. |
| `soundEnabled` | Boolean? | Whether to play the scan sound. Ignored by earlier firmware that does not support it. |

Example:

```kotlin
val config = ScannerConfig(
    outputMode = 2,
    suffix = "1",
    broadcastEnabled = true,
    broadcastAction = "com.imin.scanner.api.RESULT_ACTION",
    broadcastExtraStr = "decode_data_str",
    broadcastExtraByte = "decode_data",
    soundEnabled = true
)
ICS.scanner().applyConfig(config, callback)
```

### 11.2 Individual Settings

When you change one setting at a time, the scanner may reset other basic settings to their defaults. Prefer `applyConfig()`.

| Method | Parameter | Description |
| --- | --- | --- |
| `fun setOutputMode(mode: Int, cb: IIcsCallback)` | `mode`: `0` no output, `1` keyboard emulation, `2` direct fill | Sets the output mode. |
| `fun setSuffix(suffix: String, cb: IIcsCallback)` | `suffix`: `0` TAB, `1` Enter, `2` space, `3` overwrite. Can be combined | Sets the suffix. |
| `fun setBroadcastEnabled(enabled: Boolean, cb: IIcsCallback)` | `enabled`: `true` on, `false` off | Turns the result broadcast on or off. |
| `fun setBroadcastAction(action: String, cb: IIcsCallback)` | `action`: broadcast action | Sets the broadcast action. |
| `fun setBroadcastExtra(strKey: String, byteKey: String, cb: IIcsCallback)` | `strKey`: string result extra key<br>`byteKey`: byte array result extra key | Sets the broadcast extra keys. |
| `fun setSoundEnabled(enabled: Boolean, cb: IIcsCallback)` | `enabled`: `true` on, `false` off | Turns the scan sound on or off. |

Return parameter: `code=0` means the configuration request was sent.

Example:

```kotlin
ICS.scanner().setOutputMode(2, callback)
ICS.scanner().setSuffix("1", callback)
```

### 11.3 Receive Scan Results

```kotlin
val receiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra("decode_data_str")
        val bytes = intent.getByteArrayExtra("decode_data")
    }
}
context.registerReceiver(receiver, IntentFilter("com.imin.scanner.api.RESULT_ACTION"))
```

## 12. Electronic Scale

Scale APIs are available through `ICS.scale()`. The scale works by register-and-push: register a listener first, then call `start()`, and weight data is pushed to the listener continuously.

Control methods return a Kotlin `Result<Unit>`. `isSuccess` means success; on failure, get the reason from `exceptionOrNull()?.message`, which ends with the error code, for example `(code=7001)`. Control callbacks run on a Binder thread, so switch to the main thread before updating the UI.

### 12.1 Register and Unregister a Listener

| Property | Description |
| --- | --- |
| Method | `fun registerListener(listener: ScaleListener)`<br>`fun unregisterListener(listener: ScaleListener)` |
| Function | Registers or unregisters a scale data listener. Multiple listeners are allowed. Unregistering does not stop the scale; call `stop()` when you no longer need it. |
| Parameter | `listener`: `ScaleListener`<br>`onScaleData(data: ScaleData)`: data received, on the main thread<br>`onError(errorCode: Int, message: String)`: an error occurred |
| Return Parameter | None. The pushed `ScaleData` fields are in the table below |

`ScaleData` fields, grouped by `type`:

| Field | Type | `type` | Description |
| --- | --- | --- | --- |
| `type` | `ScaleDataType` | - | `RESULT` weight, `STATUS` status, `PRICE` pricing, `ERROR` error. |
| `net` | Int | `RESULT` | Net weight, in grams. |
| `tare` | Int | `RESULT` | Tare weight, in grams. |
| `isStable` | Boolean | `RESULT` | Whether the weight is stable. |
| `ret` | Int | `RESULT` | Scale status: `-2` overweight, `-3` calibrate zero, `-4` calibrate a point, `-5` zeroing at startup failed, please restart, `-6` no weight data, `-7` data checksum error, `-8` weight data error. |
| `isLightWeight` | Boolean | `STATUS` | Whether the weight is below the minimum. |
| `overload` | Boolean | `STATUS` | Whether the scale is overloaded. |
| `clearZeroErr` | Boolean | `STATUS` | Whether zeroing failed. |
| `calibrationErr` | Boolean | `STATUS` | Whether calibration failed. |
| `unit` | Int | `PRICE` | Price unit: `0` gram, `1` 100 g, `2` 500 g, `3` kilogram. |
| `unitPrice` | String | `PRICE` | Unit price. |
| `totalPrice` | String | `PRICE` | Total price. |
| `errorCode` | Int | `ERROR` | Error code. |

Example:

```kotlin
val listener = object : ScaleListener {
    override fun onScaleData(data: ScaleData) {
        when (data.type) {
            ScaleDataType.RESULT -> {
                val netGrams = data.net
                val stable = data.isStable
            }
            ScaleDataType.STATUS -> {
                val overload = data.overload
            }
            ScaleDataType.PRICE -> {
                val totalPrice = data.totalPrice
            }
            ScaleDataType.ERROR -> Unit
        }
    }

    override fun onError(errorCode: Int, message: String) {
        // Handle the scale error.
    }
}
ICS.scale().registerListener(listener)
```

### 12.2 Start Weighing

| Property | Description |
| --- | --- |
| Method | `fun start(callback: (Result<Unit>) -> Unit)` |
| Function | Connects to the scale and starts pushing weight data |
| Parameter | `callback`: result callback |
| Return Parameter | `Result.isSuccess`: whether the connection succeeded |

Example:

```kotlin
ICS.scale().start { result ->
    if (result.isFailure) {
        val message = result.exceptionOrNull()?.message
    }
}
```

### 12.3 Stop Weighing

| Property | Description |
| --- | --- |
| Method | `fun stop(callback: (Result<Unit>) -> Unit)` |
| Function | Stops pushing data and disconnects the scale |
| Parameter | `callback`: result callback |
| Return Parameter | `Result.isSuccess`: whether the call succeeded |

Example:

```kotlin
ICS.scale().unregisterListener(listener)
ICS.scale().stop { }
```

### 12.4 Tare

| Property | Description |
| --- | --- |
| Method | `fun tare(callback: (Result<Unit>) -> Unit)` |
| Function | Uses the current weight on the scale as the tare |
| Parameter | `callback`: result callback |
| Return Parameter | `Result.isSuccess`: whether the call succeeded |

Example:

```kotlin
ICS.scale().tare { result -> }
```

### 12.5 Zero

| Property | Description |
| --- | --- |
| Method | `fun zero(callback: (Result<Unit>) -> Unit)` |
| Function | Resets the reading to zero when the platter is empty |
| Parameter | `callback`: result callback |
| Return Parameter | `Result.isSuccess`: whether the call succeeded |

Example:

```kotlin
ICS.scale().zero { result -> }
```

### 12.6 Digital Tare

| Property | Description |
| --- | --- |
| Method | `fun digitalTare(grams: Int, callback: (Result<Unit>) -> Unit)` |
| Function | Sets a tare value directly, without placing the container on the scale |
| Parameter | `grams`: Int, tare in grams, `0..999999`<br>`callback`: result callback |
| Return Parameter | `Result.isSuccess`: whether the call succeeded |

Example:

```kotlin
ICS.scale().digitalTare(100) { result -> }
```

### 12.7 Extended Commands and Queries

| Property | Description |
| --- | --- |
| Method | `fun sendCommand(key: String, params: Map<String, Any>? = null, callback: (Result<Unit>) -> Unit)`<br>`fun query(key: String, callback: (Result<String>) -> Unit)` |
| Function | `sendCommand`: sends an extended control command, such as setting the unit, unit price or buzzer<br>`query`: queries scale parameters, such as capacity, minimum weight or firmware version |
| Parameter | `key`: a `ScaleCommand` constant<br>Control: `SET_UNIT`, `SET_UNIT_PRICE`, `SET_BUZZER_STATUS`, `SET_MODE`, etc.<br>Query: `CURRENT_WEIGHT`, `CAPACITY`, `MINIMUM_WEIGHT`, `MAX_WEIGHT`, `FIRMWARE_VERSION`, `GET_UNIT`, `GET_UNIT_PRICE`, etc.<br>`params`: command parameters<br>`callback`: result callback |
| Return Parameter | `sendCommand`: `Result.isSuccess`, whether the call succeeded<br>`query`: `Result.getOrNull()`, the query result string |

Example:

```kotlin
ICS.scale().query(ScaleCommand.CAPACITY) { result ->
    val capacity = result.getOrNull()
}
```

## 13. Status Indicator Light

Indicator light APIs are available through `ICS.light()`. Call order: `isSupported()` → `connect()` → turn on or off → `close()`.

### 13.1 Check Indicator Light Support

| Property | Description |
| --- | --- |
| Method | `fun isSupported(cb: IIcsCallback)` |
| Function | Checks whether a status indicator light is connected |
| Parameter | `cb`: result callback |
| Return Parameter | `data.supported`: Boolean, `true` supported, `false` not supported |

Example:

```kotlin
ICS.light().isSupported(callback)
```

### 13.2 Connect the Indicator Light

| Property | Description |
| --- | --- |
| Method | `fun connect(cb: IIcsCallback)` |
| Function | Opens the USB connection to the light. Connect before turning the light on or off. |
| Parameter | `cb`: result callback |
| Return Parameter | `data.connected`: Boolean, whether the connection succeeded<br>Returns `1001` if there is no light and `1003` without USB permission |

Example:

```kotlin
ICS.light().connect(callback)
```

### 13.3 Green / Red / Off

| Property | Description |
| --- | --- |
| Method | `fun turnOnGreen(cb: IIcsCallback)`<br>`fun turnOnRed(cb: IIcsCallback)`<br>`fun turnOff(cb: IIcsCallback)` |
| Function | Turns on the green light, turns on the red light, or turns the light off |
| Parameter | `cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
ICS.light().turnOnGreen(callback)
```

### 13.4 Control a Single LED

| Property | Description |
| --- | --- |
| Method | `fun setLedState(id: Int, state: Int, cb: IIcsCallback)` |
| Function | Turns a single LED on or off |
| Parameter | `id`: Int, `0` green, `1` red<br>`state`: Int, `0` off, `1` on<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
ICS.light().setLedState(1, 1, callback)
```

### 13.5 Disconnect the Indicator Light

| Property | Description |
| --- | --- |
| Method | `fun close(cb: IIcsCallback)` |
| Function | Releases the USB connection to the light |
| Parameter | `cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
ICS.light().close(callback)
```

## 14. PSAM

PSAM APIs are available through `ICS.psam()` on models with a PSAM slot. Call order: `isSupported()` → `open()` to power on and read the ATR → `command()` to exchange APDUs → `close()` to power off.

`data.ret` is the low-level result code. `0` means success and a negative value means failure; for example, `-2405` means the card was removed.

Constants:

| Constant | Value | Description |
| --- | --- | --- |
| `PsamApi.NORMAL_SLOT` | `0x01` | Normal PSAM slot. |
| `PsamApi.FAST_SLOT` | `0x41` | High-speed PSAM slot. |
| `PsamApi.VCC_5V` | `1` | 5V supply. |
| `PsamApi.VCC_3V` | `2` | 3V supply. |
| `PsamApi.VCC_1P8V` | `3` | 1.8V supply. |

### 14.1 Check PSAM Support

| Property | Description |
| --- | --- |
| Method | `fun isSupported(cb: IIcsCallback)` |
| Function | Checks whether the model supports PSAM |
| Parameter | `cb`: result callback |
| Return Parameter | `data.supported`: Boolean |

Example:

```kotlin
ICS.psam().isSupported(callback)
```

### 14.2 Open the Card

| Property | Description |
| --- | --- |
| Method | `fun open(slot: Int, vccMode: Int, cb: IIcsCallback)` |
| Function | Powers on and resets the card, and reads the ATR |
| Parameter | `slot`: Int, slot, `NORMAL_SLOT` or `FAST_SLOT`<br>`vccMode`: Int, supply voltage, `VCC_5V` / `VCC_3V` / `VCC_1P8V`<br>`cb`: result callback |
| Return Parameter | `data.ret`: int, low-level result code<br>`data.atr`: String, card answer-to-reset as a hex string |

Example:

```kotlin
ICS.psam().open(PsamApi.NORMAL_SLOT, PsamApi.VCC_5V, callback)
```

### 14.3 Send an APDU

| Property | Description |
| --- | --- |
| Method | `fun command(slot: Int, apduHex: String, cb: IIcsCallback)`<br>`fun commandNew(slot: Int, apduHex: String, cb: IIcsCallback)` |
| Function | Sends an APDU to the card and receives the response. `commandNew` uses the newer low-level channel with the same parameters and result. |
| Parameter | `slot`: Int, slot<br>`apduHex`: String, hex APDU. Spaces are allowed<br>Frame format: `CLA INS P1 P2 Lc(2 bytes) DATA Le(2 bytes)`. `Lc` and `Le` are 2-byte big-endian, which differs from standard ISO 7816<br>`cb`: result callback |
| Return Parameter | `data.ret`: int, low-level result code<br>`data.respLen`: int, response data length. `-1` means the length is invalid<br>`data.data`: String, response data (hex)<br>`data.sw`: String, status word SW1SW2, for example `9000`<br>`data.resp`: String, full response (length header + data + SW)<br>If the length header does not match the actual data length, `1006` is returned and the frame is not sent to the card |

Example:

```kotlin
// Select PSE "1PAY.SYS.DDF01": 14 data bytes (Lc=000E), expect up to 256 bytes (Le=0100)
val apdu = "00A40400 000E 315041592E5359532E4444463031 0100"
ICS.psam().command(PsamApi.NORMAL_SLOT, apdu, object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val data = JSONObject(result ?: "{}").optJSONObject("data")
        val sw = data?.optString("sw")
    }
})
```

### 14.4 Set Card Parameters

| Property | Description |
| --- | --- |
| Method | `fun setDevPara(slot: Int, clkSel: Int, mode: Int, pps: Int, cb: IIcsCallback)` |
| Function | Sets card channel parameters. Usually called before `open()` according to the card specification |
| Parameter | `slot`: Int, slot<br>`clkSel`: Int, clock selection<br>`mode`: Int, card mode<br>`pps`: Int, PPS protocol parameter<br>`cb`: result callback |
| Return Parameter | `data.ret`: int, low-level result code |

Example:

```kotlin
ICS.psam().setDevPara(PsamApi.NORMAL_SLOT, 0, 0, 0, callback)
```

### 14.5 Close the Card

| Property | Description |
| --- | --- |
| Method | `fun close(slot: Int, cb: IIcsCallback)` |
| Function | Powers off the card |
| Parameter | `slot`: Int, slot<br>`cb`: result callback |
| Return Parameter | `data.ret`: int, low-level result code |

Example:

```kotlin
ICS.psam().close(PsamApi.NORMAL_SLOT, callback)
```

## 15. GlowEdge Light Strip

GlowEdge APIs are available through `ICS.glowEdge()` on devices with a light strip. Queries and settings work only after `connect()` succeeds; otherwise they return `8004`.

If a setting returns `8003`, the device management platform controls that setting, and the app should not keep retrying it.

### 15.1 Connect and Disconnect

| Property | Description |
| --- | --- |
| Method | `fun connect(cb: IIcsCallback)`<br>`fun disconnect(cb: IIcsCallback)` |
| Function | Connects to or disconnects from the light strip service |
| Parameter | `cb`: result callback |
| Return Parameter | `code=0` means success. Returns `1008` while a connection is in progress and `8004` if the light strip service is unavailable |

Example:

```kotlin
ICS.glowEdge().connect(callback)
```

### 15.2 Get Current Configuration

| Property | Description |
| --- | --- |
| Method | `fun getConfig(cb: IIcsCallback)` |
| Function | Gets the current light strip configuration |
| Parameter | `cb`: result callback |
| Return Parameter | `data`: Object. Fields are in the table below |

`data` fields:

| Field | Type | Description |
| --- | --- | --- |
| `power_switch` | int | `0` off, `1` on. |
| `brightness_percent` | int | Brightness percentage, `0..100`. |
| `standby_effect` | String | Standby effect: `breath`, `static`, `colorful`. |
| `sleep_timer_seconds` | int | Sleep timer: `1`, `30`, `60`, `300`, in seconds. |
| `notification_effect` | String | Notification effect: `flash`, `off`. |
| `color_source` | String | Color source: `preset_0` to `preset_7`, `custom`, `brand`. |
| `custom_color` | Object | Custom color with `r`, `g` and `b`, each `0..255`. |
| `brand_color` | Object | Brand color. May be absent if not configured. |
| `is_rgb_light` | boolean | Whether RGB lighting is supported. |
| `is_kc_controlled` | boolean | Whether the current configuration is controlled by KiwiCloud. |

Example:

```kotlin
ICS.glowEdge().getConfig(callback)
```

### 15.3 Get Light Strip Properties

| Property | Description |
| --- | --- |
| Method | `fun isRgbLight(cb: IIcsCallback)`<br>`fun isKcControlled(cb: IIcsCallback)`<br>`fun getProtocolInfo(cb: IIcsCallback)` |
| Function | `isRgbLight`: whether the strip is RGB and supports color settings<br>`isKcControlled`: whether the device management platform controls the strip settings<br>`getProtocolInfo`: gets the light strip service protocol information |
| Parameter | `cb`: result callback |
| Return Parameter | `isRgbLight`: `data.is_rgb_light`, Boolean<br>`isKcControlled`: `data.is_kc_controlled`, Boolean<br>`getProtocolInfo`: `data.protocol_version` protocol version, `data.service_version` service version, `data.extension_methods` supported extension methods |

Example:

```kotlin
ICS.glowEdge().isRgbLight(callback)
```

### 15.4 Turn the Light Strip On or Off

| Property | Description |
| --- | --- |
| Method | `fun setPowerSwitch(value: Int, cb: IIcsCallback)` |
| Function | Turns the light strip on or off |
| Parameter | `value`: Int, `0` off, `1` on<br>`cb`: result callback |
| Return Parameter | `code=0` means success. An invalid value returns `8001` |

Example:

```kotlin
ICS.glowEdge().setPowerSwitch(1, callback)
```

### 15.5 Set Brightness

| Property | Description |
| --- | --- |
| Method | `fun setBrightness(percent: Int, cb: IIcsCallback)` |
| Function | Sets the light strip brightness |
| Parameter | `percent`: Int, brightness percentage `0..100`<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
ICS.glowEdge().setBrightness(60, callback)
```

### 15.6 Set Standby Effect

| Property | Description |
| --- | --- |
| Method | `fun setStandbyEffect(effect: String, cb: IIcsCallback)` |
| Function | Sets the lighting effect in standby |
| Parameter | `effect`: String, `breath`, `static` or `colorful`, as supported by the device<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
ICS.glowEdge().setStandbyEffect("breath", callback)
```

### 15.7 Set Sleep Timer

| Property | Description |
| --- | --- |
| Method | `fun setSleepTimer(seconds: Int, cb: IIcsCallback)` |
| Function | Sets how long the light strip waits before sleeping |
| Parameter | `seconds`: Int, `1`, `30`, `60` or `300` seconds<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
ICS.glowEdge().setSleepTimer(60, callback)
```

### 15.8 Set Notification Effect

| Property | Description |
| --- | --- |
| Method | `fun setNotificationEffect(effect: String, cb: IIcsCallback)` |
| Function | Sets the lighting effect when a notification arrives |
| Parameter | `effect`: String, `flash` or `off`<br>`cb`: result callback |
| Return Parameter | `code=0` means success |

Example:

```kotlin
ICS.glowEdge().setNotificationEffect("flash", callback)
```

### 15.9 Notification App Whitelist

| Property | Description |
| --- | --- |
| Method | `fun setNotificationWhitelist(packageNames: List<String>, cb: IIcsCallback)`<br>`fun getNotificationWhitelist(cb: IIcsCallback)` |
| Function | Sets or gets the apps that can trigger the notification flash |
| Parameter | `packageNames`: app package names. An empty list clears the whitelist so every app can trigger it<br>`cb`: result callback |
| Return Parameter | `setNotificationWhitelist`: `code=0` means success<br>`getNotificationWhitelist`: `data.notification_whitelist`, array of package names. An empty array means no whitelist is set |

Example:

```kotlin
ICS.glowEdge().setNotificationWhitelist(listOf("com.example.message"), callback)
ICS.glowEdge().getNotificationWhitelist(callback)
```

### 15.10 Set Color

| Property | Description |
| --- | --- |
| Method | `fun setColorSource(source: String, cb: IIcsCallback)`<br>`fun setCustomColor(red: Int, green: Int, blue: Int, cb: IIcsCallback)` |
| Function | `setColorSource`: selects the color source<br>`setCustomColor`: sets the custom color |
| Parameter | `source`: String, `preset_0` to `preset_7` for preset colors, `custom` for the custom color, `brand` for the brand color (unavailable if the device has no brand color configured)<br>`red` / `green` / `blue`: Int, each component `0..255`<br>`cb`: result callback |
| Return Parameter | `code=0` means success. An invalid value returns `8001` |
| Note | Check support with `isRgbLight()` before setting colors |

Example:

```kotlin
ICS.glowEdge().setCustomColor(16, 128, 255, callback)
ICS.glowEdge().setColorSource("custom", callback)
```

## 16. Resource Release and Checklist

| Feature | Release action |
| --- | --- |
| Electronic scale | Call `unregisterListener()`, then `stop()`. |
| Status indicator light | Call `close()`. |
| PSAM | Call `close()`. |
| GlowEdge | Call `disconnect()`. |
| Transaction printing | Call `enableTransMode(false)`. |
| Status bar / navigation bar | If hidden, call `setHideStatusBar(false)` / `setHideNavigationBar(false)`. |
| iCS SDK | Call `ICS.release()`. |

Checklist:

- [ ] Call device features after `onConnected()`.
- [ ] Check device support before calling hardware features.
- [ ] Handle every callback by `code`.
- [ ] Limit retries for `1007` and `1008`.
- [ ] Switch to the main thread before updating the UI from `IIcsCallback`.
- [ ] Use printer settings returned by the device query.
- [ ] Prefer `applyConfig()` for scanner configuration.
- [ ] When a page ends, unregister scale listeners and close the indicator light, PSAM and GlowEdge connections.
- [ ] Do not log card data, payment data, serial numbers, IMEI, MAC addresses or other sensitive content.

## 17. Device Information Data Reference

### 17.1 `DisplayInfo`

| Field | Type | Description |
| --- | --- | --- |
| `name` | String | Display name. |
| `displayId` | Integer | Display ID. |
| `state` | Integer | Display state: `1` off, `2` on, `3` doze, `4` doze suspended. |
| `width` | Integer | Width, in pixels. |
| `height` | Integer | Height, in pixels. |
| `density` | Float | Density, in dpi. |
| `refreshRate` | Float | Refresh rate, in frames per second. |

### 17.2 `MemoryInfo`

| Field | Type | Description |
| --- | --- | --- |
| `totalRam` | String | Total RAM, in bytes. |
| `availableram` | String | Available RAM, in bytes. |
| `totalInternalStorage` | String | Total internal storage, in bytes. |
| `availablestorage` | String | Available internal storage, in bytes. |

### 17.3 `MemoryDetail`

| Field | Type | Description |
| --- | --- | --- |
| `totalMemory` | String | Total memory, in bytes. |
| `availableMemory` | String | Available memory, in bytes. |
| `usedMemory` | String | Used memory, in bytes. |
| `freeMemory` | String | Free memory. |
| `buffers` | String | Buffers. |
| `cached` | String | Cached. |
| `shmem` | String | Shared memory. |
| `sreclaimable` | String | Reclaimable kernel memory. |
| `swapTotal` | String | Total swap. |
| `swapFree` | String | Free swap. |
| `swap` | String | Used swap. |

### 17.4 `StorageDetail`

| Field | Type | Description |
| --- | --- | --- |
| `totalStorage` | String | Total storage. |
| `availableStorage` | String | Available storage. |
| `usedStorage` | String | Used storage. |
| `disks` | Array | Disks. Each item has `diskId`, `size`, `label` and `sysPath`. |
| `volumes` | Array | Storage volumes. Each item has `id`, `type`, `state`, `fsType`, `fsUuid` and `path`. |

### 17.5 `CPUDetail`

| Field | Type | Description |
| --- | --- | --- |
| `model` | String | CPU model. |
| `manufacturer` | String | CPU manufacturer. |
| `revision` | String | CPU revision. |
| `architecture` | String | CPU architecture. |
| `cores` | String | Number of cores. |
| `totalCPU` | String | Total CPU information. |
| `usedCPU` | String | CPU usage information. |
| `cpuTemperatureAlert` | Double | CPU temperature alert threshold. |
| `cpu` | Array | Per-core information. Each item has `online` whether the core is online, `frequency` current frequency, `minfreq` minimum frequency, `maxfreq` maximum frequency, `frequencyList` available frequencies, `mode` governor and `modeList` available governors. |

### 17.6 `BatteryDetail`

| Field | Type | Description |
| --- | --- | --- |
| `batteryLevel` | String | Battery level. Not returned on models without a battery. |
| `batteryStatus` | String | Charging status. Same values as Android `BatteryManager.BATTERY_STATUS_*`. |
| `batteryPlugType` | String | Power source. Same values as Android `BatteryManager.BATTERY_PLUGGED_*`. |
| `batteryHealth` | String | Estimated battery health (percent), calculated from the cycle count. |
| `batteryCycle` | Integer | Cycle count. |
| `batteryCurrent` | String | Current. |
| `batteryCapacity` | String | Current capacity. |
| `batteryRatedCapacity` | String | Rated capacity. |
| `batteryTemperatureAlert` | Double | Battery temperature alert threshold. |
| `manufactureDate` | String | Manufacture date. |
| `serialNumber` | String | Battery serial number. |
| `batteryPartNumber` | String | Battery part number. |

### 17.7 `SoftwareInfo`

| Field | Type | Description |
| --- | --- | --- |
| `androidVersion` | String | Android version, for example `13`. |
| `androidBuildNumber` | String | Build number. |
| `androidBuildTime` | String | Build time in RFC 3339 format. |
| `securityPatchLevel` | String | Security patch level, for example `2025-05-01`. |
| `deviceKernelVersion` | String | Kernel version. |
| `bootloaderVersion` | String | Bootloader version. |
| `primaryLanguageCode` | String | Primary system language in BCP 47 format. |
| `buildType` | String | Build type: `user`, `userdebug` or `eng`. |
| `supportedAbis` | Array | Supported ABIs. |
| `deviceBuildSignature` | String | SHA-256 of the system signature. Can be used to check whether the system was modified. |
| `icsversion` | String | iCS service version. |
| `icpversion` | String | Configuration service version. |
| `systemUpdateInfo` | Object | System update information: `updateStatus` update status, `updateReceivedTime` when the update was first received. |

### 17.8 `HardwareInfo`

| Field | Type | Description |
| --- | --- | --- |
| `brand` | String | Device brand, for example `iMin`. |
| `manufacturer` | String | Manufacturer, for example `iMin Technology`. |
| `model` | String | Device model, for example `I26M01`. |
| `deviceName` | String | Device name, for example `Swift 3`. |
| `product_code` | String | Product code. |
| `hardware` | String | Hardware platform, for example `mt8781`. |
| `soc` | String | Chip vendor, for example `Mediatek`. |
| `deviceBasebandVersion` | String | Baseband version. |
| `serialNumber` | String | Device serial number. |
| `enterpriseSpecificId` | String | Enterprise-specific device ID. |
| `batteryShutdownTemperatures` / `batteryThrottlingTemperatures` | Number[] | Shutdown / throttling temperature thresholds of each battery (°C). |
| `cpuShutdownTemperatures` / `cpuThrottlingTemperatures` | Number[] | Shutdown / throttling temperature thresholds of each CPU (°C). |
| `gpuShutdownTemperatures` / `gpuThrottlingTemperatures` | Number[] | Shutdown / throttling temperature thresholds of each GPU (°C). |
| `skinShutdownTemperatures` / `skinThrottlingTemperatures` | Number[] | Device skin shutdown / throttling temperature thresholds (°C). |

Temperature threshold fields are returned only when the device policy allows it; most devices omit them.

### 17.9 `NetworkInfo`

| Field | Type | Description |
| --- | --- | --- |
| `imei` | String | IMEI number. |
| `meid` | String | MEID number. CDMA devices only. |
| `wifiIP` | String | Wi-Fi IP address. |
| `wifiMacAddress` | String | Wi-Fi MAC address. |
| `btmac` | String | Bluetooth MAC address. |
| `lan_mac` | String | Ethernet MAC address. |
| `telephonyInfos` | Array | Information for each SIM card. Each item has `phoneNumber` and `carrierName`. Empty when there is no SIM card. |

## 18. Print Style Reference

Every style field has a default value, so set only the fields you want to change. Each print call applies the full style, so it never carries over styles from earlier calls.

### 18.1 `BaseStyle`

| Field | Type | Default | Description |
| --- | --- | --- | --- |
| `width` | Int | `0` | Content width (dots). `0` uses the paper width. |
| `height` | Int | `0` | Line height (dots). `0` fits the content. |
| `align` | `Align` | `LEFT` | Alignment: `LEFT`, `CENTER`, `RIGHT`. |
| `posX` | Int | `0` | Left start offset (dots). |

### 18.2 `TextStyle`

| Field | Type | Default | Description |
| --- | --- | --- | --- |
| `textSize` | Int | `24` | Font size. |
| `bold` | Boolean | `false` | Bold. |
| `italic` | Boolean | `false` | Italic. |
| `underline` | Boolean | `false` | Underline. |
| `strikethrough` | Boolean | `false` | Strikethrough. |
| `antiColor` | Boolean | `false` | Inverted printing (white on black). |
| `textSpace` | Int | `0` | Character spacing (dots). |
| `lineSpacing` | Float | `0` | Line spacing multiplier. `0` means 1.0. |
| `font` | String | `""` | Font name or path. An empty string uses the default font. |
| `posX` | Int | `0` | Left start offset (dots). |
| `align` | `Align` | `LEFT` | Alignment. |

### 18.3 `BarcodeStyle`

| Field | Type | Default | Description |
| --- | --- | --- | --- |
| `symbology` | `Symbology` | `CODE128` | Symbology: `UPCA`, `UPCE`, `EAN13`, `EAN8`, `CODE39`, `ITF`, `CODABAR`, `CODE93`, `CODE128`, `GS1_128`, `GS1_DATABAR_*`. |
| `dotWidth` | Int | `2` | Minimum module width (dots). |
| `barHeight` | Int | `72` | Bar height (dots). |
| `readable` | `HumanReadable` | `HIDE` | Readable text: `HIDE` none, `POS_ONE` below, `POS_TWO` above, `POS_THREE` above and below. |
| `align` | `Align` | `LEFT` | Alignment. |
| `width` | Int | `0` | Barcode area width. `0` fits the content. |
| `height` | Int | `0` | Barcode area height. `0` fits the content. |

### 18.4 `QrStyle`

| Field | Type | Default | Description |
| --- | --- | --- | --- |
| `symbology` | Int | `TwoDSymbology.QR` | Type: `QR`, `PDF417`, `DATA_MATRIX`, `AZTEC`, `MAXI_CODE`. Ignored by `printQrCode`. |
| `dot` | Int | `6` | Module size (dots). |
| `errorLevel` | Int | `1` | Error correction level. QR: `0` L, `1` M, `2` Q, `3` H. |
| `align` | `Align` | `LEFT` | Alignment. |
| `width` / `height` | Int | `0` | Area size. `0` fits the content. |
| `columns` / `rows` | Int | `0` | Columns / rows, for PDF417 and DataMatrix. |
| `moduleWidth` / `rowHeight` | Int | `0` | Module width / row height, for PDF417. |
| `selectOptions` | Int | `0` | Options, for PDF417. |
| `symbolType` | Int | `0` | Symbol type, for DataMatrix. |
| `modeType` | Int | `0` | Mode, for Aztec and MaxiCode. |
| `dataLayers` | Int | `0` | Data layers, for Aztec. |

### 18.5 `DoubleQrStyle`

| Field | Type | Default | Description |
| --- | --- | --- | --- |
| `size` | Int | `0` | QR size. `0` uses the default size. |
| `qr1MarginLeft` / `qr2MarginLeft` | Int | `0` | Left margin of the left / right QR code. |
| `qr1Level` / `qr2Level` | Int | `0` | Error correction level of the left / right QR code. |
| `qr1Version` / `qr2Version` | Int | `0` | Version of the left / right QR code. `0` is automatic. |

### 18.6 `BitmapStyle`

| Field | Type | Default | Description |
| --- | --- | --- | --- |
| `algorithm` | `ImageAlgorithm` | `BINARIZATION` | Black-and-white conversion: `BINARIZATION` for text and line art, `DITHERING` for photos. |
| `value` | Int | `128` | Binarization threshold `0..255`. Ignored with `DITHERING`. |
| `align` | `Align` | `LEFT` | Alignment. |
| `width` | Int | `0` | Print width. `0` uses the original width. |
| `height` | Int | `0` | Print height. `0` scales proportionally to the width. |

### 18.7 Label Styles

| Style | Fields and defaults |
| --- | --- |
| `LabelStyle` | `width=0`, `height=0`, `posX=0`, `posY=0`, `enableReverse=false`, `enableMirror=false` |
| `LabelTextStyle` | `posX=0`, `posY=0`, `textSize=24`, `width=-1`, `height=-1`, `align=LabelAlign.DEFAULT`, `rotate=Rotate.ROTATE_0`, `textSpace=0`; `bold`, `underline`, `strikethrough`, `italic` and `antiColor` are all `false` |
| `LabelBarcodeStyle` | `posX=0`, `posY=0`, `dotWidth=2`, `barHeight=162`, `readable=HumanReadable.HIDE`, `symbology=Symbology.CODE128`, `align=LabelAlign.DEFAULT`, `rotate=Rotate.ROTATE_0`, `width=-1`, `height=-1` |
| `LabelQrStyle` | `posX=0`, `posY=0`, `dot=4`, `errorLevel=ErrorLevel.L`, `rotate=Rotate.ROTATE_0`, `width=-1`, `height=-1` |
| `LabelBitmapStyle` | `posX=0`, `posY=0`, `algorithm=ImageAlgorithm.BINARIZATION`, `value=200`, `width=-1`, `height=-1` |
| `AreaStyle` | `shape=Shape.RECT_FILL`, `posX=0`, `posY=0`, `width=50`, `height=50`, `endX=50`, `endY=50`, `thick=1` |

Enum values:

- `LabelAlign`: `DEFAULT` (same as left), `LEFT`, `CENTER`, `RIGHT`. Label alignment and receipt `Align` use different values; do not mix them.
- `Rotate`: `ROTATE_0`, `ROTATE_90`, `ROTATE_180`, `ROTATE_270`.
- `ErrorLevel`: `L`, `M`, `Q`, `H`.
- A size field of `-1` fits the content.
