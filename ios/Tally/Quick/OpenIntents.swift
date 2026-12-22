import AppIntents
import Observation

/// What a control, a widget or a shortcut asked the app to show.
@MainActor @Observable
final class QuickStart {
    enum Place { case scan, count }

    static let shared = QuickStart()
    var place: Place?
}

/// Control Center and the Lock Screen use these from the widget extension, Shortcuts from the app.
struct ScanIntent: AppIntent {
    static let title: LocalizedStringResource = "Scan a code"
    static let description = IntentDescription("Opens the camera to read a code.")
    static let openAppWhenRun = true

    @MainActor func perform() async throws -> some IntentResult {
        QuickStart.shared.place = .scan
        return .result()
    }
}

struct CountIntent: AppIntent {
    static let title: LocalizedStringResource = "Count codes"
    static let description = IntentDescription("Opens the camera to count many codes in a row.")
    static let openAppWhenRun = true

    @MainActor func perform() async throws -> some IntentResult {
        QuickStart.shared.place = .count
        return .result()
    }
}
