# iCS SDK 接入文档

> 适用版本：iCS SDK 1.0.x  
> 最低系统版本：Android 13（API 33）  
> 更新日期：2026-12-09

[English](iCS-SDK-Guide-en.md)

## 1. 功能总览

应用通过 `ICS` 获取各功能接口。不同设备支持的功能可能不同，调用硬件功能前请先检查设备是否支持。

| 功能 | 入口 | 主要方法 | 章节 |
| --- | --- | --- | --- |
| 初始化与释放 | `ICS` | `init`、`release`、`getVersion` | 3 |
| 设备信息 | `ICS.admin()` | `getDeviceInfoAsyn` | 5 |
| 设备设置与应用管理 | `ICS.admin()` | `setBTName`、`screenBrightness`、`setHideStatusBar`、`installApp`、`setPermissionGrantState`、`sendAMCommandAsyn` 等 | 6 |
| 小票打印 | `ICS.printer().lineApi()` | `initLine`、`printText`、`printBarCode`、`printQrCode`、`printBitmap`、`autoOut` 等 | 7 |
| 标签打印 | `ICS.printer().canvasApi()` | `initCanvas`、`renderText`、`renderBarCode`、`printCanvas` 等 | 8 |
| 打印机查询与设置 | `ICS.printer().queryApi()` | `getStatus`、`getInfo`、`setConfig` | 9 |
| 钱箱 | `ICS.printer().cashDrawerApi()` | `isSupported`、`open`、`isOpen`、`setVoltage` | 10 |
| 扫码头配置 | `ICS.scanner()` | `applyConfig`、`setOutputMode`、`setSuffix` 等 | 11 |
| 电子秤 | `ICS.scale()` | `registerListener`、`start`、`tare`、`zero`、`stop` 等 | 12 |
| 状态指示灯 | `ICS.light()` | `connect`、`turnOnGreen`、`turnOnRed`、`turnOff`、`close` | 13 |
| PSAM | `ICS.psam()` | `open`、`command`、`close` | 14 |
| GlowEdge 灯带 | `ICS.glowEdge()` | `connect`、`setBrightness`、`setCustomColor` 等 | 15 |

## 2. 集成 SDK

### 2.1 使用远程依赖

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

### 2.2 使用本地 AAR

将 `releases/1.0.1/ics-sdk-1.0.1.aar` 放入应用模块的 `libs` 目录。本地 AAR 不会自动带入依赖，需要手动声明：

```groovy
dependencies {
    implementation files('libs/ics-sdk-1.0.1.aar')
    implementation 'org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.6.10'
    runtimeOnly 'com.github.iminsoftware:IminPrinterLibrary:V2.0.0.19'
}
```

### 2.3 与 IminLibs、电子秤 SDK 同时使用

iCS SDK 已内置以下类，用于设备管理和电子秤功能：

| 内置的包 | 来源 |
| --- | --- |
| `com.device.manager.server.aidl` | IminLibs（`com.github.iminsoftware:IminDeviceLibrary`）中的设备服务接口 |
| `com.imin.scalelibrary` | iMin 电子秤 SDK |

如果应用同时依赖 IminLibs 或电子秤 SDK，构建时会报 `Duplicate class` 错误。这些类打包在 iCS SDK 的 AAR 内部，无法通过 Gradle `exclude` 排除。处理方式：

- iCS SDK 已提供设备管理（`ICS.admin()`，第 5、6 节）和电子秤（`ICS.scale()`，第 12 节）功能，迁移到 iCS SDK 后移除 IminLibs 和电子秤 SDK 的依赖。
- 如果暂时无法移除，请联系 iMin 技术支持。

## 3. 初始化与释放

### 3.1 初始化 SDK

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun init(context: Context, config: IcsConfig = IcsConfig.Builder().build(), callback: IcsInitCallback? = null)` |
| 功能 | 连接设备服务，初始化所有功能接口。建议在 `Application.onCreate()` 中调用。 |
| 参数 | `context`：Context，SDK 内部使用 `applicationContext`<br>`config`：初始化配置，见 3.2，可不传<br>`callback`：初始化结果回调，可不传 |
| 返回参数 | 无返回值。结果通过 `IcsInitCallback` 在主线程回调：<br>`onConnected()`：服务连接成功，可以调用设备功能<br>`onDisconnected()`：服务断开，此时调用接口会返回 `1002`<br>`onFailed(code, message)`：初始化失败，`code` 见 4.2 |
| 异常 | 开启版本检查时，版本或所需功能不满足会抛出 `IcsNegotiationException`（`1010` / `1011`） |

示例：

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
                // SDK 已就绪，可以调用设备功能。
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

### 3.2 初始化配置 `IcsConfig.Builder`

| 方法 | 默认值 | 说明 |
| --- | --- | --- |
| `requireMinVersion(v: String)` | `"1.0.0"` | 应用要求的最低 iCS SDK 版本。不满足时 `init` 抛出 `1010`。 |
| `requireApis(apis: Set<String>)` | 空集合 | 应用需要使用的功能。有不可用的功能时 `init` 抛出 `1011`。 |
| `allowPreview(enabled: Boolean)` | `false` | 是否允许调用预览接口。未开启时调用预览接口返回 `1012`。生产应用建议保持关闭。 |
| `enableNegotiation(enabled: Boolean)` | `true` | 是否在初始化时检查版本和所需功能。关闭后 `init` 不做上述检查。 |
| `build()` | - | 生成 `IcsConfig`。 |

### 3.3 获取 SDK 版本

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getVersion(): String` |
| 功能 | 获取当前集成的 iCS SDK 版本号，无需等待初始化完成。 |
| 参数 | 无 |
| 返回参数 | `String`：版本号，例如 `1.0.0` |

示例：

```kotlin
val version = ICS.getVersion()
```

### 3.4 释放 SDK

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun release()` |
| 功能 | 断开设备服务并释放所有功能接口。 |
| 参数 | 无 |
| 返回参数 | 无 |
| 说明 | 调用后再使用任何功能接口会抛出 `IllegalStateException`，需要重新调用 `ICS.init()`。 |

示例：

```kotlin
ICS.release()
```

## 4. 返回结果与错误处理

### 4.1 `IIcsCallback`

打印、扫码、设备信息与设置、钱箱、指示灯、PSAM 和 GlowEdge 等接口使用 `IIcsCallback`。回调结果是 JSON 字符串：

```json
{"code":0,"message":"success","data":{}}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | int | 结果码，`0` 表示成功，其他值见 4.2。 |
| `message` | String | 结果说明，仅供日志排查使用。 |
| `data` | Object / Array / String / null | 返回数据。各方法的 `data` 内容见对应方法的「返回参数」。 |

`IIcsCallback` 在 Binder 线程回调，更新界面前需切换到主线程。业务逻辑应根据 `code` 判断结果，不要根据 `message` 文本判断。

本文示例中的 `callback` 均指下面这个通用回调：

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

### 4.2 错误码

| code | 常量 | 说明与处理建议 |
| ---: | --- | --- |
| `0` | `ICS_OK` | 操作成功。 |
| `1001` | `ICS_NOT_SUPPORTED` | 当前设备不支持该功能。隐藏对应功能入口。 |
| `1002` | `ICS_SERVICE_NOT_READY` | 设备服务未连接。等待 `onConnected()` 后重试。 |
| `1003` | `ICS_PERMISSION_DENIED` | 当前应用没有所需权限。 |
| `1004` | `ICS_DOMAIN_EXCLUSIVE` | 该功能正被其他应用独占使用。 |
| `1005` | `ICS_PERIPHERAL_DISCONNECTED` | 外设未连接。检查外设连接。 |
| `1006` | `ICS_PROTOCOL_ERROR` | 参数格式或取值错误。检查入参。 |
| `1007` | `ICS_TIMEOUT` | 操作超时。可按业务需要限次重试。 |
| `1008` | `ICS_BUSY_RETRY_LATER` | 服务繁忙。稍后重试。 |
| `1009` | `ICS_SYSTEM_ERROR` | 系统错误。记录错误信息并联系技术支持。 |
| `1010` | `ICS_VERSION_MISMATCH` | SDK 版本低于 `requireMinVersion`。 |
| `1011` | `ICS_API_UNAVAILABLE` | `requireApis` 中有当前设备不可用的功能。 |
| `1012` | `ICS_PREVIEW_NOT_ENABLED` | 调用了预览接口但未开启 `allowPreview`。 |
| `1101` | `ICS_RUNTIME_UNAVAILABLE` | 设备运行时服务暂不可用。稍后重试。 |
| `2000` | `ICS_CLEAR_APP_FAIL` | 清除应用数据失败。检查包名是否正确。 |
| `3001` | `ICS_PRINTER_DISCONNECT` | 打印机未连接。 |
| `3002` | `ICS_PRINTER_UNUSUAL` | 打印机异常。 |
| `3003` | `ICS_PRINTER_UNCAP` | 打印机开盖。 |
| `3004` | `ICS_PRINTER_LOWER_POWER` | 打印机电压低。 |
| `3005` | `ICS_PRINTER_OVER_HEAT` | 打印头过热。 |
| `3006` | `ICS_PRINTER_CUTTING_ERROR` | 切刀卡住。 |
| `3007` | `ICS_PRINTER_PAPER_OUT` | 缺纸。 |
| `3009` | `ICS_PRINTER_READ_TIMEOUT` | 读取打印机超时。 |
| `3012` | `ICS_PRINTER_NO_LABEL_DETECTED` | 检测不到标签纸。 |
| `3020` | `ICS_PRINTER_NOT_CONNECTED` | 打印服务未连接。 |
| `3021` | `ICS_PRINTER_BUSY` | 打印机繁忙。 |
| `3022` | `ICS_PRINTER_ERROR` | 打印失败。 |
| `4002` | `ICS_SCANNER_CONFIG_FAILED` | 扫码配置失败。 |
| `4003` | `ICS_SCANNER_NOT_DETECTED` | 未检测到扫码头。 |
| `4004` | `ICS_SCANNER_INVALID_PARAM` | 扫码配置参数不合法。 |
| `7001` | `ICS_SCALE_NOT_CONNECTED` | 电子秤未连接。 |
| `7002` | `ICS_SCALE_TARE_FAILED` | 去皮失败。 |
| `7003` | `ICS_SCALE_ZERO_FAILED` | 置零失败。 |
| `8001` | `ICS_GLOWEDGE_INVALID_ARGUMENT` | 灯带参数不合法。 |
| `8002` | `ICS_GLOWEDGE_UNSUPPORTED_DEVICE` | 当前设备不支持灯带。 |
| `8003` | `ICS_GLOWEDGE_KC_CONTROLLED` | 灯带设置由设备管理平台控制，不要重复设置。 |
| `8004` | `ICS_GLOWEDGE_SERVICE_UNAVAILABLE` | 灯带服务不可用或未连接。重新调用 `connect()`。 |
| `8005` | `ICS_GLOWEDGE_UNSUPPORTED_EXTENSION` | 灯带扩展功能不支持。 |
| `8006` | `ICS_GLOWEDGE_INTERNAL_ERROR` | 灯带服务内部错误。 |

