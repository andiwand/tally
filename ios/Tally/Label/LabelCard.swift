import SwiftUI

/// The label of a code: its kind, the one line that matters, one sentence, the details, one action.
struct LabelCard<Header: View>: View {
    /// The way of the code from the picture to the label.
    struct Flight {
        /// Its place in the picture, before the picture moves. Nil: it does not fly.
        var from: CGRect?
        var hasLanded = true
    }

    let code: Code
    let image: Data?
    let reading: Reading
    var flight = Flight()
    /// Off when it is read again from Recent, which must not move it to the top.
    var notes = true
    @ViewBuilder var header: Header

    @Environment(Preferences.self) private var preferences
    @Environment(RecentStore.self) private var recent
    @Environment(ProductNames.self) private var names
    @Environment(\.dynamicTypeSize) private var typeSize
    @Environment(\.scenePhase) private var scenePhase
    @State private var showsSecrets = false
    @State private var showsLarge = false
    @State private var contact: ContactCard?
    @State private var calendarEntry: CalendarEntry?
    @State private var asksForEntry = false
    @State private var asksForName = false
    @State private var newName = ""
    @State private var shared: SharedText?
    @State private var message: String?

    private struct SharedText: Identifiable {
        var id: String { text }
        var text: String
    }

    var body: some View {
        ViewThatFits(in: .vertical) {
            content
            ScrollView { content }.scrollBounceBehavior(.basedOnSize)
                .clipShape(.rect(cornerRadius: 34))
        }
        .background {
            RoundedRectangle(cornerRadius: 34)
                .fill(Color.label)
                .shadow(color: .black.opacity(notes ? 0.28 : 0), radius: 20)
                .opacity(flight.hasLanded ? 1 : 0)
        }
        .onChange(of: code, initial: true) {
            showsSecrets = false
            message = nil
            note(in: recent)
        }
        .onChange(of: scenePhase) {
            // iOS takes a picture of the app when it leaves the screen.
            if scenePhase != .active { showsSecrets = false }
        }
        .onChange(of: image) {
            // The picture is drawn a moment after the label opens.
            note(in: recent)
        }
        .fullScreenCover(isPresented: $showsLarge) {
            if let image { LargeCodeView(code: code, image: image, reading: reading) }
        }
        .sheet(item: $contact) { ContactSheet(card: $0).ignoresSafeArea() }
        .sheet(item: $calendarEntry) { entry in
            CalendarSheet(entry: entry) { say(String(localized: "Added to the calendar.")) }.ignoresSafeArea()
        }
        .confirmationDialog("Which one?", isPresented: $asksForEntry, titleVisibility: .visible) {
            if case .addToCalendar(let entries) = reading.action {
                ForEach(entries) { entry in Button(entry.label) { calendarEntry = entry } }
            }
        }
        .alert("What do you call it?", isPresented: $asksForName) {
            TextField("Name", text: $newName)
            Button("Save") { if let key = reading.itemKey { names.set(newName, for: key) } }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("The name shows up wherever this product is scanned. It stays on this phone.")
        }
        .sheet(item: $shared) { ShareSheet(items: [$0.text]).presentationDetents([.medium, .large]) }
    }

    private func note(in recent: RecentStore) {
        guard notes else { return }
        recent.note(code, image: image, isPrivate: reading.isPrivate, keeps: preferences.keepsRecent)
    }

    private var isPinned: Bool { recent.entry(for: code)?.isPinned ?? false }

