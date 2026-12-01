# iCS SDK Integration Guide

> Applies to: iCS SDK 1.0.x  
> Minimum OS: Android 5.0 (API 21)  
> Last updated: 2026-11-26

[中文](iCS-SDK-Guide.md)

## 1. Overview

iCS SDK provides a unified device interface for apps running on iMin devices, including:

- Device information and common settings
- Receipt printing and label printing
- Cash drawer
- Scanner configuration
- Electronic scale
- Status indicator light
- PSAM
- GlowEdge light strip
- Device capability detection
- Configuration status query

Apps access each feature through `ICS`. Supported features vary by device, so check support as described in this guide before use.

## 2. Integrating the SDK

### 2.1 Remote dependency

```groovy
// settings.gradle
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

// app/build.gradle
implementation 'com.github.iminsoftware:ics-sdk:1.0.0'
```

### 2.2 Local AAR

Put the delivered `icsSdk-release.aar` into the `libs` directory of your app module:

```groovy
dependencies {
    implementation files('libs/icsSdk-release.aar')
}
```

The artifact coordinates and file name depend on the version actually delivered.

## 3. Initialization and Release

Initialize the SDK in `Application.onCreate()` and call device features after `onConnected()`.

```kotlin
import android.app.Application
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.IcsConfig
import com.imin.ics.sdk.IcsInitCallback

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
                // SDK is ready.
            }

            override fun onDisconnected() {
                // Connection lost. Pause device operations.
            }

            override fun onFailed(code: Int, message: String) {
                // Handle the initialization failure based on the error code.
            }
        })
    }
}
```

Release resources when the SDK is no longer needed:

```kotlin
ICS.release()
```

After calling `ICS.release()`, you must initialize the SDK again before further use.

### 3.1 Initialization options

| Option | Default | Description |
| --- | --- | --- |
| `requireMinVersion` | `1.0.0` | Minimum SDK version required by the app. |
| `requireApis` | Empty set | Features the app needs to use. |
| `allowPreview` | `false` | Whether to enable preview features. Keep it disabled in production apps. |
| `enableNegotiation` | `true` | Whether to check the version and required features during initialization. |

Get the current SDK version:

```kotlin
val version = ICS.getVersion()
```

## 4. Results and Error Handling

### 4.1 `IcsResult<T>`

Some APIs return results through `IcsResult<T>`:

```kotlin
ICS.config().getIcsVersion { result ->
    if (result.isSuccess) {
        val version = result.data
    } else {
        val code = result.code
        val message = result.message
    }
}
```

| Field | Description |
| --- | --- |
| `isSuccess` | Whether the call succeeded. |
| `code` | Error code. `0` means success. |
| `message` | Result description. |
| `data` | Returned data. |

### 4.2 `IIcsCallback`

Printing, scanner, device settings, cash drawer, light, and PSAM APIs use `IIcsCallback`:

```kotlin
import com.imin.ics.sdk.IIcsCallback
import com.imin.ics.sdk.IcsErrorCode
import org.json.JSONObject

val callback = object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val json = JSONObject(result ?: "{}")
        val code = json.optInt("code", IcsErrorCode.ICS_SYSTEM_ERROR)
        if (code == IcsErrorCode.ICS_OK) {
            val data = json.optJSONObject("data")
        } else {
            val message = json.optString("message")
        }
    }
}
```

Result format:

```json
{"code":0,"message":"success","data":{}}
```

Business logic should check `code`, not the `message` text.

### 4.3 Common error codes

| code | Constant | Suggested handling |
| ---: | --- | --- |
| `0` | `ICS_OK` | Operation succeeded. |
| `1001` | `ICS_NOT_SUPPORTED` | The feature is not supported on this device. |
| `1002` | `ICS_SERVICE_NOT_READY` | Wait until the SDK is connected, then retry. |
| `1003` | `ICS_PERMISSION_DENIED` | The app lacks the required permission. |
| `1005` | `ICS_PERIPHERAL_DISCONNECTED` | Check the peripheral connection. |
| `1006` | `ICS_PROTOCOL_ERROR` | Check the parameter format. |
| `1007` | `ICS_TIMEOUT` | Retry a limited number of times if your business requires it. |
| `1008` | `ICS_BUSY_RETRY_LATER` | Retry later. |
| `1009` | `ICS_SYSTEM_ERROR` | Record the error details and contact technical support. |

