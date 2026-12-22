import Foundation
import Observation

/// The switches in Settings. None of them holds anything from a code.
@MainActor @Observable
final class Preferences {
    static let days = [1, 7, 30]

    var vibrates: Bool { didSet { defaults.set(vibrates, forKey: "vibrates") } }
    var cleansLinks: Bool { didSet { defaults.set(cleansLinks, forKey: "cleansLinks") } }
    var keepsRecent: Bool { didSet { defaults.set(keepsRecent, forKey: "keepsRecent") } }
    var keepDays: Int { didSet { defaults.set(keepDays, forKey: "keepDays") } }

    @ObservationIgnored private let defaults: UserDefaults

    init(_ defaults: UserDefaults = .standard) {
        self.defaults = defaults
        defaults.register(defaults: [
            "vibrates": true, "cleansLinks": true, "keepsRecent": true, "keepDays": 30,
        ])
        vibrates = defaults.bool(forKey: "vibrates")
        cleansLinks = defaults.bool(forKey: "cleansLinks")
        keepsRecent = defaults.bool(forKey: "keepsRecent")
        keepDays = defaults.integer(forKey: "keepDays")
    }

    static func span(_ days: Int) -> String {
        switch days {
        case 1: String(localized: "1 day")
        case 7: String(localized: "7 days")
        default: String(localized: "30 days")
        }
    }
}
