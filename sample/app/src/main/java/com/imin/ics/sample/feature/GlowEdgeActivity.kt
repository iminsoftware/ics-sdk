package com.imin.ics.sample.feature

import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS
import org.json.JSONObject

/**
 * Guide §15 GlowEdge Light Strip. Devices with a light strip only.
 *
 * Call connect() first; other calls return 8004 until it succeeds.
 * 8003 means KiwiCloud controls the setting, so do not retry it.
 */
class GlowEdgeActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_glowedge

    private val glowEdge get() = ICS.glowEdge()
    private var connected = false

    override fun setupDemo() {
        // §15.1 1008 = connection in progress, 8004 = service unavailable
        addButton(R.string.ge_connect) { glowEdge.connect(callback("connect") { connected = true }) }

        // §15.2 data: power_switch, brightness_percent, standby_effect, color_source, custom_color, ...
        addButton(R.string.ge_get_config) { glowEdge.getConfig(callback("getConfig")) }

        // §15.3
        addButton(R.string.ge_is_rgb) { glowEdge.isRgbLight(callback("isRgbLight")) }
        addButton(R.string.ge_is_kc) { glowEdge.isKcControlled(callback("isKcControlled")) }
        addButton(R.string.ge_protocol) { glowEdge.getProtocolInfo(callback("getProtocolInfo")) }

        // §15.4 0 off, 1 on
        addButton(R.string.ge_power_on) { glowEdge.setPowerSwitch(1, callback("setPowerSwitch(1)")) }
        addButton(R.string.ge_power_off) { glowEdge.setPowerSwitch(0, callback("setPowerSwitch(0)")) }

        // §15.5 0..100
        addButton(R.string.ge_brightness) { glowEdge.setBrightness(60, callback("setBrightness(60)")) }

        // §15.6 breath / static / colorful
        addButton(R.string.ge_standby) { glowEdge.setStandbyEffect("breath", callback("setStandbyEffect(breath)")) }

        // §15.7 1, 30, 60 or 300 seconds
        addButton(R.string.ge_sleep) { glowEdge.setSleepTimer(60, callback("setSleepTimer(60)")) }

        // §15.8 flash / off
        addButton(R.string.ge_notification) {
            glowEdge.setNotificationEffect("flash", callback("setNotificationEffect(flash)"))
        }

        // §15.9 An empty list clears the whitelist so every app can trigger the flash.
        addButton(R.string.ge_whitelist_set) {
            glowEdge.setNotificationWhitelist(listOf(packageName), callback("setNotificationWhitelist"))
        }
        addButton(R.string.ge_whitelist_get) {
            glowEdge.getNotificationWhitelist(callback("getNotificationWhitelist"))
        }
        addButton(R.string.ge_whitelist_clear) {
            glowEdge.setNotificationWhitelist(emptyList(), callback("setNotificationWhitelist([])"))
        }

        // §15.10 Check isRgbLight() first. source: preset_0..preset_7, custom, brand.
        addButton(R.string.ge_custom_color) {
            glowEdge.isRgbLight(callback("isRgbLight") { data ->
                if ((data as? JSONObject)?.optBoolean("is_rgb_light") == true) {
                    // Switch the source only after the color is stored, so the strip never shows the old custom color.
                    glowEdge.setCustomColor(16, 128, 255, callback("setCustomColor(16, 128, 255)") {
                        glowEdge.setColorSource("custom", callback("setColorSource(custom)"))
                    })
                } else {
                    log(getString(R.string.ge_not_rgb))
                }
            })
        }
        addButton(R.string.ge_preset_color) { glowEdge.setColorSource("preset_0", callback("setColorSource(preset_0)")) }

        // §15.1
        addButton(R.string.ge_disconnect) { glowEdge.disconnect(callback("disconnect") { connected = false }) }
    }

    override fun onDestroy() {
        // Guide §16: disconnect when the page ends.
        if (connected) runSafely("disconnect") { glowEdge.disconnect(errorsOnly("disconnect")) }
        super.onDestroy()
    }
}