Get a localized error description:

```kotlin
val text = IcsErrorMessages.getMessage(code)
```

## 5. Detecting Device Capabilities

Printers, cash drawers, scales, scanners, and other peripherals vary by device. Check support before showing a feature entry.

```kotlin
ICS.capabilities().has("d_peripheral.printer.*") { result ->
    if (result.data == true) {
        // This device supports printing.
    }
}
```

Support levels:

| Level | Description |
| --- | --- |
| `L0` | Not supported. |
| `L1` | Query only. |
| `L2` | Some settings supported. |
| `L3` | Fully supported. |

Common APIs:

```kotlin
ICS.capabilities().getCapabilities(callback)
ICS.capabilities().has(name, callback)
ICS.capabilities().getLevel(name, callback)
ICS.capabilities().getApplyMode(name, callback)
```

`getApplyMode()` returns how a setting takes effect:

| Value | Description |
| --- | --- |
| `HOT_APPLY` | Takes effect immediately. |
| `APP_RESTART_REQUIRED` | Takes effect after the app restarts. |
| `REBOOT_REQUIRED` | Takes effect after the device reboots. |
| `FIRMWARE_REQUIRED` | Requires a supporting device firmware version. |

## 6. Device Information

Query device information through `ICS.admin()`:

```kotlin
ICS.admin().getDeviceInfoAsyn(
    "DEVICE_INFO_GET_MODEL",
    callback
)
```

Available query items:

| Item | Returns |
| --- | --- |
| `DEVICE_INFO_GET_MODEL` | Device model. |
| `DEVICE_INFO_GET_PLATFORM` | Hardware platform. |
| `DEVICE_INFO_GET_BRAND` | Device brand. |
| `DEVICE_INFO_GET_DUALSCREEN` | Whether the device has dual screens. |
| `DEVICE_INFO_DISPLAY_INFO` | Screen size, resolution, and refresh rate. |
| `DEVICE_INFO_MEMORY_INFO` | Total memory and total storage. |
| `DEVICE_INFO_MEMORY_DETIAL_INFO` | Memory usage details. |
| `DEVICE_INFO_STORAGE_INFO` | Storage capacity and usage. |
| `DEVICE_INFO_CPU_INFO` | CPU architecture, core count, and runtime information. |
| `DEVICE_INFO_BATTERY_INFO` | Battery status. |
| `DEVICE_INFO_SW_INFO` | Software information such as Android version and security patch level. |

Results may differ across models and OS versions. Apps should tolerate missing fields and empty values.

## 7. Common Device Settings

```kotlin
import com.imin.ics.sdk.admin.AdminApi

val admin = ICS.admin()

admin.setBTName("Store POS", callback)
admin.setDeviceVirtualBluetoothName("Store POS", callback)
admin.screenTimeout(30, callback)
admin.screenBrightness(128, callback)
admin.subScreenBrightness(128, callback)
admin.wifiEnable(AdminApi.STATE_ENABLED, callback)
admin.bluetoothEnable(AdminApi.STATE_ENABLED, callback)
```

| API | Parameter | Description |
| --- | --- | --- |
| `setBTName(name, cb)` | Non-empty name | Sets the Bluetooth name. |
| `setDeviceVirtualBluetoothName(name, cb)` | Non-empty name | Sets the virtual Bluetooth name. |
| `screenTimeout(value, cb)` | Seconds | Sets the screen-off timeout. |
| `screenBrightness(value, cb)` | `0..255` | Sets the main screen brightness. |
| `subScreenBrightness(value, cb)` | `0..255` | Sets the secondary screen brightness. |
| `wifiEnable(state, cb)` | `STATE_USER_CHOICE`, `ENABLED`, `DISABLED` | Sets the Wi-Fi state. |
| `bluetoothEnable(state, cb)` | Same as above | Sets the Bluetooth state. |
| `setVolume(streamType, level, cb)` | Stream type and volume level | Sets the system volume. |

