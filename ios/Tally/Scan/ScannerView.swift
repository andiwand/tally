import AVFoundation
import SwiftUI

/// The test of the tags (PLAN.md, Next 1): do they hold still in a shaking hand? The switch at the
/// bottom shows the corners with and without smoothing.
struct ScannerView: View {
    @State private var tracker = TagTracker()
    @State private var picked: TagTracker.Tag?

    var body: some View {
        ZStack {
            CameraView(isFrozen: picked != nil) { seen in
                tracker.update(seen, at: ProcessInfo.processInfo.systemUptime)
            }
            ForEach(tracker.tags) { tag in
                CornerMarks(corners: tag.code.corners)
                    .stroke(.yellow, style: StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round))
                    .accessibilityHidden(true)
                TagButton(tag: tag) { picked = tag }
            }
        }
        .ignoresSafeArea()
        .background(.black)
        .overlay(alignment: .bottom) {
            Toggle("Steady tags", isOn: $tracker.isSteady)
                .padding(.horizontal, 18)
                .padding(.vertical, 10)
                .background(.regularMaterial, in: .capsule)
                .padding(.horizontal, 60)
                .padding(.bottom, 24)
        }
        .sheet(item: $picked) { tag in
            VStack(alignment: .leading, spacing: 12) {
                Text(TagLine.make(tag.code.payload)).font(.title.bold())
                Text(tag.code.payload).font(.callout.monospaced()).textSelection(.enabled)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .padding(24)
            .presentationDetents([.medium])
        }
    }
}

private struct TagButton: View {
    let tag: TagTracker.Tag
    let action: () -> Void

    var body: some View {
        let corners = tag.code.corners
        Button(TagLine.make(tag.code.payload), action: action)
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(.black)
            .lineLimit(1)
            .padding(.horizontal, 12)
            .frame(minHeight: 44)
            .background(.white, in: .rect(cornerRadius: 13))
            .shadow(radius: 8, y: 3)
            .fixedSize()
            .position(x: tag.code.center.x, y: (corners.map(\.y).max() ?? 0) + 34)
    }
}

/// The four corners of a code, open along its sides.
struct CornerMarks: Shape {
    var corners: [CGPoint]

    func path(in rect: CGRect) -> Path {
        var path = Path()
        guard corners.count == 4 else { return path }
        for index in 0..<4 {
            let corner = corners[index]
            path.move(to: corner.toward(corners[(index + 3) % 4], by: 0.22))
            path.addLine(to: corner)
            path.addLine(to: corner.toward(corners[(index + 1) % 4], by: 0.22))
        }
        return path
    }
}

extension CGPoint {
    fileprivate func toward(_ other: CGPoint, by part: CGFloat) -> CGPoint {
        CGPoint(x: x + (other.x - x) * part, y: y + (other.y - y) * part)
    }
}
