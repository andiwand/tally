package at.stefl.tally.explain

/** A person or a company: a vCard, or the shorter MECARD. */
data class ContactCard(
    val givenName: String = "",
    val familyName: String = "",
    val fullName: String = "",
    val organization: String = "",
    val phones: List<String> = emptyList(),
    val mails: List<String> = emptyList(),
    val websites: List<String> = emptyList(),
    val address: String = "",
) {
    /** The name, or the company when there is none. */
    val title: String
        get() {
            val name = listOf(givenName, familyName).filter { it.isNotEmpty() }.joinToString(" ")
            return listOf(fullName, name, organization, phones.firstOrNull(), mails.firstOrNull())
                .firstOrNull { !it.isNullOrEmpty() } ?: ""
        }

    companion object {
        fun of(payload: String): ContactCard? {
            val mecard = Fields.read(payload, "MECARD:")
            val card =
                when {
                    mecard != null -> readMecard(mecard)
                    payload.startsWith("BEGIN:VCARD", ignoreCase = true) -> readVCard(payload)
                    else -> return null
                }
            return card.takeIf { it.title.isNotEmpty() }
        }

        private fun readMecard(fields: List<Pair<String, String>>): ContactCard =
            fields
                .filter { it.second.isNotEmpty() }
                .fold(ContactCard()) { card, (name, value) ->
                    when (name) {
                        "N" -> {
                            val parts = value.split(',', limit = 2).map { it.trim() }
                            if (parts.size < 2) card.copy(fullName = value)
                            else card.copy(familyName = parts[0], givenName = parts[1])
                        }
                        "ORG" -> card.copy(organization = value)
                        "TEL" -> card.copy(phones = card.phones + value)
                        "EMAIL" -> card.copy(mails = card.mails + value)
                        "URL" -> card.copy(websites = card.websites + value)
                        "ADR" -> card.copy(address = value)
                        else -> card
                    }
                }

        private fun readVCard(payload: String): ContactCard =
            ContentLine.read(payload).fold(ContactCard()) { card, line ->
                val parts = Fields.split(line.raw, ';').map { Fields.unescape(it, true).trim() }
                fun part(index: Int) = parts.getOrElse(index) { "" }
                val value = line.text
                when {
                    parts.all { it.isEmpty() } -> card
                    line.name == "N" -> card.copy(familyName = part(0), givenName = part(1))
                    line.name == "FN" -> card.copy(fullName = value)
                    line.name == "ORG" -> card.copy(organization = join(", ", parts))
                    line.name == "TEL" ->
                        card.copy(phones = card.phones + value.removePrefix("tel:"))
                    line.name == "EMAIL" -> card.copy(mails = card.mails + value)
                    line.name == "URL" -> card.copy(websites = card.websites + value)
                    line.name == "ADR" -> {
                        val city = join(" ", listOf(part(5), part(3)))
                        card.copy(address = join(", ", listOf(part(2), city, part(4), part(6))))
                    }
                    else -> card
                }
            }

        private fun join(separator: String, parts: List<String>): String =
            parts.filter { it.isNotEmpty() }.joinToString(separator)
    }
}
