package at.stefl.tally.explain

import at.stefl.tally.R
import at.stefl.tally.explain.Reading.Action
import at.stefl.tally.explain.Reading.Icon
import at.stefl.tally.explain.Reading.Row
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Finds the words for a code. */
class Explainer(private val words: Words) {
    /** [names] is what the user calls their products. */
    fun read(code: Code, cleansLinks: Boolean, names: Map<String, String>): Reading =
        read(code, cleansLinks, Content.of(code).itemKey(code)?.let(names::get))

    fun read(
        code: Code,
        cleansLinks: Boolean = true,
        name: String? = null,
        today: LocalDate = LocalDate.now(),
    ): Reading {
        val content = Content.of(code)
        val key = content.itemKey(code)
        val reading =
            when (content) {
                is Content.Link -> read(content.link, cleansLinks)
                is Content.Transfer -> read(content.payment)
                is Content.Network -> read(content.wifi)
                is Content.Contact -> read(content.card)
                is Content.Product -> read(content.product)
                is Content.Pack -> read(content.pack, code, name, today)
                is Content.Plan -> read(content.plan, today)
                is Content.Recipe -> read(content.prescription, code)
                is Content.Pass -> read(content.pass, today)
                is Content.Date -> read(content.event)
                is Content.Bill -> read(content.receipt)
                is Content.Person -> read(content.reach)
                is Content.Key -> read(content.key)
                is Content.Sim -> read(content.sim, code)
                is Content.Setup -> read(content.setup)
                is Content.Text -> read(content.text, code)
            }.copy(isPrivate = content.isPrivate, countKey = key)
        return when (content) {
            is Content.Pack -> reading.copy(itemKey = key)
            is Content.Product,
            is Content.Text ->
                if (name == null || key == null) reading.copy(itemKey = key)
                else named(reading, name, code).copy(itemKey = key)
            else -> reading
        }
    }

    /** The name comes first, and what stood there becomes a detail. */
    private fun named(reading: Reading, name: String, code: Code): Reading {
        val old = if (reading.title.endsWith("…")) code.payload else reading.title
        val others = reading.rows.filter { it.value != code.payload }
        return reading.copy(
            title = name,
            tag = name.cut(),
            rows = listOf(Row(reading.kind, old)) + others,
        )
    }

    /** A line of a count stands for the product, not for the one pack that was counted first. */
    fun lineTitle(code: Code, key: String): String =
        if (Content.of(code) is Content.Pack) key else read(code).title

    private fun text(id: Int, vararg values: Any) = words.text(id, *values)

    private fun List<Row>.allLines() = joinToString("\n") { it.name + ": " + it.value }

    private fun read(link: WebLink, clean: Boolean): Reading {
        val oddity = link.oddity
        val note =
            when {
                oddity is WebLink.Oddity.Lookalike -> {
                    val script = if (oddity.script == "Greek") R.string.greek else R.string.cyrillic
                    text(R.string.link_lookalike, oddity.letter, text(script), oddity.latin)
                }
                oddity is WebLink.Oddity.SignIn ->
                    text(R.string.link_sign_in, oddity.user, link.site)
                oddity is WebLink.Oddity.Number -> text(R.string.link_number)
                link.isShort -> text(R.string.link_short)
                link.prefix != null -> text(R.string.link_prefix, link.prefix, link.site)
                else -> text(R.string.link_plain)
            }
        val trackers =
            when {
                link.trackers == 0 -> text(R.string.trackers_none)
                clean -> text(R.string.trackers_left_out, link.trackers)
                else -> text(R.string.trackers_in_address, link.trackers)
            }
        val connection = if (link.isEncrypted) R.string.encrypted else R.string.not_encrypted
        val url = if (clean) link.cleanUrl else link.url
        // Some links on packs carry the same fields as the other codes for goods (GS1).
        val pack = ProductPack.of(Gs1.readUrl(link.url))
        val length = link.site.codePointCount(0, link.site.length)
        return Reading(
            kind = text(R.string.kind_link),
            icon = Icon.LINK,
            title = link.site,
            // The end of a site says whose it is, so a long one is cut at the front.
            tag =
                if (length <= Reading.TAG_LENGTH) link.site
                else {
                    val hidden = length - Reading.TAG_LENGTH + 1
                    "…" + link.site.substring(link.site.offsetByCodePoints(0, hidden))
                },
            note = note,
            isUnusual = oddity != null,
            rows =
                listOf(
                    Row(text(R.string.address), link.address(clean)),
                    Row(text(R.string.trackers), trackers),
                    Row(text(R.string.connection), text(connection)),
                ) + (pack?.let(::rows) ?: emptyList()),
            action = Action.Open(url),
            actionName = text(R.string.open_link),
            copyText = url,
        )
    }

