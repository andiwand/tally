import SwiftUI

/// The picture with a tag on every code, live or from a photo, and the label of one of them.
struct ScannerView: View {
    @Bindable var model: ScanModel
    /// Another screen lies on top.
    var isCovered: Bool
    var choosePhoto: () -> Void
    var chooseFile: () -> Void
    var openRecent: () -> Void
    var openCount: () -> Void

    @Environment(Preferences.self) private var preferences
    @Environment(CountStore.self) private var counts
    @Environment(ProductNames.self) private var names
    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var layout = LayoutMemory()
    @State private var reads = 0

    /// Remembers where the tags were in the last frame. It changes while the view is drawn, so it
    /// must not cause another drawing.
    private final class LayoutMemory {
        var layout = TagLayout()
    }

    /// The camera is on the screen, live or frozen.
    private var hasCamera: Bool { model.photo == nil || model.isDemo }
    private var isLive: Bool { hasCamera && !model.isFrozen }
    private var isCounting: Bool { model.mode == .count }

    var body: some View {
        GeometryReader { geometry in
            let insets = geometry.safeAreaInsets
            let size = CGSize(
                width: geometry.size.width + insets.leading + insets.trailing,
                height: geometry.size.height + insets.top + insets.bottom)
            let tags = visible(model.tags(in: size), in: size)
            let selected = tags.first { $0.id == model.selected }

            ZStack(alignment: .top) {
                picture(size: size, insets: insets, tags: tags, selected: selected)
                    .offset(y: shift(for: selected, in: size, insets: insets))
                shades
                controls(count: tags.count, only: tags.first)
                    .padding(.top, insets.top + 8)
                    .padding(.bottom, max(insets.bottom, 16) + 6)
                    .opacity(selected == nil ? 1 : 0)
                    .accessibilityHidden(selected != nil)
                    .allowsHitTesting(selected == nil)
                if let selected {
                    LabelScreen(
                        model: model, tags: tags, selected: selected, insets: insets)
                } else if let photo = model.photo, photo.codes.isEmpty {
                    NoCodeLabel(choosePhoto: choosePhoto)
                        .padding(.bottom, max(insets.bottom - 20, 10))
                        .frame(maxHeight: .infinity, alignment: .bottom)
                }
            }
            .frame(width: size.width, height: size.height)
            .coordinateSpace(.named(LabelScreen.space))
            .ignoresSafeArea()
        }
        .background(.black)
        .sensoryFeedback(trigger: reads) { _, _ in
            preferences.vibrates ? .impact(weight: .medium) : nil
        }
        .onChange(of: model.selected) { old, new in
            if old == nil, new != nil { reads += 1 }
        }
        .onChange(of: counts.total) { old, new in
            guard isCounting, new > old else { return }
            reads += 1
            AccessibilityNotification.Announcement(String(localized: "\(new) counted")).post()
        }
        .onChange(of: model.tracker.tags.map(\.id)) { announce() }
        // The camera stops under another screen, and its light with it.
        .onChange(of: isCovered) { model.isLightOn = false }
    }

    // MARK: The picture

