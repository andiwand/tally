import Foundation

/// The words for a code: what its tag and its label say, and what can be done with it.
struct Reading: Equatable, Sendable {
    struct Row: Equatable, Sendable {
        var name: String
        var value: String
        /// Hidden until asked for.
        var isSecret = false
    }

    enum Action: Equatable, Sendable {
        case open(URL)
        case copy(String)
        case join(Wifi)
        case add(ContactCard)
        case search(String)
        case addToCalendar([CalendarEntry])
        /// For somebody else to scan.
        case showCode
    }

    var kind: String
    var icon: String
    /// The one line that matters.
    var title: String
    /// The same for the tag: at most 22 characters.
    var tag: String
    var tagDetail: String?
    var note: String
    var isUnusual = false
    var rows: [Row] = []
    var action: Action
    var actionName: String
    /// What "Copy" and "Share" hand over.
    var copyText: String
    var isPrivate: Bool
    /// The line in Recent that hides what is private.
    var cover: String?
    /// What a name of the user belongs to. Nil when the code can have none.
    var itemKey: String?
    /// Its line in a count. Nil when the code is private.
    var countKey: String?

    static let tagLength = 22

    /// `name` is what the user calls the product.
    init(_ code: Code, cleansLinks: Bool = true, names: [String: String]) {
        self.init(code, cleansLinks: cleansLinks, name: Content(code).itemKey(code).flatMap { names[$0] })
    }

    init(_ code: Code, cleansLinks: Bool = true, name: String? = nil, today: Day = Day(.now)) {
        let content = Content(code)
        switch content {
        case .link(let link): self.init(link, clean: cleansLinks)
        case .payment(let payment): self.init(payment)
        case .wifi(let wifi): self.init(wifi)
        case .contact(let contact): self.init(contact)
        case .product(let product): self.init(product)
        case .pack(let pack): self.init(pack, code: code, name: name, today: today)
        case .plan(let plan): self.init(plan, today: today)
        case .prescription(let prescription): self.init(prescription, code: code)
        case .pass(let pass): self.init(pass, today: today)
        case .event(let event): self.init(event)
        case .receipt(let receipt): self.init(receipt, code: code)
        case .reach(let reach): self.init(reach)
        case .oneTimeKey(let key): self.init(key)
        case .sim(let sim): self.init(sim, code: code)
        case .setup(let setup): self.init(setup)
        case .text(let text): self.init(text, code: code)
        }
        countKey = content.itemKey(code)
        switch content {
        case .product, .text:
            itemKey = content.itemKey(code)
            if let name, itemKey != nil {
                rows.removeAll { $0.value == code.payload }
                rows.insert(Row(name: kind, value: title.hasSuffix("…") ? code.payload : title), at: 0)
                (title, tag) = (name, Self.cut(name))
            }
        case .pack: itemKey = content.itemKey(code)
        default: break
        }
    }

    init(_ link: WebLink, clean: Bool) {
        kind = String(localized: "Link")
        icon = "link"
        title = link.site
        // The end of a site says whose it is, so a long one is cut at the front.
        tag = link.site.count > Self.tagLength ? "…" + link.site.suffix(Self.tagLength - 1) : link.site
        switch link.oddity {
        case .lookalike(let letter, let latin, let script):
            let name = script == "Greek" ? String(localized: "Greek") : String(localized: "Cyrillic")
            note = String(
                localized: "The letter “\(letter)” here is \(name). It looks like the Latin “\(latin)”.")
            isUnusual = true
        case .signIn(let user):
            note = String(
                localized: "“\(user)” before the @ is only a sign-in name. The site is \(link.site).")
            isUnusual = true
        case .number:
            note = String(localized: "The address is a number instead of a name, so it doesn’t say whose it is.")
            isUnusual = true
        case nil:
            if link.isShort {
                note = String(localized: "A short link. It doesn’t say where it leads.")
            } else if let prefix = link.prefix {
                note = String(
                    localized: "It starts with “\(prefix)”, but that is only a prefix. The site is \(link.site).")
            } else {
                note = String(localized: "The whole address is on this site, with nothing unusual in it.")
            }
        }
        let trackers =
            switch (link.trackers, clean) {
            case (0, _): String(localized: "None")
            case (let count, true): String(localized: "\(count) left out")
            case (let count, false): String(localized: "\(count) in the address")
            }
        rows = [
            Row(name: String(localized: "Address"), value: link.address(clean: clean)),
            Row(name: String(localized: "Trackers"), value: trackers),
            Row(
                name: String(localized: "Connection"),
                value: link.isEncrypted
                    ? String(localized: "Encrypted") : String(localized: "Not encrypted")),
        ]
        // Some links on packs carry the same fields as the other codes for goods (GS1).
        if let pack = ProductPack(fields: Gs1.read(link.url)) { rows += pack.rows }
        let url = clean ? link.cleanURL : link.url
        action = .open(url)
        actionName = String(localized: "Open link")
        copyText = url.absoluteString
        isPrivate = false
    }

