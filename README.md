# iCS SDK

[中文](README.zh-CN.md)

iCS SDK provides a unified device interface for apps running on iMin devices, covering device information, device settings and app management, receipt and label printing, cash drawer, scanner configuration, electronic scale, status indicator light, PSAM, and GlowEdge light strip.

[![](https://jitpack.io/v/iminsoftware/ics-sdk.svg)](https://jitpack.io/#iminsoftware/ics-sdk)

## What is iCS SDK

iCS SDK (iMin device Capability SDK) is a unified adaptation layer for iMin device capabilities. Integrate one SDK and use device features on every iMin model, without dealing with these underlying differences:

| Underlying difference | With iCS SDK |
| --- | --- |
| Each device series has its own low-level hardware interfaces. | One API for all models. A single codebase works across the whole device lineup. |
| Android 13 and Android 14+ differ significantly in system policies and permission model. | No version-specific branches. Your app code stays the same after a system upgrade. |

## Demo

The [sample app](sample) reading device information and changing common device settings on an iMin Swan 4:

![iCS SDK sample app demo](docs/images/ics-sdk-demo-en.gif)

## Installation

Add the JitPack repository in `settings.gradle`:

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}
```

Add the dependency in your app module's `build.gradle`:

```groovy
dependencies {
    implementation 'com.github.iminsoftware:ics-sdk:1.0.1'
}
```

Requires Android 13 (API 33) or later.

## Quick Start

```kotlin
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.IcsInitCallback

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        ICS.init(this, callback = object : IcsInitCallback {
            override fun onConnected() {
                // SDK is ready. Device features can be called now.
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

Release resources when no longer needed:

```kotlin
ICS.release()
```

## Documentation

See the [iCS SDK Integration Guide](docs/iCS-SDK-Guide-en.md) for the full API reference, and the [sample app](sample/) for working code of every feature.

To try the SDK without building anything, install the prebuilt [sample APK](sample/ics-sdk-sample-1.0.1.apk) on an iMin device.

## Notes

- This SDK already includes the iMin device service interfaces. If your app depends on the legacy `IminLibs` or `deviceSdk`, remove them first, or the build will fail with `Duplicate class` errors.
- This SDK already bundles the scale library (`com.imin.scalelibrary`). Do not add `iMinEscale_SDK.jar` to your app again, or the build will fail with `Duplicate class` errors.
- Supported features vary by device. Check device support before calling hardware features.

## Changelog

| Version | Date | Notes |
| --- | --- | --- |
| 1.0.1 | 2026-12-09 | Device information queries now return the standard `{"code","message","data"}` result on devices with an older device service. |
| 1.0.0 | 2026-11-26 | First stable release. |
