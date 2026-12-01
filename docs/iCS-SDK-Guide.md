# iCS SDK 接入文档

> 适用版本：iCS SDK 1.0.x  
> 最低系统版本：Android 5.0（API 21）  
> 更新日期：2026-11-26

[English](iCS-SDK-Guide-en.md)

## 1. SDK 简介

iCS SDK 为 iMin 设备应用提供统一的设备功能接口，包括：

- 设备信息与常用设置
- 小票打印与标签打印
- 钱箱
- 扫码头配置
- 电子秤
- 状态指示灯
- PSAM
- GlowEdge 灯带
- 设备功能检测
- 配置状态查询

应用通过 `ICS` 获取各功能接口。不同设备支持的功能可能不同，使用前请按本文说明进行检测。

## 2. 集成 SDK

### 2.1 使用远程依赖

```groovy
// settings.gradle
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

// app/build.gradle
implementation 'com.github.iminsoftware:ics-sdk:1.0.0'
```

### 2.2 使用本地 AAR

将交付的 `icsSdk-release.aar` 放入应用模块的 `libs` 目录：

```groovy
dependencies {
    implementation files('libs/icsSdk-release.aar')
}
```

发布坐标和文件名以实际交付版本为准。

## 3. 初始化与释放

建议在 `Application.onCreate()` 中初始化 SDK，并在 `onConnected()` 后调用设备功能。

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
                // SDK 已就绪。
            }

            override fun onDisconnected() {
                // 连接已断开，暂停设备操作。
            }

            override fun onFailed(code: Int, message: String) {
                // 根据错误码处理初始化失败。
            }
        })
    }
}
```

不再使用 SDK 时释放资源：

```kotlin
ICS.release()
```

调用 `ICS.release()` 后如需继续使用，必须重新初始化。

### 3.1 初始化配置

| 配置 | 默认值 | 说明 |
| --- | --- | --- |
| `requireMinVersion` | `1.0.0` | 应用要求的最低 SDK 版本。 |
| `requireApis` | 空集合 | 应用需要使用的功能。 |
| `allowPreview` | `false` | 是否启用预览功能。生产应用建议保持关闭。 |
| `enableNegotiation` | `true` | 是否在初始化时检查版本和所需功能。 |

获取当前 SDK 版本：

```kotlin
val version = ICS.getVersion()
```

## 4. 返回结果与错误处理

### 4.1 `IcsResult<T>`

部分接口通过 `IcsResult<T>` 返回结果：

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

| 字段 | 说明 |
| --- | --- |
| `isSuccess` | 是否成功。 |
| `code` | 错误码，`0` 表示成功。 |
| `message` | 结果说明。 |
| `data` | 返回数据。 |

### 4.2 `IIcsCallback`

打印、扫码、设备设置、钱箱、灯和 PSAM 等接口使用 `IIcsCallback`：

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

返回格式：

```json
{"code":0,"message":"success","data":{}}
```

业务逻辑应根据 `code` 判断结果，不要根据 `message` 文本判断。

### 4.3 常用错误码

| code | 常量 | 处理建议 |
| ---: | --- | --- |
| `0` | `ICS_OK` | 操作成功。 |
| `1001` | `ICS_NOT_SUPPORTED` | 当前设备不支持该功能。 |
| `1002` | `ICS_SERVICE_NOT_READY` | 等待 SDK 连接成功后重试。 |
| `1003` | `ICS_PERMISSION_DENIED` | 当前应用没有所需权限。 |
| `1005` | `ICS_PERIPHERAL_DISCONNECTED` | 检查外设连接。 |
| `1006` | `ICS_PROTOCOL_ERROR` | 检查参数格式。 |
| `1007` | `ICS_TIMEOUT` | 可按业务需要限次重试。 |
| `1008` | `ICS_BUSY_RETRY_LATER` | 稍后重试。 |
| `1009` | `ICS_SYSTEM_ERROR` | 记录错误信息并联系技术支持。 |

获取本地化错误说明：

```kotlin
val text = IcsErrorMessages.getMessage(code)
```

## 5. 检测设备功能

不同设备支持的打印机、钱箱、电子秤、扫码头和其他外设可能不同。显示功能入口前，建议先检测设备是否支持。

```kotlin
ICS.capabilities().has("d_peripheral.printer.*") { result ->
    if (result.data == true) {
        // 当前设备支持打印功能。
    }
}
```

支持级别：

| 级别 | 说明 |
| --- | --- |
| `L0` | 不支持。 |
| `L1` | 支持查询。 |
| `L2` | 支持部分设置。 |
| `L3` | 完整支持。 |

常用接口：

```kotlin
ICS.capabilities().getCapabilities(callback)
ICS.capabilities().has(name, callback)
ICS.capabilities().getLevel(name, callback)
ICS.capabilities().getApplyMode(name, callback)
```

`getApplyMode()` 返回设置的生效方式：

| 返回值 | 说明 |
| --- | --- |
| `HOT_APPLY` | 立即生效。 |
| `APP_RESTART_REQUIRED` | 重启应用后生效。 |
| `REBOOT_REQUIRED` | 重启设备后生效。 |
| `FIRMWARE_REQUIRED` | 需要设备版本支持。 |

## 6. 设备信息

通过 `ICS.admin()` 查询设备信息：

```kotlin
ICS.admin().getDeviceInfoAsyn(
    "DEVICE_INFO_GET_MODEL",
    callback
)
```

可用查询项：

| 查询项 | 返回内容 |
| --- | --- |
| `DEVICE_INFO_GET_MODEL` | 设备型号。 |
| `DEVICE_INFO_GET_PLATFORM` | 硬件平台。 |
| `DEVICE_INFO_GET_BRAND` | 设备品牌。 |
| `DEVICE_INFO_GET_DUALSCREEN` | 是否为双屏设备。 |
| `DEVICE_INFO_DISPLAY_INFO` | 屏幕尺寸、分辨率和刷新率。 |
| `DEVICE_INFO_MEMORY_INFO` | 总内存与总存储空间。 |
| `DEVICE_INFO_MEMORY_DETIAL_INFO` | 内存使用详情。 |
| `DEVICE_INFO_STORAGE_INFO` | 存储容量和使用情况。 |
| `DEVICE_INFO_CPU_INFO` | CPU 架构、核心数和运行信息。 |
| `DEVICE_INFO_BATTERY_INFO` | 电池状态。 |
| `DEVICE_INFO_SW_INFO` | Android 版本和安全补丁版本等软件信息。 |

设备信息结果可能随机型和系统版本不同。应用应兼容字段缺失或空值。

## 7. 常用设备设置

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

| 接口 | 参数 | 说明 |
| --- | --- | --- |
| `setBTName(name, cb)` | 非空名称 | 设置蓝牙名称。 |
| `setDeviceVirtualBluetoothName(name, cb)` | 非空名称 | 设置虚拟蓝牙名称。 |
| `screenTimeout(value, cb)` | 秒 | 设置屏幕自动关闭时间。 |
| `screenBrightness(value, cb)` | `0..255` | 设置主屏亮度。 |
| `subScreenBrightness(value, cb)` | `0..255` | 设置副屏亮度。 |
| `wifiEnable(state, cb)` | `STATE_USER_CHOICE`、`ENABLED`、`DISABLED` | 设置 Wi-Fi 状态。 |
| `bluetoothEnable(state, cb)` | 同上 | 设置蓝牙状态。 |
| `setVolume(streamType, level, cb)` | 音频类型和音量值 | 设置系统音量。 |

没有副屏或不支持对应功能时，接口会返回 `ICS_NOT_SUPPORTED`。

## 8. 打印

打印接口通过 `ICS.printer()` 获取。

### 8.1 小票打印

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

主要接口：

| 功能 | 接口 |
| --- | --- |
| 初始化打印样式 | `initLine` |
| 打印文本 | `printText` |
| 同行追加文本 | `addText` |
| 多列文本 | `printTexts` |
| 一维条码 | `printBarCode` |
| QR 码 | `printQrCode` |
| 其他二维条码 | `print2DCode` |
| 双 QR 码 | `printDoubleQR` |
| 图片 | `printBitmap`、`printMultiBitmap`、`printBitmapColorChart` |
| 分割线 | `printDividingLine` |
| 走纸 | `printAndFeedPaper`、`printAndLineFeed` |
| 切纸 | `autoOut`、`partialCutAndFeedPaper`、`fullCutAndFeedPaper` |
| 事务打印 | `enableTransMode`、`printTrans` |

切纸和事务打印是否可用取决于设备型号。页面退出前应关闭事务打印模式：

```kotlin
line.enableTransMode(false, callback)
```

### 8.2 标签打印

支持标签打印的设备可使用 `CanvasApi`：

```kotlin
import com.imin.ics.sdk.printer.PrinterConfigKey

