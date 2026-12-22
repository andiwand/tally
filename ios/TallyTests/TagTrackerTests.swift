import XCTest

@testable import Tally

final class TagTrackerTests: XCTestCase {
    private func code(_ payload: String, x: CGFloat, y: CGFloat = 300) -> SeenCode {
        SeenCode(
            code: Code(payload: payload, symbology: .qr),
            corners: [
                CGPoint(x: x, y: y), CGPoint(x: x + 100, y: y), CGPoint(x: x + 100, y: y + 100),
                CGPoint(x: x, y: y + 100),
            ])
    }

    /// The mean step between frames of a code that trembles by up to 3 points around one place.
    private func tremble(steady: Bool) -> CGFloat {
        var tracker = TagTracker()
        tracker.isSteady = steady
        var random = SystemRandomNumberGenerator()
        var last: CGFloat?
        var steps: [CGFloat] = []
        for frame in 0..<300 {
            let x = 100 + CGFloat.random(in: -3...3, using: &random)
            tracker.update([code("a", x: x)], at: Double(frame) / 30)
            let now = tracker.tags[0].code.corners[0].x
            if frame > 30, let last { steps.append(abs(now - last)) }
            last = now
        }
        return steps.reduce(0, +) / CGFloat(steps.count)
    }

    func testSmoothingCalmsTrembling() {
        XCTAssertLessThan(tremble(steady: true), tremble(steady: false) * 0.4)
    }

    func testTagFollowsAMovement() {
        var tracker = TagTracker()
        // 300 points in half a second, a quick pan.
        for frame in 0...15 {
            tracker.update([code("a", x: CGFloat(frame) * 20)], at: Double(frame) / 30)
        }
        XCTAssertEqual(tracker.tags[0].code.corners[0].x, 300, accuracy: 30)
    }

    func testTagIsHeldThenDropped() {
        var tracker = TagTracker()
        tracker.update([code("a", x: 0)], at: 0)
        tracker.update([], at: 0.3)
        XCTAssertEqual(tracker.tags.count, 1)
        tracker.update([], at: 0.4)
        XCTAssertTrue(tracker.tags.isEmpty)
    }

    func testTagGoesWithoutAnotherFrame() {
        var tracker = TagTracker()
        tracker.update([code("a", x: 0)], at: 0)
        tracker.expire(at: 0.4)
        XCTAssertTrue(tracker.tags.isEmpty)
    }

    func testTwoEqualCodesKeepTheirTags() {
        var tracker = TagTracker()
        tracker.update([code("jar", x: 0), code("jar", x: 200)], at: 0)
        let before = tracker.tags.map(\.id)
        // The camera reports them in the other order.
        tracker.update([code("jar", x: 202), code("jar", x: 2)], at: 1.0 / 30)
        XCTAssertEqual(tracker.tags.map(\.id), before)
        XCTAssertLessThan(tracker.tags[0].code.corners[0].x, 100)
    }
}
