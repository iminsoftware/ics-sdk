package com.imin.ics.sample.feature

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.InputType
import androidx.core.content.ContextCompat
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.scanner.bean.ScannerConfig

/**
 * Guide §11 Scanner Configuration.
 *
 * code=0 only means the configuration request was sent. Confirm the effect with a real scan.
 * Results arrive by broadcast (§11.3) or, in direct-fill mode, in the focused input field.
 */
class ScannerActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_scanner

    private val scanner get() = ICS.scanner()

    // §11.3 Scan result broadcast
    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val text = intent.getStringExtra(EXTRA_STRING)
            val bytes = intent.getByteArrayExtra(EXTRA_BYTES)
            log(getString(R.string.sc_broadcast_result, text ?: "", bytes?.size ?: 0))
        }
    }

    override fun setupDemo() {
        showHint(R.string.scanner_hint)

        // Input field for the direct-fill and keyboard output modes.
        val inputLayout = TextInputLayout(this).apply { hint = getString(R.string.sc_input_hint) }
        inputLayout.addView(TextInputEditText(inputLayout.context).apply { inputType = InputType.TYPE_CLASS_TEXT })
        addContentView(inputLayout)

        // §11.1 Recommended: send the whole configuration at once. Only non-null fields are sent.
        addButton(R.string.sc_apply_config) {
            val config = ScannerConfig(
                outputMode = 2,              // 0 none, 1 keyboard emulation, 2 direct fill
                suffix = "1",                // 0 TAB, 1 Enter, 2 space, 3 overwrite; can be combined, e.g. "012"
                broadcastEnabled = true,
                broadcastAction = ACTION_RESULT,
                broadcastExtraStr = EXTRA_STRING,
                broadcastExtraByte = EXTRA_BYTES,
                soundEnabled = true
            )
            scanner.applyConfig(config, callback("applyConfig"))
        }

        // §11.2 Individual settings. Changing one item may reset the others, so prefer applyConfig().
        addButton(R.string.sc_output_keyboard) { scanner.setOutputMode(1, callback("setOutputMode(1)")) }
        addButton(R.string.sc_output_fill) { scanner.setOutputMode(2, callback("setOutputMode(2)")) }
        addButton(R.string.sc_suffix_enter) { scanner.setSuffix("1", callback("setSuffix(1)")) }
        addButton(R.string.sc_broadcast_on) { scanner.setBroadcastEnabled(true, callback("setBroadcastEnabled(true)")) }
        addButton(R.string.sc_broadcast_off) { scanner.setBroadcastEnabled(false, callback("setBroadcastEnabled(false)")) }
        addButton(R.string.sc_broadcast_action) { scanner.setBroadcastAction(ACTION_RESULT, callback("setBroadcastAction")) }
        addButton(R.string.sc_broadcast_extra) {
            scanner.setBroadcastExtra(EXTRA_STRING, EXTRA_BYTES, callback("setBroadcastExtra"))
        }
        addButton(R.string.sc_sound_on) { scanner.setSoundEnabled(true, callback("setSoundEnabled(true)")) }
        addButton(R.string.sc_sound_off) { scanner.setSoundEnabled(false, callback("setSoundEnabled(false)")) }
    }

    override fun onResume() {
        super.onResume()
        // The broadcast comes from the system scanner service, so the receiver must be exported.
        ContextCompat.registerReceiver(this, scanReceiver, IntentFilter(ACTION_RESULT), ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onPause() {
        unregisterReceiver(scanReceiver)
        super.onPause()
    }

    private companion object {
        const val ACTION_RESULT = "com.imin.scanner.api.RESULT_ACTION"
        const val EXTRA_STRING = "decode_data_str"
        const val EXTRA_BYTES = "decode_data"
    }
}