If the device has no secondary screen or does not support a feature, the API returns `ICS_NOT_SUPPORTED`.

## 8. Printing

Get the printing APIs through `ICS.printer()`.

### 8.1 Receipt printing

```kotlin
import com.imin.ics.sdk.printer.Align
import com.imin.ics.sdk.printer.BaseStyle
import com.imin.ics.sdk.printer.TextStyle

val line = ICS.printer().lineApi()

line.initLine(
    BaseStyle(align = Align.CENTER),
    callback
)

line.printText(
    "iMin iCS SDK\n",
    TextStyle(
        textSize = 28,
        bold = true,
        align = Align.CENTER
    ),
    callback
)

line.autoOut(callback)
```

Main APIs:

| Feature | API |
| --- | --- |
| Initialize print style | `initLine` |
| Print text | `printText` |
| Append text on the same line | `addText` |
| Multi-column text | `printTexts` |
| 1D barcode | `printBarCode` |
| QR code | `printQrCode` |
| Other 2D codes | `print2DCode` |
| Double QR code | `printDoubleQR` |
| Image | `printBitmap`, `printMultiBitmap`, `printBitmapColorChart` |
| Dividing line | `printDividingLine` |
| Paper feed | `printAndFeedPaper`, `printAndLineFeed` |
| Paper cut | `autoOut`, `partialCutAndFeedPaper`, `fullCutAndFeedPaper` |
| Transaction printing | `enableTransMode`, `printTrans` |

Paper cutting and transaction printing depend on the device model. Disable transaction mode before leaving the page:

```kotlin
line.enableTransMode(false, callback)
```

### 8.2 Label printing

Devices that support label printing can use `CanvasApi`:

```kotlin
import com.imin.ics.sdk.printer.PrinterConfigKey

val printer = ICS.printer()
printer.queryApi().setConfig(PrinterConfigKey.MODE, "1", callback)

val canvas = printer.canvasApi()
canvas.initCanvas(labelStyle, callback)
canvas.renderText("Product name", textStyle, callback)
canvas.renderBarCode("1234567890", barcodeStyle, callback)
canvas.renderQrCode("https://www.imin.sg", qrStyle, callback)
canvas.printCanvas(1, callback)
```

Call order:

1. Call `initCanvas()` to initialize the label.
2. Call one or more `render*()` methods to add content.
3. Call `printCanvas()` to print.

Label size, coordinates, and barcode parameters must fit the device's print width.

### 8.3 Querying the printer

```kotlin
import com.imin.ics.sdk.printer.PrinterInfoKey

val query = ICS.printer().queryApi()
query.getStatus(callback)
query.getInfo(PrinterInfoKey.MODEL_NAME, callback)
query.getInfo(PrinterInfoKey.FIRMWARE_VERSION, callback)
query.getInfo(PrinterInfoKey.DENSITY_LIST, callback)
```

Common query items:

- Printer status
- Model, hardware version, and firmware version
- Paper specification and print mode
- Current density and speed
- Available density, speed, paper, and character set lists
- Printed distance and cutter count

### 8.4 Setting print parameters

```kotlin
import com.imin.ics.sdk.printer.PrinterConfigKey

query.setConfig(PrinterConfigKey.DENSITY, "150", callback)
query.setConfig(PrinterConfigKey.SPEED, "1", callback)
query.setConfig(PrinterConfigKey.CHARACTER_ENCODE, "UTF-8", callback)
```

| Option | Values |
| --- | --- |
| `DENSITY` | Query `DENSITY_LIST` first and pass a value from the list. |
| `SPEED` | `0` low, `1` medium, `2` high. |
| `MODE` | `0` receipt, `1` label. |
| `PAGE_FORMAT` | `58` or `80`. |
| `ENCODE` | `0` default, `1` GB18030. |
| `CODEPAGE` | An index from the supported list. |
| `CHARACTER_ENCODE` | `GB18030`, `BIG-5`, `UTF-8`. |

Query the supported list before setting a value. If the device does not support a setting, the API returns `ICS_NOT_SUPPORTED`.

## 9. Cash Drawer

