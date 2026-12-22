package at.stefl.tally.scan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/**
 * Where the tags go: never on a code, never on each other, always within reach. A tag sits below
 * its code, else above it, else at its side.
 */
class TagLayout {
    enum class Side {
        BELOW,
        ABOVE,
        RIGHT,
        LEFT,
    }

    data class Item(val id: Int, val box: Rect, val size: Size)

    /** The last side of each tag. It stays there while it can, so tags don't jump about. */
    var sides = emptyMap<Int, Side>()
        private set

    fun place(items: List<Item>, bounds: Rect): Map<Int, Rect> {
        val frames = mutableMapOf<Int, Rect>()
        val next = mutableMapOf<Int, Side>()
        val codes = items.map { it.box.inflate(4f) }
        // In the order of their IDs, so that the same tag gives way every time.
        for (item in items.sortedBy { it.id }) {
            val order = (listOfNotNull(sides[item.id]) + Side.entries).distinct()
            val options =
                // One step further out only when a tag is in the way.
                (order.map { it to 0 } + order.map { it to 1 })
                    .map { (side, step) -> side to frame(item, side, bounds, step) }
                    .filter { (_, frame) ->
                        frame in bounds && codes.none { it.overlaps(frame) }
                    }
            // In a crowd, two tags may touch before one covers a code.
            val choice =
                options.firstOrNull { (_, frame) -> frames.values.none { it.overlaps(frame) } }
                    ?: options.firstOrNull()
                    ?: (Side.BELOW to clamp(frame(item, Side.BELOW, bounds), bounds))
            next[item.id] = choice.first
            frames[item.id] = choice.second
        }
        sides = next
        return frames
    }

    private fun frame(item: Item, side: Side, bounds: Rect, step: Int = 0): Rect {
        val (box, size) = item.box to item.size
        val away = step * (size.height + GAP)
        val middle = box.center - Offset(size.width / 2, size.height / 2)
        val place =
            when (side) {
                Side.BELOW -> Offset(middle.x, box.bottom + GAP + away)
                Side.ABOVE -> Offset(middle.x, box.top - GAP - size.height - away)
                Side.RIGHT -> Offset(box.right + GAP, middle.y)
                Side.LEFT -> Offset(box.left - GAP - size.width, middle.y)
            }
        val frame = Rect(place, size)
        // Along the code, a tag may slide to stay on the screen.
        val isAlong = side == Side.BELOW || side == Side.ABOVE
        return if (isAlong) Rect(Offset(clampX(frame, bounds), place.y), size) else frame
    }

    private fun clampX(frame: Rect, bounds: Rect) =
        minOf(maxOf(frame.left, bounds.left), maxOf(bounds.left, bounds.right - frame.width))

    private fun clamp(frame: Rect, bounds: Rect): Rect {
        val lowest = maxOf(bounds.top, bounds.bottom - frame.height)
        val y = minOf(maxOf(frame.top, bounds.top), lowest)
        return Rect(Offset(clampX(frame, bounds), y), frame.size)
    }

    private operator fun Rect.contains(other: Rect) =
        other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

    companion object {
        const val MOST = 6
        const val GAP = 14f

        /** The items nearest to the middle, at most six. */
        fun nearest(items: List<Item>, middle: Offset): List<Item> =
            if (items.size <= MOST) items
            else items.sortedBy { (it.box.center - middle).getDistance() }.take(MOST)
    }
}
