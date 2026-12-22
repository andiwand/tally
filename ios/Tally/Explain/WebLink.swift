import Foundation

/// A web address, taken apart so that people see whose site it is.
struct WebLink: Equatable, Sendable {
    enum Oddity: Equatable, Sendable {
        /// A letter of another script that looks like a Latin one.
        case lookalike(letter: String, latin: String, script: String)
        /// "bank.example@site.example": the part before the @ is not the site.
        case signIn(String)
        /// A number instead of a name.
        case number
    }

    /// As it is in the code.
    var url: URL
    /// Without its trackers.
    var cleanURL: URL
    var trackers: Int
    /// The whole name of the computer, with its real letters.
    var host: String
    /// The part of the host that somebody registered: it says whose site it is.
    var site: String
    /// What stands before the site, unless it is an everyday word such as "www".
    var prefix: String?
    var isEncrypted: Bool
    var isShort: Bool
    var oddity: Oddity?

    init?(_ payload: String) {
        let text = payload.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.contains(where: \.isWhitespace), let parts = URLComponents(string: text), let url = parts.url,
            let scheme = parts.scheme?.lowercased(), ["http", "https"].contains(scheme),
            var name = (parts.encodedHost ?? parts.host)?.lowercased(), !name.isEmpty
        else { return nil }
        name = name.removingPercentEncoding ?? name
        if name.hasSuffix(".") { name.removeLast() }

        let labels = name.split(separator: ".").map { Punycode.decodeLabel(String($0)) }
        guard !labels.isEmpty else { return nil }
        let isNumber =
            name.contains(":") || labels.allSatisfy { $0.allSatisfy(\.isNumber) || $0.hasPrefix("0x") }
        let count = isNumber ? labels.count : Self.siteLength(name, labels)
        let before = labels.dropLast(count).joined(separator: ".")

        self.url = url
        host = isNumber ? name : labels.joined(separator: ".")
        site = isNumber ? name : labels.suffix(count).joined(separator: ".")
        prefix =
            before.isEmpty || before.count == 2 || Tables.shared.everydayPrefixes.contains(before)
            ? nil : before
        isEncrypted = scheme == "https"
        isShort = Tables.shared.shortLinks.contains(site)
        (cleanURL, trackers) = Self.withoutTrackers(parts, url)

        if let user = parts.percentEncodedUser, !user.isEmpty {
            oddity = .signIn(user)
        } else if isNumber {
            oddity = .number
        } else {
            oddity = labels.lazy.compactMap(Self.lookalike).first
        }
    }

    /// The address without "https://", as people read it.
    func address(clean: Bool) -> String {
        let parts = URLComponents(url: clean ? cleanURL : url, resolvingAgainstBaseURL: false)
        var text = host
        if let port = parts?.port { text += ":\(port)" }
        if let path = parts?.percentEncodedPath, path != "/" { text += path }
        if let query = parts?.percentEncodedQuery { text += "?" + query }
        if let fragment = parts?.percentEncodedFragment { text += "#" + fragment }
        return text
    }

    /// How many labels at the end belong to the site. A short rule instead of the full Public
    /// Suffix List; when it is wrong for a rare ending, it may name too little (spec/kinds.md).
    private static func siteLength(_ name: String, _ labels: [String]) -> Int {
        for ending in Tables.shared.sharedEndings where name.hasSuffix("." + ending) {
            return ending.split(separator: ".").count + 1
        }
        if labels.count >= 3, labels[labels.count - 1].count == 2,
            Tables.shared.countrySecondLevels.contains(labels[labels.count - 2])
        {
            return 3
        }
        return min(2, labels.count)
    }

    private static func withoutTrackers(_ parts: URLComponents, _ url: URL) -> (URL, Int) {
        guard let items = parts.percentEncodedQueryItems else { return (url, 0) }
        let kept = items.filter { item in
            let name = item.name.lowercased()
            return !Tables.shared.trackerNames.contains(name)
                && !Tables.shared.trackerPrefixes.contains { name.hasPrefix($0) }
        }
        guard kept.count < items.count else { return (url, 0) }
        var clean = parts
        clean.percentEncodedQueryItems = kept.isEmpty ? nil : kept
        return (clean.url ?? url, items.count - kept.count)
    }

    /// A word is an imitation when it mixes in Latin letters, or when every letter has a Latin
    /// twin. An ordinary Russian or Greek word has neither.
    private static func lookalike(_ label: String) -> Oddity? {
        let letters = label.filter(\.isLetter).map(String.init)
        for table in Tables.shared.lookalikes {
            guard let first = letters.first(where: { table.letters[$0] != nil }) else { continue }
            let mixes = letters.contains { $0 >= "a" && $0 <= "z" && $0.utf8.count == 1 }
            if mixes || letters.allSatisfy({ table.letters[$0] != nil }) {
                return .lookalike(letter: first, latin: table.letters[first]!, script: table.script)
            }
        }
        return nil
    }
}

/// Site names with other letters travel as "xn--…" (RFC 3492). This turns them back.
enum Punycode {
    static func decodeLabel(_ label: String) -> String {
        guard label.hasPrefix("xn--") else { return label }
        // Invisible characters and signs that look like a dot or a slash stay in their code.
        guard let word = decode(String(label.dropFirst(4))),
            word.unicodeScalars.allSatisfy({ allowed.contains($0) })
        else { return label }
        return word
    }

    private static let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "-"))

    private static func decode(_ input: String) -> String? {
        var output: [Unicode.Scalar] = []
        var rest = Substring(input)
        if let dash = input.lastIndex(of: "-") {
            output = Array(input[..<dash].unicodeScalars)
            rest = input[input.index(after: dash)...]
        }
        var n = 128
        var i = 0
        var bias = 72
        var digits = rest.utf8.makeIterator()
        var next = digits.next()
        while next != nil {
            let start = i
            var weight = 1
            var k = 36
            while true {
                guard let byte = next else { return nil }
                let digit: Int
                switch byte {
                case 97...122: digit = Int(byte) - 97
                case 48...57: digit = Int(byte) - 22
                default: return nil
                }
                next = digits.next()
                let (product, tooBig) = digit.multipliedReportingOverflow(by: weight)
                guard !tooBig, product < 1 << 32, i < 1 << 32 else { return nil }
                i += product
                let threshold = min(max(k - bias, 1), 26)
                if digit < threshold { break }
                weight *= 36 - threshold
                guard weight < 1 << 32 else { return nil }
                k += 36
            }
            let length = output.count + 1
            bias = adapt(i - start, length: length, isFirst: start == 0)
            n += i / length
            i %= length
            guard let scalar = Unicode.Scalar(UInt32(clamping: n)) else { return nil }
            output.insert(scalar, at: i)
            i += 1
        }
        return String(String.UnicodeScalarView(output))
    }

    private static func adapt(_ delta: Int, length: Int, isFirst: Bool) -> Int {
        var delta = isFirst ? delta / 700 : delta / 2
        delta += delta / length
        var k = 0
        while delta > 455 {
            delta /= 35
            k += 36
        }
        return k + 36 * delta / (delta + 38)
    }
}