辅助方法：

| 方法 | 说明 |
| --- | --- |
| `IcsErrorCode.isRetryable(code: Int): Boolean` | 是否建议重试，`1007`、`1008`、`1101` 返回 `true`。 |
| `IcsErrorMessages.getMessage(code: Int): String` | 获取错误码的本地化说明。 |

## 5. 设备信息

设备信息统一通过 `getDeviceInfoAsyn(name, cb)` 查询，`name` 决定返回内容。结果可能随机型和系统版本不同，应用应兼容字段缺失或空值。返回对象的字段说明见第 17 节。

### 5.1 获取设备型号

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取设备型号 |
| 参数 | `name`：`DEVICE_INFO_GET_MODEL`<br>`cb`：结果回调 |
| 返回参数 | `data`：String，设备型号（`Build.MODEL`） |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_MODEL", object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val model = JSONObject(result ?: "{}").optString("data")
    }
})
```

### 5.2 获取硬件平台

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取设备硬件平台 |
| 参数 | `name`：`DEVICE_INFO_GET_PLATFORM`<br>`cb`：结果回调 |
| 返回参数 | `data`：String，硬件平台名称（`Build.HARDWARE`） |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_PLATFORM", callback)
```

### 5.3 获取设备品牌

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取设备品牌 |
| 参数 | `name`：`DEVICE_INFO_GET_BRAND`<br>`cb`：结果回调 |
| 返回参数 | `data`：String，设备品牌（`Build.BRAND`） |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_BRAND", callback)
```

### 5.4 判断是否为双屏设备

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 判断设备是否带副屏 |
| 参数 | `name`：`DEVICE_INFO_GET_DUALSCREEN`<br>`cb`：结果回调 |
| 返回参数 | `data`：String<br>`"true"`：双屏设备<br>`"false"`：单屏设备 |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_DUALSCREEN", object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val isDual = JSONObject(result ?: "{}").optString("data") == "true"
    }
})
```

### 5.5 获取屏幕信息

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取每块屏幕的尺寸、分辨率和刷新率 |
| 参数 | `name`：`DEVICE_INFO_DISPLAY_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Array，每个元素为一块屏幕，字段见 17.1 `DisplayInfo` |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_DISPLAY_INFO", object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val displays = JSONObject(result ?: "{}").optJSONArray("data")
        val main = displays?.optJSONObject(0)
        val width = main?.optInt("width")
    }
})
```

### 5.6 获取内存与存储总量

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取内存与内部存储的总量和可用量 |
| 参数 | `name`：`DEVICE_INFO_MEMORY_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Object，字段见 17.2 `MemoryInfo` |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_MEMORY_INFO", callback)
```

### 5.7 获取内存详情

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取内存使用详情 |
| 参数 | `name`：`DEVICE_INFO_MEMORY_DETIAL_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Object，字段见 17.3 `MemoryDetail` |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_MEMORY_DETIAL_INFO", callback)
```

### 5.8 获取存储详情

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取存储容量、使用情况和存储卷信息 |
| 参数 | `name`：`DEVICE_INFO_STORAGE_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Object，字段见 17.4 `StorageDetail` |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_STORAGE_INFO", callback)
```

### 5.9 获取 CPU 信息

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取 CPU 架构、核心数和各核心运行频率 |
| 参数 | `name`：`DEVICE_INFO_CPU_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Object，字段见 17.5 `CPUDetail` |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_CPU_INFO", callback)
```

### 5.10 获取电池信息

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取电池状态、电量和健康度 |
| 参数 | `name`：`DEVICE_INFO_BATTERY_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Object，字段见 17.6 `BatteryDetail`。无电池的桌面机型不返回 `batteryLevel` 字段 |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_BATTERY_INFO", callback)
```

### 5.11 获取软件信息

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取 Android 版本、安全补丁、内核版本等软件信息 |
| 参数 | `name`：`DEVICE_INFO_SW_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Object，字段见 17.7 `SoftwareInfo` |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_SW_INFO", callback)
```

### 5.12 获取设备 SN

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取设备序列号 |
| 参数 | `name`：`DEVICE_INFO_GET_SN`<br>`cb`：结果回调 |
| 返回参数 | `data`：String，设备序列号 |
| 说明 | SN 能唯一标识设备，属于敏感信息，不要写入日志 |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_GET_SN", object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val sn = JSONObject(result ?: "{}").optString("data")
    }
})
```

### 5.13 获取硬件信息

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取品牌、型号、设备名称、硬件平台、序列号等硬件信息 |
| 参数 | `name`：`DEVICE_INFO_HW_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Object，字段见 17.8 `HardwareInfo` |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_HW_INFO", callback)
```

### 5.14 获取网络信息

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getDeviceInfoAsyn(name: String, cb: IIcsCallback)` |
| 功能 | 获取 IMEI、Wi-Fi IP、MAC 地址和 SIM 卡信息 |
| 参数 | `name`：`DEVICE_INFO_NETWORK_INFO`<br>`cb`：结果回调 |
| 返回参数 | `data`：Object，字段见 17.9 `NetworkInfo` |
| 说明 | 返回内容包含 IMEI、MAC 地址等敏感信息，不要写入日志 |

示例：

```kotlin
ICS.admin().getDeviceInfoAsyn("DEVICE_INFO_NETWORK_INFO", callback)
```

## 6. 设备设置与应用管理

以下接口均通过 `ICS.admin()` 调用。除经 `sendAMCommandAsyn` 下发的指令（返回格式见 6.19）外，设置成功时返回 `code=0`，`data` 无业务内容。参数取值不合法时返回 `1006`，`message` 说明原因。设备不支持对应功能时返回 `1001`，系统执行失败时返回 `1009`。

### 6.1 设置蓝牙名称

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setBTName(name: String, cb: IIcsCallback)` |
| 功能 | 设置设备蓝牙名称 |
| 参数 | `name`：String，蓝牙名称，不能为空<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功 |

示例：

```kotlin
ICS.admin().setBTName("Store POS", callback)
```

### 6.2 设置虚拟蓝牙名称

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setDeviceVirtualBluetoothName(name: String, cb: IIcsCallback)` |
| 功能 | 设置虚拟蓝牙名称 |
| 参数 | `name`：String，虚拟蓝牙名称，不能为空<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功 |

示例：

```kotlin
ICS.admin().setDeviceVirtualBluetoothName("Store POS", callback)
```

### 6.3 设置屏幕自动关闭时间

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun screenTimeout(value: Int, cb: IIcsCallback)` |
| 功能 | 设置无操作后屏幕自动关闭的时间 |
| 参数 | `value`：Int，单位为秒，不能小于 0；传 `Int.MAX_VALUE` 表示不自动关闭<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功 |

示例：

```kotlin
ICS.admin().screenTimeout(30, callback)
```

### 6.4 设置主屏亮度

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun screenBrightness(value: Int, cb: IIcsCallback)` |
| 功能 | 设置主屏亮度 |
| 参数 | `value`：Int，取值 `0..255`，值越大越亮<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功 |

示例：

```kotlin
ICS.admin().screenBrightness(128, callback)
```

### 6.5 设置副屏亮度

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun subScreenBrightness(value: Int, cb: IIcsCallback)` |
| 功能 | 设置副屏亮度，仅双屏设备可用 |
| 参数 | `value`：Int，取值 `0..255`<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功 |

示例：

```kotlin
ICS.admin().subScreenBrightness(128, callback)
```

### 6.6 设置 Wi-Fi 状态

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun wifiEnable(state: String, cb: IIcsCallback)` |
| 功能 | 打开或关闭 Wi-Fi，或交还给用户控制 |
| 参数 | `state`：String<br>`AdminApi.STATE_ENABLED`：打开<br>`AdminApi.STATE_DISABLED`：关闭<br>`AdminApi.STATE_USER_CHOICE`：不做管控，由用户自行切换<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功；`state` 不在上述范围时返回 `1006` |

示例：

```kotlin
ICS.admin().wifiEnable(AdminApi.STATE_ENABLED, callback)
```

### 6.7 设置蓝牙状态

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun bluetoothEnable(state: String, cb: IIcsCallback)` |
| 功能 | 打开或关闭蓝牙，或交还给用户控制 |
| 参数 | `state`：String，取值同 6.6<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功 |

示例：

```kotlin
ICS.admin().bluetoothEnable(AdminApi.STATE_DISABLED, callback)
```

### 6.8 设置系统音量

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setVolume(streamType: Int, level: Int, cb: IIcsCallback)` |
| 功能 | 设置指定音频类型的音量 |
| 参数 | `streamType`：Int，音频类型，取 `AudioManager.STREAM_*`，例如 `AudioManager.STREAM_MUSIC`<br>`level`：Int，音量值，范围为 `0` 到该类型的最大音量（`AudioManager.getStreamMaxVolume()`）<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功；类型或音量值不合法时返回 `1006` |

示例：

```kotlin
ICS.admin().setVolume(AudioManager.STREAM_MUSIC, 8, callback)
```

### 6.9 设置悬浮窗权限

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setAppsHaveAlertWindowPermiss(packageName: String, enabled: Boolean, cb: IIcsCallback)` |
| 功能 | 允许或撤销指定应用显示悬浮窗 |
| 参数 | `packageName`：String，应用包名，不能为空<br>`enabled`：Boolean，`true` 允许，`false` 撤销<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功；包名为空时返回 `1006` |

示例：

```kotlin
ICS.admin().setAppsHaveAlertWindowPermiss("com.example.app", true, callback)
```

### 6.10 显示 / 隐藏状态栏

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setHideStatusBar(isHide: Boolean, cb: IIcsCallback)` |
| 功能 | 隐藏或显示系统状态栏 |
| 参数 | `isHide`：Boolean，`true` 隐藏，`false` 显示<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功 |
| 说明 | 设置对整台设备生效，应用退出后不会自动恢复 |

示例：

```kotlin
ICS.admin().setHideStatusBar(true, callback)
```

### 6.11 显示 / 隐藏导航栏

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setHideNavigationBar(isHide: Boolean, cb: IIcsCallback)` |
| 功能 | 隐藏或显示系统导航栏 |
| 参数 | `isHide`：Boolean，`true` 隐藏，`false` 显示<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功 |
| 说明 | 设置对整台设备生效，应用退出后不会自动恢复 |

示例：

```kotlin
ICS.admin().setHideNavigationBar(true, callback)
```

### 6.12 设置系统时间与时区

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setTime(value: Long, cb: IIcsCallback)`<br>`fun sendAMCommandAsyn(json: String, cb: IIcsCallback)` |
| 功能 | `setTime`：设置系统时间<br>`sendAMCommandAsyn`：设置时区，JSON 见下方示例 |
| 参数 | `value`：Long，时间戳，单位为毫秒<br>`json`：`{"oemConfig":{"setTimeZone":"Asia/Shanghai"}}`，`setTimeZone` 必须是 `TimeZone.getAvailableIDs()` 中的值<br>`cb`：结果回调 |
| 返回参数 | `setTime`：`code=0` 表示设置成功<br>`sendAMCommandAsyn`：返回格式见 6.19。时区 ID 无效时 `data.setTimeZone.code` 为 `3`，`msg` 说明原因 |
| 说明 | 目前设置时区成功时，`data.setTimeZone.code` 也返回 `1`，不能作为成功依据。请以 `data.setTimeZone.code` 不等于 `3` 且设备时区已变更为准 |

