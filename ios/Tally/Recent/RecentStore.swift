import Foundation
import Observation

/// What was read, in one file on this phone: encrypted while the phone is locked, and never in a
/// backup. The rules are in spec/recent.md.
@MainActor @Observable
final class RecentStore {
    struct Entry: Codable, Identifiable, Equatable {
        var id = UUID()
        var code: Code
        /// The code as a small picture, one point for each module.
        var image: Data?
        var date: Date
        var isPinned = false
    }

    /// Newest first.
    private(set) var entries: [Entry] = []

    @ObservationIgnored private let file: URL
    @ObservationIgnored private var isLoaded = false

    init(file: URL = URL.applicationSupportDirectory.appending(path: "recent.json")) {
        self.file = file
        load()
    }

    /// The file can't be read while the phone is locked. Then nothing is written over it, and the
    /// app tries again when it is in front.
    func load() {
        guard !isLoaded else { return }
        if FileManager.default.fileExists(atPath: file.path(percentEncoded: false)) {
            guard let data = try? Data(contentsOf: file) else { return }
            let old = (try? JSONDecoder().decode([Entry].self, from: data)) ?? []
            entries = (entries + old.filter { entry in !entries.contains { $0.code == entry.code } })
                .sorted { $0.date > $1.date }
        }
        isLoaded = true
    }

    func entry(for code: Code) -> Entry? {
        entries.first { $0.code == code }
    }

    /// A code was read. Reading it again moves it to the top.
    func note(_ code: Code, image: Data?, isPrivate: Bool, keeps: Bool, at date: Date = .now) {
        let old = entry(for: code)
        guard old?.isPinned == true || (keeps && !isPrivate) else { return }
        put(Entry(code: code, image: image ?? old?.image, date: date, isPinned: old?.isPinned ?? false))
    }

    /// Pinning is a choice, so it also keeps what is private, and works while Recent is off.
    func pin(_ code: Code, image: Data?, at date: Date = .now) {
        let old = entry(for: code)
        put(Entry(code: code, image: image ?? old?.image, date: old?.date ?? date, isPinned: true))
    }

    /// Without its pin, an entry stays only if it would have been kept.
    func unpin(_ code: Code, isPrivate: Bool, keeps: Bool) {
        guard let index = entries.firstIndex(where: { $0.code == code }) else { return }
        if isPrivate || !keeps {
            entries.remove(at: index)
        } else {
            entries[index].isPinned = false
        }
        save()
    }

    func delete(_ entry: Entry) {
        entries.removeAll { $0.id == entry.id }
        save()
    }

    func deleteAll() {
        entries = []
        isLoaded = true
        save()
    }

    func deleteOld(days: Int, now: Date = .now) {
        let limit = now.addingTimeInterval(-Double(days) * 86400)
        guard entries.contains(where: { !$0.isPinned && $0.date < limit }) else { return }
        entries.removeAll { !$0.isPinned && $0.date < limit }
        save()
    }

    private func put(_ entry: Entry) {
        entries.removeAll { $0.code == entry.code }
        entries.append(entry)
        entries.sort { $0.date > $1.date }
        save()
    }

    private func save() {
        guard isLoaded else { return }
        do {
            if entries.isEmpty {
                try? FileManager.default.removeItem(at: file)
                return
            }
            try FileManager.default.createDirectory(
                at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
            try JSONEncoder().encode(entries).write(to: file, options: [.atomic, .completeFileProtection])
            // Writing replaces the file, and with it this mark.
            var url = file
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try url.setResourceValues(values)
        } catch {
            // The list in memory still works. The message could hold nothing useful to a person.
        }
    }
}
