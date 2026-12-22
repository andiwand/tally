import SwiftUI

/// The open label over the frozen picture. The code lifts off the picture and lands on the label.
struct LabelScreen: View {
    nonisolated static let space = "picture"

    let model: ScanModel
    let tags: [TagTracker.Tag]
    let selected: TagTracker.Tag
    let insets: EdgeInsets

    @Environment(Preferences.self) private var preferences
    @Environment(ProductNames.self) private var names
    @Environment(\.accessibilityReduceMotion) private var reducesMotion
    @State private var drag: CGFloat = 0
    @State private var images: [Code: Data] = [:]

    var body: some View {
        let code = selected.code.code
        VStack(alignment: .leading) {
            Button("Back", systemImage: "xmark", action: close)
                .buttonStyle(GlassButtonStyle())
                .padding(.leading, 22)
                .opacity(model.isLabelUp ? 1 : 0)
            Spacer(minLength: 12)
            LabelCard(
                code: code, image: images[code],
                reading: model.reading(code, cleansLinks: preferences.cleansLinks, names: names.names),
                flight: LabelCard.Flight(
                    from: reducesMotion ? nil : selected.code.box, hasLanded: model.isLabelUp)
            ) {
                if tags.count > 1 { picker }
            }
            .frame(maxWidth: 480)
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { height in
                withAnimation(.snappy) { model.labelHeight = height + bottom }
            }
            .padding(.horizontal, 10)
            .offset(y: drag)
            .gesture(
                DragGesture(minimumDistance: 12)
                    .onChanged { drag = max(0, $0.translation.height) }
                    .onEnded { value in
                        if value.translation.height > 90 || value.predictedEndTranslation.height > 240 {
                            close()
                        } else {
                            withAnimation(.snappy) { drag = 0 }
                        }
                    }
            )
            .frame(maxWidth: .infinity)
        }
        .padding(.top, insets.top + 8)
        .padding(.bottom, bottom)
        .accessibilityAddTraits(.isModal)
        .accessibilityAction(.escape, close)
        .onAppear {
            draw(selected)
            withAnimation(
                reducesMotion ? .easeOut(duration: 0.2) : .timingCurve(0.3, 1.1, 0.35, 1, duration: 0.45)
            ) { model.isLabelUp = true }
        }
        .onChange(of: selected.id) { draw(selected) }
    }

    private var bottom: CGFloat { max(insets.bottom - 20, 10) }

    /// The other codes of the picture, without going back.
    private var picker: some View {
        ScrollViewReader { reader in
            ScrollView(.horizontal, showsIndicators: false) {
                pickerButtons
            }
            .onChange(of: selected.id, initial: true) { _, id in reader.scrollTo(id) }
        }
    }

    private var pickerButtons: some View {
        HStack(spacing: 7) {
            ForEach(tags) { tag in
                let isOn = tag.id == selected.id
                let reading = model.reading(
                    tag.code.code, cleansLinks: preferences.cleansLinks, names: names.names)
                Button {
                    model.selected = tag.id
                } label: {
                    Text(reading.tag)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(isOn ? Color.onInk : Color.ink)
                        .padding(.horizontal, 16)
                        .frame(minHeight: 44)
                        .background(isOn ? Color.ink : Color.fill, in: .capsule)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(verbatim: "\(reading.kind), \(reading.tag)"))
                .accessibilityAddTraits(isOn ? .isSelected : [])
            }
        }
    }

    private func draw(_ tag: TagTracker.Tag) {
        let code = tag.code.code
        if images[code] == nil { images[code] = CodeImage.make(code, descriptor: tag.code.descriptor) }
    }

    private func close() {
        withAnimation(.easeIn(duration: 0.25)) {
            model.isLabelUp = false
        } completion: {
            model.close()
        }
    }
}

/// Shown instead of a label when a photo has no code.
struct NoCodeLabel: View {
    var choosePhoto: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("No code in this photo").font(.title2.bold()).accessibilityAddTraits(.isHeader)
            Text("It may be too small or blurred. A closer photo usually helps.").font(.subheadline)
            Button("Choose another photo", action: choosePhoto)
                .buttonStyle(MainButtonStyle())
                .padding(.top, 8)
        }
        .foregroundStyle(Color.ink)
        .padding(20)
        .frame(maxWidth: 480, alignment: .leading)
        .background(Color.label, in: .rect(cornerRadius: 34))
        .padding(.horizontal, 10)
    }
}
