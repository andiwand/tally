import Foundation

/// A day as it is printed on a pack: without a time and without a time zone.
struct Day: Hashable, Comparable, Sendable {
    var year: Int
    var month: Int
    var day: Int

    /// Nil for a day that does not exist. Day 0 stands for the last one of the month, as in GS1.
    init?(year: Int, month: Int, day: Int) {
        guard (1...12).contains(month), (1900...2999).contains(year) else { return nil }
        let first = DateComponents(year: year, month: month, day: 1, hour: 12)
        let last = Self.calendar.range(of: .day, in: .month, for: Self.calendar.date(from: first)!)!.count
        guard (0...last).contains(day) else { return nil }
        (self.year, self.month, self.day) = (year, month, day == 0 ? last : day)
    }

    /// "270331" or "20270331".
    init?(digits: some StringProtocol) {
        guard digits.utf8.allSatisfy({ (48...57).contains($0) }), [6, 8].contains(digits.count) else { return nil }
        let full = digits.count == 6 ? "20" + digits : String(digits)
        self.init(
            year: Int(full.prefix(4))!, month: Int(full.dropFirst(4).prefix(2))!, day: Int(full.suffix(2))!)
    }

    init(_ date: Date) {
        let parts = Self.calendar.dateComponents([.year, .month, .day], from: date)
        (year, month, day) = (parts.year!, parts.month!, parts.day!)
    }

    static var calendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        return calendar
    }

    static func < (a: Day, b: Day) -> Bool { (a.year, a.month, a.day) < (b.year, b.month, b.day) }

    /// Its start on this phone.
    var date: Date { Self.calendar.date(from: DateComponents(year: year, month: month, day: day))! }

    var iso: String { String(format: "%04d-%02d-%02d", year, month, day) }

    func days(since other: Day) -> Int {
        Self.calendar.dateComponents([.day], from: other.date, to: date).day!
    }
}
