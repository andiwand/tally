package at.stefl.tally.scan

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI

/**
 * Keeps the tags still while the hand shakes: it follows each code from frame to frame, smooths its
 * corners, and holds a tag for a moment when the camera loses the code. Times are in seconds.
 */
class TagTracker(private val isSteady: Boolean = true) {
    data class Tag(val id: Int, val code: SeenCode, val lastSeen: Double)

    /** Bars can be misread once, but hardly twice in the same way, so they need a second frame. */
    val tags: List<Tag>
        get() = all.filter { it.id !in unsure }

    private var all = emptyList<Tag>()
    private val unsure = mutableSetOf<Int>()

    private val filters = mutableMapOf<Int, List<PointFilter>>()
    private var nextId = 0

    fun update(seen: List<SeenCode>, time: Double) {
        val next = all.toMutableList()
        val free = next.indices.toMutableSet()
        for (code in seen) {
            // Two jars can carry the same code: the nearest tag with this content is the same one.
            val match =
                free
                    .filter {
                        next[it].code.code == code.code &&
                            next[it].code.corners.size == code.corners.size
                    }
                    .minByOrNull { (next[it].code.center - code.center).getDistance() }
            if (match != null) {
                free.remove(match)
                unsure.remove(next[match].id)
                val points = filters.getValue(next[match].id)
                val calm = code.corners.mapIndexed { i, corner -> points[i].next(corner, time) }
                val corners = if (isSteady) calm else code.corners
                next[match] = next[match].copy(code = code.copy(corners = corners), lastSeen = time)
            } else {
                filters[nextId] = code.corners.map { PointFilter(it, time) }
                next += Tag(nextId, code, time)
                if (code.code.symbology.isLinear) unsure += nextId
                nextId++
            }
        }
        all = next
        expire(time)
    }

    /** Drops the tags whose codes are gone. */
    fun expire(time: Double) {
        all = all.filter { time - it.lastSeen <= HOLD }
        val ids = all.map { it.id }.toSet()
        filters.keys.retainAll(ids)
        unsure.retainAll(ids)
    }

    companion object {
        /** How long a tag stays after its code was last seen. */
        const val HOLD = 0.35
    }
}

/**
 * The One Euro filter: strong smoothing while a point is nearly still, little while it moves, so a
 * tag neither trembles nor drags behind. https://gery.casiez.net/1euro/
 */
class PointFilter(private var value: Offset, private var time: Double) {
    private var speed = Offset.Zero

    fun next(raw: Offset, now: Double): Offset {
        val step = now - time
        if (step <= 0) return value
        speed += ((raw - value) / step.toFloat() - speed) * weight(1.0, step)
        val cutoff = MIN_CUTOFF + BETA * speed.getDistance()
        value += (raw - value) * weight(cutoff, step)
        time = now
        return value
    }

    private fun weight(cutoff: Double, step: Double): Float {
        val r = 2 * PI * cutoff * step
        return (r / (r + 1)).toFloat()
    }

    private companion object {
        /** Lower is calmer at rest. */
        const val MIN_CUTOFF = 1.2
        /** Higher follows a fast movement more closely. */
        const val BETA = 0.02
    }
}
