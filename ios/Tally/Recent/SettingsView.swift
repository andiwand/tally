import SwiftUI

struct SettingsView: View {
    @Environment(Preferences.self) private var preferences
    @Environment(RecentStore.self) private var recent
    @State private var asksToDelete = false

    var body: some View {
        @Bindable var preferences = preferences
        Form {
            Section("Scanning") {
                Toggle("Vibrate when a code is read", isOn: $preferences.vibrates).tint(.green)
                Toggle("Leave out trackers in links", isOn: $preferences.cleansLinks).tint(.green)
            }
            Section {
                Toggle("Keep what I scan", isOn: $preferences.keepsRecent).tint(.green)
                Picker("Delete after", selection: $preferences.keepDays) {
                    ForEach(Preferences.days, id: \.self) { Text(Preferences.span($0)).tag($0) }
                }
                Button("Delete everything now", role: .destructive) { asksToDelete = true }
                    .disabled(recent.entries.isEmpty)
                    .confirmationDialog(
                        "Delete everything in Recent?", isPresented: $asksToDelete, titleVisibility: .visible
                    ) {
                        Button("Delete everything", role: .destructive) { recent.deleteAll() }
                    }
            } header: {
                Text("Recent")
            } footer: {
                Text("Pinned codes go too when you delete everything.")
            }
            Section("About") {
                Link(destination: URL(string: "https://github.com/andiwand/tally")!) {
                    LabeledContent("Source code", value: "GitHub")
                }
                .foregroundStyle(Color.ink)
                LabeledContent("Privacy") { Text("Nothing is collected") }
            }
        }
        .navigationTitle("Settings")
        .onChange(of: preferences.keepDays) { recent.deleteOld(days: preferences.keepDays) }
    }
}
