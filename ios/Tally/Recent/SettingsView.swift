import SwiftUI

struct SettingsView: View {
    @Environment(Preferences.self) private var preferences
    @Environment(RecentStore.self) private var recent
    @Environment(ProductNames.self) private var names
    @State private var asksToDelete = false
    @State private var asksToDeleteNames = false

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
            if !names.names.isEmpty {
                Section {
                    Button("Delete all names", role: .destructive) { asksToDeleteNames = true }
                        .confirmationDialog(
                            "Delete the names you gave to products?", isPresented: $asksToDeleteNames,
                            titleVisibility: .visible
                        ) {
                            Button("Delete all names", role: .destructive) { names.deleteAll() }
                        }
                } header: {
                    Text("Names of products")
                } footer: {
                    Text("\(names.names.count) names, on this phone only.")
                }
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
