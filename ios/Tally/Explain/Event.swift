import Foundation

/// An entry for a calendar (iCalendar, VEVENT).
struct Event: Equatable, Sendable {
    /// A day, or a time in a zone. A time without a zone means the time on this phone.
    struct Moment: Equatable, Sendable {
        var day: Day
        var hour = 0
        var minute = 0
        var hasTime = false
        var zone: TimeZone?

        /// "20270612", "20270612T180000" or "20270612T160000Z".
        init?(_ text: String, zone: String?) {
            guard let match = text.wholeMatch(of: /([0-9]{8})(?:T([0-9]{2})([0-9]{2})(?:[0-9]{2})?(Z)?)?/),
                let day = Day(digits: match.1)
            else { return nil }
            self.day = day
            if let hour = match.2.flatMap({ Int($0) }), let minute = match.3.flatMap({ Int($0) }) {
                guard hour < 24, minute < 60 else { return nil }
                (self.hour, self.minute, hasTime) = (hour, minute, true)
                self.zone = match.4 != nil ? TimeZone(identifier: "UTC") : zone.flatMap(TimeZone.init(identifier:))
            }
        }

        var date: Date {
            var calendar = Day.calendar
            if let zone { calendar.timeZone = zone }
            return calendar.date(
                from: DateComponents(year: day.year, month: day.month, day: day.day, hour: hour, minute: minute))!
        }
    }

    var title: String
    var start: Moment
    /// The end, or the last day. Nil when the code has none.
    var end: Date?
    var place: String
    var notes: String
    var repeats: Bool

    init?(_ payload: String) {
        let lines = ContentLine.read(payload)
        guard lines.first?.name == "BEGIN",
            let begin = lines.firstIndex(where: { $0.name == "BEGIN" && $0.raw.uppercased() == "VEVENT" })
        else { return nil }
        // An alarm inside the event has fields of its own.
        let fields = lines[(begin + 1)...].prefix { !["BEGIN", "END"].contains($0.name) }
        func line(_ name: String) -> ContentLine? { fields.first { $0.name == name } }
        func moment(_ name: String) -> Moment? {
            line(name).flatMap { Moment($0.raw.trimmingCharacters(in: .whitespaces), zone: $0.parameter("TZID")) }
        }
        guard let start = moment("DTSTART") else { return nil }
        self.start = start
        title = line("SUMMARY")?.text ?? ""
        place = line("LOCATION")?.text ?? ""
        notes = line("DESCRIPTION")?.text ?? ""
        repeats = line("RRULE") != nil
        if let last = moment("DTEND") {
            // An event of whole days ends on the day before.
            let end = start.hasTime ? last.date : Day.calendar.date(byAdding: .day, value: -1, to: last.date)!
            self.end = max(end, start.date)
        } else if let length = line("DURATION").flatMap({ Self.seconds($0.raw) }) {
            end = start.date.addingTimeInterval(max(0, start.hasTime ? length : length - 86400))
        }
    }

    /// "P1D", "PT1H30M".
    private static func seconds(_ text: String) -> TimeInterval? {
        guard
            let match = text.wholeMatch(
                of: /P(?:([0-9]{1,4})W)?(?:([0-9]{1,4})D)?(?:T(?:([0-9]{1,4})H)?(?:([0-9]{1,4})M)?(?:[0-9]{1,4}S)?)?/)
        else { return nil }
        func value(_ part: Substring?) -> Double { part.flatMap { Double($0) } ?? 0 }
        return value(match.1) * 604800 + value(match.2) * 86400 + value(match.3) * 3600 + value(match.4) * 60
    }
}

/// A line of a vCard or an iCalendar: "NAME;PARAMETER=x:value".
struct ContentLine {
    var name: String
    var parameters: [String]
    var raw: String

    var text: String {
        Fields.unescape(raw, newlines: true).trimmingCharacters(in: .whitespacesAndNewlines)
    }

    func parameter(_ name: String) -> String? {
        parameters.first { $0.uppercased().hasPrefix(name + "=") }
            .map { $0.dropFirst(name.count + 1).trimmingCharacters(in: ["\""]) }
    }

    static func read(_ payload: String) -> [ContentLine] {
        // A long line goes on in the next one, after a space.
        var text = payload.replacingOccurrences(of: "\r\n", with: "\n")
            .replacingOccurrences(of: "\n ", with: "").replacingOccurrences(of: "\n\t", with: "")
        if text.uppercased().contains("QUOTED-PRINTABLE") {
            text = text.replacingOccurrences(of: "=\n", with: "")
        }
        return text.split(separator: "\n").compactMap { line in
            guard let colon = line.firstIndex(of: ":") else { return nil }
            let head = line[..<colon].split(separator: ";").map(String.init)
            // "item1.TEL" is TEL in a group.
            guard let name = head.first?.split(separator: ".").last else { return nil }
            var raw = String(line[line.index(after: colon)...])
            if head.contains(where: { $0.uppercased().hasSuffix("QUOTED-PRINTABLE") }) {
                raw = raw.replacing(/=([0-9A-Fa-f]{2})/) { "%" + $0.1 }.removingPercentEncoding ?? raw
            }
            return ContentLine(name: name.uppercased(), parameters: Array(head.dropFirst()), raw: raw)
        }
    }
}
