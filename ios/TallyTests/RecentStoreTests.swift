import XCTest

@testable import Tally

@MainActor
final class RecentStoreTests: XCTestCase {
    private let file = URL.temporaryDirectory.appending(path: "\(UUID().uuidString)/recent.json")
    private let link = Code(payload: "https://a.example", symbology: .qr)
    private let wifi = Code(payload: "WIFI:S:a;P:b;;", symbology: .qr)

    func testReadingAgainMovesToTheTop() {
        let store = RecentStore(file: file)
        let other = Code(payload: "b", symbology: .qr)
        store.note(link, image: nil, isPrivate: false, keeps: true, at: Date(timeIntervalSince1970: 1))
        store.note(other, image: nil, isPrivate: false, keeps: true, at: Date(timeIntervalSince1970: 2))
        store.note(link, image: nil, isPrivate: false, keeps: true, at: Date(timeIntervalSince1970: 3))
        XCTAssertEqual(store.entries.map(\.code), [link, other])
    }

    func testPrivateIsKeptOnlyWhilePinned() {
        let store = RecentStore(file: file)
        store.note(wifi, image: nil, isPrivate: true, keeps: true)
        XCTAssertTrue(store.entries.isEmpty)
        store.pin(wifi, image: nil)
        XCTAssertEqual(store.entries.count, 1)
        store.unpin(wifi, isPrivate: true, keeps: true)
        XCTAssertTrue(store.entries.isEmpty)
    }

    func testOffKeepsNothingButPins() {
        let store = RecentStore(file: file)
        store.note(link, image: nil, isPrivate: false, keeps: false)
        XCTAssertTrue(store.entries.isEmpty)
        store.pin(link, image: nil)
        XCTAssertEqual(store.entries.count, 1)
    }

    func testOldEntriesGoUnlessPinned() {
        let store = RecentStore(file: file)
        let now = Date.now
        let old = now.addingTimeInterval(-31 * 86400)
        store.note(link, image: nil, isPrivate: false, keeps: true, at: old)
        store.pin(wifi, image: nil, at: old)
        store.deleteOld(days: 30, now: now)
        XCTAssertEqual(store.entries.map(\.code), [wifi])
    }

    func testTheFileIsReadBackAndStaysOutOfBackups() throws {
        let store = RecentStore(file: file)
        store.pin(link, image: Data([1]))
        store.pin(wifi, image: nil)
        XCTAssertEqual(RecentStore(file: file).entries, store.entries)
        let values = try URL(filePath: file.path()).resourceValues(forKeys: [.isExcludedFromBackupKey])
        XCTAssertEqual(values.isExcludedFromBackup, true)
        store.deleteAll()
        XCTAssertFalse(FileManager.default.fileExists(atPath: file.path()))
    }
}