val printer = ICS.printer()
printer.queryApi().setConfig(PrinterConfigKey.MODE, "1", callback)

val canvas = printer.canvasApi()
canvas.initCanvas(labelStyle, callback)
canvas.renderText("商品名称", textStyle, callback)
canvas.renderBarCode("1234567890", barcodeStyle, callback)
canvas.renderQrCode("https://www.imin.sg", qrStyle, callback)
canvas.printCanvas(1, callback)
```

调用顺序：

1. `initCanvas()` 初始化标签。
2. 调用一个或多个 `render*()` 添加内容。
3. 调用 `printCanvas()` 打印。

标签尺寸、坐标和条码参数应符合设备的打印宽度。

### 8.3 查询打印机

```kotlin
import com.imin.ics.sdk.printer.PrinterInfoKey

val query = ICS.printer().queryApi()
query.getStatus(callback)
query.getInfo(PrinterInfoKey.MODEL_NAME, callback)
query.getInfo(PrinterInfoKey.FIRMWARE_VERSION, callback)
query.getInfo(PrinterInfoKey.DENSITY_LIST, callback)
```

常用查询内容：

- 打印机状态
- 型号、硬件版本和固件版本
- 纸张规格和打印模式
- 当前浓度和速度
- 可选浓度、速度、纸张和字符集列表
- 已打印距离和切刀次数

### 8.4 设置打印参数

```kotlin
import com.imin.ics.sdk.printer.PrinterConfigKey