    private fun read(payment: Payment): Reading {
        val amount = payment.amount?.let { words.money(it, payment.currency) }
        val name = payment.name.ifEmpty { payment.iban.take(4) + "…" }
        val unreadable = payment.unreadableAmount
        val isUnusual = !payment.isIbanValid || unreadable != null
        val copyText =
            listOf(payment.name, payment.groupedIban, amount ?: "", payment.reference)
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        return Reading(
            kind = text(R.string.kind_payment),
            icon = Icon.PAYMENT,
            title = amount ?: name,
            tag = (amount ?: text(R.string.kind_payment)).cut(),
            tagDetail = name.cut(Reading.DETAIL_LENGTH),
            note =
                when {
                    !payment.isIbanValid -> text(R.string.payment_wrong_iban)
                    unreadable != null -> text(R.string.payment_wrong_amount, unreadable)
                    amount == null -> text(R.string.payment_open_amount)
                    else -> text(R.string.payment_to, name)
                },
            isUnusual = isUnusual,
            rows =
                listOfNotNull(
                    // Otherwise the title or the sentence has the name.
                    if (isUnusual) Row(text(R.string.recipient), name) else null,
                    Row("IBAN", payment.groupedIban),
                    payment.reference
                        .takeIf { it.isNotEmpty() }
                        ?.let { Row(text(R.string.reference), it) },
                ),
            action = Action.Copy(copyText),
            actionName = text(R.string.copy_for_bank),
            copyText = copyText,
            cover = "$name · " + payment.iban.take(4) + " •••• " + payment.iban.takeLast(4),
        )
    }

    private fun read(wifi: Wifi): Reading {
        val password = wifi.password
        val copyText = password ?: wifi.name
        val copyName = if (password == null) R.string.copy_name else R.string.copy_password
        return Reading(
            kind = text(R.string.kind_wifi),
            icon = Icon.WIFI,
            title = wifi.name,
            note =
                text(
                    when {
                        wifi.needsUser -> R.string.wifi_needs_user
                        wifi.security == null -> R.string.wifi_open
                        else -> R.string.wifi_password
                    }
                ),
            rows =
                listOfNotNull(
                    password?.let { Row(text(R.string.password), it, isSecret = true) },
                    Row(text(R.string.security), wifi.security ?: text(R.string.no_password)),
                ),
            action = if (wifi.needsUser) Action.Copy(copyText) else Action.Join(wifi),
            actionName = text(if (wifi.needsUser) copyName else R.string.join_network),
            copyText = copyText,
            cover = if (password == null) wifi.name else text(R.string.wifi_cover, wifi.name),
        )
    }

    private fun read(card: ContactCard): Reading {
        val rows =
            listOf(
                    Row(text(R.string.company), card.organization),
                    Row(text(R.string.phone), card.phones.joinToString("\n")),
                    Row(text(R.string.mail), card.mails.joinToString("\n")),
                    Row(text(R.string.website), card.websites.joinToString("\n")),
                    Row(text(R.string.postal_address), card.address),
                )
                .filter { it.value.isNotEmpty() && it.value != card.title }
        return Reading(
            kind = text(R.string.kind_contact),
            icon = Icon.CONTACT,
            title = card.title,
            note = text(R.string.contact_note),
            rows = rows,
            action = Action.Add(card),
            actionName = text(R.string.add_to_contacts),
            copyText = (listOf(card.title) + rows.map { it.value }).joinToString("\n"),
        )
    }