The cash drawer API is part of the printing feature:

```kotlin
val cashDrawer = ICS.printer().cashDrawerApi()

cashDrawer.isSupported(callback)
cashDrawer.open(callback)
cashDrawer.isOpen(callback)
```

| API | Description |
| --- | --- |
| `isSupported` | Checks whether the device supports a cash drawer. |
| `open` | Opens the cash drawer. |
| `isOpen` | Queries the cash drawer state. |

Check `isSupported()` before calling `open()`.

## 10. Scanner Configuration

Submit the complete configuration at once with `applyConfig()`:

```kotlin
import com.imin.ics.sdk.scanner.bean.ScannerConfig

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

Parameters:

| Field | Values |
| --- | --- |
| `outputMode` | `0` no output, `1` keyboard emulation, `2` direct fill. |
| `suffix` | `0` TAB, `1` Enter, `2` Space, `3` overwrite. Values can be combined, e.g. `012`. |
| `broadcastEnabled` | Whether to broadcast scan results. |
| `broadcastAction` | Defaults to `com.imin.scanner.api.RESULT_ACTION`. |
| `broadcastExtraStr` | Extra key for the string result. Defaults to `decode_data_str`. |
| `broadcastExtraByte` | Extra key for the byte result. Defaults to `decode_data`. |
| `soundEnabled` | Whether to play the scan beep. |

You can also set items individually:

```kotlin
ICS.scanner().setOutputMode(2, callback)
ICS.scanner().setSuffix("1", callback)
ICS.scanner().setBroadcastEnabled(true, callback)
ICS.scanner().setBroadcastAction("com.imin.scanner.api.RESULT_ACTION", callback)
ICS.scanner().setBroadcastExtra("decode_data_str", "decode_data", callback)
ICS.scanner().setSoundEnabled(true, callback)
```

Setting a single item may reset other basic scanner settings to their defaults, so prefer `applyConfig()`.

Scan results are delivered by broadcast:

- Action: `com.imin.scanner.api.RESULT_ACTION`
- String extra: `decode_data_str`
- Byte extra: `decode_data`

`code=0` means the configuration request was sent. Confirm the result with an actual scan.

## 11. Electronic Scale

The scale reports weight data continuously. Register a listener before starting the scale.

```kotlin
import com.imin.ics.sdk.scale.ScaleData
import com.imin.ics.sdk.scale.ScaleDataType
import com.imin.ics.sdk.scale.ScaleListener

val scale = ICS.scale()

