package at.stefl.tally

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import at.stefl.tally.explain.Reading

/** The icons of the design: lines on a square of 20 by 20. */
object Icons {
    val link =
        icon(
            "M8.5 11.5l3-3M9 5.8l1.600-1.600a3.700 3.700 0 0 1 5.200 5.200L14.200 11M11 14.200l-1.600 1.600a3.700 3.700 0 0 1-5.200-5.200L5.800 9"
        )
    val payment =
        icon(
            "M2.500 6.500a2 2 0 0 1 2-2h11a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-11a2 2 0 0 1-2-2zM2.500 8.300h15M5.500 12.300h3"
        )
    val wifi =
        icon(
            "M2.500 8a11 11 0 0 1 15 0M5 11a7.300 7.300 0 0 1 10 0M7.500 13.800a3.700 3.700 0 0 1 5 0M10 16.500h.01"
        )
    val contact =
        icon(
            "M10 10a3.200 3.200 0 1 0 0-6.400 3.200 3.200 0 0 0 0 6.400zM3.800 17a6.200 6.200 0 0 1 12.400 0"
        )
    val product =
        icon("M3 4.500v11M6 4.500v11M8.800 4.500v11M12.400 4.500v11M14.400 4.500v11M17 4.500v11")
    val pack = icon("M3 6.500L10 3l7 3.500v7L10 17l-7-3.500zM3 6.500l7 3.500 7-3.500M10 10v7")
    val medicine =
        icon(
            "M4.300 10.300l6-6a3.800 3.800 0 0 1 5.400 5.400l-6 6a3.800 3.800 0 0 1-5.400-5.400zM7.300 7.300l5.400 5.400"
        )
    val prescription = icon("M5 3h10v14H5zM10 6.500v5M7.500 9h5M7.500 14h5")
    val pass =
        icon(
            "M10 3v14M10 3c1 1 1.200 2.500 1.200 4.500L17 11.500v1.500l-5.800-1.500v3l2 1.500v1L10 16.200 6.800 17v-1l2-1.500v-3L3 13v-1.500l5.800-4C8.800 5.500 9 4 10 3z"
        )
    val event = icon("M3 5h14v12H3zM3 8.500h14M6.500 3v3M13.500 3v3")
    val receipt =
        icon(
            "M5 3l1.700 1.200L8.300 3 10 4.200 11.700 3l1.600 1.200L15 3v14l-1.700-1.200L11.700 17 10 15.800 8.300 17l-1.600-1.200L5 17zM7.500 8h5M7.500 11h5"
        )
    val phone =
        icon(
            "M4 3.500h3l1.500 4-2 1.300a10 10 0 0 0 4.700 4.700l1.300-2 4 1.500v3a1.500 1.500 0 0 1-1.600 1.500A13.500 13.500 0 0 1 2.500 5.100 1.500 1.500 0 0 1 4 3.500z"
        )
    val message = icon("M3 4.500h14v9.500H9l-3.500 3v-3H3z")
    val mail = icon("M2.500 5h15v10.500h-15zM2.500 5.500l7.500 6 7.500-6")
    val place =
        icon(
            "M10 17.500s5.500-5 5.500-9.300a5.500 5.500 0 0 0-11 0c0 4.300 5.500 9.300 5.500 9.300zM10 10a1.900 1.900 0 1 0 0-3.800 1.900 1.900 0 0 0 0 3.800z"
        )
    val key =
        icon(
            "M7 16a3.800 3.800 0 1 0 0-7.600A3.800 3.800 0 0 0 7 16zM9.700 9.500L16.500 3M13.500 5.800l2.200 2.200"
        )
    val sim = icon("M5 3h6.500L15 6.500V17H5zM7.500 10h5v4.500h-5z")
    val home = icon("M3 9.500L10 3.500l7 6M5 8v8.500h10V8M8.500 16.500v-4.500h3v4.500")
    val text = icon("M4 5h12M4 9h12M4 13h7")
    val torch = icon("M11 2L5 11h4.500L8.500 18 15 8.500h-4.700z")
    val photo = icon("M3 4.500h14v11H3zM3 13l4-4 4 4 2.500-2.500L17 14M12.800 8.200h.01")
    val file = icon("M2.500 5h5l1.500 2h8.500v9h-15z")
    val clock = icon("M10 17a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM10 6v4l2.800 1.800")
    val list = icon("M7 5.500h10M7 10h10M7 14.500h10M3.500 5.500h.01M3.500 10h.01M3.500 14.500h.01")
    val pin = icon("M7 3h6l-.6 5 2.600 2.700H5L7.600 8zM10 10.700V17")
    val pinned = icon("M7 3h6l-.6 5 2.600 2.700H5L7.600 8zM10 10.700V17", isFilled = true)
    val copy = icon("M7 7h9.500v9.500H7zM13 7V3.500H3.500V13H7")
    val share = icon("M10 12.500V3M6.500 6L10 2.800 13.500 6M5.500 9H4v8h12V9h-1.500")
    val edit = icon("M4 16l.8-3.500L13 4.300a1.700 1.700 0 0 1 2.700 2.700L7.500 15.200z")
    val large =
        icon("M11.500 3.500h5v5M16.500 3.500l-5.500 5.500M8.500 16.500h-5v-5M3.500 16.500L9 11")
    val close = icon("M5 5l10 10M15 5L5 15")
    val back = icon("M16.500 10h-13M8.500 5l-5 5 5 5")
    val next = icon("M8 4.500l5.500 5.500L8 15.500")
    val delete =
        icon(
            "M3.500 5.500h13M8 5.500V3.500h4v2M5 5.500l.8 11.500h8.400L15 5.500M8.500 8.500v5.500M11.500 8.500v5.500"
        )
    val eye =
        icon(
            "M2 10s3-5 8-5 8 5 8 5-3 5-8 5-8-5-8-5zM10 12.300a2.300 2.300 0 1 0 0-4.600 2.300 2.300 0 0 0 0 4.600z"
        )
    val eyeOff = icon("M2 10s3-5 8-5 8 5 8 5-3 5-8 5-8-5-8-5zM4 16.500L16 3.500")
    val camera =
        icon(
            "M3 6.500h3L7.500 4.500h5L14 6.500h3v9H3zM10 13.500a2.700 2.700 0 1 0 0-5.400 2.700 2.700 0 0 0 0 5.400z"
        )
    val settings =
        icon(
            "M3 6h7M14 6h3M12 8a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM3 14h3M10 14h7M8 16a2 2 0 1 0 0-4 2 2 0 0 0 0 4z"
        )
    val search = icon("M9 14.500a5.500 5.500 0 1 0 0-11 5.500 5.500 0 0 0 0 11zM13 13l4 4")
    val plus = icon("M10 4v12M4 10h12")
    val minus = icon("M4 10h12")

    fun of(icon: Reading.Icon): ImageVector =
        when (icon) {
            Reading.Icon.LINK -> link
            Reading.Icon.PAYMENT -> payment
            Reading.Icon.WIFI -> wifi
            Reading.Icon.CONTACT -> contact
            Reading.Icon.PRODUCT -> product
            Reading.Icon.PACK -> pack
            Reading.Icon.MEDICINE -> medicine
            Reading.Icon.PRESCRIPTION -> prescription
            Reading.Icon.PASS -> pass
            Reading.Icon.EVENT -> event
            Reading.Icon.RECEIPT -> receipt
            Reading.Icon.PHONE -> phone
            Reading.Icon.MESSAGE -> message
            Reading.Icon.MAIL -> mail
            Reading.Icon.PLACE -> place
            Reading.Icon.KEY -> key
            Reading.Icon.SIM -> sim
            Reading.Icon.HOME -> home
            Reading.Icon.TEXT -> text
        }

    private fun icon(path: String, isFilled: Boolean = false): ImageVector =
        ImageVector.Builder("icon", 24.dp, 24.dp, 20f, 20f)
            .addPath(
                addPathNodes(path),
                fill = if (isFilled) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