示例：

```kotlin
val admin = ICS.admin()
admin.setTime(System.currentTimeMillis(), callback)

val json = JSONObject().put("oemConfig", JSONObject().put("setTimeZone", "Asia/Shanghai"))
admin.sendAMCommandAsyn(json.toString(), callback)
```

### 6.13 静默安装 APK

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun installApp(traceId: String, apkUri: String, installApkPackage: String, isLaunchAfterInstallation: Boolean, cb: IIcsCallback)`<br>`fun sendAMCommandAsyn(json: String, cb: IIcsCallback)` |
| 功能 | 不弹出确认界面，直接安装设备上的 APK 文件。需要安装后删除 APK 时使用 `sendAMCommandAsyn` |
| 参数 | `installApp`：<br>`traceId`：String，请求标识，原样返回在结果的 `traceId` 中，用于对应请求与结果<br>`apkUri`：String，APK 在设备上的路径，例如 `/sdcard/Download/app.apk`<br>`installApkPackage`：String，APK 的包名<br>`isLaunchAfterInstallation`：Boolean，安装后是否启动应用<br>`sendAMCommandAsyn` 的 `json`：<br>`{"oemConfig":{"installApkPath":"/sdcard/Download/app.apk","installApkPackage":"com.example.app","isLaunchAfterInstallation":true,"isDeleteAfterInstallation":true}}`<br>`isDeleteAfterInstallation`：Boolean，安装后是否删除 APK 文件<br>其余字段含义同 `installApp` |
| 返回参数 | 返回格式见 6.19，安装结果在 `data.installApk` 中<br>`data.installApk.code=0` 只表示安装请求已提交给系统，文件不存在时也返回 `0`。安装是否成功请通过 `PackageManager` 查询包是否已安装或版本是否已更新 |
| 说明 | APK 需使用有效签名，未签名的 APK 无法安装 |

示例：

```kotlin
// 只安装
ICS.admin().installApp(
    UUID.randomUUID().toString(),
    "/sdcard/Download/app.apk",
    "com.example.app",
    false,
    callback
)

// 安装后删除 APK
val oemConfig = JSONObject()
    .put("installApkPath", "/sdcard/Download/app.apk")
    .put("installApkPackage", "com.example.app")
    .put("isLaunchAfterInstallation", false)
    .put("isDeleteAfterInstallation", true)
ICS.admin().sendAMCommandAsyn(JSONObject().put("oemConfig", oemConfig).toString(), callback)
```

### 6.14 清除应用数据

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun clearAppData(packageName: String, cb: IIcsCallback)` |
| 功能 | 清除指定应用的全部数据，效果等同于在系统设置中清除存储 |
| 参数 | `packageName`：String，应用包名<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示清除成功；清除失败或应用不存在时返回 `2000` |
| 说明 | 清除时目标应用会被强制停止。不要传入调用方自身的包名，否则调用方会被结束 |

示例：

```kotlin
ICS.admin().clearAppData("com.example.app", callback)
```

### 6.15 设置应用开机自启

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setAppStartOnBoot(packageName: String, value: Boolean, cb: IIcsCallback)` |
| 功能 | 设置指定应用是否在设备开机后自动启动 |
| 参数 | `packageName`：String，应用包名<br>`value`：Boolean，`true` 开机自启，`false` 取消<br>`cb`：结果回调 |
| 返回参数 | 返回格式见 6.19，结果在 `data.<包名>.setAppStartOnBoot.code` 中，`0` 表示设置成功 |

示例：

```kotlin
ICS.admin().setAppStartOnBoot("com.example.app", true, callback)
```

### 6.16 授予或拒绝单个权限

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setPermissionGrantState(packageName: String, permission: String, permissionPolicyType: String, cb: IIcsCallback)` |
| 功能 | 设置指定应用某个运行时权限的授予状态，用户无法在系统设置中修改 |
| 参数 | `packageName`：String，应用包名<br>`permission`：String，权限名，例如 `Manifest.permission.CAMERA`，必须在目标应用的清单中声明<br>`permissionPolicyType`：String<br>`AdminApi.PERMISSION_GRANT`：授予<br>`AdminApi.PERMISSION_DENY`：拒绝<br>`AdminApi.PERMISSION_PROMPT`：恢复默认，由用户决定<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示请求已执行 |

示例：

```kotlin
ICS.admin().setPermissionGrantState(
    "com.example.app",
    Manifest.permission.CAMERA,
    AdminApi.PERMISSION_GRANT,
    callback
)
```

### 6.17 授予或拒绝全部声明的权限

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setPermissionPolicy(packageName: String, permissionPolicyType: String, cb: IIcsCallback)` |
| 功能 | 对指定应用在清单中声明的全部危险权限，统一设置授予状态 |
| 参数 | `packageName`：String，应用包名<br>`permissionPolicyType`：String，取值同 6.16<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示请求已执行；应用不存在时返回 `1009` |
| 说明 | 部分权限设置失败时也返回 `0`，需要确认结果时可用 `ContextCompat.checkSelfPermission()` 在目标应用内检查 |

示例：

```kotlin
ICS.admin().setPermissionPolicy("com.example.app", AdminApi.PERMISSION_GRANT, callback)
```

### 6.18 批量授予权限

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun sendAMCommandAsyn(json: String, cb: IIcsCallback)` |
| 功能 | 一次设置一个或多个应用的多个权限 |
| 参数 | `json`：<br>`{"applications":[{"packageName":"com.example.app","permissionGrants":[{"permission":"android.permission.CAMERA","policy":"GRANT"},{"permission":"android.permission.RECORD_AUDIO","policy":"GRANT"}]}]}`<br>`applications`：Array，每项对应一个应用<br>`packageName`：String，应用包名<br>`permissionGrants`：Array，每项包含 `permission` 权限名和 `policy`（`GRANT` 授予、`DENY` 拒绝、`PROMPT` 恢复默认）<br>`cb`：结果回调 |
| 返回参数 | 返回格式见 6.19，结果在 `data.<包名>.permissionGrants.code` 中，`0` 表示设置成功 |
| 说明 | 通过本接口授予的权限会被系统锁定，之后无法再用 6.16、6.17 撤销 |

示例：

```kotlin
val grants = JSONArray()
    .put(JSONObject().put("permission", Manifest.permission.CAMERA).put("policy", "GRANT"))
    .put(JSONObject().put("permission", Manifest.permission.RECORD_AUDIO).put("policy", "GRANT"))
val app = JSONObject().put("packageName", "com.example.app").put("permissionGrants", grants)
val json = JSONObject().put("applications", JSONArray().put(app))
ICS.admin().sendAMCommandAsyn(json.toString(), callback)
```

### 6.19 JSON 指令通道的返回格式

6.12、6.13、6.15、6.18 中经 `sendAMCommandAsyn` 下发的指令（`installApp`、`setAppStartOnBoot` 内部也使用该通道），返回格式与 4.1 不同：

```json
{"code":0,"traceId":"...","data":{"<指令名>":{"code":0,"msg":"true"}}}
```

| 字段 | 说明 |
| --- | --- |
| `code` | 指令是否被受理。`0` 受理，`1` 参数无效，`2` 设备不支持，`3` 系统错误。 |
| `traceId` | 请求中带了 `traceId` 时原样返回。 |
| `data` | 每条指令的执行结果，键为指令名。按应用下发的指令（6.15、6.18）多一层包名。 |
| `data.<指令名>.code` | 该指令的结果：`0` 成功，`1` 参数无效，`2` 设备不支持，`3` 系统错误。 |
| `data.<指令名>.msg` | 结果说明或错误信息。 |

### 6.20 设置应用免 USB 授权

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun sendAdmin(key: String, params: Map<String, Any>, cb: IIcsCallback)`<br>`fun sendAdmin(key: String, jsonParams: String, cb: IIcsCallback)` |
| 功能 | 把应用加入设备的 USB 授权白名单。调用后，该应用用 `UsbManager.openDevice()` 打开 USB 设备时，系统不再弹出授权框 |
| 参数 | `key`：String，固定为 `"enableUSBPermission"`<br>`params`：Map，`{"packageName": "<应用包名>"}`。`jsonParams` 传同样内容的 JSON 字符串<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示该应用已在白名单中，应用本来就在白名单中时同样返回 `0`。`packageName` 为空或系统设置写入失败时返回 `1006`，原因见 `message` |
| 说明 | 不是全局开关，每个包名需要单独调用一次。不在白名单中的应用仍会弹出授权框。只传 `packageName`，不要传 Boolean 类型的 `value` |

示例：

```kotlin
ICS.admin().sendAdmin(
    "enableUSBPermission",
    mapOf("packageName" to "com.example.app"),
    callback
)
```

### 6.21 撤销应用免 USB 授权

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun sendAdmin(key: String, params: Map<String, Any>, cb: IIcsCallback)`<br>`fun sendAdmin(key: String, jsonParams: String, cb: IIcsCallback)` |
| 功能 | 把应用从 6.20 设置的 USB 授权白名单中移除，系统对该应用恢复弹出授权框 |
| 参数 | `key`：String，固定为 `"disableUSBPermission"`<br>`params`：Map，`{"packageName": "<应用包名>"}`，与 6.20 相同<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示该应用已不在白名单中，应用本来就不在白名单中时同样返回 `0`。`packageName` 为空或系统设置写入失败时返回 `1006`，原因见 `message` |
| 说明 | 在 Android 13 及以下、且设备使用较早版本设备服务的机型上不支持，返回 `1001`。6.20 不受影响 |

示例：

```kotlin
ICS.admin().sendAdmin(
    "disableUSBPermission",
    mapOf("packageName" to "com.example.app"),
    callback
)
```

## 7. 小票打印

小票打印接口通过 `ICS.printer().lineApi()` 获取。典型流程：`initLine()` → 多次 `printText()` / `printBarCode()` / `printQrCode()` 等 → `printAndFeedPaper()` 走纸 → `autoOut()` 切纸。

打印类接口执行后，按打印机实时状态返回 `code`：`0` 表示正常，`3003` 开盖、`3007` 缺纸等见 4.2。各样式类的字段见第 18 节。

### 7.1 初始化打印样式

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun initLine(style: BaseStyle, cb: IIcsCallback)` |
| 功能 | 清除上一次的样式设置并应用基础样式。每张小票开始前调用。 |
| 参数 | `style`：`BaseStyle`，基础宽度、高度、对齐和左边距，见 18.1<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
val line = ICS.printer().lineApi()
line.initLine(BaseStyle(align = Align.CENTER), callback)
```

