import Foundation

/// The one line on a tag. A first version for the test of the tags: the rules for every kind come
/// with `spec/` (PLAN.md, Next 3).
enum TagLine {
    static func make(_ payload: String) -> String {
        if let amount = paymentAmount(payload) { return amount }
        if let url = URLComponents(string: payload), ["http", "https"].contains(url.scheme?.lowercased()),
            let host = url.host, !host.isEmpty
        {
            return host
        }
        let words = payload.split(whereSeparator: \.isWhitespace).joined(separator: " ")
        return words.count > 22 ? words.prefix(21) + "…" : words
    }

    /// An EPC QR code ("Girocode") has a fixed line for each field; the amount is the eighth.
    private static func paymentAmount(_ payload: String) -> String? {
        let lines = payload.split(omittingEmptySubsequences: false, whereSeparator: \.isNewline)
            .map { $0.trimmingCharacters(in: .whitespaces) }
        guard lines.count >= 7, lines[0] == "BCD", lines[3] == "SCT" else { return nil }
        guard lines.count > 7, lines[7].hasPrefix("EUR"), lines[7].count > 3 else { return "Payment" }
        return "€" + lines[7].dropFirst(3)
    }
}
