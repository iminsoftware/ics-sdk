package com.imin.ics.sample.feature

import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS
import org.json.JSONObject

/** Guide §10 Cash Drawer. Only models with a cash drawer port support it. */
class CashDrawerActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_cash_drawer

    private val drawer get() = ICS.printer().cashDrawerApi()

    override fun setupDemo() {
        // §10.1 data.supported: Boolean
        addButton(R.string.cd_supported) { drawer.isSupported(callback("isSupported")) }

        // §10.2 Check isSupported() first, then open.
        addButton(R.string.cd_open) {
            drawer.isSupported(callback("isSupported") { data ->
                if ((data as? JSONObject)?.optBoolean("supported") == true) {
                    drawer.open(callback("open"))
                } else {
                    log(getString(R.string.cd_not_supported))
                }
            })
        }

        // §10.3 data.isOpen: Boolean
        addButton(R.string.cd_is_open) { drawer.isOpen(callback("isOpen")) }

        // §10.4 level 1, 2 or 3. It must match the connected drawer; the voltage of each level depends on the model.
        addButton(R.string.cd_voltage) { drawer.setVoltage(2, callback("setVoltage(2)")) }
    }
}
