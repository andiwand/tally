import Foundation

/// The code on a smart home device that adds it to a home: Matter ("MT:…") or HomeKit ("X-HM://…").
/// Both hold a number that is also printed on the device; `number` has it in the same groups.
struct SetupCode: Equatable, Sendable {
    var standard: String
    var number: String

    init?(_ payload: String) {
        if let match = payload.wholeMatch(of: /MT:([0-9A-Z.\-]{19,})/) {
            self.init(matter: match.1)
        } else if let match = payload.wholeMatch(of: /X-HM:\/\/([0-9A-Z]{9})[0-9A-Z]{4,}/) {
            self.init(homeKit: match.1)
        } else {
            return nil
        }
    }

    /// Five signs hold three bytes. The bits are counted from the end of each byte.
    private init?(matter text: Substring) {
        let letters = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-.")
        let signs = text.prefix(19).map { letters.firstIndex(of: $0) ?? 0 }
        var bits: [Bool] = []
        for start in stride(from: 0, to: signs.count, by: 5) {
            let part = signs[start..<min(start + 5, signs.count)]
            let value = part.reversed().reduce(0) { $0 * 38 + $1 }
            let length = part.count == 5 ? 24 : 16
            guard value < 1 << length else { return nil }
            bits += (0..<length).map { value >> $0 & 1 == 1 }
        }
        func field(_ start: Int, _ length: Int) -> Int {
            (0..<length).reduce(0) { $0 + (bits[start + $1] ? 1 << $1 : 0) }
        }
        let (vendor, product) = (field(3, 16), field(19, 16))
        let isPlain = field(35, 2) == 0
        let short = field(45, 12) >> 8
        let pin = field(57, 27)
        guard field(0, 3) == 0, (1...99_999_998).contains(pin) else { return nil }
        // The number for typing (Matter Core Specification 5.1.4).
        var digits = String(short >> 2 | (isPlain ? 0 : 4))
        digits += Self.pad((short & 3) << 14 | pin & 0x3FFF, 5) + Self.pad(pin >> 14, 4)
        if !isPlain { digits += Self.pad(vendor, 5) + Self.pad(product, 5) }
        digits += String(Self.verhoeff(digits))
        standard = "Matter"
        number = Self.group(digits, isPlain ? [4, 3, 4] : [4, 3, 4, 5, 5])
    }

    private init?(homeKit text: Substring) {
        guard let value = Int(text, radix: 36) else { return nil }
        let pin = value & ((1 << 27) - 1)
        guard (1...99_999_998).contains(pin) else { return nil }
        standard = "HomeKit"
        number = Self.group(Self.pad(pin, 8), [3, 2, 3])
    }

    private static func pad(_ number: Int, _ length: Int) -> String {
        let text = String(number)
        return String(repeating: "0", count: max(0, length - text.count)) + text
    }

    private static func group(_ digits: String, _ lengths: [Int]) -> String {
        var rest = Substring(digits)
        return lengths.map { length in
            defer { rest = rest.dropFirst(length) }
            return String(rest.prefix(length))
        }.joined(separator: "-")
    }

    /// The check digit after Verhoeff, worked out in the group of turns of a pentagon.
    private static func verhoeff(_ digits: String) -> Int {
        func turn(_ a: Int, _ b: Int) -> Int {
            if a < 5 { return b < 5 ? (a + b) % 5 : (a + b - 5) % 5 + 5 }
            return b < 5 ? (a - b) % 5 + 5 : (a - b + 5) % 5
        }
        let shuffle = [1, 5, 7, 6, 2, 8, 3, 0, 9, 4]
        var sum = 0
        for (index, digit) in digits.utf8.reversed().enumerated() {
            let value = (0..<(index + 1) % 8).reduce(Int(digit) - 48) { value, _ in shuffle[value] }
            sum = turn(sum, value)
        }
        return (1...4).contains(sum) ? 5 - sum : sum
    }
}
