package com.imin.ics.sample.feature

import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.printer.PrinterConfigKey
import com.imin.ics.sdk.printer.PrinterInfoKey
import com.imin.ics.sdk.printer.PrinterSpeed
import org.json.JSONArray
import org.json.JSONObject

/** Guide §9 Printer Query and Settings. */
class PrinterQueryActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_printer_query

    private val query get() = ICS.printer().queryApi()

    override fun setupDemo() {
        // §9.1 data.status: 0 normal, 3003 cover open, 3007 out of paper, ...
        addButton(R.string.pq_status) { query.getStatus(callback("getStatus")) }

        // §9.2 data.value holds the result. Its type depends on the key.
        addInfo(R.string.pq_model, PrinterInfoKey.MODEL_NAME)
        addInfo(R.string.pq_firmware, PrinterInfoKey.FIRMWARE_VERSION)
        addInfo(R.string.pq_paper_type, PrinterInfoKey.PAPER_TYPE)
        addInfo(R.string.pq_print_mode, PrinterInfoKey.PRINT_MODE)
        addInfo(R.string.pq_density, PrinterInfoKey.DENSITY)
        addInfo(R.string.pq_density_list, PrinterInfoKey.DENSITY_LIST)
        addInfo(R.string.pq_speed_list, PrinterInfoKey.SPEED_LIST)
        addInfo(R.string.pq_print_distance, PrinterInfoKey.PRINT_DISTANCE)
        addInfo(R.string.pq_cut_times, PrinterInfoKey.CUT_TIMES)

        // §9.3 data.models
        addButton(R.string.pq_models) { query.getInstalledPrinterModels(callback("getInstalledPrinterModels")) }

        // §9.4 Read DENSITY_LIST first, then pass one of its values.
        addButton(R.string.pq_set_density) {
            query.getInfo(PrinterInfoKey.DENSITY_LIST, callback("getInfo(DENSITY_LIST)") { data ->
                val list = (data as? JSONObject)?.optJSONArray("value") ?: JSONArray()
                if (list.length() == 0) {
                    log(getString(R.string.pq_density_list_empty))
                } else {
                    val value = list.get(list.length() / 2).toString()
                    query.setConfig(PrinterConfigKey.DENSITY, value, callback("setConfig(DENSITY, $value)"))
                }
            })
        }

        // §9.4 "0" low, "1" medium, "2" high
        addButton(R.string.pq_set_speed) {
            val value = PrinterSpeed.MEDIUM.toString()
            query.setConfig(PrinterConfigKey.SPEED, value, callback("setConfig(SPEED, $value)"))
        }

        // §9.4 "GB18030", "BIG-5" or "UTF-8"
        addButton(R.string.pq_set_encoding) {
            query.setConfig(PrinterConfigKey.CHARACTER_ENCODE, "UTF-8", callback("setConfig(CHARACTER_ENCODE, UTF-8)"))
        }
    }

    private fun addInfo(labelRes: Int, key: String) {
        addButton(labelRes) { query.getInfo(key, callback("getInfo($key)")) }
    }
}