    private fun read(product: ProductNumber): Reading {
        val note =
            when {
                !product.isValid -> R.string.product_wrong
                product.range == ProductNumber.Range.BOOK -> R.string.product_book
                product.range == ProductNumber.Range.MAGAZINE -> R.string.product_magazine
                product.range == ProductNumber.Range.COUPON -> R.string.product_coupon
                product.range == ProductNumber.Range.STORE -> R.string.product_store
                product.issuer == null -> R.string.product_right
                else -> R.string.product_right_issued
            }
        return Reading(
            kind = text(R.string.product_number),
            icon = Icon.PRODUCT,
            title = product.grouped,
            note = text(note),
            isUnusual = !product.isValid,
            rows =
                listOfNotNull(
                    product.issuer?.let { Row(text(R.string.issued_in), words.region(it)) },
                    Row(text(R.string.kind_of_code), product.symbologyName),
                ),
            action = Action.Search(product.digits),
            actionName = text(R.string.search_web),
            copyText = product.digits,
        )
    }

    private fun rows(pack: ProductPack): List<Row> {
        val until = if (pack.isBestBefore) R.string.best_before else R.string.expires
        return listOf(
                until to pack.expiry?.let(words::long),
                R.string.product_number to pack.number,
                R.string.medicine_number to pack.pzn,
                R.string.shipment_number to pack.shipment,
                R.string.batch to pack.batch,
                R.string.serial_number to pack.serial,
                R.string.made_on to pack.made?.let(words::long),
                R.string.weight to pack.weight?.let { words.number(it) + " kg" },
            )
            .mapNotNull { (name, value) -> value?.let { Row(text(name), it) } }
    }

    private fun read(pack: ProductPack, code: Code, name: String?, today: LocalDate): Reading {
        val number = pack.number ?: pack.pzn?.let { "PZN $it" } ?: pack.shipment ?: code.payload
        val kind =
            when {
                pack.pzn != null -> R.string.kind_medicine
                pack.shipment != null -> R.string.kind_shipment
                else -> R.string.kind_pack
            }
        val plain =
            Reading(
                kind = text(kind),
                icon = if (pack.pzn != null) Icon.MEDICINE else Icon.PACK,
                title = name ?: number,
                note = text(R.string.pack_note),
                rows = rows(pack),
                action = Action.Search(pack.pzn?.let { "PZN $it" } ?: number),
                actionName = text(R.string.search_web),
                copyText = code.payload.replace(Gs1.SEPARATOR, ' '),
            )
        val expiry = pack.expiry
        if (expiry == null) {
            if (pack.shipment == null) return plain
            return plain.copy(
                note = text(R.string.shipment_note),
                action = Action.Copy(number),
                actionName = text(R.string.copy_number),
            )
        }

        fun until(date: String) =
            text(if (pack.isBestBefore) R.string.best_before_date else R.string.expires_date, date)
        val left = today.until(expiry, ChronoUnit.DAYS).toInt()
        val isOver = left < 0
        // The code does not say what is in the pack, only its number.
        val entryTitle =
            text(
                if (pack.isBestBefore) R.string.best_before_what else R.string.expires_what,
                name ?: number,
            )
        val dated =
            plain.copy(
                title = until(words.long(expiry)),
                tag = until(words.date(expiry, "MMMy")).cut(),
                tagDetail = name?.cut(Reading.DETAIL_LENGTH),
                note =
                    text(if (isOver) R.string.that_was else R.string.that_is, words.distance(left)),
                isUnusual = isOver,
                rows =
                    listOfNotNull(name?.let { Row(text(R.string.name), it) }) + plain.rows.drop(1),
            )
        if (isOver) return dated
        return dated.copy(
            action = Action.AddToCalendar(listOf(CalendarEntry.expiry(expiry, entryTitle, today))),
            actionName = text(R.string.remind_me),
        )
    }

