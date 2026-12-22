package at.stefl.tally.explain

/**
 * What a code holds, without any words for people. The rules are in spec/kinds.md, and
 * spec/examples.json tests them.
 */
sealed interface Content {
    data class Link(val link: WebLink) : Content

    data class Transfer(val payment: Payment) : Content

    data class Network(val wifi: Wifi) : Content

    data class Contact(val card: ContactCard) : Content

    data class Product(val product: ProductNumber) : Content

    data class Pack(val pack: ProductPack) : Content

    data class Plan(val plan: MedicationPlan) : Content

    data class Recipe(val prescription: Prescription) : Content

    data class Pass(val pass: BoardingPass) : Content

    data class Date(val event: Event) : Content

    data class Bill(val receipt: Receipt) : Content

    data class Person(val reach: Reach) : Content

    data class Key(val key: OneTimeKey) : Content

    data class Sim(val sim: SimCode) : Content

    data class Setup(val setup: SetupCode) : Content

    data class Text(val text: PlainText) : Content

    /** Kept in Recent only when pinned. */
    val isPrivate: Boolean
        get() =
            when (this) {
                is Transfer,
                is Network,
                is Plan,
                is Recipe,
                is Pass,
                is Key,
                is Sim,
                is Setup -> true
                is Text -> text.isPrivate
                is Link,
                is Contact,
                is Product,
                is Pack,
                is Date,
                is Bill,
                is Person -> false
            }

    /**
     * What the names of the user and the count go by: the same product has the same key, whatever
     * code it is in and whatever its pack says. Null for what is private.
     */
    fun itemKey(code: Code): String? =
        when {
            isPrivate -> null
            this is Product -> product.gtin
            this is Pack -> pack.number ?: pack.pzn?.let { "PZN $it" } ?: code.payload
            else -> code.payload
        }

    companion object {
        /** The first kind that matches wins, in the order of spec/kinds.md. */
        fun of(code: Code): Content {
            val text = code.payload
            return ProductNumber.of(code)?.let(::Product)
                ?: ProductPack.of(code)?.let(::Pack)
                ?: WebLink.of(text)?.let(::Link)
                ?: Payment.of(text)?.let(::Transfer)
                ?: Wifi.of(text)?.let(::Network)
                ?: ContactCard.of(text)?.let(::Contact)
                ?: Event.of(text)?.let(::Date)
                ?: MedicationPlan.of(text)?.let(::Plan)
                ?: Prescription.of(text)?.let(::Recipe)
                ?: BoardingPass.of(text)?.let(::Pass)
                ?: Receipt.of(text)?.let(::Bill)
                ?: Reach.of(text)?.let(::Person)
                ?: OneTimeKey.of(text)?.let(::Key)
                ?: SimCode.of(text)?.let(::Sim)
                ?: SetupCode.of(text)?.let(::Setup)
                ?: Text(PlainText.of(text))
        }
    }
}

data class PlainText(
    /** On one line, without repeated spaces and hidden signs. */
    val line: String,
    /** Set when the text is an address for another app, such as "tel". */
    val scheme: String?,
    /** The country at the end of an international parcel number (UPU S10). */
    val parcelRegion: String?,
    val isPrivate: Boolean,
) {
    companion object {
        private val address = Regex("^([A-Za-z][A-Za-z0-9+.-]*):\\S")
        private val parcel = Regex("[A-Z]{2}([0-9]{8})([0-9])([A-Z]{2})")
        /** Characters that turn the direction of writing can make a text look like another. */
        private val turning = Regex("[\u061C\u200E\u200F\u202A-\u202E\u2066-\u2069]")

        fun of(payload: String): PlainText {
            val scheme = address.find(payload)?.groupValues?.get(1)?.lowercase()
            val firstLine = payload.lineSequence().firstOrNull { it.isNotEmpty() }?.trim()
            return PlainText(
                line =
                    payload
                        .replace(turning, "")
                        .map { if (it.isISOControl()) ' ' else it }
                        .joinToString("")
                        .split(Regex("\\s+"))
                        .filter { it.isNotEmpty() }
                        .joinToString(" "),
                scheme = scheme,
                parcelRegion = parcelRegion(payload),
                isPrivate =
                    scheme in Tables.privateSchemes ||
                        firstLine in Tables.privateFirstLines ||
                        Tables.privateStarts.any(payload::startsWith),
            )
        }

        private fun parcelRegion(payload: String): String? {
            val (number, digit, region) = parcel.matchEntire(payload)?.destructured ?: return null
            val weights = listOf(8, 6, 4, 2, 3, 5, 9, 7)
            val check =
                11 - number.toList().zip(weights).sumOf { (sign, by) -> (sign - '0') * by } % 11
            val right = if (check == 10) 0 else if (check == 11) 5 else check
            return region.takeIf { right.toString() == digit }
        }
    }
}
