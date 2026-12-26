package at.stefl.tally.scan

/**
 * Makes a grey picture black and white, each point compared with its surroundings.
 *
 * For bars, zxing-cpp takes one threshold for a whole line of the picture. A dark bottle beside the
 * label moves it so far that thin bars vanish.
 */
object LocalContrast {
    /** The surroundings reach this part of the shorter side: wider than a bar, not than a label. */
    private const val REACH = 20

    /** One byte for each point, line by line, in and out. */
    fun blackAndWhite(grey: ByteArray, width: Int, height: Int): ByteArray {
        val reach = maxOf(1, minOf(width, height) / REACH)
        val result = ByteArray(width * height)
        // The sum of each column over the lines in reach. It moves down with the line.
        val columns = IntArray(width)
        fun add(line: Int, sign: Int) {
            val start = line * width
            for (x in 0 until width) columns[x] += sign * (grey[start + x].toInt() and 0xFF)
        }
        for (y in 0 until minOf(reach, height)) add(y, 1)
        for (y in 0 until height) {
            if (y + reach < height) add(y + reach, 1)
            if (y - reach > 0) add(y - reach - 1, -1)
            val lines = minOf(height - 1, y + reach) - maxOf(0, y - reach) + 1
            var sum = 0
            for (x in 0 until minOf(reach, width)) sum += columns[x]
            for (x in 0 until width) {
                if (x + reach < width) sum += columns[x + reach]
                if (x - reach > 0) sum -= columns[x - reach - 1]
                val count = lines * (minOf(width - 1, x + reach) - maxOf(0, x - reach) + 1)
                val at = y * width + x
                if ((grey[at].toInt() and 0xFF) * count >= sum) result[at] = -1
            }
        }
        return result
    }
}
