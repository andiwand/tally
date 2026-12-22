package at.stefl.tally.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.geometry.Offset
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A photo and the codes in it. Their corners go from 0 to 1 along the sides of the picture. */
class Photo(val image: Bitmap?, val codes: List<SeenCode>)

object PhotoReader {
    /** Larger photos are made smaller first, which still leaves small codes readable. */
    private const val LONGEST_SIDE = 4000
    private const val LARGER = 1.5f
    private const val PAGE_SIDE = 2600
    private const val PAGES = 10

    /** A picture that can't be opened has no code either, and gets the same answer. */
    suspend fun read(context: Context, uri: Uri): Photo =
        withContext(Dispatchers.IO) {
            try {
                if (isDocument(context, uri)) readDocument(context, uri) else Photo(context, uri)
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: IllegalStateException) {
                null
            } ?: Photo(null, emptyList())
        }

    private fun Photo(context: Context, uri: Uri): Photo {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        // This also turns the picture upright.
        val image =
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = LONGEST_SIDE.toFloat() / maxOf(info.size.width, info.size.height)
                if (scale < 1) {
                    decoder.setTargetSize(
                        maxOf(1, (info.size.width * scale).toInt()),
                        maxOf(1, (info.size.height * scale).toInt()),
                    )
                }
            }
        return Photo(image, codes(image))
    }

    /** Bars that are too fine for the reader come out when the picture is larger. */
    private fun read(image: Bitmap): List<SeenCode> {
        val reader = CodeReader()
        val seen = reader.read(image)
        if (maxOf(image.width, image.height) * LARGER > LONGEST_SIDE * 1.1f) return seen
        val width = (image.width * LARGER).toInt()
        val large = image.scale(width, (image.height * LARGER).toInt())
        val more =
            reader.read(large).map { code ->
                code.copy(corners = code.corners.map { it / LARGER })
            }
        return SeenCode.unique(seen + more)
    }

    private fun codes(image: Bitmap): List<SeenCode> =
        read(image)
            .map { seen ->
                val corners = seen.corners.map { Offset(it.x / image.width, it.y / image.height) }
                seen.copy(corners = corners)
            }
            // From top to bottom, as people read.
            .sortedWith(compareBy({ it.box.top }, { it.box.left }))

    private fun isDocument(context: Context, uri: Uri): Boolean =
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val start = ByteArray(4)
            stream.read(start) == 4 && start.decodeToString() == "%PDF"
        } ?: false

    /** Tickets often come as a PDF: the first page with a code, among the first ten. */
    private fun readDocument(context: Context, uri: Uri): Photo? {
        // Not every app hands over a file that can be read from any place, so this takes a copy.
        val copy = File.createTempFile("document", ".pdf", context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { from ->
                copy.outputStream().use(from::copyTo)
            }
            val file = ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(file).use { document ->
                var first: Photo? = null
                for (number in 0 until minOf(document.pageCount, PAGES)) {
                    val image = document.openPage(number).use(::draw)
                    val photo = Photo(image, codes(image))
                    if (photo.codes.isNotEmpty()) return photo
                    first = first ?: photo
                }
                return first
            }
        } finally {
            copy.delete()
        }
    }

    private fun draw(page: PdfRenderer.Page): Bitmap {
        val scale = PAGE_SIDE.toFloat() / maxOf(page.width, page.height)
        val image =
            createBitmap(
                maxOf(1, (page.width * scale).toInt()),
                maxOf(1, (page.height * scale).toInt()),
            )
        image.eraseColor(Color.WHITE)
        page.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return image
    }
}
