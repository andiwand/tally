import Foundation

/// A person or a company: a vCard, or the shorter MECARD.
struct ContactCard: Equatable, Sendable {
    struct Address: Equatable, Sendable {
        var street = ""
        var city = ""
        var region = ""
        var postalCode = ""
        var country = ""

        var line: String {
            [street, [postalCode, city].filter { !$0.isEmpty }.joined(separator: " "), region, country]
                .filter { !$0.isEmpty }.joined(separator: ", ")
        }
    }

    var givenName = ""
    var familyName = ""
    var fullName = ""
    var organization = ""
    var phones: [String] = []
    var mails: [String] = []
    var websites: [String] = []
    var address: Address?

    /// The name, or the company when there is none.
    var title: String {
        if !fullName.isEmpty { return fullName }
        let name = [givenName, familyName].filter { !$0.isEmpty }.joined(separator: " ")
        return [name, organization, phones.first ?? "", mails.first ?? ""].first { !$0.isEmpty } ?? ""
    }

    init?(_ payload: String) {
        if let fields = Fields.read(payload, after: "MECARD:") {
            readMecard(fields)
        } else if payload.prefix(11).uppercased() == "BEGIN:VCARD" {
            readVCard(payload)
        } else {
            return nil
        }
        if title.isEmpty { return nil }
    }

    private mutating func readMecard(_ fields: [(name: String, value: String)]) {
        for (name, value) in fields where !value.isEmpty {
            switch name {
            case "N":
                let parts = value.split(separator: ",", maxSplits: 1)
                    .map { $0.trimmingCharacters(in: .whitespaces) }
                if parts.count == 2 {
                    (familyName, givenName) = (parts[0], parts[1])
                } else {
                    fullName = value
                }
            case "ORG": organization = value
            case "TEL": phones.append(value)
            case "EMAIL": mails.append(value)
            case "URL": websites.append(value)
            case "ADR": address = Address(street: value)
            default: break
            }
        }
    }

    private mutating func readVCard(_ payload: String) {
        // A long line goes on in the next one, after a space.
        var text = payload.replacingOccurrences(of: "\r\n", with: "\n")
            .replacingOccurrences(of: "\n ", with: "").replacingOccurrences(of: "\n\t", with: "")
        if text.uppercased().contains("QUOTED-PRINTABLE") {
            text = text.replacingOccurrences(of: "=\n", with: "")
        }
        for line in text.split(separator: "\n") {
            guard let colon = line.firstIndex(of: ":") else { continue }
            let head = line[..<colon].uppercased().split(separator: ";")
            // "item1.TEL" is TEL in a group.
            guard let name = head.first?.split(separator: ".").last else { continue }
            var raw = String(line[line.index(after: colon)...])
            if head.contains(where: { $0.hasSuffix("QUOTED-PRINTABLE") }) {
                raw = raw.replacing(/=([0-9A-Fa-f]{2})/) { "%" + $0.1 }.removingPercentEncoding ?? raw
            }
            let parts = Fields.split(raw, at: ";").map {
                Fields.unescape($0, newlines: true).trimmingCharacters(in: .whitespacesAndNewlines)
            }
            func part(_ index: Int) -> String { index < parts.count ? parts[index] : "" }
            let value = Fields.unescape(raw, newlines: true).trimmingCharacters(in: .whitespacesAndNewlines)
            guard parts.contains(where: { !$0.isEmpty }) else { continue }
            switch name {
            case "N": (familyName, givenName) = (part(0), part(1))
            case "FN": fullName = value
            case "ORG": organization = parts.filter { !$0.isEmpty }.joined(separator: ", ")
            case "TEL": phones.append(value.hasPrefix("tel:") ? String(value.dropFirst(4)) : value)
            case "EMAIL": mails.append(value)
            case "URL": websites.append(value)
            case "ADR":
                address = Address(
                    street: part(2), city: part(3), region: part(4), postalCode: part(5), country: part(6))
            default: break
            }
        }
    }
}
