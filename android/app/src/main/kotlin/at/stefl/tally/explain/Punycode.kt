package at.stefl.tally.explain

/** Site names with other letters travel as "xn--…" (RFC 3492). */
object Punycode {
    fun decodeLabel(label: String): String {
        if (!label.startsWith("xn--")) return label
        // Invisible characters and signs that look like a dot or a slash stay in their code.
        val word = decode(label.drop(4))
        return word?.takeIf { it.isNotEmpty() && it.codePoints().allMatch(::isAllowed) } ?: label
    }

    fun encodeLabel(label: String): String =
        if (label.all { it.code < 128 }) label else "xn--" + encode(label.codePoints().toArray())

    private fun isAllowed(point: Int): Boolean =
        point == '-'.code ||
            Character.isLetterOrDigit(point) ||
            Character.getType(point).toByte() in
                setOf(Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK)

    private fun encode(points: IntArray): String = buildString {
        val basic = points.filter { it < 128 }
        basic.forEach { append(it.toChar()) }
        if (basic.isNotEmpty()) append('-')
        var n = 128
        var delta = 0L
        var bias = 72
        var done = basic.size
        while (done < points.size) {
            val next = points.filter { it >= n }.min()
            delta += (next - n).toLong() * (done + 1)
            n = next
            for (point in points) {
                if (point < n) delta++
                if (point != n) continue
                var rest = delta
                var k = 36
                while (true) {
                    val threshold = (k - bias).coerceIn(1, 26)
                    if (rest < threshold) break
                    append(digit(threshold + ((rest - threshold) % (36 - threshold)).toInt()))
                    rest = (rest - threshold) / (36 - threshold)
                    k += 36
                }
                append(digit(rest.toInt()))
                bias = adapt(delta, done + 1, done == basic.size)
                delta = 0
                done++
            }
            delta++
            n++
        }
    }

    private fun digit(value: Int): Char = if (value < 26) 'a' + value else '0' + (value - 26)

    private fun decode(input: String): String? {
        val output = mutableListOf<Int>()
        val dash = input.lastIndexOf('-')
        if (dash > 0) input.take(dash).mapTo(output) { it.code }
        var n = 128L
        var i = 0L
        var bias = 72
        var index = dash + 1
        while (index < input.length) {
            val start = i
            var weight = 1L
            var k = 36
            while (true) {
                val digit =
                    when (val char = input.getOrNull(index++)) {
                        null -> return null
                        in 'a'..'z' -> char - 'a'
                        in '0'..'9' -> char - '0' + 26
                        else -> return null
                    }
                i += digit * weight
                if (i > Int.MAX_VALUE) return null
                val threshold = (k - bias).coerceIn(1, 26)
                if (digit < threshold) break
                weight *= 36 - threshold
                if (weight > Int.MAX_VALUE) return null
                k += 36
            }
            val length = output.size + 1
            bias = adapt(i - start, length, start == 0L)
            n += i / length
            i %= length
            if (n > 0x10FFFF || n in 0xD800..0xDFFF) return null
            output.add(i.toInt(), n.toInt())
            i++
        }
        return output.joinToString("") { String(Character.toChars(it)) }
    }

    private fun adapt(change: Long, length: Int, isFirst: Boolean): Int {
        var delta = if (isFirst) change / 700 else change / 2
        delta += delta / length
        var k = 0
        while (delta > 455) {
            delta /= 35
            k += 36
        }
        return (k + 36 * delta / (delta + 38)).toInt()
    }
}
