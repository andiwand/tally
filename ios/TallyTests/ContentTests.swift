import XCTest

@testable import Tally

/// Every example in spec/examples.json. The Android app is tested against the same file.
final class ContentTests: XCTestCase {
    private struct Example: Decodable {
        var name: String
        var payload: String
        var symbology: Symbology
        var kind: String
        var `private`: Bool?
        var facts: [String: String]?
    }

    func testExamples() throws {
        let url = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "examples", withExtension: "json"))
        let examples = try JSONDecoder().decode([Example].self, from: Data(contentsOf: url))
        XCTAssertGreaterThan(examples.count, 20)
        for example in examples {
            let content = Content(Code(payload: example.payload, symbology: example.symbology))
            let (kind, facts) = describe(content)
            XCTAssertEqual(kind, example.kind, example.name)
            XCTAssertEqual(content.isPrivate, example.private ?? false, example.name)
            for (name, value) in example.facts ?? [:] {
                XCTAssertEqual(facts[name], value, "\(example.name): \(name)")
            }
        }
    }

    private func describe(_ content: Content) -> (String, [String: String]) {
        func yes(_ value: Bool) -> String { value ? "yes" : "no" }
        switch content {
        case .link(let link):
            var facts = [
                "site": link.site, "prefix": link.prefix ?? "", "trackers": String(link.trackers),
                "opens": link.cleanURL.absoluteString, "encrypted": yes(link.isEncrypted),
                "short": yes(link.isShort), "unusual": "",
            ]
            switch link.oddity {
            case .lookalike(let letter, _, _):
                facts["unusual"] = "lookalike"
                facts["letter"] = letter
            case .signIn: facts["unusual"] = "sign-in"
            case .number: facts["unusual"] = "number"
            case nil: break
            }
            return ("link", facts)
        case .payment(let payment):
            return (
                "payment",
                [
                    "name": payment.name, "iban": payment.iban, "ibanValid": yes(payment.isIbanValid),
                    "amount": payment.amount.map { "\($0)" } ?? "", "reference": payment.reference,
                ]
            )
        case .wifi(let wifi):
            return (
                "wifi",
                [
                    "name": wifi.name, "password": wifi.password ?? "", "security": wifi.security ?? "",
                    "hidden": yes(wifi.isHidden),
                ]
            )
        case .contact(let contact):
            return (
                "contact",
                [
                    "name": contact.title, "organization": contact.organization,
                    "phone": contact.phones.first ?? "", "mail": contact.mails.first ?? "",
                ]
            )
        case .product(let product):
            return (
                "product",
                [
                    "number": product.grouped, "valid": yes(product.isValid),
                    "issuer": product.issuer ?? "", "range": product.range.rawValue,
                ]
            )
        case .text(let text):
            return ("text", ["scheme": text.scheme ?? "", "parcelRegion": text.parcelRegion ?? ""])
        }
    }

    func testBrokenCodesDoNotCrash() {
        let payloads = [
            "", " ", "http://", "https://.", "https://xn--.example", "https://xn--99999999999.example",
            "WIFI:", "WIFI:S:;;", "MECARD:;;", "BEGIN:VCARD", "BEGIN:VCARD\nN:;;;\nTEL", "BCD\n\n\nSCT\n\n\n",
            "https://[::1]/", "\\", "WIFI:S:a\\",
        ]
        for payload in payloads {
            for symbology in [Symbology.qr, .ean13, .upce, .code128] {
                XCTAssertFalse(Reading(Code(payload: payload, symbology: symbology)).kind.isEmpty)
            }
        }
    }
}
