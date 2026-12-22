import Foundation

/// What a code holds, without any words for people. The rules are in spec/kinds.md, and
/// spec/examples.json tests them.
enum Content: Equatable, Sendable {
    case link(WebLink)
    case payment(Payment)
    case wifi(Wifi)
    case contact(ContactCard)
    case product(ProductNumber)
    case text(PlainText)

    init(_ code: Code) {
        if let product = ProductNumber(code) {
            self = .product(product)
        } else if let link = WebLink(code.payload) {
            self = .link(link)
        } else if let payment = Payment(code.payload) {
            self = .payment(payment)
        } else if let wifi = Wifi(code.payload) {
            self = .wifi(wifi)
        } else if let contact = ContactCard(code.payload) {
            self = .contact(contact)
        } else {
            self = .text(PlainText(code.payload))
        }
    }

    /// Kept in Recent only when pinned.
    var isPrivate: Bool {
        switch self {
        case .payment, .wifi: true
        case .text(let text): text.isPrivate
        case .link, .contact, .product: false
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
        line = String(String.UnicodeScalarView(payload.unicodeScalars.filter { !$0.properties.isBidiControl }))
            .split(whereSeparator: \.isWhitespace).joined(separator: " ")
        if let match = payload.firstMatch(of: /^([A-Za-z][A-Za-z0-9+.\-]*):\S/) {
            scheme = match.1.lowercased()
        }
        let firstLine = payload.split(whereSeparator: \.isNewline).first
            .map { $0.trimmingCharacters(in: .whitespaces) }
        isPrivate =
            Tables.shared.privateSchemes.contains(scheme ?? "")
            || Tables.shared.privateFirstLines.contains(firstLine ?? "")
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
