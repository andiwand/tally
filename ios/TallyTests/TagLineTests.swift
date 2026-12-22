import XCTest

@testable import Tally

final class TagLineTests: XCTestCase {
    func testLinkShowsItsHost() {
        XCTAssertEqual(
            TagLine.make("https://parken-wien.pay-ticket.example/z3?utm_source=sticker"),
            "parken-wien.pay-ticket.example")
    }

    func testPaymentShowsItsAmount() {
        let code = "BCD\n002\n1\nSCT\n\nTischlerei Holzer\nAT611904300234573201\nEUR184.50\n\n\nRechnung"
        XCTAssertEqual(TagLine.make(code), "€184.50")
        XCTAssertEqual(TagLine.make(code.replacingOccurrences(of: "\n", with: "\r\n")), "€184.50")
        XCTAssertEqual(TagLine.make("BCD\n002\n1\nSCT\n\nHolzer\nAT611904300234573201"), "Payment")
    }

    func testLongTextIsCut() {
        XCTAssertEqual(TagLine.make("KP204817360AT"), "KP204817360AT")
        XCTAssertEqual(TagLine.make("one two three four five six"), "one two three four fi…")
    }
}
