package at.stefl.tally.explain

/** What a scanner reads: the text in the code, and the kind of code it was in. */
data class Code(val payload: String, val symbology: Symbology) {
    companion object {
        /** As a camera reports it. ITF-14 is Interleaved 2 of 5 with a product number in it. */
        fun scanned(payload: String, symbology: Symbology): Code {
            val isProduct =
                symbology == Symbology.INTERLEAVED_2_OF_5 &&
                    payload.length == 14 &&
                    Gtin.isValid(payload)
            return Code(payload, if (isProduct) Symbology.ITF_14 else symbology)
        }
    }
}

/**
 * The kinds of codes. [id] is their name in files and in spec/examples.json; [label] is the name
 * people can search for, only ever a detail and never a title.
 */
enum class Symbology(val id: String, val label: String, val isLinear: Boolean = true) {
    QR("qr", "QR", false),
    MICRO_QR("microQR", "Micro QR", false),
    DATA_MATRIX("dataMatrix", "Data Matrix", false),
    AZTEC("aztec", "Aztec", false),
    PDF_417("pdf417", "PDF417"),
    MICRO_PDF_417("microPDF417", "MicroPDF417"),
    EAN_13("ean13", "EAN-13"),
    EAN_8("ean8", "EAN-8"),
    UPC_E("upce", "UPC-E"),
    ITF_14("itf14", "ITF-14"),
    INTERLEAVED_2_OF_5("interleaved2of5", "Interleaved 2 of 5"),
    CODE_128("code128", "Code 128"),
    CODE_39("code39", "Code 39"),
    CODE_93("code93", "Code 93"),
    CODABAR("codabar", "Codabar"),
    GS1_DATA_BAR("gs1DataBar", "GS1 DataBar"),
    GS1_DATA_BAR_EXPANDED("gs1DataBarExpanded", "GS1 DataBar Expanded");

    companion object {
        fun of(id: String): Symbology? = entries.firstOrNull { it.id == id }
    }
}
