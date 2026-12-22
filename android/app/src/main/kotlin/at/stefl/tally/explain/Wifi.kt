package at.stefl.tally.explain

/** A Wi-Fi network: "WIFI:T:WPA;S:name;P:password;;". */
data class Wifi(
    val name: String,
    val password: String?,
    /** As the code names it, such as "WPA". Null for an open network. */
    val security: String?,
    val isHidden: Boolean,
) {
    /** Networks of companies ask for a user as well, which the app cannot fill in. */
    val needsUser: Boolean
        get() = security?.contains("EAP") == true

    companion object {
        fun of(payload: String): Wifi? {
            val fields = Fields.read(payload, "WIFI:") ?: return null
            fun value(name: String) =
                fields.firstOrNull { it.first == name }?.second?.takeIf { it.isNotEmpty() }
            val name = value("S") ?: return null
            val isOpen = value("T").equals("nopass", ignoreCase = true)
            val password = if (isOpen) null else value("P")
            val type = value("T")?.takeUnless { isOpen }?.uppercase()
            return Wifi(
                name,
                password,
                type ?: if (password == null) null else "WPA",
                value("H").equals("true", ignoreCase = true),
            )
        }
    }
}
