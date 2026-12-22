package at.stefl.tally.scan

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Offset
import at.stefl.tally.explain.Code
import at.stefl.tally.explain.Symbology
import zxingcpp.BarcodeReader
import zxingcpp.BarcodeReader.Format

/** Reads the codes of a picture with zxing-cpp. Use one for each thread. */
class CodeReader {
    private val reader =
        BarcodeReader(
            BarcodeReader.Options(
                formats = symbologies.keys,
                tryHarder = true,
                tryRotate = true,
                tryInvert = true,
                tryDownscale = true,
                // As it is in the code: the fields of a GS1 code with separators, not brackets.
                textMode = BarcodeReader.TextMode.PLAIN,
            )
        )

    /** The corners are in the pixels of the visible part, turned upright. */
    fun read(image: ImageProxy): List<SeenCode> = convert(reader.read(image))

    fun read(bitmap: Bitmap): List<SeenCode> {
        // The reader knows only pictures with 8 bits for each colour.
        val plain = Bitmap.Config.ARGB_8888
        val image = if (bitmap.config == plain) bitmap else bitmap.copy(plain, false)
        return convert(reader.read(image))
    }

    private fun convert(results: List<BarcodeReader.Result>): List<SeenCode> =
        SeenCode.unique(
            results.mapNotNull { result ->
                val code = code(result) ?: return@mapNotNull null
                val corners =
                    with(result.position) { listOf(topLeft, topRight, bottomRight, bottomLeft) }
                SeenCode(code, corners.map { Offset(it.x.toFloat(), it.y.toFloat()) })
            }
        )

    private fun code(result: BarcodeReader.Result): Code? {
        val text = result.text?.takeIf { it.isNotEmpty() } ?: return null
        return when (val symbology = symbologies[result.format]) {
            null -> null
            // Both apps take UPC-A as an EAN-13 with a 0 in front, as iOS reports it.
            Symbology.EAN_13 -> Code(text.padStart(13, '0'), symbology)
            // The short form, as it is printed.
            Symbology.UPC_E -> {
                val short = if (text.length == 8) text else result.extra["UPCE"] as? String
                short?.let { Code(it, symbology) }
            }
            else -> Code.scanned(text, symbology)
        }
    }

    private companion object {
        val symbologies =
            mapOf(
                Format.QR_CODE to Symbology.QR,
                Format.QR_CODE_MODEL_1 to Symbology.QR,
                Format.QR_CODE_MODEL_2 to Symbology.QR,
                Format.MICRO_QR_CODE to Symbology.MICRO_QR,
                Format.DATA_MATRIX to Symbology.DATA_MATRIX,
                Format.AZTEC to Symbology.AZTEC,
                Format.AZTEC_CODE to Symbology.AZTEC,
                Format.PDF_417 to Symbology.PDF_417,
                Format.COMPACT_PDF_417 to Symbology.PDF_417,
                Format.MICRO_PDF_417 to Symbology.MICRO_PDF_417,
                Format.EAN_13 to Symbology.EAN_13,
                Format.ISBN to Symbology.EAN_13,
                Format.UPC_A to Symbology.EAN_13,
                Format.EAN_8 to Symbology.EAN_8,
                Format.UPC_E to Symbology.UPC_E,
                Format.ITF to Symbology.INTERLEAVED_2_OF_5,
                Format.ITF_14 to Symbology.ITF_14,
                Format.CODE_128 to Symbology.CODE_128,
                Format.CODE_39 to Symbology.CODE_39,
                Format.CODE_39_STD to Symbology.CODE_39,
                Format.CODE_39_EXT to Symbology.CODE_39,
                Format.PZN to Symbology.CODE_39,
                Format.CODE_93 to Symbology.CODE_93,
                Format.CODABAR to Symbology.CODABAR,
                Format.DATA_BAR to Symbology.GS1_DATA_BAR,
                Format.DATA_BAR_OMNI to Symbology.GS1_DATA_BAR,
                Format.DATA_BAR_STK to Symbology.GS1_DATA_BAR,
                Format.DATA_BAR_STK_OMNI to Symbology.GS1_DATA_BAR,
                Format.DATA_BAR_LTD to Symbology.GS1_DATA_BAR,
                Format.DATA_BAR_EXP to Symbology.GS1_DATA_BAR_EXPANDED,
                Format.DATA_BAR_EXP_STK to Symbology.GS1_DATA_BAR_EXPANDED,
            )
    }
}
