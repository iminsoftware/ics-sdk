package com.imin.ics.sample.feature

import android.content.Context
import android.media.AudioManager
import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.admin.AdminApi

/**
 * Guide §6 Common Device Settings.
 *
 * Success returns code=0. An invalid value returns 1006, an unsupported feature returns 1001.
 * These calls change real device settings.
 */
class DeviceSettingsActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_device_settings

    // Get the API on each call: ICS.admin() throws IllegalStateException before ICS.init().
    private val admin get() = ICS.admin()

    override fun setupDemo() {
        showHint(R.string.settings_hint)

        // §6.1 name must not be empty
        addButton(R.string.st_bt_name) { admin.setBTName("iMin POS", callback("setBTName")) }

        // §6.2
        addButton(R.string.st_virtual_bt_name) {
            admin.setDeviceVirtualBluetoothName("iMin POS", callback("setDeviceVirtualBluetoothName"))
        }

        // §6.3 value is in seconds. Int.MAX_VALUE keeps the screen on.
        addButton(R.string.st_screen_timeout) { admin.screenTimeout(60, callback("screenTimeout")) }

        // §6.4 / §6.5 value range 0..255
        addButton(R.string.st_brightness) { admin.screenBrightness(128, callback("screenBrightness")) }
        addButton(R.string.st_sub_brightness) { admin.subScreenBrightness(128, callback("subScreenBrightness")) }

        // §6.6 STATE_ENABLED / STATE_DISABLED / STATE_USER_CHOICE
        addButton(R.string.st_wifi_on) { admin.wifiEnable(AdminApi.STATE_ENABLED, callback("wifiEnable")) }
        addButton(R.string.st_wifi_off) { admin.wifiEnable(AdminApi.STATE_DISABLED, callback("wifiEnable")) }
        addButton(R.string.st_wifi_user) { admin.wifiEnable(AdminApi.STATE_USER_CHOICE, callback("wifiEnable")) }

        // §6.7 same values as §6.6
        addButton(R.string.st_bt_on) { admin.bluetoothEnable(AdminApi.STATE_ENABLED, callback("bluetoothEnable")) }
        addButton(R.string.st_bt_off) { admin.bluetoothEnable(AdminApi.STATE_DISABLED, callback("bluetoothEnable")) }
        addButton(R.string.st_bt_user) { admin.bluetoothEnable(AdminApi.STATE_USER_CHOICE, callback("bluetoothEnable")) }

        // §6.8 level must be between 0 and the stream's maximum volume
        addButton(R.string.st_volume) {
            val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val level = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2
            admin.setVolume(AudioManager.STREAM_MUSIC, level, callback("setVolume(STREAM_MUSIC, $level)"))
        }
    }
}