    private fun read(plan: MedicationPlan, today: LocalDate): Reading {
        val kind = text(R.string.kind_plan)
        val title = words.count(R.plurals.medicines, plan.medicines.size)
        val medicines =
            plan.medicines.map { medicine ->
                val times =
                    medicine.doses.entries.joinToString(", ") { nameOf(it.key) + " " + it.value }
                val value =
                    listOf(times.ifEmpty { medicine.freeDose }, medicine.hint, medicine.reason)
                Row(
                    (medicine.shownName + " " + medicine.strength).trim(),
                    value.filter { it.isNotEmpty() }.joinToString("\n").ifEmpty { "–" },
                )
            }
        val rows =
            medicines +
                listOf(
                        Row(text(R.string.plan_for), plan.person),
                        Row(text(R.string.printed_by), plan.issuer),
                        Row(text(R.string.printed_on), plan.printed?.let(words::long) ?: ""),
                    )
                    .filter { it.value.isNotEmpty() }
        val copyText = rows.map { it.copy(value = it.value.replace("\n", ", ")) }.allLines()
        val entries = MedicationPlan.Time.entries.mapNotNull { entry(it, plan, today) }
        return Reading(
            kind = kind,
            icon = Icon.MEDICINE,
            title = title,
            tag = kind.cut(),
            tagDetail = title,
            note =
                if (plan.pages > 1) text(R.string.plan_page, plan.page, plan.pages)
                else text(R.string.plan_note),
            rows = rows,
            action =
                if (entries.isEmpty()) Action.Copy(copyText) else Action.AddToCalendar(entries),
            actionName = text(if (entries.isEmpty()) R.string.copy_text else R.string.add_calendar),
            copyText = copyText,
            cover = text(R.string.hidden_private),
        )
    }

    private fun nameOf(time: MedicationPlan.Time) =
        text(
            when (time) {
                MedicationPlan.Time.MORNING -> R.string.morning
                MedicationPlan.Time.NOON -> R.string.noon
                MedicationPlan.Time.EVENING -> R.string.evening
                MedicationPlan.Time.NIGHT -> R.string.night
            }
        )

    /** What to take at one time of the day, every day. */
    private fun entry(
        time: MedicationPlan.Time,
        plan: MedicationPlan,
        today: LocalDate,
    ): CalendarEntry? {
        val lines =
            plan.medicines.mapNotNull { medicine ->
                medicine.doses[time]?.let { it + " × " + medicine.shownName }
            }
        if (lines.isEmpty()) return null
        val start = today.atTime(time.hour, 0).atZone(ZoneId.systemDefault()).toInstant()
        return CalendarEntry(
            title = text(R.string.medicine_at, nameOf(time)),
            start = start,
            end = start + Duration.ofMinutes(15),
            notes = lines.joinToString("\n"),
            repeatsDaily = true,
            label = nameOf(time),
        )
    }

    private fun read(prescription: Prescription, code: Code) =
        Reading(
            kind = text(R.string.kind_prescription),
            icon = Icon.PRESCRIPTION,
            title = words.count(R.plurals.prescriptions, prescription.count),
            note = text(R.string.prescription_note),
            action = Action.ShowCode,
            actionName = text(R.string.show_large),
            copyText = code.payload,
            cover = text(R.string.hidden_private),
        )

    private fun read(pass: BoardingPass, today: LocalDate): Reading {
        val first = pass.flights.first()
        val route = (listOf(first.from) + pass.flights.map { it.to }).joinToString(" → ")
        val rows = mutableListOf<Row>()
        val entries = mutableListOf<CalendarEntry>()
        for (flight in pass.flights) {
            val way = flight.from + " → " + flight.to
            val seat = if (flight.seat.isEmpty()) null else text(R.string.seat, flight.seat)
            val day = flight.day(today)
            rows +=
                Row(
                    flight.number,
                    listOfNotNull(way, day?.let(words::medium), seat).joinToString(", "),
                )
            val start = day?.atStartOfDay(ZoneId.systemDefault())?.toInstant() ?: continue
            entries +=
                CalendarEntry(
                    flight.number + ", " + way,
                    start,
                    start,
                    isAllDay = true,
                    notes = seat ?: "",
                )
        }
        rows += Row(text(R.string.passenger), pass.passenger)
        if (first.booking.isNotEmpty()) {
            rows += Row(text(R.string.booking_code), first.booking, isSecret = true)
        }
        val copyText = rows.allLines()
        return Reading(
            kind = text(R.string.kind_pass),
            icon = Icon.PASS,
            title = route,
            tagDetail = first.number.cut(Reading.DETAIL_LENGTH),
            note = text(R.string.pass_note),
            rows = rows,
            action =
                if (entries.isEmpty()) Action.Copy(copyText) else Action.AddToCalendar(entries),
            actionName = text(if (entries.isEmpty()) R.string.copy_text else R.string.add_calendar),
            copyText = copyText,
            cover = first.number + " · " + route,
        )
    }

