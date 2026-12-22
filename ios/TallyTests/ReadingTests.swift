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

    func testTheReminderComesBeforeTheExpiryDate() throws {
        let code = Code(payload: "010401234567890117270331", symbology: .dataMatrix)
        func entry(_ year: Int, _ month: Int, _ day: Int) throws -> CalendarEntry? {
            let reading = Reading(code, today: try XCTUnwrap(Day(year: year, month: month, day: day)))
            if case .addToCalendar(let entries) = reading.action { return entries.first }
            return nil
        }
        let nine = 9 * 3600.0
        XCTAssertEqual(try entry(2026, 12, 22)?.alarm, -14 * 86400 + nine)
        XCTAssertEqual(try entry(2027, 3, 25)?.alarm, -86400 + nine)
        XCTAssertEqual(try entry(2027, 3, 31)?.alarm, nine)
        XCTAssertEqual(try entry(2026, 12, 22)?.start, Day(year: 2027, month: 3, day: 31)?.date)
        // Too late to be reminded.
        XCTAssertNil(try entry(2027, 4, 1))
        XCTAssertTrue(Reading(code, today: Day(year: 2027, month: 4, day: 1)!).isUnusual)
    }

    func testThePlanBecomesOneEntryForEachTimeOfDay() {
        let plan = "<MP v=\"025\"><P f=\"Muster\"/><S><M a=\"Eins\" m=\"1\" v=\"1/2\"/><M a=\"Zwei\" m=\"2\"/></S></MP>"
        guard case .addToCalendar(let entries) = read(plan, .dataMatrix).action else { return XCTFail() }
        XCTAssertEqual(entries.map(\.notes), ["1 × Eins\n2 × Zwei", "1/2 × Eins"])
        XCTAssertTrue(entries.allSatisfy(\.repeatsDaily))
        XCTAssertEqual(entries.map { Day.calendar.component(.hour, from: $0.start) }, [8, 18])
    }

    func testAFlightIsOnTheNearestSuchDay() throws {
        let flight = BoardingPass.Flight(booking: "", from: "VIE", to: "FRA", number: "OS 1", dayOfYear: 5, seat: "")
        XCTAssertEqual(flight.day(near: Day(year: 2026, month: 12, day: 22)!)?.iso, "2027-01-05")
        XCTAssertEqual(flight.day(near: Day(year: 2027, month: 1, day: 10)!)?.iso, "2027-01-05")
    }

    func testALinkOnAPackSaysWhenItExpires() {
        let rows = read("https://id.muster.example/01/04012345678901/10/K7204?17=270331").rows
        XCTAssertTrue(rows.contains { $0.value == "K7204" } && rows.contains { $0.value == "04012345678901" })
    }

    func testNumbersThatCostOrChangeSomethingArePointedOut() {
        XCTAssertTrue(read("tel:*21*123%23").isUnusual)
        XCTAssertTrue(read("SMSTO:82222:ABO").isUnusual)
        XCTAssertFalse(read("tel:+4315550142").isUnusual)
    }

    func testSecretsAreHiddenRows() {
        for payload in ["otpauth://totp/a:b?secret=GEHEIM", "LPA:1$a.example$GEHEIM"] {
            let reading = read(payload)
            XCTAssertTrue(reading.isPrivate)
            XCTAssertEqual(reading.rows.filter { $0.value.contains("GEHEIM") }.map(\.isSecret), [true])
            XCTAssertFalse(reading.cover?.contains("GEHEIM") ?? true)
        }
    }

    func testANamedTextKeepsAllOfIt() {
        let long = String(repeating: "Kasten 14 ", count: 12)
        let reading = Reading(Code(payload: long, symbology: .code128), names: [long: "Winter"])
        XCTAssertEqual(reading.title, "Winter")
        XCTAssertEqual(reading.rows.filter { $0.value == long }.count, 1)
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
