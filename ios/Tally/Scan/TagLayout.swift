import CoreGraphics

/// Where the tags go: never on a code, never on each other, always within reach. A tag sits below
/// its code, else above it, else at its side.
struct TagLayout {
    enum Side: CaseIterable {
        case below, above, right, left
    }
    struct Item {
        var id: Int
        var box: CGRect
        var size: CGSize
    }

    static let most = 6
    static let gap: CGFloat = 14

    /// The last side of each tag. It stays there while it can, so tags don't jump about.
    private(set) var sides: [Int: Side] = [:]

    /// The items nearest to the middle, at most six.
    static func nearest(_ items: [Item], to middle: CGPoint) -> [Item] {
        guard items.count > most else { return items }
        func distance(_ item: Item) -> CGFloat { hypot(item.box.midX - middle.x, item.box.midY - middle.y) }
        return Array(items.sorted { distance($0) < distance($1) }.prefix(most))
    }

    mutating func place(_ items: [Item], in bounds: CGRect) -> [Int: CGRect] {
        var frames: [Int: CGRect] = [:]
        var next: [Int: Side] = [:]
        // In the order of their IDs, so that the same tag gives way every time.
        for item in items.sorted(by: { $0.id < $1.id }) {
            var order = Side.allCases
            if let last = sides[item.id] {
                order.removeAll { $0 == last }
                order.insert(last, at: 0)
            }
            let codes = items.map { $0.box.insetBy(dx: -4, dy: -4) }
            // One step further out only when a tag is in the way.
            let options = [0, 1].flatMap { step in order.map { ($0, Self.frame(item, $0, in: bounds, step: step)) } }
                .filter { _, frame in bounds.contains(frame) && !codes.contains { $0.intersects(frame) } }
            // In a crowd, two tags may touch before one covers a code.
            let choice =
                options.first { _, frame in !frames.values.contains { $0.intersects(frame) } }
                ?? options.first
            let side = choice?.0 ?? .below
            frames[item.id] = choice?.1 ?? Self.clamp(Self.frame(item, side, in: bounds), into: bounds)
            next[item.id] = side
        }
        sides = next
        return frames
    }

    private static func frame(_ item: Item, _ side: Side, in bounds: CGRect, step: CGFloat = 0) -> CGRect {
        let away = step * (item.size.height + gap)
        let (box, size) = (item.box, item.size)
        var frame = CGRect(
            x: box.midX - size.width / 2, y: box.midY - size.height / 2, width: size.width, height: size.height)
        switch side {
        case .below: frame.origin.y = box.maxY + gap + away
        case .above: frame.origin.y = box.minY - gap - size.height - away
        case .right: frame.origin.x = box.maxX + gap
        case .left: frame.origin.x = box.minX - gap - size.width
        }
        if side == .below || side == .above {
            // Along the code, a tag may slide to stay on the screen.
            frame.origin.x = min(max(frame.minX, bounds.minX), max(bounds.minX, bounds.maxX - size.width))
        }
        return frame
    }

    private static func clamp(_ frame: CGRect, into bounds: CGRect) -> CGRect {
        CGRect(
            x: min(max(frame.minX, bounds.minX), max(bounds.minX, bounds.maxX - frame.width)),
            y: min(max(frame.minY, bounds.minY), max(bounds.minY, bounds.maxY - frame.height)),
            width: frame.width, height: frame.height)
    }
}
