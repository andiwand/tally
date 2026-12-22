import SwiftUI

/// What was read, by day. A tap reads a code again, offline.
struct RecentView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(Preferences.self) private var preferences
    @Environment(RecentStore.self) private var recent
    @Environment(ProductNames.self) private var names
    @State private var search = ""
    @State private var opened: RecentStore.Entry?

    private var days: [(day: Date, entries: [RecentStore.Entry])] {
        Dictionary(grouping: recent.entries.filter(matches)) { Calendar.current.startOfDay(for: $0.date) }
            .sorted { $0.key > $1.key }
            .map { ($0.key, $0.value) }
    }

    /// Every word has to be there. What is private is found only by what the list shows of it.
    private func matches(_ entry: RecentStore.Entry) -> Bool {
        let words = search.split(whereSeparator: \.isWhitespace)
        if words.isEmpty { return true }
        let reading = reading(entry)
        let text =
            [reading.kind, reading.cover ?? ""]
            + (reading.isPrivate ? [] : [reading.title, reading.copyText] + reading.rows.flatMap { [$0.name, $0.value] })
        let all = text.joined(separator: "\n")
        return words.allSatisfy { all.localizedStandardContains($0) }
    }

    private func reading(_ entry: RecentStore.Entry) -> Reading {
        Reading(entry.code, cleansLinks: preferences.cleansLinks, names: names.names)
    }

    var body: some View {
        NavigationStack {
            Group {
                if recent.entries.isEmpty { empty } else { list }
            }
            .navigationTitle("Recent")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Done") { dismiss() } }
                ToolbarItem(placement: .primaryAction) {
                    NavigationLink("Settings") { SettingsView() }
                }
            }
        }
        .tint(Color.berry)
        .onAppear { recent.deleteOld(days: preferences.keepDays) }
        .sheet(item: $opened) { entry in
            ScrollView {
                LabelCard(
                    code: entry.code, image: entry.image,
                    reading: reading(entry), notes: false
                ) {}
                .padding(.top, 14)
            }
            .background(Color.label)
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
        }
    }

    private var empty: some View {
        ContentUnavailableView {
            Text(preferences.keepsRecent ? "Nothing here yet" : "Recent is off")
        } description: {
            if preferences.keepsRecent {
                Text("What you scan shows up here for \(Preferences.span(preferences.keepDays)), on this phone only.")
            } else {
                Text("Nothing you scan is kept. You can change this in Settings.")
            }
        }
        .background(Color.ground)
    }

    private var list: some View {
        List {
            if days.isEmpty { Text("Nothing found").foregroundStyle(Color.quiet) }
            ForEach(days, id: \.day) { day, entries in
                Section {
                    ForEach(entries) { entry in row(entry) }
                } header: {
                    Text(Self.name(of: day)).textCase(nil).font(.subheadline.weight(.semibold))
                }
            }
            Section {
            } footer: {
                Text(
                    "Deleted after \(Preferences.span(preferences.keepDays)) unless pinned. Payments, Wi-Fi and other private codes are kept only when you pin them."
                )
            }
        }
        .searchable(text: $search, placement: .navigationBarDrawer(displayMode: .always))
    }

    private func row(_ entry: RecentStore.Entry) -> some View {
        let reading = reading(entry)
        let time = entry.date.formatted(date: .omitted, time: .shortened)
        return Button {
            opened = entry
        } label: {
            HStack(spacing: 12) {
                Group {
                    if let image = entry.image {
                        CodePicture(data: image, isLinear: entry.code.symbology.isLinear)
                            .frame(width: 44, height: entry.code.symbology.isLinear ? 30 : 44)
                            .padding(6)
                            .background(.white, in: .rect(cornerRadius: 12))
                    } else {
                        Image(systemName: reading.icon).foregroundStyle(Color.ink)
                            .frame(width: 56, height: 56)
                            .background(Color.fill, in: .rect(cornerRadius: 12))
                    }
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(reading.isPrivate ? reading.kind : reading.title)
                        .fontWeight(.semibold).foregroundStyle(Color.ink).lineLimit(2)
                    Text(verbatim: reading.cover ?? "\(reading.kind) · \(time)")
                        .font(.subheadline).foregroundStyle(Color.quiet)
                }
                Spacer(minLength: 0)
                Image(systemName: entry.isPinned ? "pin.fill" : "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(entry.isPinned ? Color.berry : Color.quiet)
                    .accessibilityLabel(entry.isPinned ? Text("Pinned") : Text(verbatim: ""))
            }
        }
        .listRowInsets(EdgeInsets(top: 10, leading: 10, bottom: 10, trailing: 14))
        .swipeActions(edge: .trailing) {
            Button("Delete", systemImage: "trash", role: .destructive) { recent.delete(entry) }
        }
        .swipeActions(edge: .leading) {
            if entry.isPinned {
                Button("Unpin", systemImage: "pin.slash") {
                    recent.unpin(entry.code, isPrivate: reading.isPrivate, keeps: preferences.keepsRecent)
                }
            } else {
                Button("Pin", systemImage: "pin") { recent.pin(entry.code, image: entry.image) }
            }
        }
    }

    private static func name(of day: Date) -> String {
        if Calendar.current.isDateInToday(day) { return String(localized: "Today") }
        if Calendar.current.isDateInYesterday(day) { return String(localized: "Yesterday") }
        return day.formatted(.dateTime.weekday(.wide).day().month(.wide))
    }
}
