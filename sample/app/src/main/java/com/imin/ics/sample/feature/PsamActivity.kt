package com.imin.ics.sample.feature

import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.psam.PsamApi

/**
 * Guide §14 PSAM.
 *
 * Order: isSupported() -> open() -> command() -> close().
 * data.ret is the low-level result: 0 success, negative failure (-2405 card removed).
 * Do not log card data in production apps.
 */
class PsamActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_psam

    private val psam get() = ICS.psam()
    private var opened = false

    override fun setupDemo() {
        showHint(R.string.psam_hint)

        // §14.1 data.supported
        addButton(R.string.ps_supported) { psam.isSupported(callback("isSupported")) }

        // §14.4 Optional. Set channel parameters before open() if the card requires it.
        addButton(R.string.ps_set_para) {
            psam.setDevPara(PsamApi.NORMAL_SLOT, 0, 0, 0, callback("setDevPara"))
        }

        // §14.2 data.ret + data.atr (hex)
        addButton(R.string.ps_open) {
            psam.open(PsamApi.NORMAL_SLOT, PsamApi.VCC_5V, callback("open") { opened = true })
        }

        // §14.3 Frame: CLA INS P1 P2 Lc(2 bytes) DATA Le(2 bytes). Lc and Le are 2-byte big-endian.
        // Select PSE "1PAY.SYS.DDF01": 14 data bytes (Lc=000E), expect up to 256 bytes (Le=0100).
        addButton(R.string.ps_select_pse) {
            psam.command(PsamApi.NORMAL_SLOT, SELECT_PSE, callback("command"))
        }
        addButton(R.string.ps_select_pse_new) {
            psam.commandNew(PsamApi.NORMAL_SLOT, SELECT_PSE, callback("commandNew"))
        }

        // §14.5
        addButton(R.string.ps_close) { psam.close(PsamApi.NORMAL_SLOT, callback("close") { opened = false }) }
    }

    override fun onDestroy() {
        // Guide §16: power off the card when the page ends.
        if (opened) runSafely("close") { psam.close(PsamApi.NORMAL_SLOT, errorsOnly("close")) }
        super.onDestroy()
    }

    private companion object {
        const val SELECT_PSE = "00A40400 000E 315041592E5359532E4444463031 0100"
    }
}
