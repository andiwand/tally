import SwiftUI

/// The colours of design/2026-12-22-full-design.html.
extension Color {
    static let label = Color(light: 0xFFFFFF, dark: 0x1C1C1E)
    static let ink = Color(light: 0x111111, dark: 0xF5F5F7)
    static let onInk = Color(light: 0xFFFFFF, dark: 0x111111)
    static let quiet = Color(light: 0x66666C, dark: 0xA1A1A8)
    static let berry = Color(light: 0xB3263E, dark: 0xFF7D92)
    static let ground = Color(light: 0xF2F2F7, dark: 0x000000)
    static let line = Color(light: 0xCFCFD4, dark: 0x3E3E42)
    static let fill = Color(light: 0xEFEFF1, dark: 0x323236)
    /// Only ever outlines a code.
    static let outline = Color(light: 0xFFD60A, dark: 0xFFD60A)

    private init(light: UInt32, dark: UInt32) {
        self.init(
            uiColor: UIColor { traits in
                let value = traits.userInterfaceStyle == .dark ? dark : light
                return UIColor(
                    red: CGFloat(value >> 16 & 0xFF) / 255, green: CGFloat(value >> 8 & 0xFF) / 255,
                    blue: CGFloat(value & 0xFF) / 255, alpha: 1)
            })
    }
}

/// The one black button of a screen.
struct MainButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .multilineTextAlignment(.center)
            .foregroundStyle(Color.onInk)
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: 52)
            .background(Color.ink, in: .rect(cornerRadius: 26))
            .opacity(configuration.isPressed ? 0.7 : 1)
    }
}

/// A round button on the picture.
struct GlassButtonStyle: ButtonStyle {
    var isOn = false

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .labelStyle(.iconOnly)
            .font(.system(size: 20, weight: .medium))
            .foregroundStyle(isOn ? .black : .white)
            .frame(width: 52, height: 52)
            .background {
                if isOn { Circle().fill(.white) } else { Circle().fill(.ultraThinMaterial) }
            }
            .environment(\.colorScheme, .dark)
            .contentShape(.circle)
            .opacity(configuration.isPressed ? 0.6 : 1)
    }
}
