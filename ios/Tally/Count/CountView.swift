import SwiftUI

/// The list of a count, with tally strokes, to correct and to share.
struct CountView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(CountStore.self) private var counts
    @Environment(ProductNames.self) private var names
    @State private var edited: CountStore.Line?
    @State private var shared: SharedFile?
    @State private var asksToClear = false

    private struct SharedFile: Identifiable {
        var id: URL { url }
        var url: URL
    }

    var body: some View {
        NavigationStack {
            Group {
                if counts.lines.isEmpty { empty } else { list }
            }
            .navigationTitle("Count")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Done") { dismiss() } }
                ToolbarItem(placement: .primaryAction) {
                    Button("Share list", systemImage: "square.and.arrow.up", action: share)
                        .disabled(counts.lines.isEmpty)
                }
            }
        }
        .tint(Color.berry)
        .sheet(item: $edited) { LineEditor(line: $0).presentationDetents([.medium, .large]) }
        .sheet(item: $shared, onDismiss: deleteFiles) {
            ShareSheet(items: [$0.url]).presentationDetents([.medium, .large])
        }
    }

    private var empty: some View {
        ContentUnavailableView {
            Text("Nothing counted yet")
        } description: {
            Text("Each code that comes into view adds one. Payments, Wi-Fi and other private codes are left out.")
        }
        .background(Color.ground)
    }

    private var list: some View {
        List {
            Section {
                ForEach(counts.lines) { line in row(line) }
                    .onDelete { places in
                        for key in places.map({ counts.lines[$0].key }) { counts.set(key, to: 0) }
                    }
            } header: {
                Text("\(counts.total) counted").textCase(nil).font(.subheadline.weight(.semibold))
            } footer: {
                Text("Tap a line to correct its number or to give it a name.")
            }
            Section {
                Button("Start a new count", role: .destructive) { asksToClear = true }
                    .confirmationDialog(
                        "Delete this list and start again?", isPresented: $asksToClear, titleVisibility: .visible
                    ) {
                        Button("Delete the list", role: .destructive) { counts.clear() }
                    }
            }
        }
    }

    private func row(_ line: CountStore.Line) -> some View {
        let reading = Reading(line.code, names: names.names)
        let title = names[line.key] ?? reading.lineTitle(line)
        return Button {
            edited = line
        } label: {
            HStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(title).fontWeight(.semibold).foregroundStyle(Color.ink).lineLimit(2)
                    TallyMarks(count: line.count)
                        .stroke(Color.berry, style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                        .frame(height: 18)
                        .accessibilityHidden(true)
                }
                Text(verbatim: "\(line.count)").font(.title3.bold().monospacedDigit()).foregroundStyle(Color.ink)
            }
            .accessibilityElement(children: .combine)
        }
        .accessibilityIdentifier("line")
    }

    private func share() {
        let head = [
            String(localized: "Name"), String(localized: "Code"), String(localized: "Kind"),
            String(localized: "Number"),
        ]
        let rows = counts.lines.map { line in
            let reading = Reading(line.code)
            return [names[line.key] ?? "", line.key, reading.kind, String(line.count)]
        }
        shared = CountTable.file([head] + rows).map { SharedFile(url: $0) }
    }

    /// The other app has its own copy by now.
    private func deleteFiles() {
        let folder = URL.temporaryDirectory
        for file in (try? FileManager.default.contentsOfDirectory(at: folder, includingPropertiesForKeys: nil)) ?? []
        where file.pathExtension == "csv" { try? FileManager.default.removeItem(at: file) }
    }
}

extension Reading {
    /// A line stands for the product, not for the one pack that was counted first.
    func lineTitle(_ line: CountStore.Line) -> String {
        if case .pack = Content(line.code) { return line.key }
        return title
    }
}

/// The number and the name of one line.
private struct LineEditor: View {
    let line: CountStore.Line

    @Environment(\.dismiss) private var dismiss
    @Environment(CountStore.self) private var counts
    @Environment(ProductNames.self) private var names
    @State private var count = 0
    @State private var name = ""

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Name", text: $name)
                    Stepper(value: $count, in: 0...9999) {
                        HStack {
                            Text("Number")
                            Spacer()
                            TextField("Number", value: $count, format: .number.grouping(.never))
                                .keyboardType(.numberPad)
                                .multilineTextAlignment(.trailing)
                                .fontWeight(.semibold)
                                .frame(maxWidth: 90)
                        }
                    }
                } footer: {
                    Text(count == 0 ? "At 0, the line goes away." : "The name shows up wherever this product is scanned. It stays on this phone.")
                }
            }
            .navigationTitle(Reading(line.code).lineTitle(line))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        names.set(name, for: line.key)
                        counts.set(line.key, to: min(max(count, 0), 9999))
                        dismiss()
                    }
                }
            }
        }
        .tint(Color.berry)
        .onAppear {
            count = line.count
            name = names[line.key] ?? ""
        }
    }
}

/// Strokes in groups of five, as many as fit on one line.
struct TallyMarks: Shape {
    var count: Int

    func path(in rect: CGRect) -> Path {
        var path = Path()
        let step: CGFloat = 6
        let group = step * 4 + 10
        let fit = max(1, Int(rect.width / group)) * 5
        for index in 0..<min(count, fit) {
            let start = rect.minX + 2 + CGFloat(index / 5) * group
            if index % 5 == 4 {
                path.move(to: CGPoint(x: start - 3, y: rect.maxY - 4))
                path.addLine(to: CGPoint(x: start + step * 3 + 3, y: rect.minY + 4))
            } else {
                let x = start + CGFloat(index % 5) * step
                path.move(to: CGPoint(x: x, y: rect.minY + 1))
                path.addLine(to: CGPoint(x: x, y: rect.maxY - 1))
            }
        }
        return path
    }
}
