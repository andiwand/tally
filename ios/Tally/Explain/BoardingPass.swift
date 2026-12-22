import Foundation

/// A boarding pass (IATA BCBP). Every field has a fixed place.
struct BoardingPass: Equatable, Sendable {
    struct Flight: Equatable, Sendable {
        var booking: String
        var from: String
        var to: String
        /// Such as "OS 123".
        var number: String
        /// 1 to 366. The code does not say the year.
        var dayOfYear: Int
        var seat: String

        /// The day with this number that is nearest to today.
        func day(near today: Day) -> Day? {
            (today.year - 1...today.year + 1).compactMap { year -> Day? in
                guard let first = Day(year: year, month: 1, day: 1),
                    let date = Day.calendar.date(byAdding: .day, value: dayOfYear - 1, to: first.date)
                else { return nil }
                let day = Day(date)
                return day.year == year ? day : nil
            }
            .min { abs($0.days(since: today)) < abs($1.days(since: today)) }
        }
    }

    var passenger: String
    var flights: [Flight]

    init?(_ payload: String) {
        let text = Array(payload)
        guard text.count >= 58, text[0] == "M", let count = text[1].wholeNumberValue, (1...9).contains(count)
        else { return nil }
        func field(_ start: Int, _ length: Int) -> String {
            guard start < text.count else { return "" }
            return String(text[start..<min(start + length, text.count)]).trimmingCharacters(in: .whitespaces)
        }
        let name = field(2, 20).split(separator: "/").map(String.init)
        passenger = (name.dropFirst() + name.prefix(1)).joined(separator: " ")
        flights = []
        var start = 23
        for _ in 0..<count {
            guard start + 35 <= text.count, let day = Int(field(start + 21, 3)), (1...366).contains(day) else {
                return nil
            }
            let (from, to) = (field(start + 7, 3), field(start + 10, 3))
            guard from.wholeMatch(of: /[A-Z]{3}/) != nil, to.wholeMatch(of: /[A-Z]{3}/) != nil else { return nil }
            func plain(_ text: String) -> String { String(text.drop { $0 == "0" }) }
            flights.append(
                Flight(
                    booking: field(start, 7), from: from, to: to,
                    number: field(start + 13, 3) + " " + plain(field(start + 16, 5)), dayOfYear: day,
                    seat: plain(field(start + 25, 4))))
            // Fields of the airline follow, as many characters as these two hexadecimal digits say.
            start += 37 + (Int(field(start + 35, 2), radix: 16) ?? 0)
        }
    }
}
