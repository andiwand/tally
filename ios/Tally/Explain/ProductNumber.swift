import Foundation

/// The number under the bars of a product (GTIN). Only the codes made for products count: the same
/// digits in a QR code are text.
struct ProductNumber: Equatable, Sendable {
    enum Range: String, Sendable {
        /// Given by a national GS1 organisation, or unknown.
        case product
        /// Given by the shop itself, for scales and own goods.
        case store
        case book, magazine, coupon
    }

    /// The digits as printed.
    var digits: String
    /// In the groups in which they are printed.
    var grouped: String
    /// With 14 digits, the same for every code that holds this number.
    var gtin: String
    var symbologyName: String
    var isValid: Bool
    var range: Range
    /// The region whose GS1 organisation gave the number.
    var issuer: String?

    init?(_ code: Code) {
        let text = code.payload
        guard !text.isEmpty, text.utf8.allSatisfy({ (48...57).contains($0) }) else { return nil }
        /// The digits that the number has in its 13-digit form; its first three are the prefix.
        let full: String
        digits = text
        symbologyName = code.symbology.name
        switch (code.symbology, text.count) {
        case (.ean13, 13) where text.hasPrefix("0"):
            digits = String(text.dropFirst())
            grouped = Self.group(digits, [1, 5, 5, 1])
            symbologyName = "UPC-A"
            full = text
        case (.ean13, 13):
            grouped = Self.group(text, [1, 6, 6])
            full = text
        case (.ean8, 8):
            grouped = Self.group(text, [4, 4])
            full = text
        case (.upce, 8):
            grouped = Self.group(text, [1, 6, 1])
            full = "0" + Self.expand(text)
        case (.itf14, 14):
            grouped = text
            full = String(text.dropFirst())
        default: return nil
        }
        gtin =
            code.symbology == .itf14
            ? text : String(repeating: "0", count: 14 - full.count) + full
        isValid = Gtin.isValid(code.symbology == .itf14 ? text : full)

        let prefix = Int(full.prefix(3))!
        switch prefix {
        case 0...99 where code.symbology == .ean8, 20...29, 40...49, 200...299: range = .store
        case 50...59, 980...999: range = .coupon
        case 977: range = .magazine
        case 978, 979: range = .book
        default: range = .product
        }
        issuer =
            range == .product
            ? Tables.shared.issuers.first { ($0.from...$0.to).contains(prefix) }?.region : nil
    }

    private static func group(_ text: String, _ sizes: [Int]) -> String {
        var rest = Substring(text)
        return sizes.map { size in
            defer { rest = rest.dropFirst(size) }
            return String(rest.prefix(size))
        }.joined(separator: " ")
    }

    /// UPC-E leaves out zeros; its check digit belongs to the long form (UPC-A).
    static func expand(_ short: String) -> String {
        let d = short.map(String.init)
        let middle =
            switch d[6] {
            case "0", "1", "2": d[1] + d[2] + d[6] + "0000" + d[3] + d[4] + d[5]
            case "3": d[1] + d[2] + d[3] + "00000" + d[4] + d[5]
            case "4": d[1] + d[2] + d[3] + d[4] + "00000" + d[5]
            default: d[1] + d[2] + d[3] + d[4] + d[5] + "0000" + d[6]
            }
        return d[0] + middle + d[7]
    }
}
