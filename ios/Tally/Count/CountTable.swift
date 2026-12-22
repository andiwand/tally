import Foundation

/// The list of a count as a CSV file, for Numbers, Excel and others.
enum CountTable {
    /// Where people write 1,5, spreadsheets expect a semicolon between the columns.
    static func text(_ rows: [[String]], locale: Locale = .current) -> String {
        let separator = locale.decimalSeparator == "," ? ";" : ","
        // Excel reads the text as UTF-8 only with this mark.
        return "\u{FEFF}" + rows.map { $0.map(cell).joined(separator: separator) + "\r\n" }.joined()
    }

    private static func cell(_ text: String) -> String {
        // A code could start a formula. The sign ' makes it text.
        let safe = text.first.map { "=+-@\t\r".contains($0) } == true ? "'" + text : text
        guard safe.contains(where: { ",;\"\n\r\r\n".contains($0) }) else { return safe }
        return "\"" + safe.replacing("\"", with: "\"\"") + "\""
    }

    /// Writes the file to share. The caller deletes it afterwards.
    static func file(_ rows: [[String]], at date: Date = .now) -> URL? {
        let name = String(localized: "Count") + " " + Day(date).iso + ".csv"
        let url = URL.temporaryDirectory.appending(path: name)
        let data = Data(text(rows).utf8)
        guard (try? data.write(to: url, options: [.atomic, .completeFileProtection])) != nil else { return nil }
        return url
    }
}
