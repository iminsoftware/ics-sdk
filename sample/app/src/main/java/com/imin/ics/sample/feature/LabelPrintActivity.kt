package com.imin.ics.sample.feature

import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sample.SampleBitmaps
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.printer.HumanReadable
import com.imin.ics.sdk.printer.PrinterConfigKey
import com.imin.ics.sdk.printer.Symbology
import com.imin.ics.sdk.printer.label.AreaStyle
import com.imin.ics.sdk.printer.label.LabelBarcodeStyle
import com.imin.ics.sdk.printer.label.LabelBitmapStyle
import com.imin.ics.sdk.printer.label.LabelQrStyle
import com.imin.ics.sdk.printer.label.LabelStyle
import com.imin.ics.sdk.printer.label.LabelTextStyle
import com.imin.ics.sdk.printer.label.Shape

/**
 * Guide §8 Label Printing. Only for devices that support label paper.
 *
 * Call order:
 * 1. setConfig(PrinterConfigKey.MODE, "1") to switch to label mode (§9.4)
 * 2. initCanvas()
 * 3. one or more render*() calls
 * 4. printCanvas()
 *
 * Coordinates and sizes are in dots. Style fields are described in Guide §18.7.
 */
class LabelPrintActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_label_print

    private val printer get() = ICS.printer()

    override fun setupDemo() {
        showHint(R.string.label_hint)

        // §9.4 "1" = label mode, "0" = receipt mode
        addButton(R.string.lb_label_mode) {
            printer.queryApi().setConfig(PrinterConfigKey.MODE, "1", callback("setConfig(MODE, 1)"))
        }
        addButton(R.string.lb_receipt_mode) {
            printer.queryApi().setConfig(PrinterConfigKey.MODE, "0", callback("setConfig(MODE, 0)"))
        }

        addButton(R.string.lb_print_sample) { printSampleLabel() }
    }

    private fun printSampleLabel() {
        val canvas = printer.canvasApi()

        // §8.1 Canvas size of a 50 x 30 mm label at 8 dots/mm.
        canvas.initCanvas(LabelStyle(width = 400, height = 240), errorsOnly("initCanvas"))

        // §8.6 Border. PATH draws a line from posX/posY to endX/endY.
        canvas.renderArea(
            AreaStyle(shape = Shape.BOX, posX = 4, posY = 4, width = 392, height = 232, thick = 2),
            errorsOnly("renderArea")
        )

        // §8.2 Text
        canvas.renderText(
            "Product Name",
            LabelTextStyle(posX = 20, posY = 20, textSize = 28, bold = true),
            errorsOnly("renderText")
        )
        canvas.renderText("Price: 9.90", LabelTextStyle(posX = 20, posY = 60, textSize = 24), errorsOnly("renderText"))

        // §8.3 Barcode
        canvas.renderBarCode(
            "1234567890",
            LabelBarcodeStyle(
                posX = 20,
                posY = 100,
                barHeight = 80,
                symbology = Symbology.CODE128,
                readable = HumanReadable.POS_ONE
            ),
            errorsOnly("renderBarCode")
        )

        // §8.4 Labels support QR codes only.
        canvas.renderQrCode("https://www.imin.sg", LabelQrStyle(posX = 280, posY = 20, dot = 4), errorsOnly("renderQrCode"))

        // §8.5 Image
        canvas.renderBitmap(
            SampleBitmaps.logo("iMin", width = 100, height = 40),
            LabelBitmapStyle(posX = 280, posY = 180),
            errorsOnly("renderBitmap")
        )

        // §8.7 3012 means no label paper was detected.
        canvas.printCanvas(1, callback("printCanvas"))
    }
}
