import CoreGraphics
import Foundation

/// Keeps the tags still while the hand shakes: it follows each code from frame to frame, smooths
/// its corners, and holds a tag for a moment when the camera loses the code.
struct TagTracker {
    struct Tag: Identifiable, Equatable {
        let id: Int
        var code: SeenCode
        var lastSeen: TimeInterval
    }

    /// Off leaves the corners as the camera reports them, for the tests to compare.
    var isSteady = true
    /// How long a tag stays after its code was last seen.
    var hold: TimeInterval = 0.35

    private(set) var tags: [Tag] = []
    private var filters: [Int: [PointFilter]] = [:]
    private var nextID = 0

    mutating func update(_ seen: [SeenCode], at time: TimeInterval) {
        var free = Set(tags.indices)
        for code in seen {
            // Two jars can carry the same code: the nearest tag with this content is the same one.
            let match = free.filter {
                tags[$0].code.code == code.code
                    && tags[$0].code.corners.count == code.corners.count
            }
            .min { distance(tags[$0].code, code) < distance(tags[$1].code, code) }

            if let match {
                free.remove(match)
                tags[match].code.corners = smooth(code.corners, of: tags[match].id, at: time)
                tags[match].lastSeen = time
            } else {
                filters[nextID] = code.corners.map { PointFilter($0, at: time) }
                tags.append(Tag(id: nextID, code: code, lastSeen: time))
                nextID += 1
            }
        }
        expire(at: time)
    }

    /// Drops the tags whose codes are gone.
    mutating func expire(at time: TimeInterval) {
        tags.removeAll { time - $0.lastSeen > hold }
        let alive = Set(tags.map(\.id))
        filters = filters.filter { alive.contains($0.key) }
    }

    private mutating func smooth(_ corners: [CGPoint], of id: Int, at time: TimeInterval) -> [CGPoint] {
        corners.indices.map { index in
            let point = filters[id]![index].next(corners[index], at: time)
            return isSteady ? point : corners[index]
        }
    }

    private func distance(_ a: SeenCode, _ b: SeenCode) -> CGFloat {
        hypot(a.center.x - b.center.x, a.center.y - b.center.y)
    }
}

/// The One Euro filter: strong smoothing while a point is nearly still, little while it moves, so
/// a tag neither trembles nor drags behind. https://gery.casiez.net/1euro/
struct PointFilter {
    /// Lower is calmer at rest.
    static let minCutoff = 1.2
    /// Higher follows a fast movement more closely.
    static let beta = 0.02

    private var value: CGPoint
    private var speed = CGPoint.zero
    private var time: TimeInterval

    init(_ value: CGPoint, at time: TimeInterval) {
        self.value = value
        self.time = time
    }

    mutating func next(_ raw: CGPoint, at now: TimeInterval) -> CGPoint {
        let step = now - time
        guard step > 0 else { return value }
        let calm = Self.weight(cutoff: 1, step: step)
        speed.x += calm * ((raw.x - value.x) / step - speed.x)
        speed.y += calm * ((raw.y - value.y) / step - speed.y)
        let cutoff = Self.minCutoff + Self.beta * Double(hypot(speed.x, speed.y))
        let weight = Self.weight(cutoff: cutoff, step: step)
        value.x += weight * (raw.x - value.x)
        value.y += weight * (raw.y - value.y)
        time = now
        return value
    }

    private static func weight(cutoff: Double, step: TimeInterval) -> CGFloat {
        let r = 2 * Double.pi * cutoff * step
        return CGFloat(r / (r + 1))
    }
}
