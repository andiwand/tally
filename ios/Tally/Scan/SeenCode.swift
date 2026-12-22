import CoreGraphics
import CoreImage

/// A code in one frame or in a photo. Its corners are in the coordinates of the view that shows it.
struct SeenCode: Equatable {
    var code: Code
    var corners: [CGPoint]
    /// The modules of the code, to draw it again. Not every kind has them.
    var descriptor: CIBarcodeDescriptor?

    var center: CGPoint {
        let count = CGFloat(max(corners.count, 1))
        return CGPoint(
            x: corners.reduce(0) { $0 + $1.x } / count,
            y: corners.reduce(0) { $0 + $1.y } / count)
    }

    /// Adds a code unless it is there already: iOS can report one code several times, bars as flat
    /// strips one above the other, and ITF-14 under two names.
    static func add(_ new: SeenCode, to seen: inout [SeenCode]) {
        let reach = new.box.insetBy(
            dx: 0, dy: new.code.symbology.isLinear ? -max(new.box.width / 2, 1) : -1)
        if !seen.contains(where: { $0.code == new.code && $0.box.intersects(reach) }) { seen.append(new) }
    }

    var box: CGRect {
        guard let first = corners.first else { return .null }
        return corners.reduce(CGRect(origin: first, size: .zero)) {
            $0.union(CGRect(origin: $1, size: .zero))
        }
    }
}
