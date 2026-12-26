package at.stefl.tally.scan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import at.stefl.tally.count.CountGate
import at.stefl.tally.explain.Code
import at.stefl.tally.explain.Symbology
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagTest {
    private fun seen(text: String, x: Float, y: Float = 0f, side: Float = 40f) =
        SeenCode(
            Code(text, Symbology.QR),
            with(Rect(x, y, x + side, y + side)) {
                listOf(topLeft, topRight, bottomRight, bottomLeft)
            },
        )

    @Test
    fun aTagKeepsItsCodeAndStaysForAMoment() {
        val tracker = TagTracker()
        tracker.update(listOf(seen("a", 0f), seen("a", 200f)), 0.0)
        val (left, right) = tracker.tags.map { it.id }
        tracker.update(listOf(seen("a", 205f)), 0.1)
        assertEquals(listOf(left, right), tracker.tags.map { it.id })
        assertTrue(tracker.tags.last().code.box.left in 200f..205f)
        tracker.update(listOf(seen("a", 205f)), 0.4)
        assertEquals(listOf(right), tracker.tags.map { it.id })
    }

    @Test
    fun aCodeThatComesBackSoonCountsOnce() {
        val tracker = TagTracker()
        val gate = CountGate()
        fun count(codes: List<SeenCode>, time: Double): Int {
            tracker.update(codes, time)
            return gate.new(tracker.tags, time).size
        }
        assertEquals(2, count(listOf(seen("a", 0f), seen("a", 200f)), 0.0))
        assertEquals(0, count(listOf(seen("a", 0f)), 0.1))
        assertEquals(0, count(emptyList(), 0.6))
        assertEquals(0, count(listOf(seen("a", 5f)), 1.0))
        assertEquals(1, count(listOf(seen("a", 5f), seen("a", 400f)), 1.1))
        assertEquals(0, count(emptyList(), 2.0))
        assertEquals(1, count(listOf(seen("a", 5f)), 4.0))
    }

    @Test
    fun tagsCoverNoCodeAndStayInside() {
        val bounds = Rect(0f, 0f, 400f, 800f)
        val size = Size(150f, 48f)
        val items =
            listOf(
                TagLayout.Item(0, Rect(10f, 740f, 60f, 790f), size),
                TagLayout.Item(1, Rect(100f, 300f, 200f, 400f), size),
                TagLayout.Item(2, Rect(110f, 420f, 210f, 520f), size),
            )
        val layout = TagLayout()
        val frames = layout.place(items, bounds)
        assertEquals(TagLayout.Side.ABOVE, layout.sides[0])
        for (frame in frames.values) {
            assertTrue(frame.left >= 0 && frame.right <= 400 && frame.bottom <= 800)
            assertFalse(items.any { it.box.overlaps(frame) })
            assertFalse(frames.values.any { it != frame && it.overlaps(frame) })
        }
        val many = List(9) { TagLayout.Item(it, Rect(Offset(it * 40f, 0f), Size(20f, 20f)), size) }
        assertEquals(6, TagLayout.nearest(many, Offset.Zero).size)
    }

    @Test
    fun barsNeedASecondFrame() {
        val tracker = TagTracker()
        val bars = seen("a", 0f).let { it.copy(code = Code("96385074", Symbology.EAN_8)) }
        tracker.update(listOf(bars), 0.0)
        assertTrue(tracker.tags.isEmpty())
        tracker.update(listOf(bars), 0.1)
        assertEquals(1, tracker.tags.size)
    }

    @Test
    fun misreadBarsAreLeftOut() {
        fun bars(text: String, top: Float, bottom: Float): SeenCode {
            val box = Rect(0f, top, 200f, bottom)
            val corners = with(box) { listOf(topLeft, topRight, bottomRight, bottomLeft) }
            return SeenCode(Code(text, Symbology.EAN_13), corners)
        }
        val wrong = bars("0004930500012", 40f, 50f)
        val right = bars("2001234500012", 10f, 90f)
        assertEquals(listOf(right), SeenCode.unique(listOf(wrong, right)))
        assertTrue(SeenCode.unique(listOf(bars("0004930500012", 40f, 42f))).isEmpty())
    }

    @Test
    fun thinBarsStayBesideADarkBottle() {
        // The left half is dark. On the right, thin bars that are blurred to a light grey.
        val (width, height) = 200 to 100
        val isBar = { x: Int -> x >= 120 && x % 4 == 0 }
        val grey =
            ByteArray(width * height) {
                val x = it % width
                (if (x < 100) 10 else if (isBar(x)) 120 else 180).toByte()
            }
        val plain = LocalContrast.blackAndWhite(grey, width, height)
        for (y in listOf(0, 50, 99)) for (x in 120 until width) {
            assertEquals(isBar(x), plain[y * width + x].toInt() == 0)
        }
    }

    @Test
    fun theSameBarsAreReportedOnce() {
        val bars = { y: Float ->
            val corners =
                with(Rect(0f, y, 200f, y + 10)) {
                    listOf(topLeft, topRight, bottomRight, bottomLeft)
                }
            SeenCode(Code("96385074", Symbology.EAN_8), corners)
        }
        assertEquals(1, SeenCode.unique(listOf(bars(0f), bars(50f))).size)
        assertEquals(2, SeenCode.unique(listOf(bars(0f), bars(300f))).size)
        assertEquals(2, SeenCode.unique(listOf(seen("a", 0f), seen("a", 60f))).size)
    }

    @Test
    fun theKindsThatCanBeDrawn() {
        val codes =
            listOf(
                Code("Grüße", Symbology.QR),
                Code("0109002490100070" + "21A1", Symbology.DATA_MATRIX),
                Code("0109002490100070" + "10B\u001D21A1", Symbology.CODE_128),
                Code("M1TEST", Symbology.AZTEC),
                Code("text", Symbology.PDF_417),
                Code("9002490100070", Symbology.EAN_13),
                Code("0036000291452", Symbology.EAN_13),
                Code("96385074", Symbology.EAN_8),
                Code("01234565", Symbology.UPC_E),
                Code("19002490100077", Symbology.ITF_14),
                Code("-01234562", Symbology.CODE_39),
                Code("TEST93", Symbology.CODE_93),
                Code("A12345B", Symbology.CODABAR),
            )
        for (code in codes) assertTrue(code.toString(), CodeImage.matrix(code) != null)
        assertEquals(null, CodeImage.matrix(Code("letters", Symbology.EAN_13)))
        assertEquals(null, CodeImage.matrix(Code("12", Symbology.MICRO_QR)))
    }

    @Test
    fun aPhotoFitsOrFills() {
        val view = Size(100f, 200f)
        assertEquals(Rect(0f, 50f, 100f, 150f), ScanModel.fit(Size(10f, 10f), view))
        assertEquals(Rect(-50f, 0f, 150f, 200f), ScanModel.fit(Size(10f, 10f), view, fills = true))
    }
}
