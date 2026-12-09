package com.imin.ics.sample

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.imin.ics.sample.databinding.ActivityDemoBinding
import com.imin.ics.sdk.IIcsCallback
import com.imin.ics.sdk.IcsErrorCode
import com.imin.ics.sdk.IcsErrorMessages
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shared screen for every feature page: a list of action buttons on top and
 * a result log at the bottom.
 *
 * Subclasses only add buttons and call the SDK. The helpers below show how to
 * read the IIcsCallback result described in Guide §4.1.
 */
abstract class BaseDemoActivity : AppCompatActivity() {

    protected lateinit var binding: ActivityDemoBinding

    @get:StringRes
    protected abstract val titleRes: Int

    /** Add buttons and other views here. */
    protected abstract fun setupDemo()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    /** Callbacks created by this page. They are detached in onDestroy() so the service cannot keep the page alive. */
    private val activeCallbacks = mutableListOf<JsonCallback>()
    private var destroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDemoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(titleRes)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.clearButton.setOnClickListener { binding.logView.text = "" }
        setupDemo()
    }

    override fun onDestroy() {
        destroyed = true
        activeCallbacks.forEach { it.detach() }
        activeCallbacks.clear()
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    // ---------------------------------------------------------------------
    // UI helpers
    // ---------------------------------------------------------------------

    protected fun showHint(@StringRes textRes: Int) {
        binding.hintView.setText(textRes)
        binding.hintView.visibility = View.VISIBLE
    }

    /** Adds a full-width button. Exceptions thrown by [action] are shown in the log. */
    protected fun addButton(@StringRes labelRes: Int, action: () -> Unit) {
        val button = MaterialButton(this).apply {
            setText(labelRes)
            isAllCaps = false
            setOnClickListener { runSafely(getString(labelRes), action) }
        }
        binding.contentContainer.addView(
            button,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
    }

    protected fun addContentView(view: View) {
        binding.contentContainer.addView(
            view,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
    }

    /** Adds a single-line text field and returns it so the page can read the value. */
    protected fun addInput(@StringRes hintRes: Int, initial: String = ""): EditText {
        val layout = TextInputLayout(this).apply { hint = getString(hintRes) }
        val edit = TextInputEditText(layout.context).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
            setText(initial)
        }
        layout.addView(edit)
        addContentView(layout)
        return edit
    }

    protected fun addCheckBox(@StringRes labelRes: Int, checked: Boolean = false): CheckBox {
        val box = MaterialCheckBox(this).apply {
            setText(labelRes)
            isChecked = checked
        }
        addContentView(box)
        return box
    }

    protected fun runSafely(name: String, action: () -> Unit) {
        try {
            action()
        } catch (e: IllegalStateException) {
            // ICS.xxx() throws this when ICS.init() has not been called or ICS.release() was called (Guide §3.4).
            log("$name: ${getString(R.string.error_not_initialized)}")
        } catch (e: Exception) {
            log("$name: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    protected fun log(text: String) {
        if (isFinishing || isDestroyed) return
        val line = "[${timeFormat.format(Date())}] $text\n\n"
        binding.logView.append(line)
        binding.logScroll.post { binding.logScroll.fullScroll(View.FOCUS_DOWN) }
    }

    /** Logs from any thread. */
    protected fun logOnUi(text: String) = runOnUiThread { log(text) }

    // ---------------------------------------------------------------------
    // Callback helpers
    // ---------------------------------------------------------------------

    /**
     * Guide §4.1: IIcsCallback returns {"code":0,"message":"success","data":...}.
     * It runs on a Binder thread, so switch to the main thread before touching views.
     *
     * @param onSuccess optional handler that receives `data` when code == 0 (on the main thread).
     */
    protected fun callback(name: String, onSuccess: ((Any?) -> Unit)? = null): IIcsCallback =
        jsonCallback(name, logSuccess = true, onSuccess = onSuccess)

    /** Same as [callback] but only logs failures. Useful for multi-step jobs such as a full receipt. */
    protected fun errorsOnly(name: String): IIcsCallback = jsonCallback(name, logSuccess = false, onSuccess = null)

    private fun jsonCallback(name: String, logSuccess: Boolean, onSuccess: ((Any?) -> Unit)?): IIcsCallback {
        // Created after onDestroy() (for example a cleanup call): keep no reference to the page.
        if (destroyed) return JsonCallback(null, name, logSuccess, null)
        return JsonCallback(this, name, logSuccess, onSuccess).also { activeCallbacks += it }
    }

    private fun handleResult(name: String, logSuccess: Boolean, onSuccess: ((Any?) -> Unit)?, result: String?) {
        val json = parse(result)
        if (json == null) {
            // Not the standard envelope (for example a device with an older device service).
            // Show the raw result instead of guessing a code.
            log("$name → ${getString(R.string.raw_result)}\n${result ?: "null"}")
            return
        }
        val code = json.optInt("code", IcsErrorCode.ICS_SYSTEM_ERROR)
        val data = if (json.isNull("data")) null else json.opt("data")
        if (logSuccess || code != IcsErrorCode.ICS_OK) {
            log(formatResult(name, code, json.optString("message"), data))
        }
        if (code == IcsErrorCode.ICS_OK) onSuccess?.invoke(data)
    }

    /**
     * A static (non-inner) Binder stub. The remote service may hold it after the page closes,
     * so it drops the page and the success handler in [detach] instead of leaking them.
     */
    private class JsonCallback(
        owner: BaseDemoActivity?,
        private val name: String,
        private val logSuccess: Boolean,
        onSuccess: ((Any?) -> Unit)?
    ) : IIcsCallback.Stub() {
        @Volatile private var owner: BaseDemoActivity? = owner
        @Volatile private var onSuccess: ((Any?) -> Unit)? = onSuccess

        override fun onResult(result: String?) {
            val page = owner ?: return
            page.runOnUiThread {
                // Read the fields again: the page may have been destroyed while the result was queued.
                if (owner != null) page.handleResult(name, logSuccess, onSuccess, result)
            }
        }

        fun detach() {
            owner = null
            onSuccess = null
        }
    }

    /** Prints a code with its localized description (Guide §4.2) and the returned data. */
    protected fun formatResult(name: String, code: Int, message: String, data: Any?): String {
        val codeText = "code=$code (${IcsErrorMessages.getMessage(code)})"
        val dataText = when (data) {
            null -> "null"
            is JSONObject -> data.toString(2)
            is JSONArray -> data.toString(2)
            else -> data.toString()
        }
        val messageText = if (message.isNotEmpty() && code != IcsErrorCode.ICS_OK) "\nmessage=$message" else ""
        return "$name → $codeText$messageText\ndata=$dataText"
    }

    /** Returns the result as a JSON object, or null if it is not a {"code":...} envelope. */
    private fun parse(result: String?): JSONObject? = try {
        (JSONTokener(result ?: "").nextValue() as? JSONObject)?.takeIf { it.has("code") }
    } catch (e: Exception) {
        null
    }
}
