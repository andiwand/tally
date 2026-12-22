import Foundation

/// What a code holds, without any words for people. The rules are in spec/kinds.md, and
/// spec/examples.json tests them.
enum Content: Equatable, Sendable {
    case link(WebLink)
    case payment(Payment)
    case wifi(Wifi)
    case contact(ContactCard)
    case product(ProductNumber)
    case pack(ProductPack)
    case plan(MedicationPlan)
    case prescription(Prescription)
    case pass(BoardingPass)
    case event(Event)
    case receipt(Receipt)
    case reach(Reach)
    case oneTimeKey(OneTimeKey)
    case sim(SimCode)
    case setup(SetupCode)
    case text(PlainText)

    init(_ code: Code) {
        if let product = ProductNumber(code) {
            self = .product(product)
        } else if let pack = ProductPack(code) {
            self = .pack(pack)
        } else if let link = WebLink(code.payload) {
            self = .link(link)
        } else if let payment = Payment(code.payload) {
            self = .payment(payment)
        } else if let wifi = Wifi(code.payload) {
            self = .wifi(wifi)
        } else if let contact = ContactCard(code.payload) {
            self = .contact(contact)
        } else if let event = Event(code.payload) {
            self = .event(event)
        } else if let plan = MedicationPlan(code.payload) {
            self = .plan(plan)
        } else if let prescription = Prescription(code.payload) {
            self = .prescription(prescription)
        } else if let pass = BoardingPass(code.payload) {
            self = .pass(pass)
        } else if let receipt = Receipt(code.payload) {
            self = .receipt(receipt)
        } else if let reach = Reach(code.payload) {
            self = .reach(reach)
        } else if let key = OneTimeKey(code.payload) {
            self = .oneTimeKey(key)
        } else if let sim = SimCode(code.payload) {
            self = .sim(sim)
        } else if let setup = SetupCode(code.payload) {
            self = .setup(setup)
        } else {
            self = .text(PlainText(code.payload))
        }
    }

    /// Kept in Recent only when pinned.
    var isPrivate: Bool {
        switch self {
        case .payment, .wifi, .plan, .prescription, .pass, .oneTimeKey, .sim, .setup: true
        case .text(let text): text.isPrivate
        case .link, .contact, .product, .pack, .event, .receipt, .reach: false
        }
    }

    /// What the names of the user and the count go by: the same product has the same key, whatever
    /// code it is in and whatever its pack says. Nil for what is private.
    func itemKey(_ code: Code) -> String? {
        if isPrivate { return nil }
        switch self {
        case .product(let product): return product.gtin
        case .pack(let pack): return pack.number ?? pack.pzn.map { "PZN " + $0 } ?? code.payload
        default: return code.payload
        }
    }
}

struct PlainText: Equatable, Sendable {
    /// On one line, without repeated spaces and hidden signs.
    var line: String
    /// Set when the text is an address for another app, such as "tel".
    var scheme: String?
    /// The country at the end of an international parcel number (UPU S10).
    var parcelRegion: String?
    var isPrivate: Bool

    init(_ payload: String) {
        // Characters that turn the direction of writing can make a text look like another.
        let visible = payload.unicodeScalars.filter { !$0.properties.isBidiControl }
            .map { $0.properties.generalCategory == .control ? " " : $0 }
        line = String(String.UnicodeScalarView(visible)).split(whereSeparator: \.isWhitespace).joined(separator: " ")
        if let match = payload.firstMatch(of: /^([A-Za-z][A-Za-z0-9+.\-]*):\S/) {
            scheme = match.1.lowercased()
        }
        let firstLine = payload.split(whereSeparator: \.isNewline).first
            .map { $0.trimmingCharacters(in: .whitespaces) }
        isPrivate =
            Tables.shared.privateSchemes.contains(scheme ?? "")
            || Tables.shared.privateFirstLines.contains(firstLine ?? "")
            || Tables.shared.privateStarts.contains { payload.hasPrefix($0) }
        parcelRegion = Self.parcelRegion(payload)
    }

    private static func parcelRegion(_ payload: String) -> String? {
        guard let match = payload.wholeMatch(of: /[A-Z]{2}([0-9]{8})([0-9])([A-Z]{2})/) else { return nil }
        let sum = zip(match.1.utf8, [8, 6, 4, 2, 3, 5, 9, 7]).reduce(0) { $0 + (Int($1.0) - 48) * $1.1 }
        let check = 11 - sum % 11
        let digit = check == 10 ? 0 : check == 11 ? 5 : check
        return String(digit) == match.2 ? String(match.3) : nil
    }
}
