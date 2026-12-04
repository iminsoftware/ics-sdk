package com.imin.ics.sample.feature

import android.widget.TextView
import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.scale.ScaleCommand
import com.imin.ics.sdk.scale.ScaleData
import com.imin.ics.sdk.scale.ScaleDataType
import com.imin.ics.sdk.scale.ScaleListener

/**
 * Guide §12 Electronic Scale.
 *
 * Register a listener first, then call start(). Weight data is pushed continuously.
 * Control callbacks run on a Binder thread; the listener runs on the main thread.
 */
class ScaleActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_scale

    private val scale get() = ICS.scale()
    private lateinit var weightView: TextView
    private var listening = false

    // §12.1 ScaleData fields depend on data.type.
    private val listener = object : ScaleListener {
        override fun onScaleData(data: ScaleData) {
            when (data.type) {
                ScaleDataType.RESULT -> {
                    val stable = getString(if (data.isStable) R.string.sl_stable else R.string.sl_unstable)
                    weightView.text = getString(R.string.sl_weight, data.net, data.tare, stable)
                }
                ScaleDataType.STATUS -> {
                    if (data.overload) log(getString(R.string.sl_overload))
                    if (data.isLightWeight) log(getString(R.string.sl_light_weight))
                }
                ScaleDataType.PRICE -> log("PRICE unitPrice=${data.unitPrice}, totalPrice=${data.totalPrice}")
                ScaleDataType.ERROR -> log("ERROR errorCode=${data.errorCode}")
            }
        }

        override fun onError(errorCode: Int, message: String) {
            log("onError code=$errorCode, $message")
        }
    }

    override fun setupDemo() {
        weightView = TextView(this).apply {
            textSize = 22f
            setPadding(0, 8, 0, 16)
            setText(R.string.sl_weight_idle)
        }
        addContentView(weightView)

        // §12.1 + §12.2
        addButton(R.string.sl_start) {
            if (!listening) {
                scale.registerListener(listener)
                listening = true
            }
            scale.start(resultCallback("start"))
        }

        // §12.3 Unregistering does not stop the scale, so call stop() as well.
        addButton(R.string.sl_stop) { stopScale() }

        // §12.4 Use the current weight as tare.
        addButton(R.string.sl_tare) { scale.tare(resultCallback("tare")) }

        // §12.5 Zero the reading with an empty platter.
        addButton(R.string.sl_zero) { scale.zero(resultCallback("zero")) }

        // §12.6 grams: 0..999999
        addButton(R.string.sl_digital_tare) { scale.digitalTare(100, resultCallback("digitalTare(100)")) }

        // §12.7 Query scale parameters with ScaleCommand keys.
        addButton(R.string.sl_capacity) {
            scale.query(ScaleCommand.CAPACITY) { result ->
                logOnUi("query(CAPACITY) → ${result.getOrElse { "failed: ${it.message}" }}")
            }
        }
        addButton(R.string.sl_firmware) {
            scale.query(ScaleCommand.FIRMWARE_VERSION) { result ->
                logOnUi("query(FIRMWARE_VERSION) → ${result.getOrElse { "failed: ${it.message}" }}")
            }
        }
    }

    /** Control methods return Result<Unit>. On failure the message ends with the code, e.g. "(code=7001)". */
    private fun resultCallback(name: String): (Result<Unit>) -> Unit = { result ->
        logOnUi(if (result.isSuccess) "$name → success" else "$name → failed: ${result.exceptionOrNull()?.message}")
    }

    private fun stopScale() {
        if (listening) {
            scale.unregisterListener(listener)
            listening = false
        }
        scale.stop(resultCallback("stop"))
        weightView.setText(R.string.sl_weight_idle)
    }

    override fun onDestroy() {
        // Guide §16: unregister the listener and stop the scale when the page ends.
        if (listening) runSafely("stop") { stopScale() }
        super.onDestroy()
    }
}
