import Foundation

/// The fields of a GS1 code: a number says what follows, such as 17 for the expiry date. A field of
/// free length ends with a separator, which scanners report as the control character 29.
enum Gs1 {
    static let separator: Character = "\u{1D}"

    /// Nil unless the whole text consists of known fields.
    static func read(_ payload: String) -> [String: String]? {
        var rest = Substring(payload)
        // Some scanners put the kind of code in front, such as "]d2".
        if rest.hasPrefix("]") { rest = rest.dropFirst(3) }
        if rest.hasPrefix("(") { return readPrinted(rest) }
        var fields: [String: String] = [:]
        while !rest.isEmpty {
            if rest.first == separator {
                rest = rest.dropFirst()
                continue
            }
            guard let size = nameLength(rest) else { return nil }
            let name = String(rest.prefix(size))
            rest = rest.dropFirst(size)
            let value: Substring
            if let length = Tables.shared.gs1Lengths[String(name.prefix(2))] {
                value = rest.prefix(length)
                guard value.count == length, !value.contains(separator) else { return nil }
            } else {
                value = rest.prefix { $0 != separator }
                guard (1...90).contains(value.count) else { return nil }
            }
            rest = rest.dropFirst(value.count)
            // The same field twice is no GS1 code, unless it says the same.
            guard fields[name] == nil || fields[name] == String(value) else { return nil }
            fields[name] = String(value)
        }
        return fields.isEmpty ? nil : fields
    }

    /// The fields in a web address: "https://example.com/01/04012345678901/10/K7204?17=270331".
    static func read(_ url: URL) -> [String: String] {
        let parts = url.path().split(separator: "/").map(String.init)
        var fields: [String: String] = [:]
        guard let start = parts.firstIndex(of: "01"), start + 1 < parts.count else { return [:] }
        for index in stride(from: start, to: parts.count - 1, by: 2) {
            fields[parts[index]] = parts[index + 1].removingPercentEncoding
        }
        for item in URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? [] {
            if item.name.wholeMatch(of: /[0-9]{2,4}/) != nil { fields[item.name] = item.value }
        }
        return fields
    }

    /// As people print it: "(01)04012345678901(17)270331".
    private static func readPrinted(_ text: Substring) -> [String: String]? {
        guard text.wholeMatch(of: /(\([0-9]{2,4}\)[^()]+)+/) != nil else { return nil }
        let pairs = text.matches(of: /\(([0-9]{2,4})\)([^()]+)/).map { (String($0.1), String($0.2)) }
        return Dictionary(pairs) { first, _ in first }
    }

    /// The first two digits say how long the name of a field is.
    private static func nameLength(_ rest: Substring) -> Int? {
        guard let start = Int(rest.prefix(2)), rest.prefix(2).allSatisfy(\.isNumber) else { return nil }
        let size =
            switch start {
            case 0...4, 10...22, 30, 37, 90...99: 2
            case 23...25, 40...42, 71: 3
            case 31...36, 39, 43, 70, 72, 80...82: 4
            default: 0
            }
        let name = rest.prefix(size)
        return size > 0 && name.count == size && name.utf8.allSatisfy { (48...57).contains($0) } ? size : nil
    }
}
