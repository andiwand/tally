package at.stefl.tally.explain

/**
 * The endings under which people register names, such as "co.uk" and "github.io":
 * spec/public-suffixes.txt, from https://publicsuffix.org.
 */
object PublicSuffixes {
    private val rules =
        Tables.resource("public-suffixes.txt")
            .lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("//") }
            .toHashSet()

    /**
     * How many labels at the end belong to the site: the ending and one more. The host itself when
     * it is only an ending.
     */
    fun siteLength(labels: List<String>): Int {
        // The longest rule wins, so the search starts with the whole host.
        for (start in labels.indices) {
            val name = labels.drop(start).joinToString(".")
            val length = labels.size - start
            // "!www.ck" is an exception to "*.ck": the name itself can be registered.
            if ("!$name" in rules) return length
            val parent = labels.drop(start + 1).joinToString(".")
            if (name in rules || (parent.isNotEmpty() && "*.$parent" in rules)) {
                return minOf(length + 1, labels.size)
            }
        }
        // An unknown ending has one label.
        return minOf(2, labels.size)
    }
}