    init(_ payment: Payment) {
        let amount = payment.amount?.formatted(.currency(code: payment.currency))
        let name = payment.name.isEmpty ? String(payment.iban.prefix(4)) + "…" : payment.name
        kind = String(localized: "Payment")
        icon = "eurosign.circle"
        title = amount ?? name
        tag = Self.cut(amount ?? kind)
        tagDetail = Self.cut(name, to: 18)
        if !payment.isIbanValid {
            note = String(localized: "The check digits of the IBAN don’t match, so it has a mistake in it.")
            isUnusual = true
        } else if let text = payment.unreadableAmount {
            note = String(localized: "The amount can’t be read. The code says “\(text)”.")
            isUnusual = true
        } else if amount == nil {
            note = String(localized: "The code leaves the amount open. Nothing is paid here; your bank app does that.")
        } else {
            note = String(localized: "To \(name). Nothing is paid here; your bank app does that.")
        }
        // Otherwise the title or the sentence has the name.
        if isUnusual { rows.append(Row(name: String(localized: "Recipient"), value: name)) }
        rows.append(Row(name: "IBAN", value: payment.groupedIban))
        if !payment.reference.isEmpty {
            rows.append(Row(name: String(localized: "Reference"), value: payment.reference))
        }
        copyText = [payment.name, payment.groupedIban, amount ?? "", payment.reference]
            .filter { !$0.isEmpty }.joined(separator: "\n")
        action = .copy(copyText)
        actionName = String(localized: "Copy for my bank")
        isPrivate = true
        cover = "\(name) · \(payment.iban.prefix(4)) •••• \(payment.iban.suffix(4))"
    }

    init(_ wifi: Wifi) {
        kind = String(localized: "Wi-Fi")
        icon = "wifi"
        title = wifi.name
        tag = Self.cut(wifi.name)
        if wifi.needsUser {
            note = String(localized: "This network also asks for a user name. Join it in Settings.")
        } else if wifi.security == nil {
            note = String(localized: "A network without a password. Whoever runs it can see which sites you visit.")
        } else {
            note = String(localized: "A network with a password. Whoever runs it can see which sites you visit.")
        }
        if let password = wifi.password {
            rows.append(Row(name: String(localized: "Password"), value: password, isSecret: true))
        }
        rows.append(
            Row(name: String(localized: "Security"), value: wifi.security ?? String(localized: "No password")))
        copyText = wifi.password ?? wifi.name
        if wifi.needsUser {
            action = .copy(copyText)
            actionName =
                wifi.password == nil ? String(localized: "Copy name") : String(localized: "Copy password")
        } else {
            action = .join(wifi)
            actionName = String(localized: "Join network")
        }
        isPrivate = true
        cover =
            wifi.password == nil ? wifi.name : String(localized: "\(wifi.name) · password hidden")
    }

    init(_ contact: ContactCard) {
        kind = String(localized: "Contact")
        icon = "person"
        title = contact.title
        tag = Self.cut(contact.title)
        note = String(localized: "A new contact. Nothing is saved until you add it.")
        rows = [
            (String(localized: "Company"), [contact.organization]),
            (String(localized: "Phone"), contact.phones),
            (String(localized: "Mail"), contact.mails),
            (String(localized: "Website"), contact.websites),
            (String(localized: "Postal address"), [contact.address?.line ?? ""]),
        ].compactMap { name, values in
            let text = values.filter { !$0.isEmpty }.joined(separator: "\n")
            return text.isEmpty || text == contact.title ? nil : Row(name: name, value: text)
        }
        action = .add(contact)
        actionName = String(localized: "Add to contacts")
        copyText = ([title] + rows.map(\.value)).joined(separator: "\n")
        isPrivate = false
    }

    init(_ product: ProductNumber) {
        kind = String(localized: "Product number")
        icon = "barcode"
        title = product.grouped
        tag = product.grouped
        if !product.isValid {
            note = String(localized: "The check digit doesn’t match, so the number has a mistake in it.")
            isUnusual = true
        } else {
            switch product.range {
            case .book: note = String(localized: "The number of a book (ISBN).")
            case .magazine: note = String(localized: "The number of a newspaper or magazine (ISSN).")
            case .coupon: note = String(localized: "The number of a coupon or a deposit slip.")
            case .store: note = String(localized: "The shop gave this number itself. It means nothing elsewhere.")
            case .product:
                note =
                    product.issuer == nil
                    ? String(localized: "The check digit is right.")
                    : String(
                        localized:
                            "The check digit is right. Where the number was issued doesn’t say where the product was made."
                    )
            }
        }
        if let issuer = product.issuer {
            rows.append(
                Row(
                    name: String(localized: "Issued in"),
                    value: Locale.current.localizedString(forRegionCode: issuer) ?? issuer))
        }
        rows.append(Row(name: String(localized: "Kind of code"), value: product.symbologyName))
        action = .search(product.digits)
        actionName = String(localized: "Search the web")
        copyText = product.digits
        isPrivate = false
    }

    init(_ text: PlainText, code: Code) {
        kind = String(localized: "Text")
        icon = "text.alignleft"
        title = Self.cut(text.line, to: 60)
        tag = Self.cut(text.line)
        if let region = text.parcelRegion {
            let name = Locale.current.localizedString(forRegionCode: region) ?? region
            note = String(
                localized: "It has the shape of an international parcel number. Its ending \(region) stands for: \(name).")
        } else if let scheme = text.scheme {
            note = String(localized: "It may be meant for another app (“\(scheme)”). Here it is only shown.")
        } else {
            note = String(localized: "Plain text, nothing to open.")
        }
        if text.line.count > 60 || text.line != code.payload {
            rows.append(Row(name: String(localized: "All of it"), value: code.payload))
        }
        if code.symbology != .qr {
            rows.append(Row(name: String(localized: "Kind of code"), value: code.symbology.name))
        }
        action = .copy(code.payload)
        actionName = String(localized: "Copy text")
        copyText = code.payload
        isPrivate = text.isPrivate
        if text.isPrivate { cover = String(localized: "Hidden, because it can be private") }
    }

    static func cut(_ text: String, to length: Int = tagLength) -> String {
        text.count > length ? text.prefix(length - 1) + "…" : text
    }
}
