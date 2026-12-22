import SwiftUI

/// The code as large as the screen, for another phone to scan.
struct LargeCodeView: View {
    let code: Code
    let image: Data
    let reading: Reading

    @Environment(\.dismiss) private var dismiss
    @State private var shared: SharedImage?
    @State private var brightness: CGFloat?

    private struct SharedImage: Identifiable {
        let id = UUID()
        var image: UIImage
    }

    var body: some View {
        VStack(spacing: 12) {
            Spacer()
            CodePicture(data: image, isLinear: code.symbology.isLinear)
                .frame(maxWidth: 420, maxHeight: code.symbology.isLinear ? 140 : 420)
            Text(reading.title).font(.title2.bold()).padding(.top, 10)
                .lineLimit(3)
            Text("For another phone to scan. The screen is at full brightness.")
                .font(.subheadline).foregroundStyle(Color.quiet)
            Spacer()
            Button("Share") {
                shared = CodeImage.large(image, isLinear: code.symbology.isLinear)
                    .map { SharedImage(image: $0) }
            }
            .buttonStyle(MainButtonStyle())
            Button("Close") { dismiss() }
                .font(.headline)
                .foregroundStyle(Color.ink)
                .frame(minHeight: 48)
        }
        .multilineTextAlignment(.center)
        .foregroundStyle(Color.ink)
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 34)
        .background(.white)
        .environment(\.colorScheme, .light)
        .sheet(item: $shared) { ShareSheet(items: [$0.image]).presentationDetents([.medium, .large]) }
        .onAppear {
            brightness = Self.screen?.brightness
            Self.screen?.brightness = 1
        }
        .onDisappear(perform: restore)
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.willResignActiveNotification)) {
            _ in restore()
        }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) {
            _ in Self.screen?.brightness = 1
        }
    }

    private func restore() {
        if let brightness { Self.screen?.brightness = brightness }
    }

    private static var screen: UIScreen? {
        UIApplication.shared.connectedScenes.lazy.compactMap { ($0 as? UIWindowScene)?.screen }.first
    }
}
