import XCTest

@testable import Tally

@MainActor
final class CountTests: XCTestCase {
    private let folder = URL.temporaryDirectory.appending(path: UUID().uuidString)
    private var file: URL { folder.appending(path: "count.json") }
    private let jar = Code(payload: "4012345678901", symbology: .ean13)

    private func pack(_ serial: String) -> Code {
        Code(payload: "010401234567890117270331" + "21" + serial, symbology: .dataMatrix)
    }

    private func tag(_ id: Int, _ code: Code, x: CGFloat) -> TagTracker.Tag {
        let corners = [(0, 0), (100, 0), (100, 60), (0, 60)].map { CGPoint(x: x + $0.0, y: 300 + $0.1) }
        return TagTracker.Tag(id: id, code: SeenCode(code: code, corners: corners), lastSeen: 0)
    }

    func testTheSameProductIsOneLine() {
        let store = CountStore(file: file)
        store.add(jar)
        store.add(jar)
        store.add(pack("A"))
        store.add(Code(payload: "10012345678902", symbology: .itf14))
        XCTAssertEqual(store.lines.map(\.count), [3, 1])
        XCTAssertEqual(store.lines[0].key, "04012345678901")
        XCTAssertEqual(store.total, 4)
    }

    func testAPackWithASerialNumberCountsOnce() {
        let store = CountStore(file: file)
        XCTAssertTrue(store.add(pack("A")))
        XCTAssertFalse(store.add(pack("A")))
        XCTAssertTrue(store.add(pack("B")))
        XCTAssertEqual(store.total, 2)
        store.set("04012345678901", to: 0)
        XCTAssertTrue(store.lines.isEmpty)
        XCTAssertTrue(store.add(pack("A")))
    }

    func testPrivateCodesAreNotCounted() {
        let store = CountStore(file: file)
        XCTAssertFalse(store.add(Code(payload: "WIFI:S:a;P:b;;", symbology: .qr)))
        XCTAssertTrue(store.lines.isEmpty)
    }

    func testTheListIsKeptOutOfBackupsUntilItIsCleared() throws {
        let store = CountStore(file: file)
        store.add(jar)
        store.set("04012345678901", to: 12)
        XCTAssertEqual(CountStore(file: file).lines, store.lines)
        let values = try URL(filePath: file.path()).resourceValues(forKeys: [.isExcludedFromBackupKey])
        XCTAssertEqual(values.isExcludedFromBackup, true)
        store.clear()
        XCTAssertFalse(FileManager.default.fileExists(atPath: file.path()))
    }

    func testACodeCountsWhenItComesIntoView() {
        var gate = CountGate()
        XCTAssertEqual(gate.new([tag(0, jar, x: 0)], at: 0).count, 1)
        XCTAssertEqual(gate.new([tag(0, jar, x: 5)], at: 0.1).count, 0)
        // A second jar beside it.
        XCTAssertEqual(gate.new([tag(0, jar, x: 5), tag(1, jar, x: 200)], at: 0.2).map(\.id), [1])
        // The camera loses both for a moment: new tags, the same jars.
        XCTAssertEqual(gate.new([], at: 0.6).count, 0)
        XCTAssertEqual(gate.new([tag(2, jar, x: 10), tag(3, jar, x: 205)], at: 1).count, 0)
        // Long gone, so this is another one.
        XCTAssertEqual(gate.new([], at: 1.1).count, 0)
        XCTAssertEqual(gate.new([tag(4, jar, x: 10)], at: 3).count, 1)
        // Out at the left and in at the right.
        XCTAssertEqual(gate.new([], at: 3.1).count, 0)
        XCTAssertEqual(gate.new([tag(5, jar, x: 300)], at: 3.3).count, 1)
    }

    func testTheTable() {
        let rows = [["Marille", "0401"], ["a,b;\"c\"", "=1+1"]]
        XCTAssertEqual(
            CountTable.text(rows, locale: Locale(identifier: "en_US")),
            "\u{FEFF}Marille,0401\r\n\"a,b;\"\"c\"\"\",'=1+1\r\n")
        XCTAssertTrue(CountTable.text(rows, locale: Locale(identifier: "de_AT")).contains("Marille;0401"))
    }

    func testANameBelongsToTheProduct() {
        let names = ProductNames(file: folder.appending(path: "names.json"))
        names.set(" Marille ", for: "04012345678901")
        XCTAssertEqual(ProductNames(file: folder.appending(path: "names.json")).names, ["04012345678901": "Marille"])
        XCTAssertEqual(Reading(jar, names: names.names).title, "Marille")
        XCTAssertEqual(Reading(jar, names: names.names).rows.first?.value, "4 012345 678901")
        XCTAssertEqual(Reading(pack("A"), names: names.names).tagDetail, "Marille")
        names.set("", for: "04012345678901")
        XCTAssertTrue(names.names.isEmpty)
    }
}