    private var content: some View {
        VStack(alignment: .leading, spacing: 0) {
            Group {
                header.padding(.bottom, 14)
            }
            .opacity(flight.hasLanded ? 1 : 0)
            HStack(alignment: .top, spacing: 14) {
                VStack(alignment: .leading, spacing: 6) {
                    Label(reading.kind, systemImage: reading.icon)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(Color.berry)
                    // A site keeps together: "pay-ticket" does not break at its hyphen.
                    Text(reading.title.replacing("-", with: "\u{2011}"))
                        .font(reading.title.count > 16 ? .title2.bold() : .title.bold())
                        .accessibilityLabel(reading.title)
                        .accessibilityAddTraits(.isHeader)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .opacity(flight.hasLanded ? 1 : 0)
                if let image { picture(image) }
            }
            Group {
                note.padding(.top, 10)
                rows.padding(.top, 13)
                DashedLine().stroke(Color.line, style: StrokeStyle(lineWidth: 2, dash: [5, 4]))
                    .frame(height: 2)
                    .padding(.horizontal, -20)
                    .padding(.top, 4)
                    .padding(.bottom, 14)
                actions
                Text(message ?? keepLine)
                    .font(.footnote)
                    .foregroundStyle(Color.quiet)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 12)
            }
            .opacity(flight.hasLanded ? 1 : 0)
        }
        .foregroundStyle(Color.ink)
        .padding(20)
    }

    private func picture(_ data: Data) -> some View {
        let from = flight.from
        let hasLanded = flight.hasLanded
        let isLinear = code.symbology.isLinear
        let side: CGFloat = typeSize.isAccessibilitySize ? 70 : 86
        return CodePicture(data: data, isLinear: isLinear)
            .frame(width: isLinear ? side + 30 : side, height: isLinear ? side * 0.6 : side)
            .visualEffect { content, proxy in
                let place = proxy.frame(in: .named(LabelScreen.space))
                let isAway = !hasLanded && from != nil && place.width > 0
                let box = from ?? place
                return
                    content
                    .scaleEffect(isAway ? max(box.width, 20) / place.width : 1)
                    .offset(
                        x: isAway ? box.midX - place.midX : 0, y: isAway ? box.midY - place.midY : 0)
            }
            .opacity(hasLanded || from != nil ? 1 : 0)
            .zIndex(1)
    }

    private var note: some View {
        HStack(alignment: .firstTextBaseline, spacing: 9) {
            if reading.isUnusual {
                Image(systemName: "eye").foregroundStyle(Color.berry).accessibilityLabel("Unusual")
            }
            Text(reading.note)
        }
        .font(.subheadline)
        .frame(maxWidth: reading.isUnusual ? .infinity : nil, alignment: .leading)
        .padding(.horizontal, reading.isUnusual ? 12 : 0)
        .padding(.vertical, reading.isUnusual ? 11 : 0)
        .background(reading.isUnusual ? Color.berry.opacity(0.13) : .clear, in: .rect(cornerRadius: 14))
    }

