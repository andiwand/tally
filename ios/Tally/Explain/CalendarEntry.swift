import Foundation

/// What a label puts in the form for a new calendar entry. The person changes and saves it there.
struct CalendarEntry: Equatable, Identifiable, Sendable {
    /// Names it among several.
    var label: String
    var title: String
    var start: Date
    var end: Date
    var isAllDay: Bool
    var zone: TimeZone?
    var place = ""
    var notes = ""
    /// Seconds from the start, before it when negative.
    var alarm: TimeInterval?
    var repeatsDaily = false

    var id: String { label }

    init(label: String, title: String, start: Date, end: Date? = nil, isAllDay: Bool = false) {
        (self.label, self.title, self.start) = (label, title, start)
        (self.end, self.isAllDay) = (end ?? start, isAllDay)
    }

    /// The expiry date, with an alarm at nine o'clock: two weeks before, else the day before, else
    /// on the day.
    static func expiry(_ day: Day, title: String, today: Day) -> CalendarEntry {
        var entry = CalendarEntry(label: title, title: title, start: day.date, isAllDay: true)
        let left = day.days(since: today)
        entry.alarm = Double(left > 14 ? -14 : left > 1 ? -1 : 0) * 86400 + 9 * 3600
        return entry
    }
}