### 7.2 打印文本

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printText(text: String, style: TextStyle, cb: IIcsCallback)` |
| 功能 | 打印一段文本并换行 |
| 参数 | `text`：String，文本内容，末尾自动换行<br>`style`：`TextStyle`，字号、加粗、对齐等，见 18.2<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功，其他值为打印机状态码 |

示例：

```kotlin
line.printText(
    "iMin iCS SDK",
    TextStyle(textSize = 28, bold = true, align = Align.CENTER),
    callback
)
```

### 7.3 同行追加文本

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun addText(text: String, style: TextStyle, cb: IIcsCallback)` |
| 功能 | 在当前行追加文本，不换行。用于同一行拼接多段不同样式的文本。 |
| 参数 | `text`：String，文本内容<br>`style`：`TextStyle`，见 18.2<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.addText("Total: ", TextStyle(), callback)
line.printText("12.50", TextStyle(bold = true), callback)
```

### 7.4 打印多列文本

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printTexts(texts: Array<String>, widths: IntArray, styles: Array<TextStyle>, cb: IIcsCallback)` |
| 功能 | 在同一行按列宽比例打印多列文本，常用于商品名、数量、金额表格 |
| 参数 | `texts`：各列文本<br>`widths`：各列宽度比例，例如 `intArrayOf(2, 1, 1)`<br>`styles`：各列文本样式<br>三个数组长度必须相同<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printTexts(
    arrayOf("Coffee", "x2", "9.00"),
    intArrayOf(2, 1, 1),
    arrayOf(TextStyle(), TextStyle(align = Align.CENTER), TextStyle(align = Align.RIGHT)),
    callback
)
```

### 7.5 打印一维条码

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printBarCode(code: String, style: BarcodeStyle, cb: IIcsCallback)` |
| 功能 | 打印一维条码 |
| 参数 | `code`：String，条码内容，需符合所选码制的编码规则<br>`style`：`BarcodeStyle`，码制、模块宽度、高度、可读字符位置，见 18.3<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printBarCode(
    "1234567890",
    BarcodeStyle(symbology = Symbology.CODE128, barHeight = 80, readable = HumanReadable.POS_ONE),
    callback
)
```

### 7.6 打印 QR 码

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printQrCode(code: String, style: QrStyle, cb: IIcsCallback)` |
| 功能 | 打印 QR 码。`style.symbology` 被忽略，固定为 QR。 |
| 参数 | `code`：String，二维码内容，例如 URL<br>`style`：`QrStyle`，常用 `dot`、`errorLevel`、`align`，见 18.4<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printQrCode("https://www.imin.sg", QrStyle(dot = 6, align = Align.CENTER), callback)
```

### 7.7 打印其他二维码

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun print2DCode(data: String, style: QrStyle, cb: IIcsCallback)` |
| 功能 | 打印 QR、PDF417、DataMatrix、Aztec 或 MaxiCode |
| 参数 | `data`：String，二维码内容<br>`style`：`QrStyle`，用 `symbology` 指定码制（`TwoDSymbology.QR` / `PDF417` / `DATA_MATRIX` / `AZTEC` / `MAXI_CODE`），其余字段按码制取用，见 18.4<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.print2DCode("iMin", QrStyle(symbology = TwoDSymbology.PDF417, columns = 4), callback)
```

### 7.8 打印双 QR 码

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printDoubleQR(qr1Data: String, qr2Data: String, style: DoubleQrStyle, cb: IIcsCallback)` |
| 功能 | 在同一行左右并排打印两个 QR 码 |
| 参数 | `qr1Data`：左侧二维码内容<br>`qr2Data`：右侧二维码内容<br>`style`：`DoubleQrStyle`，尺寸、左边距、纠错等级、版本，见 18.5<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printDoubleQR("https://a.example", "https://b.example", DoubleQrStyle(size = 4), callback)
```

### 7.9 打印图片

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printBitmap(bitmap: Bitmap, style: BitmapStyle, cb: IIcsCallback)` |
| 功能 | 打印一张图片 |
| 参数 | `bitmap`：Bitmap，宽度不要超过纸宽（58 mm 约 384 点，80 mm 约 576 点）<br>`style`：`BitmapStyle`，黑白转换算法、阈值、对齐、缩放，见 18.6<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printBitmap(logo, BitmapStyle(align = Align.CENTER), callback)
```

### 7.10 打印多张图片

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printMultiBitmap(bitmaps: List<Bitmap>, align: Int, cb: IIcsCallback)` |
| 功能 | 按顺序打印多张图片 |
| 参数 | `bitmaps`：图片列表<br>`align`：Int，对齐方式，`0` 左、`1` 中、`2` 右，可传 `Align.CENTER.value`<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printMultiBitmap(listOf(header, footer), Align.CENTER.value, callback)
```

### 7.11 打印彩色图片

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printBitmapColorChart(bitmap: Bitmap, align: Int, cb: IIcsCallback)` |
| 功能 | 使用抖动算法打印彩色图片、渐变图或照片，灰度层次比二值化更好 |
| 参数 | `bitmap`：Bitmap<br>`align`：Int，`0` 左、`1` 中、`2` 右<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printBitmapColorChart(photo, Align.CENTER.value, callback)
```

### 7.12 打印分割线

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printDividingLine(style: DividingLine, offset: Int, cb: IIcsCallback)` |
| 功能 | 打印一条分割线 |
| 参数 | `style`：`DividingLine`<br>`EMPTY`：空行<br>`SOLID`：实线<br>`DOTTED`：虚线<br>`offset`：Int，距左边距的偏移，单位为点<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printDividingLine(DividingLine.DOTTED, 0, callback)
```

### 7.13 走纸

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printAndFeedPaper(length: Int, cb: IIcsCallback)`<br>`fun printAndLineFeed(cb: IIcsCallback)` |
| 功能 | `printAndFeedPaper`：打印缓冲区内容并走纸指定长度，不切纸<br>`printAndLineFeed`：打印缓冲区内容并走一行 |
| 参数 | `length`：Int，走纸长度，单位为点<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printAndFeedPaper(100, callback)
```

### 7.14 切纸

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun autoOut(cb: IIcsCallback)`<br>`fun partialCutAndFeedPaper(length: Int, cb: IIcsCallback)`<br>`fun fullCutAndFeedPaper(length: Int, cb: IIcsCallback)` |
| 功能 | `autoOut`：切纸（半切），不走纸<br>`partialCutAndFeedPaper`：走纸指定长度后半切<br>`fullCutAndFeedPaper`：走纸指定长度后全切 |
| 参数 | `length`：Int，走纸长度，单位为点<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |
| 限制 | 仅带切刀的机型可用；`partialCutAndFeedPaper` 和 `fullCutAndFeedPaper` 仅 80 mm 带切刀机型支持 |

示例：

```kotlin
line.printAndFeedPaper(100, callback)
line.autoOut(callback)
```

### 7.15 退纸

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printAndQuitPaper(length: Int, cb: IIcsCallback)` |
| 功能 | 打印并回退纸张，用于标签模式下把纸退回撕纸位 |
| 参数 | `length`：Int，退纸长度，单位为点<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
line.printAndQuitPaper(50, callback)
```

### 7.16 事务打印

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun enableTransMode(enable: Boolean, cb: IIcsCallback)`<br>`fun printTrans(cb: IIcsCallback)` |
| 功能 | `enableTransMode(true)`：开启事务模式，之后的打印指令先缓存在打印机中<br>`printTrans`：一次性提交缓存的指令并回调打印结果<br>`enableTransMode(false)`：退出事务模式，不打印 |
| 参数 | `enable`：Boolean，`true` 开启，`false` 退出<br>`cb`：结果回调 |
| 返回参数 | `printTrans`：`code=0` 表示整单打印完成，其他值为打印机状态码 |
| 限制 | 只有部分机型的打印固件支持打印完成回调，其他机型提交后不保证回调 |

示例：

```kotlin
line.enableTransMode(true, callback)
line.printText("Order #1001", TextStyle(), callback)
line.autoOut(callback)
line.printTrans(callback)
// 页面退出前关闭事务模式
line.enableTransMode(false, callback)
```

## 8. 标签打印

标签打印接口通过 `ICS.printer().canvasApi()` 获取，仅支持标签打印的设备可用。调用流程：

1. 用 `setConfig(PrinterConfigKey.MODE, "1", cb)` 切换到标签模式（见 9.4）。
2. 调用 `initCanvas()` 初始化画布。
3. 调用一个或多个 `render*()` 添加内容。
4. 调用 `printCanvas()` 打印。

坐标和尺寸单位为点，应符合标签纸的打印宽度。样式类字段见 18.7。

### 8.1 初始化画布

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun initCanvas(style: LabelStyle, cb: IIcsCallback)` |
| 功能 | 按标签尺寸初始化画布。每张标签开始前调用。 |
| 参数 | `style`：`LabelStyle`，`width` / `height` 画布尺寸，`posX` / `posY` 起始偏移，`enableReverse` 反向打印，`enableMirror` 镜像打印<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
val canvas = ICS.printer().canvasApi()
canvas.initCanvas(LabelStyle(width = 400, height = 240), callback)
```

### 8.2 绘制文本

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun renderText(text: String, style: LabelTextStyle, cb: IIcsCallback)` |
| 功能 | 在画布指定位置绘制文本 |
| 参数 | `text`：String，文本内容<br>`style`：`LabelTextStyle`，坐标、字号、对齐、旋转、加粗等<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
canvas.renderText("商品名称", LabelTextStyle(posX = 20, posY = 20, textSize = 28, bold = true), callback)
```

### 8.3 绘制一维条码

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun renderBarCode(code: String, style: LabelBarcodeStyle, cb: IIcsCallback)` |
| 功能 | 在画布指定位置绘制一维条码 |
| 参数 | `code`：String，条码内容<br>`style`：`LabelBarcodeStyle`，坐标、码制、模块宽度、条高、可读字符、旋转<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
canvas.renderBarCode("1234567890", LabelBarcodeStyle(posX = 20, posY = 80, barHeight = 80), callback)
```

### 8.4 绘制 QR 码

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun renderQrCode(code: String, style: LabelQrStyle, cb: IIcsCallback)` |
| 功能 | 在画布指定位置绘制 QR 码。标签只支持 QR 码。 |
| 参数 | `code`：String，二维码内容<br>`style`：`LabelQrStyle`，坐标、模块大小、纠错等级、旋转<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
canvas.renderQrCode("https://www.imin.sg", LabelQrStyle(posX = 280, posY = 20, dot = 4), callback)
```

### 8.5 绘制图片

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun renderBitmap(bitmap: Bitmap, style: LabelBitmapStyle, cb: IIcsCallback)` |
| 功能 | 在画布指定位置绘制图片 |
| 参数 | `bitmap`：Bitmap<br>`style`：`LabelBitmapStyle`，坐标、黑白转换算法、阈值、尺寸<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
canvas.renderBitmap(logo, LabelBitmapStyle(posX = 20, posY = 160), callback)
```

### 8.6 绘制图形

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun renderArea(style: AreaStyle, cb: IIcsCallback)` |
| 功能 | 在画布上绘制矩形、圆、椭圆或线段 |
| 参数 | `style`：`AreaStyle`<br>`shape`：`RECT_FILL` 实心矩形、`RECT_WHITE` 白色矩形、`RECT_REVERSE` 反色矩形、`BOX` 矩形框、`CIRCLE` 圆、`OVAL` 椭圆、`PATH` 线段<br>矩形、圆、椭圆用 `posX` / `posY` + `width` / `height`<br>线段用 `posX` / `posY` 起点 + `endX` / `endY` 终点<br>`thick`：线宽<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
canvas.renderArea(AreaStyle(shape = Shape.BOX, posX = 0, posY = 0, width = 400, height = 240, thick = 2), callback)
```

### 8.7 打印画布

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun printCanvas(count: Int, cb: IIcsCallback)` |
| 功能 | 打印当前画布 |
| 参数 | `count`：Int，打印份数<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功；`3012` 表示检测不到标签纸 |

