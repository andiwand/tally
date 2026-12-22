package at.stefl.tally.explain

/** The words for a code: what its tag and its label say, and what can be done with it. */
data class Reading(
    val kind: String,
    val icon: Icon,
    /** The one line that matters. */
    val title: String,
    val note: String,
    val action: Action,
    val actionName: String,
    /** What "Copy" and "Share" hand over. */
    val copyText: String,
    /** The title for the tag: at most 22 characters. */
    val tag: String = title.cut(),
    val tagDetail: String? = null,
    val isUnusual: Boolean = false,
    val rows: List<Row> = emptyList(),
    val isPrivate: Boolean = false,
    /** The line in Recent that hides what is private. */
    val cover: String? = null,
    /** What a name of the user belongs to. Null when the code can have none. */
    val itemKey: String? = null,
    /** Its line in a count. Null when the code is private. */
    val countKey: String? = null,
) {
    /** [isSecret] is hidden until asked for. */
    data class Row(val name: String, val value: String, val isSecret: Boolean = false)

    enum class Icon {
        LINK,
        PAYMENT,
        WIFI,
        CONTACT,
        PRODUCT,
        PACK,
        MEDICINE,
        PRESCRIPTION,
        PASS,
        EVENT,
        RECEIPT,
        PHONE,
        MESSAGE,
        MAIL,
        PLACE,
        KEY,
        SIM,
        HOME,
        TEXT,
    }

    sealed interface Action {
        data class Open(val url: String) : Action

        data class Copy(val text: String) : Action

        data class Join(val wifi: Wifi) : Action

        data class Add(val card: ContactCard) : Action

        data class Search(val words: String) : Action

        data class AddToCalendar(val entries: List<CalendarEntry>) : Action

        /** For somebody else to scan. */
        data object ShowCode : Action
    }

    companion object {
        const val TAG_LENGTH = 22
        const val DETAIL_LENGTH = 18
    }
}
