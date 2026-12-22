import Foundation

/// A European transfer (EPC QR code, "Girocode"). Every field has a fixed line.
struct Payment: Equatable, Sendable {
    var name: String
    var iban: String
    /// In euros. Nil when the code leaves it open.
    var amount: Decimal?
    /// The text of an amount that is there but cannot be read.
    var unreadableAmount: String?
    var reference: String

    init?(_ payload: String) {
        let lines = payload.split(omittingEmptySubsequences: false, whereSeparator: \.isNewline)
            .map { $0.trimmingCharacters(in: .whitespaces) }
        guard lines.count >= 7, lines[0] == "BCD", lines[3] == "SCT", !lines[5].isEmpty,
            !lines[6].isEmpty
        else { return nil }
        func line(_ index: Int) -> String { index < lines.count ? lines[index] : "" }

        name = lines[5]
        iban = lines[6].filter { !$0.isWhitespace }.uppercased()
        reference = line(9).isEmpty ? line(10) : line(9)
        let text = line(7)
        if !text.isEmpty {
            if text.wholeMatch(of: /EUR[0-9]{1,9}(\.[0-9]{1,2})?/) != nil {
                amount = Decimal(string: String(text.dropFirst(3)), locale: Locale(identifier: "en_US_POSIX"))
            } else {
                unreadableAmount = text
            }
        }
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
