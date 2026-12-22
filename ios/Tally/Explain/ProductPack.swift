import Foundation

/// One pack of a product, with what is printed next to its code: medicine, food, and boxes on their
/// way to a shop. Read from GS1 codes, the German PPN code and the PZN bars.
struct ProductPack: Equatable, Sendable {
    /// With 14 digits (GTIN).
    var number: String?
    /// The German number of a medicine, with 8 digits.
    var pzn: String?
    /// The number of a parcel or a pallet, with 18 digits (SSCC).
    var shipment: String?
    var expiry: Day?
    /// "Best before", as on food that keeps, as opposed to "use by".
    var isBestBefore = false
    var made: Day?
    var batch: String?
    var serial: String?
    /// In kilograms.
    var weight: Decimal?

    init?(_ code: Code) {
        let text = code.payload
        switch code.symbology {
        case .code39: self.init(bars: text)
        case .dataMatrix where text.hasPrefix("[)>\u{1E}06\u{1D}"): self.init(ppn: text)
        case .gs1DataBar where text.count == 14: self.init(fields: ["01": text])
        case .dataMatrix, .code128, .gs1DataBar, .gs1DataBarExpanded, .qr:
            guard let fields = Gs1.read(text) else { return nil }
            // In a QR code, sixteen digits may be anything.
            if code.symbology == .qr, fields.count < 2 { return nil }
            self.init(fields: fields)
        default: return nil
        }
    }

    init?(fields: [String: String]) {
        if let digits = fields["01"] ?? fields["02"] {
            let full = String(repeating: "0", count: max(0, 14 - digits.count)) + digits
            guard full.count == 14, Gtin.isValid(full) else { return nil }
            number = full
            // Inside this range of numbers, GS1 Germany carries the PZN.
            if full.hasPrefix("04150") { pzn = Self.validPzn(full.dropFirst(5).prefix(8)) }
        } else if let digits = fields["00"] {
            guard Gtin.checks(digits) else { return nil }
            shipment = digits
        } else {
            return nil
        }
        if let national = fields["710"] { pzn = Self.validPzn(national) ?? pzn }
        for (name, bestBefore) in [("17", false), ("15", true)] where expiry == nil {
            guard let digits = fields[name] else { continue }
            guard let day = Day(digits: digits) else { return nil }
            expiry = day
            isBestBefore = bestBefore
        }
        made = (fields["11"] ?? fields["13"]).flatMap { Day(digits: $0) }
        batch = fields["10"]
        serial = fields["21"]
        for places in 0...5 {
            if let digits = fields["310\(places)"], let value = Decimal(string: digits) {
                weight = value / pow(10, places)
            }
        }
    }

    /// "[)>", then the fields between control characters: 9N the PPN, 8P the GTIN, D the expiry date.
    private init?(ppn text: String) {
        let parts = text.split { $0 == Gs1.separator || $0 == "\u{1E}" || $0 == "\u{04}" }.dropFirst(2)
        for part in parts {
            if part.hasPrefix("9N") {
                let ppn = part.dropFirst(2)
                guard Self.isValidPpn(ppn) else { return nil }
                if ppn.hasPrefix("11") { pzn = Self.validPzn(ppn.dropFirst(2).dropLast(2)) }
            } else if part.hasPrefix("8P"), Gtin.isValid(String(part.dropFirst(2))) {
                let digits = part.dropFirst(2)
                number = String(repeating: "0", count: 14 - digits.count) + digits
            } else if part.hasPrefix("16D") || part.hasPrefix("D") {
                expiry = Day(digits: part.drop { $0 != "D" }.dropFirst())
            } else if part.hasPrefix("1T") {
                batch = String(part.dropFirst(2))
            } else if part.hasPrefix("S") {
                serial = String(part.dropFirst())
            }
        }
        if pzn == nil, number == nil { return nil }
    }

    /// The bars on a German medicine: "-" and the PZN.
    private init?(bars text: String) {
        guard text.hasPrefix("-"), let pzn = Self.validPzn(text.dropFirst()) else { return nil }
        self.pzn = pzn
    }

    /// The last digit is the rest after dividing the weighted sum by 11.
    static func validPzn(_ digits: some StringProtocol) -> String? {
        let values = digits.utf8.map { Int($0) - 48 }
        guard values.count == 8, values.allSatisfy({ (0...9).contains($0) }) else { return nil }
        let sum = values.dropLast().enumerated().reduce(0) { $0 + ($1.offset + 1) * $1.element }
        return sum % 11 == values[7] ? String(digits) : nil
    }

    private static func isValidPpn(_ ppn: Substring) -> Bool {
        guard ppn.count > 4, ppn.utf8.allSatisfy({ $0 < 128 }), let check = Int(ppn.suffix(2)) else { return false }
        let sum = ppn.dropLast(2).utf8.enumerated().reduce(0) { $0 + ($1.offset + 2) * Int($1.element) }
        return sum % 97 == check
    }
}
