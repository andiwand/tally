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
        for line in ContentLine.read(payload) {
            let parts = Fields.split(line.raw, at: ";").map {
                Fields.unescape($0, newlines: true).trimmingCharacters(in: .whitespacesAndNewlines)
            }
            func part(_ index: Int) -> String { index < parts.count ? parts[index] : "" }
            let value = line.text
            guard parts.contains(where: { !$0.isEmpty }) else { continue }
            switch line.name {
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