    private fun read(event: Event): Reading {
        val kind = text(R.string.kind_event)
        val title = event.title.ifEmpty { kind }.cut(60)
        val here = ZoneId.systemDefault()
        val start = event.start.instant
        val isAllDay = event.start.time == null
        fun shown(time: java.time.Instant) =
            if (isAllDay) words.long(time.atZone(here).toLocalDate()) else words.long(time)
        val zone = event.start.zone
        val isElsewhere = zone != null && zone.rules.getOffset(start) != here.rules.getOffset(start)
        val repeats = if (event.repeats) text(R.string.repeats_yes) else ""
        val rows =
            listOf(
                    Row(text(R.string.start), shown(start)),
                    Row(
                        text(R.string.time_zone),
                        if (isElsewhere) text(R.string.time_zone_here) else "",
                    ),
                    Row(text(R.string.end), event.end?.takeIf { it != start }?.let(::shown) ?: ""),
                    Row(text(R.string.place), event.place),
                    Row(text(R.string.notes), event.notes),
                    Row(text(R.string.repeats), repeats),
                )
                .filter { it.value.isNotEmpty() }
        val entry =
            CalendarEntry(
                title = title,
                start = start,
                // The form needs an end.
                end = event.end ?: if (isAllDay) start else start + Duration.ofHours(1),
                isAllDay = isAllDay,
                zone = zone,
                place = event.place,
                notes = event.notes,
            )
        return Reading(
            kind = kind,
            icon = Icon.EVENT,
            title = title,
            tagDetail = words.date(start.atZone(here).toLocalDate(), "dMMM"),
            note = text(R.string.event_note),
            rows = rows,
            action = Action.AddToCalendar(listOf(entry)),
            actionName = text(R.string.add_calendar),
            copyText = title + "\n" + rows.allLines(),
        )
    }

    private fun read(receipt: Receipt): Reading {
        val kind = text(R.string.kind_receipt)
        val title = words.money(receipt.total, "EUR")
        val rows =
            listOfNotNull(
                receipt.time?.let { Row(text(R.string.date), words.long(it)) },
                Row(text(R.string.receipt_number), receipt.number),
                Row(text(R.string.cash_register), receipt.register),
            )
        val copyText = title + "\n" + rows.allLines()
        return Reading(
            kind = kind,
            icon = Icon.RECEIPT,
            title = title,
            tagDetail = kind,
            note = text(R.string.receipt_note, words.region(receipt.region)),
            rows = rows,
            action = Action.Copy(copyText),
            actionName = text(R.string.copy_text),
            copyText = copyText,
        )
    }

    private fun read(reach: Reach): Reading {
        fun reading(kind: Int, icon: Icon, title: String, note: Int, open: Int) =
            Reading(
                kind = text(kind),
                icon = icon,
                title = title,
                note = text(note),
                action = Action.Open(reach.url ?: ""),
                actionName = text(open),
                copyText = title,
            )
        return when (reach) {
            is Reach.Call ->
                reading(
                        R.string.kind_phone,
                        Icon.PHONE,
                        reach.number,
                        R.string.phone_note,
                        R.string.call,
                    )
                    .checked(reach.number, reach.url)
            is Reach.Message ->
                reading(
                        R.string.kind_message,
                        Icon.MESSAGE,
                        reach.number,
                        R.string.message_note,
                        R.string.write_message,
                    )
                    .copy(
                        rows = filled(R.string.kind_message to reach.text),
                        copyText = (reach.number + "\n" + reach.text).trim(),
                    )
                    .checked(reach.number, reach.url)
            is Reach.Mail ->
                reading(
                        R.string.mail,
                        Icon.MAIL,
                        reach.address,
                        R.string.mail_note,
                        R.string.write_mail,
                    )
                    .copy(
                        rows =
                            filled(
                                R.string.subject to reach.subject,
                                R.string.kind_message to reach.text,
                            )
                    )
            is Reach.Place -> {
                val position = reach.position.replace(",", ", ")
                reading(
                        R.string.place,
                        Icon.PLACE,
                        reach.name.ifEmpty { position },
                        R.string.place_note,
                        R.string.open_maps,
                    )
                    .copy(
                        rows =
                            if (reach.name.isEmpty()) emptyList()
                            else filled(R.string.position to position),
                        copyText = position,
                    )
            }
        }
    }

