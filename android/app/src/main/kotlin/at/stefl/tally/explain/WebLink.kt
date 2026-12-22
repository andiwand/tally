package at.stefl.tally.explain

import java.text.Normalizer

/** A web address, taken apart so that people see whose site it is. */
data class WebLink(
    /** As it is in the code, but written so that every browser reads it the same way. */
    val url: String,
    /** Without its trackers. */
    val cleanUrl: String,
    val trackers: Int,
    /** The whole name of the computer, with its real letters. */
    val host: String,
    /** The part of the host that somebody registered: it says whose site it is. */
    val site: String,
    /** What stands before the site, unless it is an everyday word such as "www". */
    val prefix: String?,
    val isEncrypted: Boolean,
    val isShort: Boolean,
    val oddity: Oddity?,
    /** What follows the host, with and without trackers. */
    private val rest: String,
    private val cleanRest: String,
) {
    sealed interface Oddity {
        /** A letter of another script that looks like a Latin one. */
        data class Lookalike(val letter: String, val latin: String, val script: String) : Oddity

        /** "bank.example@site.example": the part before the @ is not the site. */
        data class SignIn(val user: String) : Oddity

        /** A number instead of a name. */
        data object Number : Oddity
    }

    /** The address without "https://", as people read it. */
    fun address(clean: Boolean): String = host + (if (clean) cleanRest else rest)

    companion object {
        private val shape =
            Regex(
                """(https?)://([^/?#]*)([^?#]*)(?:\?([^#]*))?(?:#(.*))?""",
                RegexOption.IGNORE_CASE,
            )
        private val portAtEnd = Regex(":([0-9]{0,5})$")
        private val loosePercent = Regex("%(?![0-9A-Fa-f]{2})")
        /** Dots of other scripts, which browsers read as a dot. */
        private val otherDots = Regex("[\u3002\uFF0E\uFF61]")
        private const val NEVER_IN_A_HOST = "/\\?#@<>\"^|%{}\u0060 "

        fun of(payload: String): WebLink? {
            val text = payload.trim()
            if (text.any { it.isWhitespace() || it.isISOControl() }) return null
            val parts = shape.matchEntire(text)?.groups ?: return null
            val scheme = parts[1]!!.value.lowercase()
            val authority = parts[2]!!.value
            val signIn = authority.substringBeforeLast('@', "")
            val machine = authority.substringAfterLast('@')
            val port = if (machine.endsWith("]")) null else portAtEnd.find(machine)
            val raw = machine.dropLast(port?.value?.length ?: 0)
            val name =
                Normalizer.normalize(raw.percentDecoded() ?: raw, Normalizer.Form.NFKC)
                    .lowercase()
                    .replace(otherDots, ".")
                    .removeSuffix(".")
            if (name.any { it in NEVER_IN_A_HOST }) return null

            val written = name.split('.').filter { it.isNotEmpty() }
            if (written.isEmpty()) return null
            val labels = written.map(Punycode::decodeLabel)
            val isNumber =
                ':' in name || labels.all { it.all(Char::isDigit) || it.startsWith("0x") }
            val count = if (isNumber) labels.size else PublicSuffixes.siteLength(labels)
            val before = labels.dropLast(count).joinToString(".")
            val host = if (isNumber) name else labels.joinToString(".")
            val site = if (isNumber) name else labels.takeLast(count).joinToString(".")

            val portText = port?.groupValues?.get(1).let { if (it.isNullOrEmpty()) "" else ":$it" }
            val path = encode(parts[3]!!.value)
            val fragment = parts[5]?.let { "#" + encode(it.value) } ?: ""
            val items = parts[4]?.let { encode(it.value).split('&') }
            val kept = items?.filterNot(::isTracker)
            fun query(items: List<String>?) = items?.let { "?" + it.joinToString("&") } ?: ""
            val query = query(items)
            val cleanQuery = if (kept == items) query else query(kept?.ifEmpty { null })
            val start = buildString {
                append(scheme).append("://")
                if (signIn.isNotEmpty()) append(encode(signIn, "-._~!$&'()*+,;=:%")).append('@')
                append(
                    if (isNumber) name else written.joinToString(".") { Punycode.encodeLabel(it) }
                )
                append(portText).append(path)
            }
            val shownPath = portText + if (path == "/") "" else path
            val user = signIn.substringBefore(':')
            return WebLink(
                url = start + query + fragment,
                cleanUrl = start + cleanQuery + fragment,
                trackers = (items?.size ?: 0) - (kept?.size ?: 0),
                host = host,
                site = site,
                prefix =
                    before.takeUnless {
                        it.isEmpty() || it.length == 2 || it in Tables.everydayPrefixes
                    },
                isEncrypted = scheme == "https",
                isShort = site in Tables.shortLinks,
                oddity =
                    when {
                        user.isNotEmpty() -> Oddity.SignIn(user)
                        isNumber -> Oddity.Number
                        else -> labels.firstNotNullOfOrNull(::lookalike)
                    },
                rest = shownPath + query + fragment,
                cleanRest = shownPath + cleanQuery + fragment,
            )
        }

        private fun isTracker(item: String): Boolean {
            val name = item.substringBefore('=').lowercase()
            return name in Tables.trackerNames || Tables.trackerPrefixes.any(name::startsWith)
        }

        /** Signs that an address can't have are written as "%20"; the others stay as they are. */
        private fun encode(text: String, allowed: String = "-._~!$&'()*+,;=:@/?%[]"): String =
            text.replace(loosePercent, "%25").percentEncoded(allowed)

        /**
         * A word is an imitation when it mixes in Latin letters, or when every letter has a Latin
         * twin. An ordinary Russian or Greek word has neither.
         */
        private fun lookalike(label: String): Oddity? {
            val letters =
                label.codePoints().toArray().filter(Character::isLetter).map {
                    String(Character.toChars(it))
                }
            for (table in Tables.lookalikes) {
                val first = letters.firstOrNull { it in table.letters } ?: continue
                val mixes = letters.any { it.length == 1 && it[0] in 'a'..'z' }
                if (mixes || letters.all { it in table.letters }) {
                    return Oddity.Lookalike(first, table.letters.getValue(first), table.script)
                }
            }
            return null
        }
    }
}
