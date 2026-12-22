import XCTest

@testable import Tally

final class GtinTests: XCTestCase {
    func testEveryLengthIsRead() {
        for code in ["96385074", "036000291452", "4006381333931", "10012345678902"] {
            XCTAssertTrue(Gtin.isValid(code), code)
        }
    }

    func testWrongCheckDigit() {
        XCTAssertFalse(Gtin.isValid("4006381333932"))
    }

    func testNotAProductNumber() {
        for code in ["", "123", "400638133393A"] {
            XCTAssertFalse(Gtin.isValid(code), code)
        }
    }
}