query.setConfig(PrinterConfigKey.DENSITY, "150", callback)
query.setConfig(PrinterConfigKey.SPEED, "1", callback)
query.setConfig(PrinterConfigKey.CHARACTER_ENCODE, "UTF-8", callback)
```

| 配置 | 取值 |
| --- | --- |
| `DENSITY` | 先查询 `DENSITY_LIST`，传列表中的值。 |
| `SPEED` | `0` 低速、`1` 中速、`2` 高速。 |
| `MODE` | `0` 小票、`1` 标签。 |
| `PAGE_FORMAT` | `58` 或 `80`。 |
| `ENCODE` | `0` 默认、`1` GB18030。 |
| `CODEPAGE` | 传支持列表中的索引。 |
| `CHARACTER_ENCODE` | `GB18030`、`BIG-5`、`UTF-8`。 |

设置前建议先查询支持列表。设备不支持某项设置时会返回 `ICS_NOT_SUPPORTED`。

## 9. 钱箱

钱箱接口位于打印功能下：

```kotlin
val cashDrawer = ICS.printer().cashDrawerApi()

cashDrawer.isSupported(callback)
cashDrawer.open(callback)
cashDrawer.isOpen(callback)
```

| 接口 | 说明 |
| --- | --- |
| `isSupported` | 检查当前设备是否支持钱箱。 |
| `open` | 打开钱箱。 |
| `isOpen` | 查询钱箱状态。 |

调用 `open()` 前应先检查 `isSupported()`。

## 10. 扫码头配置

建议通过 `applyConfig()` 一次提交完整配置：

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

参数说明：

| 字段 | 取值 |
| --- | --- |
| `outputMode` | `0` 无输出、`1` 模拟键盘、`2` 直接填充。 |
| `suffix` | `0` TAB、`1` 回车、`2` 空格、`3` 覆盖；可组合，如 `012`。 |
| `broadcastEnabled` | 是否发送扫码结果广播。 |
| `broadcastAction` | 默认 `com.imin.scanner.api.RESULT_ACTION`。 |
| `broadcastExtraStr` | 字符串结果字段名，默认 `decode_data_str`。 |
| `broadcastExtraByte` | 字节结果字段名，默认 `decode_data`。 |
| `soundEnabled` | 是否播放扫码提示音。 |

也可单独设置：

```kotlin
ICS.scanner().setOutputMode(2, callback)
ICS.scanner().setSuffix("1", callback)
ICS.scanner().setBroadcastEnabled(true, callback)
ICS.scanner().setBroadcastAction("com.imin.scanner.api.RESULT_ACTION", callback)
ICS.scanner().setBroadcastExtra("decode_data_str", "decode_data", callback)
ICS.scanner().setSoundEnabled(true, callback)
```

单独设置某一项时，扫码头可能将其他基础配置恢复为默认值，因此建议优先使用 `applyConfig()`。

扫码结果通过广播接收：

- Action：`com.imin.scanner.api.RESULT_ACTION`
- 字符串字段：`decode_data_str`
- 字节字段：`decode_data`

`code=0` 表示配置请求已发送。请通过实际扫码确认配置效果。

## 11. 电子秤

电子秤会持续返回重量数据。建议先注册监听，再启动电子秤。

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
        // 处理电子秤错误。
    }
}

scale.registerListener(listener)
scale.start { result ->
    if (!result.isSuccess) {
        val message = result.exceptionOrNull()?.message
    }
}
```

常用操作：

```kotlin
scale.tare { result -> }
scale.zero { result -> }
scale.digitalTare(100) { result -> }
```

数据字段：

| 字段 | 说明 |
| --- | --- |
| `net` | 净重，单位为克。 |
| `tare` | 皮重，单位为克。 |
| `isStable` | 重量是否稳定。 |
| `isLightWeight` | 是否低于最小称量。 |
| `overload` | 是否超载。 |
| `unit` | `0` 克、`1` 100 克、`2` 500 克、`3` 千克。 |
| `unitPrice` | 单价。 |
| `totalPrice` | 总价。 |