示例：

```kotlin
canvas.printCanvas(1, callback)
```

## 9. 打印机查询与设置

查询与设置接口通过 `ICS.printer().queryApi()` 获取。

### 9.1 查询打印机状态

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getStatus(cb: IIcsCallback)` |
| 功能 | 查询打印机当前状态 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `data.status`：int<br>`0`：正常<br>`3001`：未连接<br>`3002`：异常<br>`3003`：开盖<br>`3004`：电压低<br>`3005`：过热<br>`3006`：切刀卡住<br>`3007`：缺纸<br>`3012`：检测不到标签纸 |

示例：

```kotlin
ICS.printer().queryApi().getStatus(object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val status = JSONObject(result ?: "{}").optJSONObject("data")?.optInt("status")
        if (status == IcsErrorCode.ICS_PRINTER_PAPER_OUT) {
            // 提示用户装纸。
        }
    }
})
```

### 9.2 查询打印机信息

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getInfo(key: String, cb: IIcsCallback)` |
| 功能 | 查询打印机的指定信息 |
| 参数 | `key`：String，取 `PrinterInfoKey` 常量，见下表<br>`cb`：结果回调 |
| 返回参数 | `data.value`：查询结果，类型随 `key` 不同 |

| `PrinterInfoKey` | `data.value` 内容 |
| --- | --- |
| `MODEL_NAME` | 打印机型号。 |
| `SERIAL_NUMBER` | 打印机序列号。 |
| `FIRMWARE_VERSION` | 固件版本。 |
| `HARDWARE_VERSION` | 硬件版本。 |
| `SERVICE_VERSION` | 打印服务版本。 |
| `THERMAL_HEAD` | 热敏头信息。 |
| `PAPER_TYPE` | 当前纸张规格，`80` 或 `58`。 |
| `PRINT_MODE` | 当前打印模式，`0` 小票、`1` 标签。 |
| `DENSITY` | 当前打印浓度。 |
| `SPEED` | 当前打印速度。 |
| `PRINT_DISTANCE` | 已打印距离，单位 cm。 |
| `CUT_TIMES` | 切刀次数。 |
| `DENSITY_LIST` | 可选浓度列表。 |
| `SPEED_LIST` | 可选速度列表。 |
| `PAPER_TYPE_LIST` | 可选纸张列表。 |
| `PATTERN_LIST` | 可选模式列表。 |
| `FONT_CODEPAGE` | 可选字符集列表。 |
| `USB_VID_PID` | USB 打印机的 VID/PID。 |
| `USB_DEVICE_NAME` | USB 设备名称。 |
| `USB_PORT` | USB 打印口开关，`"1"` 开、`"0"` 关。 |
| `STATUS_ALARM` | 状态弹框和提示音开关，`"1"` 开、`"0"` 关。 |
| `BOOT_DISTURB` | 开机免打扰，`"1"` 开、`"0"` 关。 |

示例：

```kotlin
ICS.printer().queryApi().getInfo(PrinterInfoKey.MODEL_NAME, object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val model = JSONObject(result ?: "{}").optJSONObject("data")?.optString("value")
    }
})
```

### 9.3 查询已适配的打印机型号

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getInstalledPrinterModels(cb: IIcsCallback)` |
| 功能 | 查询打印机型号列表。当前版本只返回当前连接的打印机名称 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `data.models`：Array，打印机型号列表 |

示例：

```kotlin
ICS.printer().queryApi().getInstalledPrinterModels(callback)
```

### 9.4 设置打印参数

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setConfig(key: String, value: String, cb: IIcsCallback)` |
| 功能 | 设置打印机参数 |
| 参数 | `key`：String，取 `PrinterConfigKey` 常量，见下表<br>`value`：String，取值随 `key` 不同<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功；设备不支持该设置时返回 `1001` |

| `PrinterConfigKey` | `value` 取值 |
| --- | --- |
| `DENSITY` | 先查询 `DENSITY_LIST`，传列表中的值，例如 `"150"`。 |
| `SPEED` | `"0"` 低速、`"1"` 中速、`"2"` 高速，可用 `PrinterSpeed` 常量。 |
| `MODE` | `"0"` 小票、`"1"` 标签。 |
| `PAGE_FORMAT` | `"58"` 或 `"80"`。 |
| `ENCODE` | `"0"` 默认、`"1"` GB18030。 |
| `CODEPAGE` | 先查询 `FONT_CODEPAGE`，传列表中的索引，例如 `"0"`。 |
| `CHARACTER_ENCODE` | `"GB18030"`、`"BIG-5"` 或 `"UTF-8"`。 |
| `USB_PORT` | USB 打印口开关，`"1"` 开、`"0"` 关。切换后需要重新连接 USB。 |
| `STATUS_ALARM` | 状态弹框和提示音开关，`"1"` 开、`"0"` 关。 |
| `BOOT_DISTURB` | 开机免打扰，`"1"` 开、`"0"` 关。仅在 `STATUS_ALARM` 打开时生效。 |

示例：

```kotlin
val query = ICS.printer().queryApi()
query.setConfig(PrinterConfigKey.DENSITY, "150", callback)
query.setConfig(PrinterConfigKey.SPEED, PrinterSpeed.MEDIUM.toString(), callback)
query.setConfig(PrinterConfigKey.CHARACTER_ENCODE, "UTF-8", callback)
```

## 10. 钱箱

钱箱接口通过 `ICS.printer().cashDrawerApi()` 获取，仅带钱箱接口的机型可用。

### 10.1 检查是否支持钱箱

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun isSupported(cb: IIcsCallback)` |
| 功能 | 检查当前设备是否支持钱箱 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `data.supported`：Boolean，`true` 支持，`false` 不支持 |

示例：

```kotlin
ICS.printer().cashDrawerApi().isSupported(object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val supported = JSONObject(result ?: "{}").optJSONObject("data")?.optBoolean("supported") == true
    }
})
```

### 10.2 打开钱箱

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun open(cb: IIcsCallback)` |
| 功能 | 打开钱箱。调用前应先通过 `isSupported()` 确认设备支持。 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `code=0` 表示打开指令已发送，`data` 为 `null` |

示例：

```kotlin
ICS.printer().cashDrawerApi().open(callback)
```

### 10.3 查询钱箱状态

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun isOpen(cb: IIcsCallback)` |
| 功能 | 查询钱箱是否处于打开状态 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `data.isOpen`：Boolean，`true` 已打开，`false` 已关闭 |

示例：

```kotlin
ICS.printer().cashDrawerApi().isOpen(callback)
```

### 10.4 设置钱箱电压

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setVoltage(level: Int, cb: IIcsCallback)` |
| 功能 | 设置钱箱驱动电压档位，需与所接钱箱匹配 |
| 参数 | `level`：Int，电压档位 `1`、`2` 或 `3`，各档对应电压因机型而异<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示设置成功；`level` 不在 `1..3` 时返回 `1006` |

示例：

```kotlin
ICS.printer().cashDrawerApi().setVoltage(2, callback)
```

## 11. 扫码头配置

扫码头接口通过 `ICS.scanner()` 获取。所有设置接口返回 `code=0` 只表示配置请求已发送，请通过实际扫码确认效果。参数不合法时返回 `4004`，未检测到扫码头时返回 `4003`。

扫码结果通过系统广播接收：

- Action：`com.imin.scanner.api.RESULT_ACTION`
- 字符串字段：`decode_data_str`
- 字节字段：`decode_data`

### 11.1 一次提交完整配置

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun applyConfig(config: ScannerConfig, cb: IIcsCallback)` |
| 功能 | 一次下发整组扫码输出配置。只下发值不为 `null` 的字段。推荐优先使用本方法。 |
| 参数 | `config`：`ScannerConfig`，字段见下表<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示配置请求已发送 |

| 字段 | 类型 | 取值 |
| --- | --- | --- |
| `outputMode` | Int? | `0` 无输出、`1` 模拟键盘、`2` 直接填充到输入框。 |
| `suffix` | String? | `0` 补 TAB、`1` 补回车、`2` 补空格、`3` 覆盖；可组合，如 `"012"`。 |
| `broadcastEnabled` | Boolean? | 是否发送扫码结果广播。 |
| `broadcastAction` | String? | 广播 Action，默认 `com.imin.scanner.api.RESULT_ACTION`。 |
| `broadcastExtraStr` | String? | 字符串结果字段名，默认 `decode_data_str`。 |
| `broadcastExtraByte` | String? | 字节结果字段名，默认 `decode_data`。 |
| `soundEnabled` | Boolean? | 是否播放扫码提示音。早期固件不支持时忽略该项。 |

示例：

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

### 11.2 单项设置

单独设置某一项时，扫码头可能将其他基础配置恢复为默认值，因此建议优先使用 `applyConfig()`。

| 方法 | 参数 | 说明 |
| --- | --- | --- |
| `fun setOutputMode(mode: Int, cb: IIcsCallback)` | `mode`：`0` 无输出、`1` 模拟键盘、`2` 直接填充 | 设置输出方式。 |
| `fun setSuffix(suffix: String, cb: IIcsCallback)` | `suffix`：`0` TAB、`1` 回车、`2` 空格、`3` 覆盖，可组合 | 设置后缀。 |
| `fun setBroadcastEnabled(enabled: Boolean, cb: IIcsCallback)` | `enabled`：`true` 开启，`false` 关闭 | 开关结果广播。 |
| `fun setBroadcastAction(action: String, cb: IIcsCallback)` | `action`：广播 Action | 设置广播 Action。 |
| `fun setBroadcastExtra(strKey: String, byteKey: String, cb: IIcsCallback)` | `strKey`：字符串结果字段名<br>`byteKey`：字节结果字段名 | 设置广播字段名。 |
| `fun setSoundEnabled(enabled: Boolean, cb: IIcsCallback)` | `enabled`：`true` 开启，`false` 关闭 | 开关扫码提示音。 |

返回参数：`code=0` 表示配置请求已发送。

示例：

```kotlin
ICS.scanner().setOutputMode(2, callback)
ICS.scanner().setSuffix("1", callback)
```

### 11.3 接收扫码结果

```kotlin
val receiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra("decode_data_str")
        val bytes = intent.getByteArrayExtra("decode_data")
    }
}
context.registerReceiver(receiver, IntentFilter("com.imin.scanner.api.RESULT_ACTION"))
```

## 12. 电子秤

电子秤接口通过 `ICS.scale()` 获取。电子秤采用「注册监听、持续推送」模式：先注册监听，再调用 `start()`，重量数据会持续推送给监听器。

控制方法的回调参数为 Kotlin `Result<Unit>`：`isSuccess` 为成功，失败时通过 `exceptionOrNull()?.message` 获取原因，消息末尾带有错误码，例如 `(code=7001)`。控制方法的回调在 Binder 线程执行，更新界面前需切换到主线程。

### 12.1 注册与取消监听

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun registerListener(listener: ScaleListener)`<br>`fun unregisterListener(listener: ScaleListener)` |
| 功能 | 注册或取消电子秤数据监听。可注册多个监听器。取消监听不会停止电子秤，不再使用时需调用 `stop()`。 |
| 参数 | `listener`：`ScaleListener`<br>`onScaleData(data: ScaleData)`：收到数据，主线程回调<br>`onError(errorCode: Int, message: String)`：发生错误 |
| 返回参数 | 无。推送数据 `ScaleData` 字段见下表 |

