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
        app.buttons["Show: Password"].tap()
        XCTAssertTrue(app.staticTexts["kipferl-und-kaffee"].waitForExistence(timeout: 5))
        picture("3 wifi")
        app.buttons["Copy and share"].tap()
        app.buttons["Show the code large"].tap()
        XCTAssertTrue(app.buttons["Close"].waitForExistence(timeout: 5))
        picture("4 large")
        app.buttons["Close"].tap()

        button(app, "Payment, ").tap()
        XCTAssertTrue(app.buttons["Copy for my bank"].waitForExistence(timeout: 5))
        // Another run may have left it pinned.
        if app.buttons["pin"].isSelected { app.buttons["pin"].tap() }
        app.buttons["pin"].tap()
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
        app.staticTexts["pay-ticket.example"].firstMatch.tap()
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

    /// The app with a scene of screenshots/scenes in place of the camera.
    private func launch(scene: String) throws -> XCUIApplication {
        let app = XCUIApplication()
        app.launchEnvironment["TALLY_PHOTO"] = try XCTUnwrap(
            Bundle(for: Self.self).path(forResource: scene, ofType: "jpg"))
        app.launchEnvironment["TALLY_DEMO"] = "1"
        app.launchArguments = ["-AppleLanguages", "(en)", "-AppleLocale", "en_AT"]
        app.launch()
        XCTAssertTrue(app.buttons["tag"].firstMatch.waitForExistence(timeout: 30))
        return app
    }

    func testAPackGoesToTheCalendar() throws {
        let app = try launch(scene: "pack")
        app.buttons["tag"].firstMatch.tap()
        XCTAssertTrue(app.staticTexts["K7204"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["58HX02917"].exists)
        picture("pack")
        app.buttons["Remind me before"].tap()
        // The form of iOS, in another process, without a question about access.
        Thread.sleep(forTimeInterval: 4)
        picture("calendar form")
        XCTAssertFalse(XCUIApplication(bundleIdentifier: "com.apple.springboard").alerts.firstMatch.exists)
    }

    func testPicturesAlsoComeFromFiles() throws {
        let app = try launch(scene: "link")
        app.buttons["picture"].tap()
        XCTAssertTrue(app.buttons["Choose a photo"].waitForExistence(timeout: 5))
        picture("choose")
        app.buttons["Choose a file"].tap()
        Thread.sleep(forTimeInterval: 3)
        picture("files")
    }

    func testCountNameAndCorrect() throws {
        let app = try launch(scene: "shelf")
        app.buttons["mode-count"].tap()
        XCTAssertTrue(app.staticTexts["3 counted"].waitForExistence(timeout: 5) || app.buttons["list"].exists)
        app.buttons["tag"].firstMatch.tap()
        picture("count")
        app.buttons["list"].tap()
        XCTAssertTrue(app.navigationBars["Count"].waitForExistence(timeout: 5))
        picture("count list")
        app.buttons["line"].firstMatch.tap()
        let name = app.textFields["Name"].firstMatch
        XCTAssertTrue(name.waitForExistence(timeout: 5))
        name.tap()
        // An earlier run that stopped halfway can leave a name.
        let old = (name.value as? String).map { $0 == "Name" ? 0 : $0.count } ?? 0
        name.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: old) + "Marille")
        app.steppers.firstMatch.buttons.element(boundBy: 1).tap()
        picture("count line")
        app.buttons["Save"].tap()
        XCTAssertTrue(app.staticTexts["Marille"].waitForExistence(timeout: 5))
        picture("count named")
        app.buttons["Share list"].tap()
        Thread.sleep(forTimeInterval: 3)
        picture("count share")
        app.terminate()

        // The list and the name are still there. Then a new count begins.
        let again = try launch(scene: "shelf")
        XCTAssertTrue(again.buttons.matching(NSPredicate(format: "label CONTAINS 'Marille'")).firstMatch.exists)
        again.buttons["mode-count"].tap()
        again.buttons["list"].tap()
        XCTAssertTrue(again.staticTexts["Marille"].waitForExistence(timeout: 5))
        again.buttons["Start a new count"].tap()
        again.buttons["Delete the list"].firstMatch.tap()
        XCTAssertTrue(again.staticTexts["Nothing counted yet"].waitForExistence(timeout: 5))
        again.buttons["Done"].tap()
        again.buttons["recent"].tap()
        again.buttons["Settings"].tap()
        again.buttons["Delete all names"].tap()
        // The row, and the button that confirms it. Their order depends on the version of iOS, but
        // the dialog covers the row.
        let confirm = again.buttons.matching(identifier: "Delete all names")
        Thread.sleep(forTimeInterval: 1)
        picture("delete names")
        try XCTUnwrap(confirm.allElementsBoundByIndex.last { $0.isHittable }).tap()
        XCTAssertTrue(again.buttons["Delete all names"].waitForNonExistence(timeout: 5))
    }

    func testNewKindsAndSearch() throws {
        let event = "BEGIN:VEVENT\nSUMMARY:Sommerfest\nDTSTART:20270612T160000Z\nLOCATION:Mustergasse 1\nEND:VEVENT"
        let plan =
            "<MP v=\"025\"><P g=\"Anna\" f=\"Muster\"/><A n=\"Praxis Dr. Beispiel\" t=\"2026-12-01T10:00:00\"/><S>"
            + "<M a=\"Beispielmittel\" m=\"1\" v=\"1/2\" i=\"Mit Wasser\"/><M a=\"Mustermittel\" h=\"1\"/></S></MP>"
        let app = try launch([event, plan, "SMSTO:82222:ABO"])
        XCTAssertTrue(button(app, "Event, Sommerfest").waitForExistence(timeout: 20))
        picture("new tags")
        button(app, "Event, Sommerfest").tap()
        XCTAssertTrue(app.staticTexts["Mustergasse 1"].waitForExistence(timeout: 5))
        picture("event")
        button(app, "Medication plan").tap()
        XCTAssertTrue(app.staticTexts["Beispielmittel"].waitForExistence(timeout: 5))
        picture("plan")
        app.buttons["Add to calendar"].tap()
        XCTAssertTrue(app.buttons["Morning"].waitForExistence(timeout: 5))
        picture("plan times")
        app.buttons["Night"].tap()
        Thread.sleep(forTimeInterval: 4)
        picture("plan form")
        app.terminate()

        let next = try launch(["SMSTO:82222:ABO"])
        next.buttons["tag"].firstMatch.tap()
        XCTAssertTrue(next.buttons["Write message"].waitForExistence(timeout: 5))
        picture("message")
        next.buttons["Back"].tap()
        next.buttons["Recent"].firstMatch.tap()
        let search = next.searchFields.firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 5))
        search.tap()
        search.typeText("mustergasse")
        XCTAssertTrue(next.staticTexts["Sommerfest"].waitForExistence(timeout: 5))
        XCTAssertFalse(next.staticTexts["82222"].exists)
        picture("search")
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
