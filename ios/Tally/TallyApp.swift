import SwiftUI

@main
struct TallyApp: App {
    @State private var preferences = Preferences()
    @State private var recent = RecentStore()
    @State private var counts = CountStore()
    @State private var names = ProductNames()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(preferences)
                .environment(recent)
                .environment(counts)
                .environment(names)
        }
    }
}
