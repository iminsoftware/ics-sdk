# iCS SDK

[English](README.md)

iCS SDK 为 iMin 设备应用提供统一的设备功能接口，覆盖设备信息、设备设置与应用管理、小票与标签打印、钱箱、扫码头配置、电子秤、状态指示灯、PSAM 和 GlowEdge 灯带。

[![](https://jitpack.io/v/iminsoftware/ics-sdk.svg)](https://jitpack.io/#iminsoftware/ics-sdk)

## 什么是 iCS SDK

iCS SDK（iMin device Capability SDK）是 iMin 设备能力的统一适配层。接入一套 SDK，即可在所有 iMin 机型上使用设备功能，无需关心以下底层差异：

| 底层差异 | 接入 iCS SDK 后 |
| --- | --- |
| 不同机型系列的底层硬件接口各不相同 | 所有机型使用同一套 API，一份代码适配全系列设备。 |
| Android 13 与 Android 14 及以上版本在系统策略、权限模型上有较大变化 | 无需按系统版本写分支，升级系统后应用代码不用改。 |

## 演示

[示例应用](sample)在 iMin Swan 4 上读取设备信息、修改常用设备设置：

![iCS SDK 示例应用演示](docs/images/ics-sdk-demo-zh.gif)

## 集成

在 `settings.gradle` 中添加 JitPack 仓库：

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}
```

在应用模块的 `build.gradle` 中添加依赖：

```groovy
dependencies {
    implementation 'com.github.iminsoftware:ics-sdk:1.0.1'
}
```

最低支持 Android 13（API 33）。

## 快速开始

```kotlin
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.IcsInitCallback

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        ICS.init(this, callback = object : IcsInitCallback {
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

不再使用时释放资源：

```kotlin
ICS.release()
```

## 文档

完整接口说明见 [iCS SDK 接入文档](docs/iCS-SDK-Guide.md)，各功能的完整调用代码见 [示例工程](sample/)。

如需直接体验，可将预编译的 [示例 APK](sample/ics-sdk-sample-1.0.1.apk) 安装到 iMin 设备上，无需自行编译。

## 注意事项

- 本 SDK 已包含 iMin 设备服务通信接口。如果应用中已引入旧版 `IminLibs` 或 `deviceSdk`，请先移除，否则打包时会出现 `Duplicate class` 错误。
- 本 SDK 已内置电子秤依赖（`com.imin.scalelibrary`）。请勿在应用中重复引入 `iMinEscale_SDK.jar`，否则打包时会出现 `Duplicate class` 错误。
- 不同设备支持的功能不同，调用硬件功能前请先检测设备是否支持。

## 版本记录

| 版本 | 日期 | 说明 |
| --- | --- | --- |
| 1.0.1 | 2026-12-09 | 在设备服务较旧的设备上，设备信息查询也返回标准的 `{"code","message","data"}` 结果。 |
| 1.0.0 | 2026-11-26 | 首个正式版本。 |
