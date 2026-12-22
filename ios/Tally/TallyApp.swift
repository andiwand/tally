import SwiftUI

@main
struct TallyApp: App {
    @State private var preferences = Preferences()
    @State private var recent = RecentStore()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(preferences)
                .environment(recent)
        }
    }
}
