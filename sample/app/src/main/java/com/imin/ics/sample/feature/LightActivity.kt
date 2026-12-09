package com.imin.ics.sample.feature

import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS

/**
 * Guide §13 Status Indicator Light.
 *
 * Order: isSupported() -> connect() -> turnOnGreen() / turnOnRed() / turnOff() -> close().
 */
class LightActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_light

    private val light get() = ICS.light()
    private var connected = false

    override fun setupDemo() {
        // §13.1 data.supported
        addButton(R.string.lt_supported) { light.isSupported(callback("isSupported")) }

        // §13.2 data.connected. 1001 = no light, 1003 = no USB permission.
        addButton(R.string.lt_connect) { light.connect(callback("connect") { connected = true }) }

        // §13.3
        addButton(R.string.lt_green) { light.turnOnGreen(callback("turnOnGreen")) }
        addButton(R.string.lt_red) { light.turnOnRed(callback("turnOnRed")) }
        addButton(R.string.lt_off) { light.turnOff(callback("turnOff")) }

        // §13.4 id: 0 green, 1 red. state: 0 off, 1 on.
        addButton(R.string.lt_red_led_on) { light.setLedState(1, 1, callback("setLedState(1, 1)")) }

        // §13.5
        addButton(R.string.lt_close) { light.close(callback("close") { connected = false }) }
    }

    override fun onDestroy() {
        // Guide §16: release the USB connection.
        if (connected) runSafely("close") { light.close(errorsOnly("close")) }
        super.onDestroy()
    }
}
