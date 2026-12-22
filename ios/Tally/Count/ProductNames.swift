import Foundation
import Observation

/// What the user calls their products. A name belongs to the product number, so it shows up on every
/// tag, label and list.
@MainActor @Observable
final class ProductNames {
    private(set) var names: [String: String] = [:]
    @ObservationIgnored private let file: PrivateFile<[String: String]>
    @ObservationIgnored private var isLoaded = false

    init(file: URL = URL.applicationSupportDirectory.appending(path: "names.json")) {
        self.file = PrivateFile(file)
        load()
    }

    func load() {
        guard !isLoaded else { return }
        do {
            names = try (file.read() ?? [:]).merging(names) { _, new in new }
            isLoaded = true
        } catch {}
    }

    subscript(key: String?) -> String? { key.flatMap { names[$0] } }

    /// An empty name takes the name away.
    func set(_ name: String, for key: String) {
        let name = name.trimmingCharacters(in: .whitespacesAndNewlines)
        names[key] = name.isEmpty ? nil : String(name.prefix(60))
        save()
    }

    func deleteAll() {
        names = [:]
        isLoaded = true
        save()
    }

    private func save() {
        guard isLoaded else { return }
        if names.isEmpty { file.delete() } else { file.write(names) }
    }
}
