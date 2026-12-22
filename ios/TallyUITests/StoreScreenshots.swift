import XCTest

/// The pictures for the App Store (screenshots/README.md). fastlane runs them in each language, with
/// the scheme "Tally Screenshots".
@MainActor
final class StoreScreenshots: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    /// The app with a rendered scene in place of the camera.
    private func launch(_ scene: String) throws -> XCUIApplication {
        let app = XCUIApplication()
        Snapshots.prepare(app)
        let picture = try XCTUnwrap(Bundle(for: Self.self).path(forResource: scene, ofType: "jpg"))
        app.launchEnvironment = ["TALLY_PHOTO": picture, "TALLY_DEMO": "1"]
        app.launch()
        XCTAssertTrue(app.buttons["tag"].firstMatch.waitForExistence(timeout: 30))
        return app
    }

    private func open(_ app: XCUIApplication, _ index: Int = 0) {
        app.buttons.matching(identifier: "tag").element(boundBy: index).tap()
        XCTAssertTrue(app.buttons["action"].waitForExistence(timeout: 5))
        // The code has landed on the label.
        Thread.sleep(forTimeInterval: 0.7)
    }

    func testCodes() throws {
        _ = try launch("parcel")
        Snapshots.take("01-codes")
    }

    func testLink() throws {
        open(try launch("link"))
        Snapshots.take("02-link")
    }

    func testPayment() throws {
        let app = try launch("pay")
        open(app)
        // Another run may have left it pinned.
        if app.buttons["pin"].isSelected {
            app.buttons["pin"].tap()
            Thread.sleep(forTimeInterval: 1)
        }
        Snapshots.take("03-payment")
    }

    func testWifi() throws {
        open(try launch("wifi"))
        Snapshots.take("04-wifi")
    }

    func testRecent() throws {
        var app = try launch("pay")
        open(app)
        if !app.buttons["pin"].isSelected { app.buttons["pin"].tap() }
        for index in 0..<3 {
            app = try launch("parcel")
            open(app, index)
        }
        open(try launch("link"))
        app = try launch("link")
        app.buttons["recent"].tap()
        XCTAssertTrue(app.staticTexts["pay-ticket.example"].waitForExistence(timeout: 5))
        Snapshots.take("05-recent")
    }
}
