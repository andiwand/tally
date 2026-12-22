import CoreImage.CIFilterBuiltins
import UIKit
import XCTest

/// Drives the app with a photo of made-up codes, because the simulator has no camera. Each step
/// leaves a screenshot in the test report.
@MainActor
final class ScannerUITests: XCTestCase {
    private let link = "https://parken-wien.pay-ticket.example/z3?utm_source=sticker&fbclid=1"
    private let wifi = "WIFI:T:WPA;S:Cafe Morgenrot;P:kipferl-und-kaffee;;"
    private let payment =
        "BCD\n002\n1\nSCT\n\nTischlerei Holzer\nAT611904300234573201\nEUR184.50\n\n\nRechnung 2026-118"

    override func setUp() { continueAfterFailure = false }

    private func launch(_ payloads: [String], _ arguments: [String] = []) throws -> XCUIApplication {
        let app = XCUIApplication()
        let photo = URL.temporaryDirectory.appending(path: "codes.png")
        try draw(payloads).write(to: photo)
        app.launchEnvironment["TALLY_PHOTO"] = photo.path()
        app.launchArguments = ["-AppleLanguages", "(en)", "-AppleLocale", "en_AT"] + arguments
        app.launch()
        return app
    }

    /// The codes on grey, one below the other.
    private func draw(_ payloads: [String]) -> Data {
        let size = CGSize(width: 1200, height: 2600)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: size, format: format).pngData { context in
            UIColor(white: 0.55, alpha: 1).setFill()
            context.fill(CGRect(origin: .zero, size: size))
            for (index, payload) in payloads.enumerated() {
                let filter = CIFilter.qrCodeGenerator()
                filter.message = Data(payload.utf8)
                let image = filter.outputImage!
                let code = CIContext().createCGImage(image, from: image.extent)!
                let frame = CGRect(x: 160 + index * 260, y: 500 + index * 620, width: 400, height: 400)
                UIColor.white.setFill()
                context.fill(frame.insetBy(dx: -30, dy: -30))
                context.cgContext.interpolationQuality = .none
                UIImage(cgImage: code).draw(in: frame)
            }
        }
    }

    private func picture(_ name: String) {
        // Let the animation end.
        Thread.sleep(forTimeInterval: 0.8)
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    private func button(_ app: XCUIApplication, _ start: String) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", start)).firstMatch
    }

    func testReadPinAndFindAgain() throws {
        let app = try launch([link, wifi, payment])
        XCTAssertTrue(button(app, "Link, pay-ticket.example").waitForExistence(timeout: 20))
        picture("1 tags")

        button(app, "Link, pay-ticket.example").tap()
        XCTAssertTrue(app.buttons["Open link"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["2 left out"].exists)
        XCTAssertGreaterThan(app.staticTexts["Trackers"].frame.width, 20)
        XCTAssertLessThan(app.staticTexts["Trackers"].frame.height, 40)
        picture("2 link")

        button(app, "Wi-Fi, Cafe Morgenrot").tap()
        XCTAssertTrue(app.buttons["Join network"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.staticTexts["kipferl-und-kaffee"].exists)
        app.buttons["Show the password"].tap()
        XCTAssertTrue(app.staticTexts["kipferl-und-kaffee"].waitForExistence(timeout: 5))
        picture("3 wifi")
        app.buttons["Copy and share"].tap()
        app.buttons["Show the code large"].tap()
        XCTAssertTrue(app.buttons["Close"].waitForExistence(timeout: 5))
        picture("4 large")
        app.buttons["Close"].tap()

        button(app, "Payment, ").tap()
        XCTAssertTrue(app.buttons["Copy for my bank"].waitForExistence(timeout: 5))
        app.buttons["Pin in Recent"].tap()
        XCTAssertTrue(app.staticTexts["Pinned. It stays in Recent."].waitForExistence(timeout: 5))
        app.buttons["Copy for my bank"].tap()
        picture("5 payment")

        app.buttons["Back"].tap()
        XCTAssertTrue(button(app, "Link, pay-ticket.example").waitForExistence(timeout: 5))
        app.buttons["Back to the camera"].firstMatch.tap()
        XCTAssertTrue(app.buttons["Recent"].waitForExistence(timeout: 5))
        picture("6 no camera")
        app.buttons["Recent"].tap()
        XCTAssertTrue(app.staticTexts["pay-ticket.example"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Tischlerei Holzer · AT61 •••• 3201"].exists)
        XCTAssertFalse(app.staticTexts["Wi-Fi"].exists)
        picture("7 recent")
        app.staticTexts["pay-ticket.example"].tap()
        XCTAssertTrue(app.buttons["Open link"].waitForExistence(timeout: 5))
        picture("8 again")
        app.swipeDown(velocity: .fast)

        app.buttons["Settings"].tap()
        XCTAssertTrue(app.buttons["Delete everything now"].waitForExistence(timeout: 5))
        picture("9 settings")
        app.buttons["Delete everything now"].tap()
        app.buttons["Delete everything"].firstMatch.tap()
        app.navigationBars.buttons.firstMatch.tap()
        XCTAssertTrue(app.staticTexts["Nothing here yet"].waitForExistence(timeout: 5))
    }

    func testAPhotoWithoutACode() throws {
        let app = try launch([])
        XCTAssertTrue(app.staticTexts["No code in this photo"].waitForExistence(timeout: 20))
        picture("no code")
    }

    func testGermanWithTwoCodes() throws {
        let app = try launch([link, payment], ["-AppleLanguages", "(de)", "-AppleLocale", "de_DE"])
        XCTAssertTrue(app.staticTexts["2 Codes. Einen antippen."].waitForExistence(timeout: 20))
        button(app, "Link, ").tap()
        XCTAssertTrue(app.staticTexts["2 weggelassen"].waitForExistence(timeout: 5))
        picture("german link")
    }

    func testGermanLargeAndDark() throws {
        XCUIDevice.shared.appearance = .dark
        defer { XCUIDevice.shared.appearance = .light }
        let app = try launch(
            [payment],
            [
                "-AppleLanguages", "(de)", "-AppleLocale", "de_AT",
                "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityL",
            ])
        let tag = button(app, "Zahlung, ")
        XCTAssertTrue(tag.waitForExistence(timeout: 20))
        picture("german tag")
        tag.tap()
        XCTAssertTrue(app.buttons["Für die Bank kopieren"].waitForExistence(timeout: 5))
        picture("german label")
    }
}