    @ViewBuilder
    private func picture(
        size: CGSize, insets: EdgeInsets, tags: [TagTracker.Tag], selected: TagTracker.Tag?
    ) -> some View {
        ZStack(alignment: .topLeading) {
            if let photo = model.photo {
                Image(uiImage: photo.image).resizable()
                    .aspectRatio(contentMode: model.isDemo ? .fill : .fit)
                    .frame(width: size.width, height: size.height)
                    .clipped()
                    .accessibilityHidden(true)
            } else {
                CameraView(
                    isFrozen: model.isFrozen, isRunning: !isCovered, isLightOn: model.isLightOn
                ) { seen in
                    model.see(seen)
                }
                .accessibilityHidden(true)
            }
            Color.black.opacity(model.isLabelUp || model.photo?.codes.isEmpty == true ? 0.36 : 0)
                .frame(height: size.height * 2)
                .allowsHitTesting(false)
            ForEach(tags) { tag in
                if selected == nil || selected?.id == tag.id {
                    CornerMarks(corners: tag.code.corners)
                        .stroke(
                            Color.outline,
                            style: StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round))
                        .accessibilityHidden(true)
                }
            }
            if selected == nil {
                let frames = place(tags, in: size, insets: insets)
                ForEach(tags) { tag in
                    let reading = reading(tag)
                    let frame = frames[tag.id] ?? .zero
                    let box = tag.code.box.insetBy(dx: -8, dy: -8)
                    // The code itself can be tapped as well.
                    Color.clear.contentShape(.rect)
                        .frame(width: max(box.width, 44), height: max(box.height, 44))
                        .position(x: box.midX, y: box.midY)
                        .onTapGesture { tap(tag) }
                        .accessibilityHidden(true)
                    TagButton(reading: reading, count: count(of: reading)) { tap(tag) }
                        .frame(width: frame.width, height: frame.height)
                        .position(x: frame.midX, y: frame.midY)
                }
            }
        }
        .frame(width: size.width, height: size.height, alignment: .topLeading)
    }

    private func reading(_ tag: TagTracker.Tag) -> Reading {
        model.reading(tag.code.code, cleansLinks: preferences.cleansLinks, names: names.names)
    }

    /// While counting, a tap adds one more. What can't be counted opens as always.
    private func tap(_ tag: TagTracker.Tag) {
        let code = tag.code.code
        if isCounting, Content(code).itemKey(code) != nil { counts.add(code) } else { model.open(tag.id) }
    }

    private func count(of reading: Reading) -> Int? {
        guard isCounting, let key = reading.countKey else { return nil }
        return counts.count(of: key)
    }

    /// At most six, the nearest to the middle. An open one always stays.
    private func visible(_ tags: [TagTracker.Tag], in size: CGSize) -> [TagTracker.Tag] {
        let items = tags.map { TagLayout.Item(id: $0.id, box: $0.code.box, size: .zero) }
        let near = TagLayout.nearest(items, to: CGPoint(x: size.width / 2, y: size.height / 2))
        let ids = Set(near.map(\.id))
        return tags.filter { ids.contains($0.id) || $0.id == model.selected }
    }

    private func place(_ tags: [TagTracker.Tag], in size: CGSize, insets: EdgeInsets) -> [Int: CGRect] {
        let top = insets.top + 64
        let bottom = max(insets.bottom, 16) + (hasCamera ? 142 : 0)
        let bounds = CGRect(x: 8, y: top, width: size.width - 16, height: max(size.height - top - bottom, 44))
        let items = tags.map { tag in
            TagLayout.Item(
                id: tag.id, box: tag.code.box,
                size: TagButton.size(
                    reading(tag), count: count(of: reading(tag)), typeSize: typeSize, limit: bounds.width))
        }
        return layout.layout.place(items, in: bounds)
    }

    /// Moves the picture up, but only as far as the label would cover the code, and never so far
    /// that the code leaves at the top.
    private func shift(for tag: TagTracker.Tag?, in size: CGSize, insets: EdgeInsets) -> CGFloat {
        guard let box = tag?.code.box, model.isLabelUp else { return 0 }
        let free = size.height - model.labelHeight - 24
        return min(0, max(free - box.maxY, insets.top + 16 - box.minY))
    }

    private var shades: some View {
        VStack {
            LinearGradient(colors: [.black.opacity(0.5), .clear], startPoint: .top, endPoint: .bottom)
                .frame(height: 130)
            Spacer()
            LinearGradient(colors: [.clear, .black.opacity(0.6)], startPoint: .top, endPoint: .bottom)
                .frame(height: 220)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    // MARK: The buttons

    private func controls(count: Int, only: TagTracker.Tag?) -> some View {
        VStack {
            ZStack {
                HStack {
                    if isLive {
                        if CameraPreview.camera?.hasTorch == true || model.isDemo {
                            Button("Light", systemImage: model.isLightOn ? "bolt.fill" : "bolt") {
                                model.isLightOn.toggle()
                            }
                            .buttonStyle(GlassButtonStyle(isOn: model.isLightOn))
                            .accessibilityAddTraits(model.isLightOn ? .isSelected : [])
                        }
                    } else {
                        Button("Back to the camera", systemImage: "xmark") {
                            if model.photo != nil { model.leavePhoto() } else { model.close() }
                        }
                        .buttonStyle(GlassButtonStyle())
                    }
                    Spacer()
                }
                hint(count: count)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.white)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 15)
                    .padding(.vertical, 7)
                    .background(.ultraThinMaterial, in: .rect(cornerRadius: 18))
                    .environment(\.colorScheme, .dark)
                    .padding(.horizontal, 60)
            }
            .padding(.horizontal, 22)
            Spacer()
            if hasCamera {
                ModeSwitch(mode: model.mode) { model.change(to: $0) }
                    .padding(.bottom, 10)
                HStack {
                    Menu {
                        Button("Choose a photo", systemImage: "photo", action: choosePhoto)
                        Button("Choose a file", systemImage: "folder", action: chooseFile)
                    } label: {
                        Label("From a photo", systemImage: "photo")
                    }
                    .menuStyle(.button)
                    .buttonStyle(GlassButtonStyle())
                    .accessibilityIdentifier("picture")
                    Spacer()
                    if isCounting {
                        Button(action: openCount) {
                            RoundButton()
                                .overlay {
                                    Image(systemName: "list.bullet").font(.title2.weight(.semibold))
                                        .foregroundStyle(.black)
                                }
                        }
                        .accessibilityLabel("Show the list")
                        .accessibilityIdentifier("list")
                    } else {
                        Button {
                            if count == 1, let only {
                                model.open(only.id)
                            } else if count > 1 {
                                model.isFrozen = true
                            }
                        } label: {
                            RoundButton()
                        }
                        .accessibilityLabel("Freeze the picture")
                        .opacity(count == 0 || model.isFrozen ? 0.5 : 1)
                        .disabled(count == 0 || model.isFrozen)
                    }
                    Spacer()
                    Button("Recent", systemImage: "clock", action: openRecent)
                        .buttonStyle(GlassButtonStyle())
                        .accessibilityIdentifier("recent")
                }
                .padding(.horizontal, 34)
                .frame(maxWidth: 480)
            }
        }
    }

    @ViewBuilder private func hint(count: Int) -> some View {
        if model.photo?.codes.isEmpty == true {
            EmptyView()
        } else if isCounting, counts.total > 0 {
            Text("\(counts.total) counted")
        } else if count > 1, !isCounting {
            Text("\(count) codes. Tap one.")
        } else if !hasCamera {
            Text("From a photo")
        } else if count == 0 {
            Text("Point at a code")
        }
    }

    /// VoiceOver speaks each new code once.
    private func announce() {
        guard UIAccessibility.isVoiceOverRunning, isLive, !isCounting else { return }
        for code in model.unspoken() {
            let reading = model.reading(code, cleansLinks: preferences.cleansLinks, names: names.names)
            AccessibilityNotification.Announcement("\(reading.kind): \(reading.tag)").post()
        }
    }
}

