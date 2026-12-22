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
                    "currency": payment.currency,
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
        case .pack(let pack):
            return (
                "pack",
                [
                    "number": pack.number ?? "", "pzn": pack.pzn ?? "", "shipment": pack.shipment ?? "",
                    "expiry": pack.expiry?.iso ?? "", "bestBefore": yes(pack.isBestBefore),
                    "batch": pack.batch ?? "", "serial": pack.serial ?? "", "made": pack.made?.iso ?? "",
                    "weight": pack.weight.map { "\($0)" } ?? "",
                ]
            )
        case .plan(let plan):
            return (
                "plan",
                [
                    "person": plan.person, "issuer": plan.issuer, "printed": plan.printed?.iso ?? "",
                    "medicines": plan.medicines.map { medicine in
                        let doses = MedicationPlan.Time.allCases.map { medicine.doses[$0] ?? "0" }
                        return [medicine.name, medicine.pzn ?? "", medicine.strength, doses.joined(separator: "-"),
                            medicine.freeDose].joined(separator: "|")
                    }.joined(separator: "\n"),
                    "page": "\(plan.page)/\(plan.pages)",
                ]
            )
        case .prescription(let prescription): return ("prescription", ["count": String(prescription.count)])
        case .pass(let pass):
            return (
                "pass",
                [
                    "passenger": pass.passenger,
                    "flights": pass.flights.map {
                        "\($0.number) \($0.from)-\($0.to) \($0.dayOfYear) \($0.seat) \($0.booking)"
                    }.joined(separator: "\n"),
                ]
            )
        case .event(let event):
            let utc = ISO8601DateFormatter()
            return (
                "event",
                [
                    "title": event.title, "place": event.place, "day": event.start.day.iso,
                    // A time without a zone depends on the phone.
                    "start": event.start.zone == nil ? "" : utc.string(from: event.start.date),
                    "end": event.start.zone == nil ? "" : event.end.map { utc.string(from: $0) } ?? "",
                    "lastDay": event.start.hasTime ? "" : event.end.map { Day($0).iso } ?? "",
                    "hour": event.start.hasTime ? String(event.start.hour) : "", "repeats": yes(event.repeats),
                ]
            )
        case .receipt(let receipt):
            return (
                "receipt",
                [
                    "total": "\(receipt.total)", "number": receipt.number, "register": receipt.register,
                    "region": receipt.region,
                    "time": receipt.time.map { ISO8601DateFormatter().string(from: $0) } ?? "",
                ]
            )
        case .reach(let reach):
            let opens = reach.url?.absoluteString ?? ""
            switch reach {
            case .call(let number): return ("phone", ["number": number, "opens": opens])
            case .message(let number, let text):
                return ("message", ["number": number, "text": text, "opens": opens])
            case .mail(let address, let subject, let text):
                return ("mail", ["address": address, "subject": subject, "text": text, "opens": opens])
            case .place(let latitude, let longitude, let name):
                return ("place", ["position": "\(latitude),\(longitude)", "name": name])
            }
        case .oneTimeKey(let key):
            return ("oneTimeKey", ["issuer": key.issuer, "account": key.account, "secret": key.secret])
        case .sim(let sim): return ("sim", ["address": sim.address, "activation": sim.activation])
        case .setup(let setup): return ("setup", ["standard": setup.standard, "number": setup.number])
        case .text(let text):
            return ("text", ["scheme": text.scheme ?? "", "parcelRegion": text.parcelRegion ?? ""])
        }
    }

    func testBrokenCodesDoNotCrash() {
        let payloads = [
            "", " ", "http://", "https://.", "https://xn--.example", "https://xn--99999999999.example",
            "WIFI:", "WIFI:S:;;", "MECARD:;;", "BEGIN:VCARD", "BEGIN:VCARD\nN:;;;\nTEL", "BCD\n\n\nSCT\n\n\n",
            "SPC", "SPD*", "SPD*1.0*ACC:", "(01)", "01", "17", "]d2", "[)>\u{1E}06\u{1D}9N", "<MP ", "<MP v=\"025\"/>",
            "{\"urls\":[]}", "M1", "M9" + String(repeating: "A", count: 70), "BEGIN:VEVENT", "BEGIN:VEVENT\nDTSTART:99999999",
            "_R1-AT1_", "V0;;Kassenbeleg-V1;^;;;;", "tel:", "sms:", "geo:,", "geo:91,0", "mailto:@", "MATMSG:",
            "otpauth://totp/?secret=", "LPA:1$", "MT:", "MT:...................", "X-HM://ZZZZZZZZZZZZZ", "X-HM://0000000000000", "-1", "-", "https://a.example/01/",
            "https://[::1]/", "\\", "WIFI:S:a\\",
        ]
        for payload in payloads {
            for symbology in [Symbology.qr, .ean13, .upce, .code128, .code39, .dataMatrix, .gs1DataBar] {
                XCTAssertFalse(Reading(Code(payload: payload, symbology: symbology)).kind.isEmpty)
            }
        }
    }
}
