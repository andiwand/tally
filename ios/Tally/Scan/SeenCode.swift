import CoreGraphics

/// A code the camera sees in one frame, with its corners in the coordinates of the preview.
struct SeenCode: Equatable {
    var payload: String
    var corners: [CGPoint]

    var center: CGPoint {
        let count = CGFloat(max(corners.count, 1))
        return CGPoint(
            x: corners.reduce(0) { $0 + $1.x } / count,
            y: corners.reduce(0) { $0 + $1.y } / count)
    }
}