`ScaleData` 字段，按 `type` 区分数据类型：

| 字段 | 类型 | 所属 `type` | 说明 |
| --- | --- | --- | --- |
| `type` | `ScaleDataType` | - | `RESULT` 重量、`STATUS` 状态、`PRICE` 计价、`ERROR` 错误。 |
| `net` | Int | `RESULT` | 净重，单位为克。 |
| `tare` | Int | `RESULT` | 皮重，单位为克。 |
| `isStable` | Boolean | `RESULT` | 重量是否稳定。 |
| `ret` | Int | `RESULT` | 秤状态码：`-2` 超重、`-3` 请标零点、`-4` 请标任意点、`-5` 开机归零失败请重启、`-6` 无称重数据、`-7` 数据校验错、`-8` 称重数据错。 |
| `isLightWeight` | Boolean | `STATUS` | 是否低于最小称量。 |
| `overload` | Boolean | `STATUS` | 是否超载。 |
| `clearZeroErr` | Boolean | `STATUS` | 是否置零错误。 |
| `calibrationErr` | Boolean | `STATUS` | 是否标定错误。 |
| `unit` | Int | `PRICE` | 计价单位：`0` 克、`1` 100 克、`2` 500 克、`3` 千克。 |
| `unitPrice` | String | `PRICE` | 单价。 |
| `totalPrice` | String | `PRICE` | 总价。 |
| `errorCode` | Int | `ERROR` | 错误码。 |

示例：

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
        // 处理电子秤错误。
    }
}
ICS.scale().registerListener(listener)
```

### 12.2 开始称重

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun start(callback: (Result<Unit>) -> Unit)` |
| 功能 | 连接电子秤并开始持续推送重量数据 |
| 参数 | `callback`：操作结果回调 |
| 返回参数 | `Result.isSuccess`：是否连接成功 |

示例：

```kotlin
ICS.scale().start { result ->
    if (result.isFailure) {
        val message = result.exceptionOrNull()?.message
    }
}
```

### 12.3 停止称重

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun stop(callback: (Result<Unit>) -> Unit)` |
| 功能 | 停止推送并断开电子秤 |
| 参数 | `callback`：操作结果回调 |
| 返回参数 | `Result.isSuccess`：是否成功 |

示例：

```kotlin
ICS.scale().unregisterListener(listener)
ICS.scale().stop { }
```

### 12.4 去皮

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun tare(callback: (Result<Unit>) -> Unit)` |
| 功能 | 以秤上当前重量作为皮重 |
| 参数 | `callback`：操作结果回调 |
| 返回参数 | `Result.isSuccess`：是否成功 |

示例：

```kotlin
ICS.scale().tare { result -> }
```

### 12.5 置零

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun zero(callback: (Result<Unit>) -> Unit)` |
| 功能 | 秤盘为空时将读数归零 |
| 参数 | `callback`：操作结果回调 |
| 返回参数 | `Result.isSuccess`：是否成功 |

示例：

```kotlin
ICS.scale().zero { result -> }
```

### 12.6 数字去皮

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun digitalTare(grams: Int, callback: (Result<Unit>) -> Unit)` |
| 功能 | 直接设定皮重值，无需把容器放到秤上 |
| 参数 | `grams`：Int，皮重，单位为克，范围 `0..999999`<br>`callback`：操作结果回调 |
| 返回参数 | `Result.isSuccess`：是否成功 |

示例：

```kotlin
ICS.scale().digitalTare(100) { result -> }
```

### 12.7 扩展命令与查询

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun sendCommand(key: String, params: Map<String, Any>? = null, callback: (Result<Unit>) -> Unit)`<br>`fun query(key: String, callback: (Result<String>) -> Unit)` |
| 功能 | `sendCommand`：发送扩展控制命令，例如设置单位、单价、蜂鸣器<br>`query`：查询秤参数，例如量程、最小称量、固件版本 |
| 参数 | `key`：取 `ScaleCommand` 常量<br>控制类：`SET_UNIT`、`SET_UNIT_PRICE`、`SET_BUZZER_STATUS`、`SET_MODE` 等<br>查询类：`CURRENT_WEIGHT`、`CAPACITY`、`MINIMUM_WEIGHT`、`MAX_WEIGHT`、`FIRMWARE_VERSION`、`GET_UNIT`、`GET_UNIT_PRICE` 等<br>`params`：命令参数<br>`callback`：结果回调 |
| 返回参数 | `sendCommand`：`Result.isSuccess` 是否成功<br>`query`：`Result.getOrNull()` 为查询结果字符串 |

示例：

```kotlin
ICS.scale().query(ScaleCommand.CAPACITY) { result ->
    val capacity = result.getOrNull()
}
```

## 13. 状态指示灯

状态指示灯接口通过 `ICS.light()` 获取。使用顺序：`isSupported()` → `connect()` → 亮灯或关灯 → `close()`。

### 13.1 检查是否支持指示灯

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun isSupported(cb: IIcsCallback)` |
| 功能 | 检查设备是否接有状态指示灯 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `data.supported`：Boolean，`true` 支持，`false` 不支持 |

示例：

```kotlin
ICS.light().isSupported(callback)
```

### 13.2 连接指示灯

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun connect(cb: IIcsCallback)` |
| 功能 | 建立与指示灯的 USB 连接。亮灯、关灯前必须先连接。 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `data.connected`：Boolean，是否连接成功<br>无指示灯时返回 `1001`；没有 USB 权限时返回 `1003` |

示例：

```kotlin
ICS.light().connect(callback)
```

### 13.3 亮绿灯 / 亮红灯 / 关灯

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun turnOnGreen(cb: IIcsCallback)`<br>`fun turnOnRed(cb: IIcsCallback)`<br>`fun turnOff(cb: IIcsCallback)` |
| 功能 | 亮绿灯、亮红灯或关灯 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
ICS.light().turnOnGreen(callback)
```

### 13.4 单独控制某个灯

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setLedState(id: Int, state: Int, cb: IIcsCallback)` |
| 功能 | 单独打开或关闭某个灯 |
| 参数 | `id`：Int，`0` 绿灯、`1` 红灯<br>`state`：Int，`0` 关、`1` 开<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
ICS.light().setLedState(1, 1, callback)
```

### 13.5 断开指示灯

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun close(cb: IIcsCallback)` |
| 功能 | 释放指示灯的 USB 连接 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
ICS.light().close(callback)
```

## 14. PSAM

PSAM 接口通过 `ICS.psam()` 获取，仅带 PSAM 卡槽的机型支持。使用流程：`isSupported()` → `open()` 上电并获取 ATR → `command()` 交换 APDU → `close()` 下电。

`data.ret` 为底层结果码，`0` 表示成功，负数表示失败，例如 `-2405` 表示卡已拔出。

常量：

| 常量 | 值 | 说明 |
| --- | --- | --- |
| `PsamApi.NORMAL_SLOT` | `0x01` | 普通 PSAM 卡槽。 |
| `PsamApi.FAST_SLOT` | `0x41` | 高速 PSAM 卡槽。 |
| `PsamApi.VCC_5V` | `1` | 供电 5V。 |
| `PsamApi.VCC_3V` | `2` | 供电 3V。 |
| `PsamApi.VCC_1P8V` | `3` | 供电 1.8V。 |

### 14.1 检查是否支持 PSAM

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun isSupported(cb: IIcsCallback)` |
| 功能 | 检查当前机型是否支持 PSAM |
| 参数 | `cb`：结果回调 |
| 返回参数 | `data.supported`：Boolean |

示例：

```kotlin
ICS.psam().isSupported(callback)
```

### 14.2 打开卡片

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun open(slot: Int, vccMode: Int, cb: IIcsCallback)` |
| 功能 | 卡片上电复位，获取 ATR |
| 参数 | `slot`：Int，卡槽，`NORMAL_SLOT` 或 `FAST_SLOT`<br>`vccMode`：Int，供电电压，`VCC_5V` / `VCC_3V` / `VCC_1P8V`<br>`cb`：结果回调 |
| 返回参数 | `data.ret`：int，底层结果码<br>`data.atr`：String，卡片复位应答，十六进制字符串 |

示例：

```kotlin
ICS.psam().open(PsamApi.NORMAL_SLOT, PsamApi.VCC_5V, callback)
```

### 14.3 发送 APDU 指令

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun command(slot: Int, apduHex: String, cb: IIcsCallback)`<br>`fun commandNew(slot: Int, apduHex: String, cb: IIcsCallback)` |
| 功能 | 向卡片发送 APDU 并接收响应。`commandNew` 使用新版底层通道，参数和返回相同。 |
| 参数 | `slot`：Int，卡槽<br>`apduHex`：String，十六进制 APDU，可含空格<br>帧格式为 `CLA INS P1 P2 Lc(2 字节) DATA Le(2 字节)`，`Lc` 和 `Le` 均为 2 字节大端，与标准 ISO 7816 不同<br>`cb`：结果回调 |
| 返回参数 | `data.ret`：int，底层结果码<br>`data.respLen`：int，响应数据长度，`-1` 表示长度异常<br>`data.data`：String，有效响应数据（十六进制）<br>`data.sw`：String，状态字 SW1SW2，例如 `9000`<br>`data.resp`：String，完整响应（长度头 + 数据 + SW）<br>长度头与实际数据长度不一致时直接返回 `1006`，不下发给卡片 |

示例：