    private var rows: some View {
        VStack(spacing: 0) {
            ForEach(Array(reading.rows.enumerated()), id: \.offset) { _, row in
                Divider().overlay(Color.line)
                let layout =
                    typeSize.isAccessibilitySize
                    ? AnyLayout(VStackLayout(alignment: .leading, spacing: 2))
                    : AnyLayout(HStackLayout(alignment: .firstTextBaseline, spacing: 16))
                layout {
                    Text(row.name).foregroundStyle(Color.quiet)
                        .fixedSize(horizontal: !typeSize.isAccessibilitySize, vertical: true)
                    value(row)
                        .frame(maxWidth: .infinity, alignment: typeSize.isAccessibilitySize ? .leading : .trailing)
                }
                .font(.subheadline)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.vertical, 11)
            }
        }
    }

    @ViewBuilder private func value(_ row: Reading.Row) -> some View {
        if row.isSecret {
            HStack(spacing: 2) {
                Text(showsSecrets ? row.value : "••••••••")
                    .fontWeight(.medium)
                    .accessibilityLabel(showsSecrets ? Text(row.value) : Text("Hidden"))
                Button(
                    showsSecrets ? "Hide: \(row.name)" : "Show: \(row.name)",
                    systemImage: showsSecrets ? "eye.slash" : "eye"
                ) { showsSecrets.toggle() }
                .labelStyle(.iconOnly)
                .foregroundStyle(Color.berry)
                .frame(width: 44, height: 44)
                .padding(.vertical, -12)
                .padding(.trailing, -10)
            }
        } else {
            Text(row.value)
                .fontWeight(.medium)
                .multilineTextAlignment(typeSize.isAccessibilitySize ? .leading : .trailing)
                .lineLimit(8)
                .fixedSize(horizontal: false, vertical: true)
                .textSelection(.enabled)
        }
    }

    private var actions: some View {
        HStack(spacing: 9) {
            Button(actionName) { act() }.buttonStyle(MainButtonStyle())
                .accessibilityIdentifier("action")
            Menu {
                Button("Copy", systemImage: "doc.on.doc") { copy(reading.copyText) }
                Button("Share", systemImage: "square.and.arrow.up") {
                    shared = SharedText(text: reading.copyText)
                }
                if let key = reading.itemKey {
                    Button(names[key] == nil ? "Give it a name" : "Change the name", systemImage: "pencil") {
                        newName = names[key] ?? ""
                        asksForName = true
                    }
                }
                if image != nil {
                    Button("Show the code large", systemImage: "arrow.up.left.and.arrow.down.right") {
                        showsLarge = true
                    }
                }
            } label: {
                RoundIcon(name: "square.and.arrow.up", isOn: false)
            }
            .accessibilityLabel("Copy and share")
            Button {
                if isPinned {
                    recent.unpin(code, isPrivate: reading.isPrivate, keeps: preferences.keepsRecent)
                } else {
                    recent.pin(code, image: image)
                }
            } label: {
                RoundIcon(name: isPinned ? "pin.fill" : "pin", isOn: isPinned)
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("pin")
            .accessibilityLabel("Pin in Recent")
            .accessibilityAddTraits(isPinned ? .isSelected : [])
        }
    }

    private var keepLine: String {
        if isPinned { return String(localized: "Pinned. It stays in Recent.") }
        if reading.isPrivate { return String(localized: "Private, so not kept. Pin it to keep it.") }
        if !preferences.keepsRecent { return String(localized: "Recent is off, so this is not kept.") }
        return String(localized: "In Recent for \(Preferences.span(preferences.keepDays)).")
    }

    // MARK: What the button does

    /// The code can't always be drawn again.
    private var actionName: String {
        reading.action == .showCode && image == nil ? String(localized: "Copy text") : reading.actionName
    }

    private func act() {
        switch reading.action {
        case .open(let url):
            Task {
                if await !UIApplication.shared.open(url) {
                    say(String(localized: "No app on this device opens it. It can be copied instead."))
                }
            }
        case .copy(let text): copy(text)
        case .add(let card): contact = card
        case .search(let words): Task { await WebSearch.open(words) }
        case .showCode: if image == nil { copy(reading.copyText) } else { showsLarge = true }
        case .addToCalendar(let entries):
            if entries.count == 1 { calendarEntry = entries[0] } else { asksForEntry = true }
        case .join(let wifi): Task { say(await WifiJoiner.join(wifi)) }
        }
    }

    private func copy(_ text: String) {
        Clipboard.copy(text, isPrivate: reading.isPrivate)
        say(
            reading.isPrivate
                ? String(localized: "Copied, for ten minutes and on this phone only.")
                : String(localized: "Copied."))
    }

    private func say(_ text: String?) {
        guard let text else { return }
        message = text
        AccessibilityNotification.Announcement(text).post()
    }
}

/// A code, always black on white, so that others can scan it in dark mode too.
struct CodePicture: View {
    let data: Data
    let isLinear: Bool

    var body: some View {
        if let image = UIImage(data: data) {
            let picture = Image(uiImage: image).interpolation(.none).resizable()
            Group {
                // Bars have no height of their own: they fill the frame.
                if isLinear { picture } else { picture.scaledToFit() }
            }
            .background(.white)
            .accessibilityHidden(true)
        }
    }
}

private struct RoundIcon: View {
    let name: String
    let isOn: Bool

    var body: some View {
        Image(systemName: name)
            .font(.system(size: 19, weight: .medium))
            .foregroundStyle(isOn ? Color.label : Color.ink)
            .frame(width: 52, height: 52)
            .background(isOn ? Color.berry : Color.fill, in: .circle)
    }
}

/// Where the label would be torn off.
private struct DashedLine: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.midY))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.midY))
        }
    }
}
