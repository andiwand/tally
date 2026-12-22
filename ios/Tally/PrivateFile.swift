import Foundation

/// A file on this phone only: encrypted while the phone is locked, and never in a backup.
struct PrivateFile<Value: Codable> {
    let url: URL

    init(_ url: URL) { self.url = url }

    init(named name: String) { url = URL.applicationSupportDirectory.appending(path: name) }

    /// Nil when there is no file, or none that can be understood. Throws while the phone is locked:
    /// then nothing may be written over it.
    func read() throws -> Value? {
        guard FileManager.default.fileExists(atPath: url.path(percentEncoded: false)) else { return nil }
        let data = try Data(contentsOf: url)
        return try? JSONDecoder().decode(Value.self, from: data)
    }

    func write(_ value: Value) {
        do {
            try FileManager.default.createDirectory(
                at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
            try JSONEncoder().encode(value).write(to: url, options: [.atomic, .completeFileProtection])
            // Writing replaces the file, and with it this mark.
            var url = url
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try url.setResourceValues(values)
        } catch {
            // What is in memory still works. The message could hold nothing useful to a person.
        }
    }

    func delete() { try? FileManager.default.removeItem(at: url) }
}