```kotlin
// 选择 PSE "1PAY.SYS.DDF01"，数据 14 字节（Lc=000E），期望响应 256 字节（Le=0100）
val apdu = "00A40400 000E 315041592E5359532E4444463031 0100"
ICS.psam().command(PsamApi.NORMAL_SLOT, apdu, object : IIcsCallback.Stub() {
    override fun onResult(result: String?) {
        val data = JSONObject(result ?: "{}").optJSONObject("data")
        val sw = data?.optString("sw")
    }
})
```

### 14.4 设置卡片参数

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setDevPara(slot: Int, clkSel: Int, mode: Int, pps: Int, cb: IIcsCallback)` |
| 功能 | 设置卡片通道参数，一般在 `open()` 之前按卡片规格调用 |
| 参数 | `slot`：Int，卡槽<br>`clkSel`：Int，时钟选择<br>`mode`：Int，卡片模式<br>`pps`：Int，PPS 协议参数<br>`cb`：结果回调 |
| 返回参数 | `data.ret`：int，底层结果码 |

示例：

```kotlin
ICS.psam().setDevPara(PsamApi.NORMAL_SLOT, 0, 0, 0, callback)
```

### 14.5 关闭卡片

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun close(slot: Int, cb: IIcsCallback)` |
| 功能 | 卡片下电 |
| 参数 | `slot`：Int，卡槽<br>`cb`：结果回调 |
| 返回参数 | `data.ret`：int，底层结果码 |

示例：

```kotlin
ICS.psam().close(PsamApi.NORMAL_SLOT, callback)
```

## 15. GlowEdge 灯带

GlowEdge 接口通过 `ICS.glowEdge()` 获取，适用于带灯带的设备。必须在 `connect()` 返回成功后才能查询或设置；未连接时返回 `8004`。

如果设置接口返回 `8003`，表示当前设置由设备管理平台控制，应用不应继续重复设置。

### 15.1 连接与断开

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun connect(cb: IIcsCallback)`<br>`fun disconnect(cb: IIcsCallback)` |
| 功能 | 连接或断开灯带服务 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `code=0` 表示成功；连接正在进行时返回 `1008`；灯带服务不可用时返回 `8004` |

示例：

```kotlin
ICS.glowEdge().connect(callback)
```

### 15.2 查询当前配置

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun getConfig(cb: IIcsCallback)` |
| 功能 | 查询灯带当前配置 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `data`：Object，字段见下表 |

`data` 字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `power_switch` | int | `0` 关闭，`1` 开启。 |
| `brightness_percent` | int | 亮度百分比，`0..100`。 |
| `standby_effect` | String | 待机效果：`breath`、`static`、`colorful`。 |
| `sleep_timer_seconds` | int | 休眠时间：`1`、`30`、`60`、`300`，单位为秒。 |
| `notification_effect` | String | 通知效果：`flash`、`off`。 |
| `color_source` | String | 颜色来源：`preset_0` 至 `preset_7`、`custom`、`brand`。 |
| `custom_color` | Object | 自定义颜色，包含 `r`、`g`、`b`，每项范围 `0..255`。 |
| `brand_color` | Object | 品牌色。未配置时可能不存在。 |
| `is_rgb_light` | boolean | 是否支持 RGB 灯效。 |
| `is_kc_controlled` | boolean | 当前配置是否受 KiwiCloud 管控。 |

示例：

```kotlin
ICS.glowEdge().getConfig(callback)
```

### 15.3 查询灯带属性

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun isRgbLight(cb: IIcsCallback)`<br>`fun isKcControlled(cb: IIcsCallback)`<br>`fun getProtocolInfo(cb: IIcsCallback)` |
| 功能 | `isRgbLight`：是否为 RGB 灯带，可否设置颜色<br>`isKcControlled`：灯带设置是否由设备管理平台控制<br>`getProtocolInfo`：查询灯带服务协议信息 |
| 参数 | `cb`：结果回调 |
| 返回参数 | `isRgbLight`：`data.is_rgb_light`，Boolean<br>`isKcControlled`：`data.is_kc_controlled`，Boolean<br>`getProtocolInfo`：`data.protocol_version` 协议版本、`data.service_version` 服务版本、`data.extension_methods` 已支持的扩展方法 |

示例：

```kotlin
ICS.glowEdge().isRgbLight(callback)
```

### 15.4 开关灯带

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setPowerSwitch(value: Int, cb: IIcsCallback)` |
| 功能 | 打开或关闭灯带 |
| 参数 | `value`：Int，`0` 关闭、`1` 开启<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功；取值不合法时返回 `8001` |

示例：

```kotlin
ICS.glowEdge().setPowerSwitch(1, callback)
```

### 15.5 设置亮度

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setBrightness(percent: Int, cb: IIcsCallback)` |
| 功能 | 设置灯带亮度 |
| 参数 | `percent`：Int，亮度百分比 `0..100`<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
ICS.glowEdge().setBrightness(60, callback)
```

### 15.6 设置待机效果

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setStandbyEffect(effect: String, cb: IIcsCallback)` |
| 功能 | 设置待机时的灯效 |
| 参数 | `effect`：String，`breath` 呼吸、`static` 常亮、`colorful` 炫彩，以设备支持为准<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
ICS.glowEdge().setStandbyEffect("breath", callback)
```

### 15.7 设置休眠时间

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setSleepTimer(seconds: Int, cb: IIcsCallback)` |
| 功能 | 设置灯带无操作后的休眠时间 |
| 参数 | `seconds`：Int，`1`、`30`、`60` 或 `300` 秒<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
ICS.glowEdge().setSleepTimer(60, callback)
```

### 15.8 设置通知效果

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setNotificationEffect(effect: String, cb: IIcsCallback)` |
| 功能 | 设置收到通知时的灯效 |
| 参数 | `effect`：String，`flash` 闪烁、`off` 关闭<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功 |

示例：

```kotlin
ICS.glowEdge().setNotificationEffect("flash", callback)
```

### 15.9 通知应用白名单

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setNotificationWhitelist(packageNames: List<String>, cb: IIcsCallback)`<br>`fun getNotificationWhitelist(cb: IIcsCallback)` |
| 功能 | 设置或查询可以触发通知闪烁的应用 |
| 参数 | `packageNames`：应用包名列表；传空列表表示清空白名单，所有应用都可触发<br>`cb`：结果回调 |
| 返回参数 | `setNotificationWhitelist`：`code=0` 表示成功<br>`getNotificationWhitelist`：`data.notification_whitelist`，包名数组，空数组表示未设置白名单 |

示例：

```kotlin
ICS.glowEdge().setNotificationWhitelist(listOf("com.example.message"), callback)
ICS.glowEdge().getNotificationWhitelist(callback)
```

### 15.10 设置颜色

| 属性 | 说明 |
| --- | --- |
| 方法 | `fun setColorSource(source: String, cb: IIcsCallback)`<br>`fun setCustomColor(red: Int, green: Int, blue: Int, cb: IIcsCallback)` |
| 功能 | `setColorSource`：选择灯带颜色来源<br>`setCustomColor`：设置自定义颜色 |
| 参数 | `source`：String，`preset_0` 到 `preset_7` 为预设色，`custom` 为自定义色，`brand` 为品牌色（设备未配置品牌色时不可用）<br>`red` / `green` / `blue`：Int，各颜色分量 `0..255`<br>`cb`：结果回调 |
| 返回参数 | `code=0` 表示成功；参数不合法时返回 `8001` |
| 说明 | 设置颜色前应先通过 `isRgbLight()` 确认设备支持 |

示例：

```kotlin
ICS.glowEdge().setCustomColor(16, 128, 255, callback)
ICS.glowEdge().setColorSource("custom", callback)
```

## 16. 资源释放与接入检查

| 功能 | 释放操作 |
| --- | --- |
| 电子秤 | `unregisterListener()`，然后调用 `stop()`。 |
| 状态指示灯 | 调用 `close()`。 |
| PSAM | 调用 `close()`。 |
| GlowEdge | 调用 `disconnect()`。 |
| 事务打印 | 调用 `enableTransMode(false)`。 |
| 状态栏 / 导航栏 | 隐藏过的，调用 `setHideStatusBar(false)` / `setHideNavigationBar(false)` 恢复。 |
| iCS SDK | 调用 `ICS.release()`。 |

接入检查：

- [ ] 在 `onConnected()` 之后调用设备功能。
- [ ] 调用硬件功能前检查当前设备是否支持。
- [ ] 所有回调根据 `code` 判断结果。
- [ ] 对 `1007`、`1008` 设置有限次数的重试。
- [ ] `IIcsCallback` 回调中更新界面时切换到主线程。
- [ ] 打印参数使用设备查询返回的支持值。
- [ ] 扫码配置优先使用 `applyConfig()` 一次提交。
- [ ] 页面结束时注销电子秤监听，关闭指示灯、PSAM 和 GlowEdge 连接。
- [ ] 日志中不记录卡片数据、支付数据、SN、IMEI、MAC 地址或其他敏感内容。

## 17. 设备信息返回数据参考

### 17.1 `DisplayInfo`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | String | 屏幕名称。 |
| `displayId` | Integer | 屏幕 ID。 |
| `state` | Integer | 屏幕状态：`1` 关闭、`2` 开启、`3` 低功耗、`4` 低功耗挂起。 |
| `width` | Integer | 宽度，单位为像素。 |
| `height` | Integer | 高度，单位为像素。 |
| `density` | Float | 屏幕密度，单位为 dpi。 |
| `refreshRate` | Float | 刷新率，单位为帧每秒。 |

### 17.2 `MemoryInfo`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `totalRam` | String | 内存总量，单位为字节。 |
| `availableram` | String | 可用内存，单位为字节。 |
| `totalInternalStorage` | String | 内部存储总量，单位为字节。 |
| `availablestorage` | String | 可用内部存储，单位为字节。 |

### 17.3 `MemoryDetail`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `totalMemory` | String | 内存总量，单位为字节。 |
| `availableMemory` | String | 可用内存，单位为字节。 |
| `usedMemory` | String | 已用内存，单位为字节。 |
| `freeMemory` | String | 空闲内存。 |
| `buffers` | String | 缓冲区占用。 |
| `cached` | String | 缓存占用。 |
| `shmem` | String | 共享内存。 |
| `sreclaimable` | String | 可回收内核内存。 |
| `swapTotal` | String | 交换区总量。 |
| `swapFree` | String | 交换区空闲量。 |
| `swap` | String | 交换区使用量。 |

### 17.4 `StorageDetail`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `totalStorage` | String | 存储总量。 |
| `availableStorage` | String | 可用存储。 |
| `usedStorage` | String | 已用存储。 |
| `disks` | Array | 磁盘列表，每项含 `diskId`、`size`、`label`、`sysPath`。 |
| `volumes` | Array | 存储卷列表，每项含 `id`、`type`、`state`、`fsType`、`fsUuid`、`path`。 |

