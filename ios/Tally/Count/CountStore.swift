import Foundation
import Observation

/// The list of a count: how many of each thing. It stays until a new count begins.
@MainActor @Observable
final class CountStore {
    struct Line: Codable, Identifiable, Equatable {
        /// The product, whatever code it was in: `Content.itemKey`.
        var key: String
        /// The first code that was counted for it.
        var code: Code
        var count: Int

        var id: String { key }
    }
    private struct List: Codable {
        var lines: [Line] = []
        /// Packs with a serial number, which count only once.
        var serials: Set<String> = []
    }

    private var list = List()
    @ObservationIgnored private let file: PrivateFile<List>
    @ObservationIgnored private var isLoaded = false

    /// In the order in which they were first counted.
    var lines: [Line] { list.lines }
    var total: Int { list.lines.reduce(0) { $0 + $1.count } }

    init(file: URL = URL.applicationSupportDirectory.appending(path: "count.json")) {
        self.file = PrivateFile(file)
        load()
    }

    func load() {
        guard !isLoaded else { return }
        do {
            let old = try file.read() ?? List()
            if list.lines.isEmpty { list = old }
            isLoaded = true
        } catch {}
    }

    func count(of key: String?) -> Int { list.lines.first { $0.key == key }?.count ?? 0 }

    /// Adds one. False when the code can't be counted, or when this very pack was counted before.
    @discardableResult
    func add(_ code: Code) -> Bool {
        let content = Content(code)
        guard let key = content.itemKey(code) else { return false }
        if case .pack(let pack) = content, let serial = pack.serial ?? pack.shipment {
            guard list.serials.insert(key + " " + serial).inserted else { return false }
        }
        if let index = list.lines.firstIndex(where: { $0.key == key }) {
            list.lines[index].count += 1
        } else {
            list.lines.append(Line(key: key, code: code, count: 1))
        }
        save()
        return true
    }

    /// Corrects a line by hand. At 0 it goes, and its packs can be counted again.
    func set(_ key: String, to count: Int) {
        guard let index = list.lines.firstIndex(where: { $0.key == key }) else { return }
        if count > 0 {
            list.lines[index].count = count
        } else {
            list.lines.remove(at: index)
            list.serials = list.serials.filter { !$0.hasPrefix(key + " ") }
        }
        save()
    }

    func clear() {
        list = List()
        isLoaded = true
        save()
    }

    private func save() {
        guard isLoaded else { return }
        if list.lines.isEmpty { file.delete() } else { file.write(list) }
    }
}

/// Decides when a code in the live picture counts: when it comes into view. The camera loses codes
/// now and then, so one that comes back soon at the same place is still the same one.
struct CountGate {
    /// How long a lost code is remembered.
    static let memory: TimeInterval = 1.5

    private struct Known {
        var code: SeenCode
        var lastSeen: TimeInterval
    }
    private var known: [Int: Known] = [:]

    /// The tags that count now.
    mutating func new(_ tags: [TagTracker.Tag], at time: TimeInterval) -> [TagTracker.Tag] {
        let present = Set(tags.map(\.id))
        known = known.filter { present.contains($0.key) || time - $0.value.lastSeen <= Self.memory }
        var new: [TagTracker.Tag] = []
        for tag in tags {
            if known[tag.id] == nil {
                let lost = known.first { id, old in
                    !present.contains(id) && old.code.code == tag.code.code
                        && hypot(old.code.center.x - tag.code.center.x, old.code.center.y - tag.code.center.y)
                            < max(old.code.box.width, old.code.box.height) * 1.5
                }
                if let lost { known[lost.key] = nil } else { new.append(tag) }
            }
            known[tag.id] = Known(code: tag.code, lastSeen: time)
        }
        return new
    }
}
