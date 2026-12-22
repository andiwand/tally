package at.stefl.tally.scan

import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import at.stefl.tally.explain.Code
import at.stefl.tally.explain.Gs1
import at.stefl.tally.explain.Symbology
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix

/** Draws a code again as a clean picture, one pixel for each module. */
object CodeImage {
    /** Bars have no height of their own. */
    private val formats =
        mapOf(
            Symbology.QR to BarcodeFormat.QR_CODE,
            Symbology.DATA_MATRIX to BarcodeFormat.DATA_MATRIX,
            Symbology.AZTEC to BarcodeFormat.AZTEC,
            Symbology.PDF_417 to BarcodeFormat.PDF_417,
            Symbology.EAN_13 to BarcodeFormat.EAN_13,
            Symbology.EAN_8 to BarcodeFormat.EAN_8,
            Symbology.UPC_E to BarcodeFormat.UPC_E,
            Symbology.ITF_14 to BarcodeFormat.ITF,
            Symbology.INTERLEAVED_2_OF_5 to BarcodeFormat.ITF,
            Symbology.CODE_128 to BarcodeFormat.CODE_128,
            Symbology.CODE_39 to BarcodeFormat.CODE_39,
            Symbology.CODE_93 to BarcodeFormat.CODE_93,
            Symbology.CODABAR to BarcodeFormat.CODABAR,
        )
    private const val FNC1 = '\u00F1'

    private class Drawn(val image: Bitmap?)

    private val drawn = LruCache<Code, Drawn>(50)

    /** Null when this kind of code can't be drawn. */
    fun of(code: Code): Bitmap? =
        (drawn[code] ?: Drawn(matrix(code)?.let(::draw)).also { drawn.put(code, it) }).image

    /** The same picture, large enough to send to somebody. */
    fun large(code: Code): Bitmap? {
        val small = of(code) ?: return null
        val width = small.width * maxOf(1, 1000 / small.width)
        val height = if (small.height == 1) width * 2 / 5 else small.height * (width / small.width)
        return small.scale(width, height, filter = false)
    }

    fun matrix(code: Code): BitMatrix? {
        val format = formats[code.symbology] ?: return null
        val hints = mutableMapOf<EncodeHintType, Any>(EncodeHintType.MARGIN to margin(format))
        var text = code.payload
        // The separators of GS1 are a sign of their own in most codes.
        val isGs1 = !text.startsWith("(") && !text.startsWith("]") && Gs1.read(text) != null
        when (format) {
            BarcodeFormat.CODE_128 -> if (isGs1) text = FNC1 + text.replace(Gs1.SEPARATOR, FNC1)
            BarcodeFormat.DATA_MATRIX ->
                if (isGs1) {
                    hints[EncodeHintType.GS1_FORMAT] = true
                    hints[EncodeHintType.DATA_MATRIX_COMPACT] = true
                }
            else -> {}
        }
        if (text.any { it.code > 127 } && format != BarcodeFormat.CODE_128) {
            hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
        }
        return try {
            MultiFormatWriter().encode(text, format, 0, 0, hints)
        } catch (_: WriterException) {
            null
        } catch (_: IllegalArgumentException) {
            // Such as a letter in a code for digits.
            null
        }
    }

    private fun margin(format: BarcodeFormat): Int =
        when (format) {
            BarcodeFormat.QR_CODE -> 4
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.AZTEC,
            BarcodeFormat.PDF_417 -> 2
            else -> 20
        }

    private fun draw(matrix: BitMatrix): Bitmap {
        val pixels =
            IntArray(matrix.width * matrix.height) {
                if (matrix[it % matrix.width, it / matrix.width]) Color.BLACK else Color.WHITE
            }
        return createBitmap(matrix.width, matrix.height).also {
            it.setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        }
    }
}