/// The large button of the camera.
private struct RoundButton: View {
    var body: some View {
        Circle().fill(.white).padding(7).overlay(Circle().stroke(.white, lineWidth: 4))
            .frame(width: 78, height: 78)
    }
}

/// Scan one code, or count many.
private struct ModeSwitch: View {
    let mode: ScanModel.Mode
    let change: (ScanModel.Mode) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(ScanModel.Mode.allCases, id: \.self) { item in
                Button {
                    change(item)
                } label: {
                    Text(item == .scan ? "Scan" : "Count")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(item == mode ? .black : .white)
                        .padding(.horizontal, 18)
                        .frame(minWidth: 84, minHeight: 36)
                        .background(item == mode ? .white : .clear, in: .capsule)
                        .frame(minHeight: 44)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("mode-" + item.rawValue)
                .accessibilityAddTraits(item == mode ? .isSelected : [])
            }
        }
        .padding(.horizontal, 4)
        .background(.ultraThinMaterial, in: .capsule)
        .environment(\.colorScheme, .dark)
    }
}

struct TagButton: View {
    let reading: Reading
    /// While counting: how many so far.
    var count: Int?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: reading.icon)
                Text(reading.tag).layoutPriority(1)
                if let count {
                    Text(verbatim: "× \(count)").foregroundStyle(Color.berry).layoutPriority(2)
                } else if let detail = reading.tagDetail {
                    Text(detail).font(.footnote).opacity(0.7)
                }
            }
            .font(.subheadline.weight(.semibold))
            .lineLimit(1)
            .foregroundStyle(Color.ink)
            .padding(.horizontal, 11)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color.label.opacity(0.97), in: .rect(cornerRadius: 13))
            .shadow(color: .black.opacity(0.35), radius: 9, y: 5)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("tag")
        .accessibilityLabel(Text(verbatim: [reading.kind, reading.tag, count.map(String.init) ?? reading.tagDetail ?? ""]
            .filter { !$0.isEmpty }.joined(separator: ", ")))
        .accessibilityHint(count == nil ? Text("Reads the code") : Text("Adds one"))
    }

    /// Its size, needed before it is drawn to find a free place.
    static func size(_ reading: Reading, count: Int?, typeSize: DynamicTypeSize, limit: CGFloat) -> CGSize {
        let traits = UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(typeSize))
        func font(_ style: UIFont.TextStyle, _ weight: UIFont.Weight) -> UIFont {
            let size = UIFont.preferredFont(forTextStyle: style, compatibleWith: traits).pointSize
            return .systemFont(ofSize: size, weight: weight)
        }
        func width(_ text: String, _ font: UIFont) -> CGFloat {
            (text as NSString).size(withAttributes: [.font: font]).width
        }
        let main = font(.subheadline, .semibold)
        var total = 22 + main.pointSize * 1.5 + 8 + width(reading.tag, main) + 4
        if let count {
            total += 8 + width("× \(count)", main) + 2
        } else if let detail = reading.tagDetail { total += 8 + width(detail, font(.footnote, .regular)) + 2 }
        return CGSize(width: min(total.rounded(.up), limit), height: max(44, main.lineHeight + 20))
    }
}

/// The four corners of a code, open along its sides, a little outside of it.
struct CornerMarks: Shape {
    var corners: [CGPoint]

    func path(in rect: CGRect) -> Path {
        var path = Path()
        guard corners.count == 4 else { return path }
        let middle = CGPoint(
            x: corners.reduce(0) { $0 + $1.x } / 4, y: corners.reduce(0) { $0 + $1.y } / 4)
        let outer = corners.map {
            CGPoint(x: $0.x + ($0.x > middle.x ? 6 : -6), y: $0.y + ($0.y > middle.y ? 6 : -6))
        }
        for index in 0..<4 {
            let corner = outer[index]
            path.move(to: corner.toward(outer[(index + 3) % 4], by: 0.25))
            path.addLine(to: corner)
            path.addLine(to: corner.toward(outer[(index + 1) % 4], by: 0.25))
        }
        return path
    }
}

extension CGPoint {
    fileprivate func toward(_ other: CGPoint, by part: CGFloat) -> CGPoint {
        CGPoint(x: x + (other.x - x) * part, y: y + (other.y - y) * part)
    }
}
