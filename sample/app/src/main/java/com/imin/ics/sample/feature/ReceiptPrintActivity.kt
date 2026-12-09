package com.imin.ics.sample.feature

import com.imin.ics.sample.BaseDemoActivity
import com.imin.ics.sample.R
import com.imin.ics.sample.SampleBitmaps
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.printer.Align
import com.imin.ics.sdk.printer.BarcodeStyle
import com.imin.ics.sdk.printer.BaseStyle
import com.imin.ics.sdk.printer.BitmapStyle
import com.imin.ics.sdk.printer.DividingLine
import com.imin.ics.sdk.printer.DoubleQrStyle
import com.imin.ics.sdk.printer.HumanReadable
import com.imin.ics.sdk.printer.QrStyle
import com.imin.ics.sdk.printer.Symbology
import com.imin.ics.sdk.printer.TextStyle
import com.imin.ics.sdk.printer.TwoDSymbology

/**
 * Guide §7 Receipt Printing.
 *
 * Typical flow: initLine() -> printText() / printBarCode() / printQrCode() ... -> printAndFeedPaper() -> autoOut().
 * After each print call, `code` reflects the live printer status (0 normal, 3003 cover open, 3007 out of paper).
 * Style fields are described in Guide §18.
 */
class ReceiptPrintActivity : BaseDemoActivity() {

    override val titleRes = R.string.feature_receipt_print

    private val line get() = ICS.printer().lineApi()
    private var transModeOn = false

    override fun setupDemo() {
        // A complete receipt that uses the most common calls together.
        addButton(R.string.rc_sample_receipt) { printSampleReceipt() }

        // §7.1 Call before each receipt to reset styles.
        addButton(R.string.rc_init_line) { line.initLine(BaseStyle(align = Align.LEFT), callback("initLine")) }

        // §7.2 Prints text and starts a new line.
        addButton(R.string.rc_print_text) {
            line.printText(
                "iMin iCS SDK",
                TextStyle(textSize = 32, bold = true, align = Align.CENTER),
                callback("printText")
            )
        }

        // §7.3 Appends text to the current line; finish the line with printText().
        addButton(R.string.rc_add_text) {
            line.addText("Total: ", TextStyle(), callback("addText"))
            line.printText("12.50", TextStyle(bold = true), callback("printText"))
        }

        // §7.4 The three arrays must have the same length.
        addButton(R.string.rc_print_columns) {
            line.printTexts(
                arrayOf("Coffee", "x2", "9.00"),
                intArrayOf(2, 1, 1),
                arrayOf(TextStyle(), TextStyle(align = Align.CENTER), TextStyle(align = Align.RIGHT)),
                callback("printTexts")
            )
        }

        // §7.5 Content must follow the rules of the selected symbology.
        addButton(R.string.rc_barcode) {
            line.printBarCode(
                "1234567890",
                BarcodeStyle(
                    symbology = Symbology.CODE128,
                    barHeight = 80,
                    readable = HumanReadable.POS_ONE,
                    align = Align.CENTER
                ),
                callback("printBarCode")
            )
        }

        // §7.6 QR only. style.symbology is ignored.
        addButton(R.string.rc_qr_code) {
            line.printQrCode("https://www.imin.sg", QrStyle(dot = 6, align = Align.CENTER), callback("printQrCode"))
        }

        // §7.7 Other 2D codes: choose the type with QrStyle.symbology.
        addButton(R.string.rc_pdf417) {
            line.print2DCode(
                "iMin iCS SDK",
                QrStyle(symbology = TwoDSymbology.PDF417, columns = 4, align = Align.CENTER),
                callback("print2DCode")
            )
        }

        // §7.8
        addButton(R.string.rc_double_qr) {
            line.printDoubleQR(
                "https://www.imin.sg",
                "https://github.com/iminsoftware/ics-sdk",
                DoubleQrStyle(size = 4),
                callback("printDoubleQR")
            )
        }

        // §7.9 Keep the bitmap width within the paper width.
        addButton(R.string.rc_bitmap) {
            line.printBitmap(SampleBitmaps.logo(), BitmapStyle(align = Align.CENTER), callback("printBitmap"))
        }

        // §7.10 align takes an Int: 0 left, 1 center, 2 right.
        addButton(R.string.rc_multi_bitmap) {
            line.printMultiBitmap(
                listOf(SampleBitmaps.logo("Header"), SampleBitmaps.logo("Footer")),
                Align.CENTER.value,
                callback("printMultiBitmap")
            )
        }

        // §7.11 Dithering keeps gray levels for photos and gradients.
        addButton(R.string.rc_color_bitmap) {
            line.printBitmapColorChart(SampleBitmaps.colorChart(), Align.CENTER.value, callback("printBitmapColorChart"))
        }

        // §7.12 EMPTY / SOLID / DOTTED
        addButton(R.string.rc_divider) { line.printDividingLine(DividingLine.DOTTED, 0, callback("printDividingLine")) }

        // §7.13 Feed length is in dots.
        addButton(R.string.rc_feed) { line.printAndFeedPaper(100, callback("printAndFeedPaper")) }
        addButton(R.string.rc_line_feed) { line.printAndLineFeed(callback("printAndLineFeed")) }

        // §7.14 Models with a cutter only. The *AndFeedPaper variants need an 80 mm printer with a cutter.
        addButton(R.string.rc_cut) { line.autoOut(callback("autoOut")) }
        addButton(R.string.rc_partial_cut) { line.partialCutAndFeedPaper(100, callback("partialCutAndFeedPaper")) }
        addButton(R.string.rc_full_cut) { line.fullCutAndFeedPaper(100, callback("fullCutAndFeedPaper")) }

        // §7.15 Pulls the paper back, mainly for label mode.
        addButton(R.string.rc_retract) { line.printAndQuitPaper(50, callback("printAndQuitPaper")) }

        // §7.16 Transaction printing.
        addButton(R.string.rc_transaction) { printTransaction() }
    }

