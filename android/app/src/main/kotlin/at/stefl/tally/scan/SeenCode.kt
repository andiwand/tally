package at.stefl.tally.scan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import at.stefl.tally.explain.Code

/** A code in one frame or in a photo. Its corners are in the coordinates of what shows it. */
data class SeenCode(val code: Code, val corners: List<Offset>) {
    val center: Offset =
        corners.fold(Offset.Zero) { sum, corner -> sum + corner } / maxOf(corners.size, 1).toFloat()

    val box: Rect =
        if (corners.isEmpty()) Rect.Zero
        else
            Rect(
                corners.minOf { it.x },
                corners.minOf { it.y },
                corners.maxOf { it.x },
                corners.maxOf { it.y },
            )

    /** The height of the band in which the reader found the bars, by the width of the code. */
    val band: Float =
        if (corners.size != 4) 1f
        else {
            val width = (corners[1] - corners[0]).getDistance()
            (corners[3] - corners[0]).getDistance() / maxOf(width, 1f)
        }

    companion object {
        /** Below this, only a line or two agree, and such a number is often wrong. */
        private const val THINNEST = 0.04f

        /**
         * Without the second report of the same bars, as flat strips one above the other, and
         * without bars that were misread.
         */
        fun unique(seen: List<SeenCode>): List<SeenCode> {
            val result = mutableListOf<SeenCode>()
            val (bars, others) = seen.partition { it.code.symbology.isLinear }
            // Of two readings of the same bars, the one in which more lines agree is right.
            for (new in
                others + bars.filter { it.band >= THINNEST }.sortedByDescending { it.band }) {
                val isLinear = new.code.symbology.isLinear
                val more = if (isLinear) maxOf(new.box.width / 2, 1f) else 1f
                val reach = with(new.box) { Rect(left, top - more, right, bottom + more) }
                val isKnown = result.any {
                    it.code == new.code && it.box.overlaps(reach) ||
                        isLinear && it.code.symbology.isLinear && it.box.overlaps(new.box)
                }
                if (!isKnown) result += new
            }
            return result
        }
    }
}