页面结束时取消监听并停止电子秤：

```kotlin
scale.unregisterListener(listener)
scale.stop { }
```

## 12. 状态指示灯

```kotlin
val light = ICS.light()

light.isSupported(callback)
light.connect(callback)
light.turnOnGreen(callback)
light.turnOnRed(callback)
light.turnOff(callback)
light.close(callback)
```

使用顺序：

1. 调用 `isSupported()` 检查设备。
2. 调用 `connect()` 建立连接。
3. 调用亮灯或关灯接口。
4. 不再使用时调用 `close()`。

## 13. PSAM

使用 PSAM 前先检查当前设备是否支持：

```kotlin
import com.imin.ics.sdk.psam.PsamApi

val psam = ICS.psam()
psam.isSupported(callback)
```

打开和关闭卡片：

```kotlin
psam.open(
    PsamApi.NORMAL_SLOT,
    PsamApi.VCC_5V,
    callback
)

psam.close(PsamApi.NORMAL_SLOT, callback)
```

参数：

| 参数 | 可选值 |
| --- | --- |
| 卡槽 | `NORMAL_SLOT`、`FAST_SLOT` |
| 电压 | `VCC_5V`、`VCC_3V`、`VCC_1P8V` |

PSAM 的卡片命令格式由具体业务协议决定，请按照所接入业务的协议文档生成卡片命令。

## 14. GlowEdge 灯带

GlowEdge 适用于 Android 11 及以上且支持灯带功能的设备。

### 14.1 连接与断开

```kotlin
val glowEdge = ICS.glowEdge()

glowEdge.connect(callback)
glowEdge.getConfig(callback)

// 使用结束
glowEdge.disconnect(callback)
```

### 14.2 基础设置

```kotlin
glowEdge.setPowerSwitch(1, callback)
glowEdge.setBrightness(60, callback)
glowEdge.setStandbyEffect("breath", callback)
glowEdge.setSleepTimer(60, callback)
glowEdge.setNotificationEffect("flash", callback)
```

| 接口 | 参数 |
| --- | --- |
| `setPowerSwitch` | `0` 关闭、`1` 开启。 |
| `setBrightness` | `0..100`。 |
| `setStandbyEffect` | 设备支持的待机效果，例如 `breath`、`static`。 |
| `setSleepTimer` | `1`、`30`、`60`、`300` 秒。 |
| `setNotificationEffect` | `flash` 或 `off`。 |

### 14.3 通知应用列表

```kotlin
glowEdge.setNotificationWhitelist(
    listOf("com.example.message"),
    callback
)

glowEdge.getNotificationWhitelist(callback)
```

传入空列表可清空设置。

### 14.4 RGB 颜色

```kotlin
glowEdge.isRgbLight(callback)
glowEdge.setCustomColor(16, 128, 255, callback)
glowEdge.setColorSource("custom", callback)
```

RGB 每个颜色分量范围为 `0..255`。设置颜色前应先通过 `isRgbLight()` 检查设备是否支持。

如果返回 `ICS_GLOWEDGE_KC_CONTROLLED`，表示当前设置由设备管理平台控制，应用不应继续重复设置。

## 15. 配置状态查询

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

| 接口 | 说明 |
| --- | --- |
| `getConfigStatus` | 查询配置服务状态。 |
| `getCurrentConfigVersion` | 查询当前配置版本。 |
| `getSchemaVersion` | 查询配置格式版本。 |
| `getIcpRuntimeVersion` | 查询配置服务版本。 |
| `getIcsVersion` | 查询 iCS SDK 版本。 |
| `getLastExecutionResult` | 查询最近一次配置结果。 |
| `getPendingReportCount` | 查询待上报结果数量。 |

## 16. 资源释放建议

| 功能 | 释放操作 |
| --- | --- |
| 电子秤 | `unregisterListener()`，然后调用 `stop()`。 |
| 状态指示灯 | 调用 `close()`。 |
| PSAM | 调用 `close()`。 |
| GlowEdge | 调用 `disconnect()`。 |
| iCS SDK | 调用 `ICS.release()`。 |

长期运行的页面应在生命周期结束时注销监听和关闭外设连接，避免后台继续占用设备。

## 17. 接入检查

- [ ] 在 `ICS.init()` 成功后调用设备功能。
- [ ] 调用硬件功能前检查当前设备是否支持。
- [ ] 所有回调根据 `code` 判断结果。
- [ ] 对超时或繁忙错误设置有限次数的重试。
- [ ] 页面结束时注销电子秤监听。
- [ ] 使用完指示灯、PSAM 和 GlowEdge 后关闭连接。
- [ ] 打印参数使用设备查询返回的支持值。
- [ ] 扫码配置优先使用 `applyConfig()` 一次提交。
- [ ] 日志中不记录卡片数据、支付数据或其他敏感内容。
