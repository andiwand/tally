import Foundation

/// A transfer to a bank account: the European code (EPC, "Girocode"), the Swiss QR-bill and the Czech
/// and Slovak SPD code.
struct Payment: Equatable, Sendable {
    var name: String
    var iban: String
    /// Nil when the code leaves it open.
    var amount: Decimal?
    var currency = "EUR"
    /// The text of an amount that is there but cannot be read.
    var unreadableAmount: String?
    var reference: String

    init?(_ payload: String) {
        if payload.hasPrefix("SPD*") {
            self.init(spd: payload)
            return
        }
        let lines = payload.split(omittingEmptySubsequences: false, whereSeparator: \.isNewline)
            .map { $0.trimmingCharacters(in: .whitespaces) }
        if lines.first == "SPC" {
            self.init(swiss: lines)
        } else {
            self.init(european: lines)
        }
    }

    /// Every field has a fixed line.
    private init?(european lines: [String]) {
        guard lines.count >= 7, lines[0] == "BCD", lines[3] == "SCT", !lines[5].isEmpty,
            !lines[6].isEmpty
        else { return nil }
        func line(_ index: Int) -> String { index < lines.count ? lines[index] : "" }

        name = lines[5]
        iban = lines[6].filter { !$0.isWhitespace }.uppercased()
        reference = line(9).isEmpty ? line(10) : line(9)
        let text = line(7)
        if !text.isEmpty {
            amount = text.hasPrefix("EUR") ? Self.number(text.dropFirst(3)) : nil
            if amount == nil { unreadableAmount = text }
        }
    }

    /// The account in line 4, the recipient from line 5, the amount in 19, the currency in 20, the
    /// reference in 29 and the message in 30.
    private init?(swiss lines: [String]) {
        guard lines.count >= 28, !lines[3].isEmpty, !lines[5].isEmpty else { return nil }
        func line(_ index: Int) -> String { index < lines.count ? lines[index] : "" }
        name = lines[5]
        iban = lines[3].filter { !$0.isWhitespace }.uppercased()
        currency = lines[19].wholeMatch(of: /[A-Z]{3}/) == nil ? "CHF" : lines[19]
        reference = [line(28), line(29)].filter { !$0.isEmpty }.joined(separator: "\n")
        amount = Self.number(lines[18])
        if amount == nil, !lines[18].isEmpty { unreadableAmount = lines[18] }
    }

    /// "SPD*1.0*ACC:CZ…*AM:450.00*CC:CZK*MSG:…*"
    private init?(spd text: String) {
        var fields: [String: String] = [:]
        for part in text.split(separator: "*").dropFirst(2) {
            let pair = part.split(separator: ":", maxSplits: 1).map(String.init)
            if pair.count == 2 { fields[pair[0]] = pair[1].removingPercentEncoding ?? pair[1] }
        }
        guard let account = fields["ACC"]?.split(separator: "+").first else { return nil }
        iban = account.uppercased()
        name = fields["RN"] ?? ""
        currency = fields["CC"] ?? "CZK"
        reference = [fields["MSG"], fields["X-VS"]].compactMap { $0 }.joined(separator: "\n")
        if let text = fields["AM"] {
            amount = Self.number(text)
            if amount == nil { unreadableAmount = text }
        }
    }

    private static func number(_ text: some StringProtocol) -> Decimal? {
        guard String(text).wholeMatch(of: /[0-9]{1,9}(\.[0-9]{1,2})?/) != nil else { return nil }
        return Decimal(string: String(text), locale: Locale(identifier: "en_US_POSIX"))
    }

    /// ISO 7064: the whole number, read with letters as 10 to 35, leaves 1 when divided by 97.
    var isIbanValid: Bool {
        guard iban.wholeMatch(of: /[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}/) != nil else { return false }
        let remainder = (iban.dropFirst(4) + iban.prefix(4)).reduce(0) { rest, character in
            let value = Int(String(character), radix: 36)!
            return (rest * (value > 9 ? 100 : 10) + value) % 97
        }
        return remainder == 1
    }

    var groupedIban: String {
        stride(from: 0, to: iban.count, by: 4)
            .map { String(iban.dropFirst($0).prefix(4)) }
            .joined(separator: " ")
    }
}
