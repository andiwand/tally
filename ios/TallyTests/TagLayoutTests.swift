import XCTest

@testable import Tally

final class TagLayoutTests: XCTestCase {
    private let bounds = CGRect(x: 8, y: 100, width: 377, height: 600)

    private func item(_ id: Int, _ box: CGRect) -> TagLayout.Item {
        TagLayout.Item(id: id, box: box, size: CGSize(width: 150, height: 44))
    }

    func testBelowThenAbove() {
        var layout = TagLayout()
        let high = item(0, CGRect(x: 100, y: 200, width: 100, height: 100))
        XCTAssertEqual(layout.place([high], in: bounds)[0]!.minY, 300 + TagLayout.gap)
        var other = TagLayout()
        let low = item(0, CGRect(x: 100, y: 590, width: 100, height: 100))
        XCTAssertEqual(other.place([low], in: bounds)[0]!.maxY, 590 - TagLayout.gap)
    }

    func testTagsCoverNeitherCodesNorEachOther() {
        var layout = TagLayout()
        let items = [
            item(0, CGRect(x: 20, y: 300, width: 80, height: 80)),
            item(1, CGRect(x: 120, y: 300, width: 80, height: 80)),
            item(2, CGRect(x: 20, y: 440, width: 80, height: 80)),
        ]
        let frames = layout.place(items, in: bounds)
        for (id, frame) in frames {
            XCTAssertTrue(bounds.contains(frame))
            for item in items { XCTAssertFalse(frame.intersects(item.box)) }
            for (other, second) in frames where other != id { XCTAssertFalse(frame.intersects(second)) }
        }
    }

    func testATagKeepsItsSide() {
        var layout = TagLayout()
        _ = layout.place([item(0, CGRect(x: 100, y: 590, width: 100, height: 100))], in: bounds)
        XCTAssertEqual(layout.sides[0], .above)
        _ = layout.place([item(0, CGRect(x: 100, y: 400, width: 100, height: 100))], in: bounds)
        XCTAssertEqual(layout.sides[0], .above)
    }

    func testAtMostSixTheNearest() {
        let items = (0..<9).map { item($0, CGRect(x: CGFloat($0) * 100, y: 0, width: 10, height: 10)) }
        XCTAssertEqual(TagLayout.nearest(items, to: .zero).map(\.id), Array(0..<6))
    }

    func testATagStepsAsideForAnother() {
        var layout = TagLayout()
        // Two codes side by side, with bars below them.
        let items = [
            item(0, CGRect(x: 60, y: 300, width: 80, height: 80)),
            item(1, CGRect(x: 160, y: 300, width: 80, height: 80)),
            item(2, CGRect(x: 20, y: 400, width: 260, height: 60)),
        ]
        let frames = layout.place(items, in: CGRect(x: 0, y: 0, width: 300, height: 600))
        XCTAssertFalse(frames[0]!.intersects(frames[1]!))
        XCTAssertFalse(items.contains { $0.box.intersects(frames[1]!) })
    }
}