    private fun printSampleReceipt() {
        val title = TextStyle(textSize = 32, bold = true, align = Align.CENTER)
        val center = TextStyle(align = Align.CENTER)
        val right = TextStyle(align = Align.RIGHT)

        line.initLine(BaseStyle(), errorsOnly("initLine"))
        line.printText("iMin Coffee", title, errorsOnly("printText"))
        line.printText("Order #1001", center, errorsOnly("printText"))
        line.printDividingLine(DividingLine.DOTTED, 0, errorsOnly("printDividingLine"))
        line.printTexts(
            arrayOf("Latte", "x1", "4.50"),
            intArrayOf(2, 1, 1),
            arrayOf(TextStyle(), center, right),
            errorsOnly("printTexts")
        )
        line.printTexts(
            arrayOf("Croissant", "x2", "6.00"),
            intArrayOf(2, 1, 1),
            arrayOf(TextStyle(), center, right),
            errorsOnly("printTexts")
        )
        line.printDividingLine(DividingLine.SOLID, 0, errorsOnly("printDividingLine"))
        line.printText("Total  10.50", TextStyle(textSize = 28, bold = true, align = Align.RIGHT), errorsOnly("printText"))
        line.printBarCode(
            "1001",
            BarcodeStyle(symbology = Symbology.CODE128, readable = HumanReadable.POS_ONE, align = Align.CENTER),
            errorsOnly("printBarCode")
        )
        line.printQrCode("https://www.imin.sg", QrStyle(dot = 5, align = Align.CENTER), errorsOnly("printQrCode"))
        line.printAndFeedPaper(100, errorsOnly("printAndFeedPaper"))
        line.autoOut(callback("sample receipt"))
    }

    private fun printTransaction() {
        // Commands after enableTransMode(true) are buffered in the printer until printTrans().
        transModeOn = true
        line.enableTransMode(true, callback("enableTransMode(true)"))
        line.printText("Transaction #1001", TextStyle(bold = true, align = Align.CENTER), callback("printText"))
        line.printText("Printed in one job", TextStyle(align = Align.CENTER), callback("printText"))
        line.printAndFeedPaper(100, callback("printAndFeedPaper"))
        line.autoOut(callback("autoOut"))
        // code=0 means the whole job finished. Only some firmware reports completion.
        line.printTrans(callback("printTrans"))
        // printTrans() ends transaction mode, so there is nothing to undo in onDestroy().
        transModeOn = false
    }

    override fun onDestroy() {
        // Guide §16: leave transaction mode before the page closes.
        if (transModeOn) {
            runSafely("enableTransMode(false)") { line.enableTransMode(false, errorsOnly("enableTransMode(false)")) }
        }
        super.onDestroy()
    }
}
