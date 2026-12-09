package com.imin.ics.sample.feature

import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS

/**
 * Guide §5 Device Information.
 *
 * Every query uses the same method, getDeviceInfoAsyn(name, cb). The `name` decides what is returned.
 * Object fields are described in Guide §17.
 */
class DeviceInfoActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_device_info

    override fun setupDemo() {
        // §5.1 data: String, device model
        addQuery(R.string.di_model, "DEVICE_INFO_GET_MODEL")
        // §5.2 data: String, hardware platform
        addQuery(R.string.di_platform, "DEVICE_INFO_GET_PLATFORM")
        // §5.3 data: String, brand
        addQuery(R.string.di_brand, "DEVICE_INFO_GET_BRAND")
        // §5.4 data: "true" / "false"
        addQuery(R.string.di_dual_screen, "DEVICE_INFO_GET_DUALSCREEN")
        // §5.5 data: Array of DisplayInfo (§17.1)
        addQuery(R.string.di_display, "DEVICE_INFO_DISPLAY_INFO")
        // §5.6 data: MemoryInfo (§17.2)
        addQuery(R.string.di_memory, "DEVICE_INFO_MEMORY_INFO")
        // §5.7 data: MemoryDetail (§17.3)
        addQuery(R.string.di_memory_detail, "DEVICE_INFO_MEMORY_DETIAL_INFO")
        // §5.8 data: StorageDetail (§17.4)
        addQuery(R.string.di_storage, "DEVICE_INFO_STORAGE_INFO")
        // §5.9 data: CPUDetail (§17.5)
        addQuery(R.string.di_cpu, "DEVICE_INFO_CPU_INFO")
        // §5.10 data: BatteryDetail (§17.6). Desktop models without a battery omit batteryLevel.
        addQuery(R.string.di_battery, "DEVICE_INFO_BATTERY_INFO")
        // §5.11 data: SoftwareInfo (§17.7)
        addQuery(R.string.di_software, "DEVICE_INFO_SW_INFO")
        // §5.12 data: String, serial number. This page only shows it on screen. Never write it to logcat or upload it.
        addQuery(R.string.di_sn, "DEVICE_INFO_GET_SN")
        // §5.13 data: HardwareInfo (§17.8)
        addQuery(R.string.di_hardware, "DEVICE_INFO_HW_INFO")
        // §5.14 data: NetworkInfo (§17.9)
        addQuery(R.string.di_network, "DEVICE_INFO_NETWORK_INFO")
    }

    private fun addQuery(labelRes: Int, name: String) {
        addButton(labelRes) {
            ICS.admin().getDeviceInfoAsyn(name, callback(name))
        }
    }
}
