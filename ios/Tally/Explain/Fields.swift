import Foundation

/// The notation of Wi-Fi and MECARD codes: "NAME:value;NAME:value;;", where a backslash keeps the
/// next character as it is.
enum Fields {
    static func read(_ payload: String, after start: String) -> [(name: String, value: String)]? {
        guard payload.prefix(start.count).uppercased() == start else { return nil }
        return split(String(payload.dropFirst(start.count)), at: ";").compactMap { field in
            guard let colon = field.firstIndex(of: ":") else { return nil }
            return (
                field[..<colon].trimmingCharacters(in: .whitespacesAndNewlines).uppercased(),
                unescape(String(field[field.index(after: colon)...]))
            )
        }
    }

    /// Splits at a character that has no backslash before it, and leaves the backslashes in.
    static func split(_ text: String, at separator: Character) -> [String] {
        var parts = [""]
        var isEscaped = false
        for character in text {
            if character == separator, !isEscaped {
                parts.append("")
            } else {
                parts[parts.count - 1].append(character)
            }
            isEscaped = character == "\\" && !isEscaped
        }
        return parts
    }

    static func unescape(_ text: String, newlines: Bool = false) -> String {
        var result = ""
        var isEscaped = false
        for character in text {
            if isEscaped {
                result.append(newlines && (character == "n" || character == "N") ? "\n" : character)
                isEscaped = false
            } else if character == "\\" {
                isEscaped = true
            } else {
                result.append(character)
            }
        }
        return result
    }
}
