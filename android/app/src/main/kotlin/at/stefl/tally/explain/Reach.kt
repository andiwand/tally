package at.stefl.tally.explain

import kotlin.math.abs

/** Somebody to call or write to, or a place to go to. */
sealed interface Reach {
    /** The address for the app that does it. Null when it must not be dialled. */
    val url: String?

    data class Call(val number: String) : Reach {
        override val url
            get() = if (isCommand(number)) null else "tel:" + plain(number)
    }

    data class Message(val number: String, val text: String) : Reach {
        override val url: String?
            get() {
                if (isCommand(number)) return null
                val body = if (text.isEmpty()) "" else "?body=" + text.percentEncoded()
                return "sms:" + plain(number) + body
            }
    }

    data class Mail(val address: String, val subject: String, val text: String) : Reach {
        override val url: String
            get() {
                val items =
                    listOf("subject" to subject, "body" to text)
                        .filter { it.second.isNotEmpty() }
                        .joinToString("&") { it.first + "=" + it.second.percentEncoded() }
                val to = address.percentEncoded("@.-_+!$'*~")
                return "mailto:$to" + if (items.isEmpty()) "" else "?$items"
            }
    }

    data class Place(val latitude: Double, val longitude: Double, val name: String) : Reach {
        val position
            get() = "$latitude,$longitude"

        override val url: String
            get() {
                val label = if (name.isEmpty()) "" else "(" + name.percentEncoded() + ")"
                return "geo:$position?q=$position$label"
            }
    }

    companion object {
        private val shape =
            Regex(
                "(tel|sms|smsto|mailto|geo):([^?]*)(?:\\?(.*))?",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
            )
        private val dialled = Regex("[+0-9*#][0-9*# ()./-]{1,30}")
        private val address = Regex("[^\\s@]+@[^\\s@]+")

        fun of(payload: String): Reach? {
            Fields.read(payload, "MATMSG:")?.let { fields ->
                fun value(name: String) = fields.firstOrNull { it.first == name }?.second ?: ""
                return mail(value("TO"), value("SUB"), value("BODY"))
            }
            val parts = shape.matchEntire(payload)?.groupValues ?: return null
            val body = decode(parts[2])
            val items = parts[3].split('&')
            fun item(name: String) =
                items
                    .firstOrNull { it.startsWith("$name=", ignoreCase = true) }
                    ?.let { decode(it.substringAfter('=')) } ?: ""
            return when (parts[1].lowercase()) {
                "tel" -> number(body)?.let(::Call)
                "sms",
                "smsto" -> {
                    // "SMSTO:number:text" is the older form.
                    val number = number(body.substringBefore(':')) ?: return null
                    Message(number, if (':' in body) body.substringAfter(':') else item("body"))
                }
                "mailto" -> mail(body, item("subject"), item("body"))
                else -> place(body, item("q"))
            }
        }

        /** "48.2,16.37;u=35?q=name" */
        private fun place(body: String, name: String): Place? {
            val numbers = body.substringBefore(';').split(',').mapNotNull { it.toDoubleOrNull() }
            if (numbers.size < 2 || abs(numbers[0]) > 90 || abs(numbers[1]) > 180) return null
            return if (numbers.any { it.isNaN() }) null else Place(numbers[0], numbers[1], name)
        }

        private fun mail(to: String, subject: String, text: String): Mail? =
            if (to.matches(address)) Mail(to, subject, text) else null

        /** The digits, with what people put between them. */
        private fun number(text: String): String? =
            text.substringBefore(';').trim().takeIf { it.matches(dialled) }

        private fun decode(text: String) = text.percentDecoded() ?: text

        private fun plain(number: String) = number.filter { it in "+0123456789" }

        /** A number with * or # can change settings of the phone or of its contract. */
        fun isCommand(number: String) = number.any { it in "*#" }

        /** Short numbers belong to paid services and to emergency calls. */
        fun isShort(number: String) = number.count { it.isDigit() } <= 6
    }
}
