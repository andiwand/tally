package at.stefl.tally.count

import at.stefl.tally.scan.SeenCode
import at.stefl.tally.scan.TagTracker

/**
 * Decides when a code in the live picture counts: when it comes into view. The camera loses codes
 * now and then, so one that comes back soon at the same place is still the same one.
 */
class CountGate {
    private class Known(val code: SeenCode, val lastSeen: Double)

    private val known = mutableMapOf<Int, Known>()

    /** The tags that count now. [time] is in seconds. */
    fun new(tags: List<TagTracker.Tag>, time: Double): List<TagTracker.Tag> {
        val present = tags.map { it.id }.toSet()
        known.entries.removeAll { (id, old) -> id !in present && time - old.lastSeen > MEMORY }
        val new = mutableListOf<TagTracker.Tag>()
        for (tag in tags) {
            if (tag.id !in known) {
                val lost =
                    known.entries.firstOrNull { (id, old) ->
                        val reach = maxOf(old.code.box.width, old.code.box.height) * 1.5f
                        id !in present &&
                            old.code.code == tag.code.code &&
                            (old.code.center - tag.code.center).getDistance() < reach
                    }
                if (lost != null) known.remove(lost.key) else new += tag
            }
            known[tag.id] = Known(tag.code, time)
        }
        return new
    }

    private companion object {
        /** How long a lost code is remembered, in seconds. */
        const val MEMORY = 1.5
    }
}
