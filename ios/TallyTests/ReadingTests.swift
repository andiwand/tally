import XCTest

@testable import Tally

final class ReadingTests: XCTestCase {
    private func read(_ payload: String, _ symbology: Symbology = .qr, clean: Bool = true) -> Reading {
        Reading(Code(payload: payload, symbology: symbology), cleansLinks: clean)
    }

    func testALongSiteIsCutAtTheFront() {
        XCTAssertEqual(read("https://pay-ticket.example/z3").tag, "pay-ticket.example")
        let tag = read("https://a-very-long-name-of-a-site.example").tag
        XCTAssertEqual(tag.count, Reading.tagLength)
        XCTAssertTrue(tag.hasPrefix("…") && tag.hasSuffix("site.example"), tag)
    }

    func testTrackersAreLeftOutOnlyWhenWanted() {
        let link = "https://shop.example/?utm_source=a"
        XCTAssertEqual(read(link).action, .open(URL(string: "https://shop.example/")!))
        XCTAssertEqual(read(link, clean: false).action, .open(URL(string: link)!))
    }

    func testLongTextIsCut() {
        XCTAssertEqual(read("KP204817360AT", .code128).tag, "KP204817360AT")
        XCTAssertEqual(read("one two three four five six").tag, "one two three four fi…")
    }

    func testWhatIsPrivateIsCovered() {
        let payment = read("BCD\n002\n1\nSCT\n\nHolzer\nAT611904300234573201\nEUR184.50")
        XCTAssertEqual(payment.title, Decimal(184.5).formatted(.currency(code: "EUR")))
        XCTAssertEqual(payment.cover, "Holzer · AT61 •••• 3201")
        let wifi = read("WIFI:T:WPA;S:Cafe;P:geheimnis;;")
        XCTAssertFalse(try XCTUnwrap(wifi.cover).contains("geheimnis"))
        XCTAssertEqual(wifi.rows.first { $0.value == "geheimnis" }?.isSecret, true)
        XCTAssertNotNil(read("otpauth://totp/a?secret=ABC").cover)
    }

    func testEveryStringIsGerman() throws {
        let path = try XCTUnwrap(Bundle.main.path(forResource: "de", ofType: "lproj"))
        let german = try XCTUnwrap(Bundle(path: path))
        XCTAssertEqual(german.localizedString(forKey: "Open link", value: nil, table: nil), "Link öffnen")
        XCTAssertNotNil(
            german.localizedInfoDictionary?["NSCameraUsageDescription"]
                ?? german.path(forResource: "InfoPlist", ofType: "strings"))
    }
}
