package com.imin.ics.sample.feature

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Environment
import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.admin.AdminApi
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.TimeZone
import java.util.UUID

/**
 * Guide §6.9–§6.18 App and system management.
 *
 * Most items use typed AdminApi methods. Delete-after-install, time zone and batch permission grants
 * use the JSON channel sendAMCommandAsyn() (Guide §6.12, §6.13, §6.18; result format in §6.19).
 * These calls change real device settings.
 */
class AppManagementActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_app_management

    private val admin get() = ICS.admin()

    private var statusBarHidden = false
    private var navigationBarHidden = false

    override fun setupDemo() {
        showHint(R.string.am_hint)

        // ---- §6.9 Floating window permission --------------------------------------------
        addButton(R.string.am_alert_window_on) {
            admin.setAppsHaveAlertWindowPermiss(packageName, true, callback("setAppsHaveAlertWindowPermiss(true)"))
        }
        addButton(R.string.am_alert_window_off) {
            admin.setAppsHaveAlertWindowPermiss(packageName, false, callback("setAppsHaveAlertWindowPermiss(false)"))
        }

        // ---- §6.10 / §6.11 Status bar and navigation bar ------------------------------------
        addButton(R.string.am_status_bar_hide) {
            admin.setHideStatusBar(true, callback("setHideStatusBar(true)") { statusBarHidden = true })
        }
        addButton(R.string.am_status_bar_show) {
            admin.setHideStatusBar(false, callback("setHideStatusBar(false)") { statusBarHidden = false })
        }
        addButton(R.string.am_nav_bar_hide) {
            admin.setHideNavigationBar(true, callback("setHideNavigationBar(true)") { navigationBarHidden = true })
        }
        addButton(R.string.am_nav_bar_show) {
            admin.setHideNavigationBar(false, callback("setHideNavigationBar(false)") { navigationBarHidden = false })
        }

        // ---- §6.12 System time and time zone --------------------------------------------------
        // setTime takes epoch milliseconds. The current time is used so the demo does not change the clock.
        addButton(R.string.am_set_time) {
            admin.setTime(System.currentTimeMillis(), callback("setTime"))
        }
        // The time zone must be one of TimeZone.getAvailableIDs().
        val timeZoneInput = addInput(R.string.am_time_zone_hint, TimeZone.getDefault().id)
        addButton(R.string.am_set_time_zone) {
            val zone = timeZoneInput.text.toString().trim()
            if (zone !in TimeZone.getAvailableIDs()) {
                log(getString(R.string.am_time_zone_invalid, zone))
                return@addButton
            }
            val json = JSONObject().put("oemConfig", JSONObject().put("setTimeZone", zone))
            admin.sendAMCommandAsyn(json.toString(), callback("sendAMCommandAsyn(setTimeZone=$zone)"))
        }

        // ---- §6.13 Silent install -------------------------------------------------------------
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val apkPathInput = addInput(R.string.am_apk_path_hint, File(downloads, "app.apk").path)
        val apkPackageInput = addInput(R.string.am_apk_package_hint)
        val launchBox = addCheckBox(R.string.am_launch_after_install)
        val deleteBox = addCheckBox(R.string.am_delete_after_install)
        addButton(R.string.am_install) {
            val path = apkPathInput.text.toString().trim()
            val pkg = apkPackageInput.text.toString().trim()
            if (path.isEmpty() || pkg.isEmpty()) {
                log(getString(R.string.am_install_input_required))
                return@addButton
            }
            if (deleteBox.isChecked) {
                // installApp() has no delete option, so send the JSON command directly.
                val oemConfig = JSONObject()
                    .put("installApkPath", path)
                    .put("installApkPackage", pkg)
                    .put("isLaunchAfterInstallation", launchBox.isChecked)
                    .put("isDeleteAfterInstallation", true)
                val json = JSONObject().put("oemConfig", oemConfig)
                admin.sendAMCommandAsyn(json.toString(), callback("sendAMCommandAsyn(install)"))
            } else {
                // traceId is echoed back in the result so you can match requests and responses.
                val traceId = UUID.randomUUID().toString()
                admin.installApp(traceId, path, pkg, launchBox.isChecked, callback("installApp"))
            }
        }

        // ---- §6.14 Clear app data --------------------------------------------------------------
        // Do not enter this app's own package name: clearing it stops this app immediately.
        val clearPackageInput = addInput(R.string.am_clear_package_hint)
        addButton(R.string.am_clear_data) {
            val pkg = clearPackageInput.text.toString().trim()
            when {
                pkg.isEmpty() -> log(getString(R.string.am_package_required))
                pkg == packageName -> log(getString(R.string.am_clear_self))
                else -> admin.clearAppData(pkg, callback("clearAppData($pkg)"))
            }
        }

        // ---- §6.15 Start on boot ---------------------------------------------------------------
        addButton(R.string.am_boot_on) { admin.setAppStartOnBoot(packageName, true, callback("setAppStartOnBoot(true)")) }
        addButton(R.string.am_boot_off) { admin.setAppStartOnBoot(packageName, false, callback("setAppStartOnBoot(false)")) }

        // ---- §6.16 Grant one permission --------------------------------------------------------
        // The permission must be declared in the target app's manifest.
        addButton(R.string.am_grant_camera) {
            admin.setPermissionGrantState(
                packageName,
                Manifest.permission.CAMERA,
                AdminApi.PERMISSION_GRANT,
                callback("setPermissionGrantState(CAMERA, GRANT)")
            )
        }

        // ---- §6.17 Grant all declared runtime permissions -------------------------------------
        addButton(R.string.am_grant_all) {
            admin.setPermissionPolicy(packageName, AdminApi.PERMISSION_GRANT, callback("setPermissionPolicy(GRANT)"))
        }

        // ---- §6.18 Grant a list of permissions in one call ------------------------------------
        addButton(R.string.am_grant_list) {
            val grants = JSONArray()
                .put(JSONObject().put("permission", Manifest.permission.CAMERA).put("policy", "GRANT"))
                .put(JSONObject().put("permission", Manifest.permission.RECORD_AUDIO).put("policy", "GRANT"))
            val app = JSONObject().put("packageName", packageName).put("permissionGrants", grants)
            val json = JSONObject().put("applications", JSONArray().put(app))
            admin.sendAMCommandAsyn(json.toString(), callback("sendAMCommandAsyn(permissionGrants)"))
        }

        // ---- §6.20 / §6.21 USB authorization allowlist ----------------------------------------
        // Not a global switch: the key takes one package name, so call it once for every app.
        val usbPackageInput = addInput(R.string.am_usb_perm_pkg_hint, "cn.wch.usbdemo")
        addButton(R.string.am_usb_perm_enable) {
            val pkg = usbPackageInput.text.toString().trim()
            if (pkg.isEmpty()) {
                log(getString(R.string.am_package_required))
                return@addButton
            }
            admin.sendAdmin("enableUSBPermission", mapOf("packageName" to pkg), callback("sendAdmin(enableUSBPermission, $pkg)"))
        }
        addButton(R.string.am_usb_perm_disable) {
            val pkg = usbPackageInput.text.toString().trim()
            if (pkg.isEmpty()) {
                log(getString(R.string.am_package_required))
                return@addButton
            }
            admin.sendAdmin("disableUSBPermission", mapOf("packageName" to pkg), callback("sendAdmin(disableUSBPermission, $pkg)"))
        }
        // ---- §6.20 verification: ask Android for USB permission --------------------------------
        // Run it before 6.20 (the system shows the authorization dialog) and after 6.20 (no dialog expected
        // for the package in the allowlist). This button checks the permission of THIS sample app only, so to
        // verify it, enter com.imin.ics.sample above, run 6.20, then tap this button. For another app
        // (such as cn.wch.usbdemo), run 6.20 and then open that app to check.
        addButton(R.string.am_usb_request) {
            val devices = usbManager.deviceList.values.toList()
            if (devices.isEmpty()) {
                log(getString(R.string.am_usb_no_device))
                return@addButton
            }
            registerUsbReceiver()
            val intent = Intent(usbAction).setPackage(packageName)
            val pendingIntent = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            devices.forEach { device ->
                val name = describeUsb(device)
                if (usbManager.hasPermission(device)) {
                    log(getString(R.string.am_usb_has_permission, name))
                } else {
                    log(getString(R.string.am_usb_asking, name))
                    usbManager.requestPermission(device, pendingIntent)
                }
            }
        }
    }

    private val usbManager get() = getSystemService(Context.USB_SERVICE) as UsbManager
    private val usbAction get() = "$packageName.USB_PERMISSION"
    private var usbReceiver: BroadcastReceiver? = null

    /** VID/PID are readable without USB permission, so they identify the device before it is granted. */
    private fun describeUsb(device: UsbDevice): String =
        "${device.deviceName} (VID=0x${device.vendorId.toString(16)}, PID=0x${device.productId.toString(16)})"

    /** Receives the result of UsbManager.requestPermission(). Registered once, removed in onDestroy(). */
    private fun registerUsbReceiver() {
        if (usbReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java) ?: return
                val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                log(getString(if (granted) R.string.am_usb_granted else R.string.am_usb_denied, describeUsb(device)))
            }
        }
        registerReceiver(receiver, IntentFilter(usbAction), Context.RECEIVER_NOT_EXPORTED)
        usbReceiver = receiver
    }
    override fun onDestroy() {
        usbReceiver?.let { runCatching { unregisterReceiver(it) } }
        // Restore the system bars this page hid so the device is not left without them.
        if (statusBarHidden) runSafely("setHideStatusBar(false)") { admin.setHideStatusBar(false, errorsOnly("setHideStatusBar")) }
        if (navigationBarHidden) {
            runSafely("setHideNavigationBar(false)") { admin.setHideNavigationBar(false, errorsOnly("setHideNavigationBar")) }
        }
        super.onDestroy()
    }
}