val listener = object : ScaleListener {
    override fun onScaleData(data: ScaleData) {
        when (data.type) {
            ScaleDataType.RESULT -> {
                val netGrams = data.net
                val tareGrams = data.tare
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

scale.registerListener(listener)
scale.start { result ->
    if (!result.isSuccess) {
        val message = result.exceptionOrNull()?.message
    }
}
```

Common operations:

```kotlin
scale.tare { result -> }
scale.zero { result -> }
scale.digitalTare(100) { result -> }
```

Data fields:

| Field | Description |
| --- | --- |
| `net` | Net weight in grams. |
| `tare` | Tare weight in grams. |
| `isStable` | Whether the weight is stable. |
| `isLightWeight` | Whether the weight is below the minimum capacity. |
| `overload` | Whether the scale is overloaded. |
| `unit` | `0` g, `1` 100 g, `2` 500 g, `3` kg. |
| `unitPrice` | Unit price. |
| `totalPrice` | Total price. |

When the page ends, unregister the listener and stop the scale:

```kotlin
scale.unregisterListener(listener)
scale.stop { }
```

## 12. Status Indicator Light

```kotlin
val light = ICS.light()

light.isSupported(callback)
light.connect(callback)
light.turnOnGreen(callback)
light.turnOnRed(callback)
light.turnOff(callback)
light.close(callback)
```

Usage order:

1. Call `isSupported()` to check the device.
2. Call `connect()` to open the connection.
3. Call the turn-on or turn-off APIs.
4. Call `close()` when finished.

## 13. PSAM

Check whether the device supports PSAM before use:

```kotlin
import com.imin.ics.sdk.psam.PsamApi

val psam = ICS.psam()
psam.isSupported(callback)
```

Open and close the card:

```kotlin
psam.open(
    PsamApi.NORMAL_SLOT,
    PsamApi.VCC_5V,
    callback
)

psam.close(PsamApi.NORMAL_SLOT, callback)
```

Parameters:

| Parameter | Values |
| --- | --- |
| Slot | `NORMAL_SLOT`, `FAST_SLOT` |
| Voltage | `VCC_5V`, `VCC_3V`, `VCC_1P8V` |

The PSAM card command format is defined by your business protocol. Build card commands according to that protocol's documentation.

## 14. GlowEdge Light Strip

GlowEdge is available on devices running Android 11 or later that support the light strip.

### 14.1 Connecting and disconnecting

```kotlin
val glowEdge = ICS.glowEdge()

glowEdge.connect(callback)
glowEdge.getConfig(callback)

// When finished
glowEdge.disconnect(callback)
```

### 14.2 Basic settings

```kotlin
glowEdge.setPowerSwitch(1, callback)
glowEdge.setBrightness(60, callback)
glowEdge.setStandbyEffect("breath", callback)
glowEdge.setSleepTimer(60, callback)
glowEdge.setNotificationEffect("flash", callback)
```

| API | Parameter |
| --- | --- |
| `setPowerSwitch` | `0` off, `1` on. |
| `setBrightness` | `0..100`. |
| `setStandbyEffect` | A standby effect supported by the device, e.g. `breath`, `static`. |
| `setSleepTimer` | `1`, `30`, `60`, or `300` seconds. |
| `setNotificationEffect` | `flash` or `off`. |

### 14.3 Notification app list

```kotlin
glowEdge.setNotificationWhitelist(
    listOf("com.example.message"),
    callback
)

glowEdge.getNotificationWhitelist(callback)
```

Pass an empty list to clear the setting.

### 14.4 RGB color

```kotlin
glowEdge.isRgbLight(callback)
glowEdge.setCustomColor(16, 128, 255, callback)
glowEdge.setColorSource("custom", callback)
```

Each RGB component ranges from `0..255`. Check support with `isRgbLight()` before setting a color.

If the API returns `ICS_GLOWEDGE_KC_CONTROLLED`, the setting is controlled by the device management platform, and the app should not keep retrying it.

## 15. Configuration Status Query

```kotlin
val config = ICS.config()

config.getConfigStatus { result -> }
config.getCurrentConfigVersion { result -> }
config.getSchemaVersion { result -> }
config.getIcpRuntimeVersion { result -> }
config.getIcsVersion { result -> }
config.getLastExecutionResult { result -> }
config.getPendingReportCount { result -> }
```

| API | Description |
| --- | --- |
| `getConfigStatus` | Queries the configuration service status. |
| `getCurrentConfigVersion` | Queries the current configuration version. |
| `getSchemaVersion` | Queries the configuration schema version. |
| `getIcpRuntimeVersion` | Queries the configuration service version. |
| `getIcsVersion` | Queries the iCS SDK version. |
| `getLastExecutionResult` | Queries the result of the last configuration run. |
| `getPendingReportCount` | Queries the number of results pending upload. |

## 16. Releasing Resources

| Feature | Release steps |
| --- | --- |
| Electronic scale | Call `unregisterListener()`, then `stop()`. |
| Status indicator light | Call `close()`. |
| PSAM | Call `close()`. |
| GlowEdge | Call `disconnect()`. |
| iCS SDK | Call `ICS.release()`. |

Long-running pages should unregister listeners and close peripheral connections when their lifecycle ends, so the device is not held in the background.

## 17. Integration Checklist

- [ ] Call device features only after `ICS.init()` succeeds.
- [ ] Check device support before calling hardware features.
- [ ] Check `code` in every callback.
- [ ] Limit the number of retries for timeout and busy errors.
- [ ] Unregister the scale listener when the page ends.
- [ ] Close the light, PSAM, and GlowEdge connections after use.
- [ ] Use print parameter values returned by the device query.
- [ ] Prefer submitting scanner configuration once with `applyConfig()`.
- [ ] Do not log card data, payment data, or other sensitive content.
