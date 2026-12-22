package at.stefl.tally.scan

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import at.stefl.tally.count.CountGate
import at.stefl.tally.count.CountStore

/** What the first screen shows: the live picture, a frozen one or a photo, and the open label. */
class ScanModel(private val counts: CountStore) {
    enum class Mode {
        SCAN,
        COUNT,
    }

    var mode by mutableStateOf(Mode.SCAN)
        private set

    /** The tags of the live or frozen picture. */
    var liveTags by mutableStateOf(emptyList<TagTracker.Tag>())
        private set

    var photo by mutableStateOf<Photo?>(null)
        private set

    /** For the store pictures: a photo stands in for the camera. */
    var isDemo = false

    var isFrozen by mutableStateOf(false)
        private set

    /** What the camera showed when the picture was frozen. */
    var frozenPicture by mutableStateOf<Bitmap?>(null)

    /** The tag whose label is open. */
    var selected by mutableStateOf<Int?>(null)

    var isLightOn by mutableStateOf(false)
    var hasLight by mutableStateOf(false)

    /** The size of the view that the tags belong to. */
    private var tagSize = Size.Zero
    private val tracker = TagTracker()
    private var gate = CountGate()

    /** The codes of a frame. */
    fun see(seen: List<SeenCode>) {
        if (isFrozen || photo != null) return
        tracker.update(seen, now())
        liveTags = tracker.tags
        if (mode == Mode.COUNT) gate.new(liveTags, now()).forEach { counts.add(it.code.code) }
    }

    fun change(to: Mode) {
        if (to == mode) return
        mode = to
        gate = CountGate()
        if (photo == null) unfreeze()
        countPhoto()
    }

    private fun countPhoto() {
        if (mode == Mode.COUNT) photo?.codes?.forEach { counts.add(it.code) }
    }

    /** The tags in a view of this size. */
    fun tags(size: Size): List<TagTracker.Tag> {
        if (!isFrozen) tagSize = size
        val photo = photo ?: return liveTags
        val image = photo.image ?: return emptyList()
        val frame = fit(Size(image.width.toFloat(), image.height.toFloat()), size, fills = isDemo)
        return photo.codes.mapIndexed { index, seen ->
            val corners =
                seen.corners.map {
                    frame.topLeft + Offset(it.x * frame.width, it.y * frame.height)
                }
            TagTracker.Tag(index, seen.copy(corners = corners), 0.0)
        }
    }

    /** False when the phone was turned after the picture was frozen. */
    fun isInPlace(size: Size) = photo != null || !isFrozen || size == tagSize

    fun freeze() {
        if (photo == null) isFrozen = true
    }

    fun open(id: Int) {
        freeze()
        selected = id
    }

    /** Back to the live picture, or to the photo when it has other codes to read. */
    fun close() {
        selected = null
        if (photo == null) unfreeze() else if (photo!!.codes.size < 2) photo = null
    }

    fun show(photo: Photo) {
        selected = null
        unfreeze()
        isLightOn = false
        this.photo = photo
        countPhoto()
    }

    /** One step back. False when the live picture is there already. */
    fun back(): Boolean {
        when {
            photo != null -> {
                photo = null
                selected = null
            }
            isFrozen -> close()
            else -> return false
        }
        return true
    }

    private fun unfreeze() {
        isFrozen = false
        frozenPicture = null
    }

    private fun now() = SystemClock.elapsedRealtime() / 1000.0

    companion object {
        fun fit(image: Size, view: Size, fills: Boolean = false): Rect {
            val (x, y) = view.width / image.width to view.height / image.height
            val scale = if (fills) maxOf(x, y) else minOf(x, y)
            val size = image * scale
            return Rect(
                Offset((view.width - size.width) / 2, (view.height - size.height) / 2),
                size,
            )
        }
    }
}
