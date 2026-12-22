import Foundation

/// The signed code on a receipt: the Austrian one (RKSV) or the German one (DSFinV-K).
struct Receipt: Equatable, Sendable {
    /// In euros.
    var total: Decimal
    var number: String
    var register: String
    var time: Date?
    /// The country whose rules it follows, "AT" or "DE".
    var region: String

    init?(_ payload: String) {
        if payload.hasPrefix("_R1-") {
            self.init(austrian: payload.split(separator: "_", omittingEmptySubsequences: false).map(String.init))
        } else if payload.hasPrefix("V0;") {
            self.init(german: payload.split(separator: ";", omittingEmptySubsequences: false).map(String.init))
        } else {
            return nil
        }
    }

    /// "_R1-AT1_register_number_time_" and five amounts, one for each tax rate.
    private init?(austrian parts: [String]) {
        guard parts.count >= 13, let total = Self.sum(parts[5...9].map { $0.replacing(",", with: ".") }) else {
            return nil
        }
        self.total = total
        (register, number, region) = (parts[2], parts[3], "AT")
        time = Self.time(parts[4], zone: "Europe/Vienna")
    }

    /// "V0;register;Kassenbeleg-V1;Beleg^amounts for each tax rate^payments;number;counter;start;end;…"
    private init?(german parts: [String]) {
        guard parts.count >= 8, parts[2] == "Kassenbeleg-V1" else { return nil }
        let data = parts[3].split(separator: "^", omittingEmptySubsequences: false)
        guard data.count >= 2, let total = Self.sum(data[1].split(separator: "_").map(String.init)) else {
            return nil
        }
        self.total = total
        (register, number, region) = (parts[1], parts[4], "DE")
        time = Self.time(parts[7], zone: "UTC")
    }

    private static func sum(_ amounts: [String]) -> Decimal? {
        guard !amounts.isEmpty,
            amounts.allSatisfy({ $0.wholeMatch(of: /-?[0-9]{1,9}(\.[0-9]{1,2})?/) != nil })
        else { return nil }
        return amounts.reduce(0) { $0 + (Decimal(string: $1, locale: Locale(identifier: "en_US_POSIX")) ?? 0) }
    }

    /// "2026-12-22T10:04:31", with or without parts of a second and "Z".
    private static func time(_ text: String, zone: String) -> Date? {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = TimeZone(identifier: zone)
        formatter.dateFormat = "yyyy-MM-dd'T'HH:mm:ss"
        return formatter.date(from: String(text.prefix(19)))
    }
}
