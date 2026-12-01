# iCS SDK

[中文](README.zh-CN.md)

iCS SDK provides a unified device interface for apps running on iMin devices, covering device information, common settings, receipt and label printing, cash drawer, scanner configuration, electronic scale, status indicator light, PSAM, GlowEdge light strip, device capability detection, and configuration status query.

[![](https://jitpack.io/v/iminsoftware/ics-sdk.svg)](https://jitpack.io/#iminsoftware/ics-sdk)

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
    implementation 'com.github.iminsoftware:ics-sdk:1.0.0'
}
```

Requires Android 5.0 (API 21) or later.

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

See the [iCS SDK Integration Guide](docs/iCS-SDK-Guide-en.md) for the full API reference.

## Notes

- This SDK already includes the iMin device service interfaces. If your app depends on the legacy `IminLibs` or `deviceSdk`, remove them first, or the build will fail with `Duplicate class` errors.
- This SDK already bundles the scale library (`com.imin.scalelibrary`). Do not add `iMinEscale_SDK.jar` to your app again, or the build will fail with `Duplicate class` errors.
- Supported features vary by device. Check device support before calling hardware features.

## Changelog

| Version | Date | Notes |
| --- | --- | --- |
| 1.0.0 | 2026-11-26 | First stable release. |