    private fun filled(vararg rows: Pair<Int, String>) =
        rows.filter { it.second.isNotEmpty() }.map { Row(text(it.first), it.second) }

    /** Numbers that change settings or cost more are pointed out. */
    private fun Reading.checked(number: String, url: String?): Reading {
        val isCommand = Reach.isCommand(number)
        if (!isCommand && !Reach.isShort(number)) return this
        val pointed =
            copy(
                note = text(if (isCommand) R.string.phone_command else R.string.phone_short),
                isUnusual = true,
            )
        return if (url != null) pointed
        else pointed.copy(action = Action.Copy(copyText), actionName = text(R.string.copy_number))
    }

    private fun read(key: OneTimeKey): Reading {
        val kind = text(R.string.kind_key)
        val title = key.issuer.ifEmpty { key.account }.ifEmpty { kind }
        return Reading(
            kind = kind,
            icon = Icon.KEY,
            title = title,
            tagDetail = kind,
            note = text(R.string.key_note),
            rows =
                filled(R.string.account to if (key.account == title) "" else key.account) +
                    Row(text(R.string.key), key.secret, isSecret = true),
            action = Action.Open(key.url),
            actionName = text(R.string.add_password_app),
            copyText = key.secret,
            cover = title,
        )
    }

    private fun read(sim: SimCode, code: Code) =
        Reading(
            kind = "eSIM",
            icon = Icon.SIM,
            title = text(R.string.sim_title),
            tag = "eSIM",
            note = text(R.string.sim_note),
            rows =
                filled(R.string.address to sim.address) +
                    filled(R.string.activation_code to sim.activation).map {
                        it.copy(isSecret = true)
                    },
            action = Action.Copy(code.payload),
            actionName = text(R.string.copy_code),
            copyText = code.payload,
            cover = sim.address,
        )

    private fun read(setup: SetupCode): Reading {
        val kind = text(R.string.kind_setup)
        return Reading(
            kind = kind,
            icon = Icon.HOME,
            title = text(R.string.setup_title),
            tag = kind.cut(),
            tagDetail = setup.standard,
            note = text(R.string.setup_note),
            rows =
                listOf(
                    Row(text(R.string.setup_code), setup.number, isSecret = true),
                    Row(text(R.string.setup_standard), setup.standard),
                ),
            action = Action.Copy(setup.number),
            actionName = text(R.string.setup_copy),
            copyText = setup.number,
            cover = setup.standard,
        )
    }

    private fun read(plain: PlainText, code: Code): Reading {
        val region = plain.parcelRegion
        val isCut = plain.line.length > 60 || plain.line != code.payload
        return Reading(
            kind = text(R.string.kind_text),
            icon = Icon.TEXT,
            title = plain.line.cut(60),
            tag = plain.line.cut(),
            note =
                when {
                    region != null -> text(R.string.text_parcel, region, words.region(region))
                    plain.scheme != null -> text(R.string.text_scheme, plain.scheme)
                    else -> text(R.string.text_plain)
                },
            rows =
                listOfNotNull(
                    if (isCut) Row(text(R.string.all_of_it), code.payload) else null,
                    if (code.symbology == Symbology.QR) null
                    else Row(text(R.string.kind_of_code), code.symbology.label),
                ),
            action = Action.Copy(code.payload),
            actionName = text(R.string.copy_text),
            copyText = code.payload,
            cover = if (plain.isPrivate) text(R.string.hidden_private) else null,
        )
    }
}
