package com.imin.ics.sample

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.imin.ics.sample.databinding.ActivityMainBinding
import com.imin.ics.sample.feature.AppManagementActivity
import com.imin.ics.sample.feature.CashDrawerActivity
import com.imin.ics.sample.feature.DeviceInfoActivity
import com.imin.ics.sample.feature.DeviceSettingsActivity
import com.imin.ics.sample.feature.GlowEdgeActivity
import com.imin.ics.sample.feature.LabelPrintActivity
import com.imin.ics.sample.feature.LightActivity
import com.imin.ics.sample.feature.PrinterQueryActivity
import com.imin.ics.sample.feature.PsamActivity
import com.imin.ics.sample.feature.ReceiptPrintActivity
import com.imin.ics.sample.feature.ScaleActivity
import com.imin.ics.sample.feature.ScannerActivity
import com.imin.ics.sdk.ICS

/**
 * Home screen: shows the SDK connection state (Guide §3) and lists one page per guide section.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val app get() = SampleApp.instance

    private val stateListener = SampleApp.StateListener { state, detail -> render(state, detail) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Guide §3.3: the SDK version is available without waiting for init.
        binding.versionView.text = getString(R.string.main_sdk_version, ICS.getVersion())

        binding.initButton.setOnClickListener {
            // Release first so init() never runs twice. ICS.release() is a no-op if init() never succeeded.
            if (app.state != SampleApp.State.RELEASED) app.releaseSdk()
            app.initSdk()
        }
        binding.releaseButton.setOnClickListener { app.releaseSdk() }

        addFeature(R.string.feature_device_info, DeviceInfoActivity::class.java)
        addFeature(R.string.feature_device_settings, DeviceSettingsActivity::class.java)
        addFeature(R.string.feature_app_management, AppManagementActivity::class.java)
        addFeature(R.string.feature_receipt_print, ReceiptPrintActivity::class.java)
        addFeature(R.string.feature_label_print, LabelPrintActivity::class.java)
        addFeature(R.string.feature_printer_query, PrinterQueryActivity::class.java)
        addFeature(R.string.feature_cash_drawer, CashDrawerActivity::class.java)
        addFeature(R.string.feature_scanner, ScannerActivity::class.java)
        addFeature(R.string.feature_scale, ScaleActivity::class.java)
        addFeature(R.string.feature_light, LightActivity::class.java)
        addFeature(R.string.feature_psam, PsamActivity::class.java)
        addFeature(R.string.feature_glowedge, GlowEdgeActivity::class.java)
    }

    override fun onStart() {
        super.onStart()
        app.addListener(stateListener)
    }

    override fun onStop() {
        app.removeListener(stateListener)
        super.onStop()
    }

    private fun addFeature(titleRes: Int, target: Class<*>) {
        val button = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            setText(titleRes)
            isAllCaps = false
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setOnClickListener { startActivity(Intent(this@MainActivity, target)) }
        }
        binding.featureContainer.addView(
            button,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
    }

    private fun render(state: SampleApp.State, detail: String) {
        val (textRes, colorRes) = when (state) {
            SampleApp.State.CONNECTING -> R.string.state_connecting to R.color.status_warn
            SampleApp.State.CONNECTED -> R.string.state_connected to R.color.status_ok
            SampleApp.State.DISCONNECTED -> R.string.state_disconnected to R.color.status_warn
            SampleApp.State.FAILED -> R.string.state_failed to R.color.status_error
            SampleApp.State.RELEASED -> R.string.state_released to R.color.status_warn
        }
        binding.statusView.setText(textRes)
        binding.statusView.setTextColor(ContextCompat.getColor(this, colorRes))
        binding.detailView.text = detail
        binding.detailView.visibility = if (detail.isEmpty()) View.GONE else View.VISIBLE
        binding.releaseButton.isEnabled = state != SampleApp.State.RELEASED
    }
}