### 17.5 `CPUDetail`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `model` | String | CPU 型号。 |
| `manufacturer` | String | CPU 厂商。 |
| `revision` | String | CPU 版本。 |
| `architecture` | String | CPU 架构。 |
| `cores` | String | 核心数。 |
| `totalCPU` | String | CPU 总量信息。 |
| `usedCPU` | String | CPU 使用信息。 |
| `cpuTemperatureAlert` | Double | CPU 温度告警阈值。 |
| `cpu` | Array | 各核心信息，每项含：`online` 是否在线、`frequency` 当前频率、`minfreq` 最低频率、`maxfreq` 最高频率、`frequencyList` 可用频率、`mode` 调频模式、`modeList` 可用调频模式。 |

### 17.6 `BatteryDetail`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `batteryLevel` | String | 电量。无电池机型不返回该字段。 |
| `batteryStatus` | String | 充电状态，取值同 Android `BatteryManager.BATTERY_STATUS_*`。 |
| `batteryPlugType` | String | 充电方式，取值同 Android `BatteryManager.BATTERY_PLUGGED_*`。 |
| `batteryHealth` | String | 电池健康度估算值（百分比），根据循环次数计算。 |
| `batteryCycle` | Integer | 循环次数。 |
| `batteryCurrent` | String | 当前电流。 |
| `batteryCapacity` | String | 当前容量。 |
| `batteryRatedCapacity` | String | 额定容量。 |
| `batteryTemperatureAlert` | Double | 电池温度告警阈值。 |
| `manufactureDate` | String | 生产日期。 |
| `serialNumber` | String | 电池序列号。 |
| `batteryPartNumber` | String | 电池料号。 |

### 17.7 `SoftwareInfo`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `androidVersion` | String | Android 版本，例如 `13`。 |
| `androidBuildNumber` | String | 系统版本号。 |
| `androidBuildTime` | String | 系统编译时间，RFC 3339 格式。 |
| `securityPatchLevel` | String | 安全补丁级别，例如 `2025-05-01`。 |
| `deviceKernelVersion` | String | 内核版本。 |
| `bootloaderVersion` | String | 引导程序版本。 |
| `primaryLanguageCode` | String | 系统主语言，BCP 47 格式。 |
| `buildType` | String | 编译类型：`user`、`userdebug` 或 `eng`。 |
| `supportedAbis` | Array | 支持的 ABI 列表。 |
| `deviceBuildSignature` | String | 系统签名的 SHA-256 值，可用于校验系统是否被修改。 |
| `icsversion` | String | iCS 服务版本。 |
| `icpversion` | String | 配置服务版本。 |
| `systemUpdateInfo` | Object | 系统更新信息：`updateStatus` 更新状态、`updateReceivedTime` 首次收到更新的时间。 |

### 17.8 `HardwareInfo`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `brand` | String | 设备品牌，例如 `iMin`。 |
| `manufacturer` | String | 制造商，例如 `iMin Technology`。 |
| `model` | String | 设备型号，例如 `I26M01`。 |
| `deviceName` | String | 设备名称，例如 `Swift 3`。 |
| `product_code` | String | 产品编码。 |
| `hardware` | String | 硬件平台，例如 `mt8781`。 |
| `soc` | String | 芯片厂商，例如 `Mediatek`。 |
| `deviceBasebandVersion` | String | 基带版本。 |
| `serialNumber` | String | 设备序列号。 |
| `enterpriseSpecificId` | String | 企业设备 ID。 |
| `batteryShutdownTemperatures` / `batteryThrottlingTemperatures` | Number[] | 每块电池的关机 / 降频温度阈值（摄氏度）。 |
| `cpuShutdownTemperatures` / `cpuThrottlingTemperatures` | Number[] | 每个 CPU 的关机 / 降频温度阈值（摄氏度）。 |
| `gpuShutdownTemperatures` / `gpuThrottlingTemperatures` | Number[] | 每个 GPU 的关机 / 降频温度阈值（摄氏度）。 |
| `skinShutdownTemperatures` / `skinThrottlingTemperatures` | Number[] | 机身关机 / 降频温度阈值（摄氏度）。 |

温度阈值字段只在设备策略允许时返回，多数设备不包含这些字段。

### 17.9 `NetworkInfo`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `imei` | String | IMEI 号码。 |
| `meid` | String | MEID 号码，仅 CDMA 设备返回。 |
| `wifiIP` | String | Wi-Fi IP 地址。 |
| `wifiMacAddress` | String | Wi-Fi MAC 地址。 |
| `btmac` | String | 蓝牙 MAC 地址。 |
| `lan_mac` | String | 有线网卡 MAC 地址。 |
| `telephonyInfos` | Array | 每张 SIM 卡的信息，每项含 `phoneNumber` 电话号码和 `carrierName` 运营商名称。无 SIM 卡时为空数组。 |

## 18. 打印样式参数参考

所有样式字段都有默认值，只需设置要修改的字段。每次打印按样式完整设置一次，不会沿用上次调用的样式。

### 18.1 `BaseStyle`

| 字段 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `width` | Int | `0` | 打印内容宽度（点），`0` 表示使用纸宽。 |
| `height` | Int | `0` | 行高（点），`0` 表示自适应。 |
| `align` | `Align` | `LEFT` | 对齐方式：`LEFT`、`CENTER`、`RIGHT`。 |
| `posX` | Int | `0` | 左侧起始偏移（点）。 |

### 18.2 `TextStyle`

| 字段 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `textSize` | Int | `24` | 字号。 |
| `bold` | Boolean | `false` | 加粗。 |
| `italic` | Boolean | `false` | 斜体。 |
| `underline` | Boolean | `false` | 下划线。 |
| `strikethrough` | Boolean | `false` | 删除线。 |
| `antiColor` | Boolean | `false` | 反色打印（黑底白字）。 |
| `textSpace` | Int | `0` | 字符间距（点）。 |
| `lineSpacing` | Float | `0` | 行间距倍率，`0` 表示 1.0 倍。 |
| `font` | String | `""` | 字体名称或路径，空字符串表示使用默认字体。 |
| `posX` | Int | `0` | 左侧起始偏移（点）。 |
| `align` | `Align` | `LEFT` | 对齐方式。 |

### 18.3 `BarcodeStyle`

| 字段 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `symbology` | `Symbology` | `CODE128` | 码制：`UPCA`、`UPCE`、`EAN13`、`EAN8`、`CODE39`、`ITF`、`CODABAR`、`CODE93`、`CODE128`、`GS1_128`、`GS1_DATABAR_*`。 |
| `dotWidth` | Int | `2` | 条码最小单元宽度（点）。 |
| `barHeight` | Int | `72` | 条码高度（点）。 |
| `readable` | `HumanReadable` | `HIDE` | 可读字符：`HIDE` 不显示、`POS_ONE` 下方、`POS_TWO` 上方、`POS_THREE` 上下都显示。 |
| `align` | `Align` | `LEFT` | 对齐方式。 |
| `width` | Int | `0` | 条码区域宽度，`0` 表示自适应。 |
| `height` | Int | `0` | 条码区域高度，`0` 表示自适应。 |

### 18.4 `QrStyle`

| 字段 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `symbology` | Int | `TwoDSymbology.QR` | 码制：`QR`、`PDF417`、`DATA_MATRIX`、`AZTEC`、`MAXI_CODE`。`printQrCode` 忽略该字段。 |
| `dot` | Int | `6` | 模块大小（点）。 |
| `errorLevel` | Int | `1` | 纠错等级。QR：`0` L、`1` M、`2` Q、`3` H。 |
| `align` | `Align` | `LEFT` | 对齐方式。 |
| `width` / `height` | Int | `0` | 区域尺寸，`0` 表示自适应。 |
| `columns` / `rows` | Int | `0` | 列数 / 行数，PDF417 和 DataMatrix 使用。 |
| `moduleWidth` / `rowHeight` | Int | `0` | 模块宽度 / 行高，PDF417 使用。 |
| `selectOptions` | Int | `0` | 选项，PDF417 使用。 |
| `symbolType` | Int | `0` | 符号类型，DataMatrix 使用。 |
| `modeType` | Int | `0` | 模式，Aztec 和 MaxiCode 使用。 |
| `dataLayers` | Int | `0` | 数据层数，Aztec 使用。 |

### 18.5 `DoubleQrStyle`

| 字段 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `size` | Int | `0` | 二维码尺寸，`0` 表示默认尺寸。 |
| `qr1MarginLeft` / `qr2MarginLeft` | Int | `0` | 左侧 / 右侧二维码的左边距。 |
| `qr1Level` / `qr2Level` | Int | `0` | 左侧 / 右侧二维码的纠错等级。 |
| `qr1Version` / `qr2Version` | Int | `0` | 左侧 / 右侧二维码的版本，`0` 表示自动。 |

### 18.6 `BitmapStyle`

| 字段 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `algorithm` | `ImageAlgorithm` | `BINARIZATION` | 黑白转换算法：`BINARIZATION` 二值化，适合文字和线条；`DITHERING` 抖动，适合照片。 |
| `value` | Int | `128` | 二值化阈值 `0..255`，`DITHERING` 时忽略。 |
| `align` | `Align` | `LEFT` | 对齐方式。 |
| `width` | Int | `0` | 打印宽度，`0` 表示原图宽度。 |
| `height` | Int | `0` | 打印高度，`0` 表示按宽度等比缩放。 |

### 18.7 标签样式

| 样式 | 字段与默认值 |
| --- | --- |
| `LabelStyle` | `width=0`、`height=0`、`posX=0`、`posY=0`、`enableReverse=false`、`enableMirror=false` |
| `LabelTextStyle` | `posX=0`、`posY=0`、`textSize=24`、`width=-1`、`height=-1`、`align=LabelAlign.DEFAULT`、`rotate=Rotate.ROTATE_0`、`textSpace=0`、`bold`、`underline`、`strikethrough`、`italic`、`antiColor` 均为 `false` |
| `LabelBarcodeStyle` | `posX=0`、`posY=0`、`dotWidth=2`、`barHeight=162`、`readable=HumanReadable.HIDE`、`symbology=Symbology.CODE128`、`align=LabelAlign.DEFAULT`、`rotate=Rotate.ROTATE_0`、`width=-1`、`height=-1` |
| `LabelQrStyle` | `posX=0`、`posY=0`、`dot=4`、`errorLevel=ErrorLevel.L`、`rotate=Rotate.ROTATE_0`、`width=-1`、`height=-1` |
| `LabelBitmapStyle` | `posX=0`、`posY=0`、`algorithm=ImageAlgorithm.BINARIZATION`、`value=200`、`width=-1`、`height=-1` |
| `AreaStyle` | `shape=Shape.RECT_FILL`、`posX=0`、`posY=0`、`width=50`、`height=50`、`endX=50`、`endY=50`、`thick=1` |

枚举取值：

- `LabelAlign`：`DEFAULT`（同左对齐）、`LEFT`、`CENTER`、`RIGHT`。标签对齐与小票的 `Align` 是两套取值，不要混用。
- `Rotate`：`ROTATE_0`、`ROTATE_90`、`ROTATE_180`、`ROTATE_270`。
- `ErrorLevel`：`L`、`M`、`Q`、`H`。
- 尺寸字段为 `-1` 时表示自适应。
