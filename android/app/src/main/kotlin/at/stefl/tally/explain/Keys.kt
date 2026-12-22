package at.stefl.tally.explain

import java.math.BigInteger

/** The key of a one-time password, for the second step of a sign-in. */
data class OneTimeKey(
    val issuer: String,
    val account: String,
    val secret: String,
    val url: String,
) {
    companion object {
        private val shape = Regex("otpauth://(?:totp|hotp)/([^?]*)\\?(.+)", RegexOption.IGNORE_CASE)

        fun of(payload: String): OneTimeKey? {
            val parts = shape.matchEntire(payload)?.groupValues ?: return null
            fun item(name: String) =
                parts[2]
                    .split('&')
                    .firstOrNull { it.startsWith("$name=", ignoreCase = true) }
                    ?.substringAfter('=')
                    ?.let { it.percentDecoded() ?: it }
            val secret = item("secret")
            if (secret.isNullOrEmpty()) return null
            val label = parts[1].percentDecoded() ?: parts[1]
            return OneTimeKey(
                issuer = item("issuer") ?: label.substringBefore(':', "").trim(),
                account = label.substringAfter(':').trim(),
                secret = secret,
                url = payload,
            )
        }
    }
}

/** The code that puts a phone contract on an eSIM: "LPA:1$address$activation code". */
data class SimCode(val address: String, val activation: String) {
    companion object {
        fun of(payload: String): SimCode? {
            val parts = payload.split('$')
            if (parts.size < 3 || parts[0].uppercase() != "LPA:1" || parts[1].isEmpty()) return null
            return SimCode(parts[1], parts[2])
        }
    }
}

/**
 * The code on a smart home device that adds it to a home: Matter ("MT:…") or HomeKit ("X-HM://…").
 * Both hold a number that is also printed on the device; [number] has it in the same groups.
 */
data class SetupCode(val standard: String, val number: String) {
    companion object {
        private const val LETTERS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-."
        private val matter = Regex("MT:([0-9A-Z.-]{19,})")
        private val homeKit = Regex("X-HM://([0-9A-Z]{9})[0-9A-Z]{4,}")

        fun of(payload: String): SetupCode? =
            matter.matchEntire(payload)?.let { ofMatter(it.groupValues[1]) }
                ?: homeKit.matchEntire(payload)?.let { ofHomeKit(it.groupValues[1]) }

        /** Five signs hold three bytes. The bits are counted from the end of each byte. */
        private fun ofMatter(text: String): SetupCode? {
            var bits = BigInteger.ZERO
            for ((index, part) in text.take(19).chunked(5).withIndex()) {
                val value =
                    part.reversed().fold(0L) { sum, sign -> sum * 38 + LETTERS.indexOf(sign) }
                if (value >= 1L shl (if (part.length == 5) 24 else 16)) return null
                bits = bits.or(BigInteger.valueOf(value).shiftLeft(index * 24))
            }
            fun field(start: Int, length: Int) =
                bits.shiftRight(start).toLong() and ((1L shl length) - 1)
            val (vendor, product) = field(3, 16) to field(19, 16)
            val isPlain = field(35, 2) == 0L
            val short = field(45, 12) shr 8
            val pin = field(57, 27)
            if (field(0, 3) != 0L || pin !in 1..99_999_998) return null
            // The number for typing (Matter Core Specification 5.1.4).
            val digits =
                ((short shr 2) or (if (isPlain) 0 else 4)).toString() +
                    ((short and 3 shl 14) or (pin and 0x3FFF)).padded(5) +
                    (pin shr 14).padded(4) +
                    if (isPlain) "" else vendor.padded(5) + product.padded(5)
            val number = digits + verhoeff(digits)
            val groups = listOf(number.take(4), number.substring(4, 7), number.substring(7, 11))
            return SetupCode("Matter", (groups + number.drop(11).chunked(5)).joinToString("-"))
        }

        private fun ofHomeKit(text: String): SetupCode? {
            val pin = text.toLong(36) and ((1L shl 27) - 1)
            if (pin !in 1..99_999_998) return null
            val number = pin.padded(8)
            val groups = listOf(number.take(3), number.substring(3, 5), number.drop(5))
            return SetupCode("HomeKit", groups.joinToString("-"))
        }

        private fun Long.padded(length: Int) = toString().padStart(length, '0')

        /** The check digit after Verhoeff, worked out in the group of turns of a pentagon. */
        private fun verhoeff(digits: String): Int {
            fun turn(a: Int, b: Int) =
                when {
                    a < 5 && b < 5 -> (a + b) % 5
                    a < 5 -> (a + b - 5) % 5 + 5
                    b < 5 -> (a - 5 - b + 5) % 5 + 5
                    else -> (a - b + 5) % 5
                }
            val shuffle = listOf(1, 5, 7, 6, 2, 8, 3, 0, 9, 4)
            var sum = 0
            for ((index, digit) in digits.reversed().withIndex()) {
                var value = digit - '0'
                repeat((index + 1) % 8) { value = shuffle[value] }
                sum = turn(sum, value)
            }
            return if (sum in 1..4) 5 - sum else sum
        }
    }
}
