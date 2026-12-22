import Foundation

/// The German medication plan on paper (BMP): which medicines a person takes, and when. Its Data
/// Matrix holds XML with short names.
struct MedicationPlan: Equatable, Sendable {
    enum Time: String, CaseIterable, Sendable {
        case morning = "m"
        case noon = "d"
        case evening = "v"
        case night = "h"
    }
    struct Medicine: Equatable, Sendable {
        /// The name, else the substances. Many plans hold only the PZN, the number of the medicine.
        var name: String
        var pzn: String?
        var strength: String
        var doses: [Time: String]
        /// Used in place of the doses, such as "every 3 days".
        var freeDose: String
        var hint: String
        var reason: String
    }

    var person: String
    var issuer: String
    var printed: Day?
    var medicines: [Medicine]
    /// A long plan has a code on each page.
    var page: Int
    var pages: Int

    init?(_ payload: String) {
        guard payload.drop(while: \.isWhitespace).hasPrefix("<MP "),
            let reader = Reader(payload), !reader.medicines.isEmpty || !reader.person.isEmpty
        else { return nil }
        person = reader.person
        issuer = reader.issuer
        printed = Day(digits: reader.printed.prefix(10).filter { $0 != "-" })
        medicines = reader.medicines
        page = reader.page
        pages = reader.pages
    }

    /// Apple's parser reads no files and no addresses from the web unless told to.
    private final class Reader: NSObject, XMLParserDelegate {
        var person = ""
        var issuer = ""
        var printed = ""
        var medicines: [Medicine] = []
        var page = 1
        var pages = 1
        private var isInMedicine = false

        init?(_ payload: String) {
            super.init()
            let parser = XMLParser(data: Data(payload.utf8))
            parser.shouldResolveExternalEntities = false
            parser.delegate = self
            guard parser.parse() else { return nil }
        }

        func parser(
            _ parser: XMLParser, didStartElement name: String, namespaceURI: String?,
            qualifiedName: String?, attributes: [String: String]
        ) {
            func text(_ key: String) -> String {
                (attributes[key] ?? "").replacing("~", with: ", ").trimmingCharacters(in: .whitespaces)
            }
            switch name {
            case "MP":
                page = max(1, Int(text("a")) ?? 1)
                pages = max(page, Int(text("z")) ?? 1)
            case "P": person = [text("g"), text("f")].filter { !$0.isEmpty }.joined(separator: " ")
            case "A":
                issuer = text("n")
                printed = text("t")
            case "M":
                let doses = Time.allCases.compactMap { time in
                    let dose = text(time.rawValue)
                    return dose.isEmpty || dose == "0" ? nil : (time, dose)
                }
                let pzn = String(repeating: "0", count: max(0, 8 - text("p").count)) + text("p")
                medicines.append(
                    Medicine(
                        name: text("a"), pzn: text("p").isEmpty ? nil : pzn, strength: "",
                        doses: Dictionary(uniqueKeysWithValues: doses), freeDose: text("t"),
                        hint: text("i"), reason: text("r")))
                isInMedicine = true
            case "W" where isInMedicine:
                let last = medicines.count - 1
                if medicines[last].name.isEmpty { medicines[last].name = text("w") }
                if medicines[last].strength.isEmpty { medicines[last].strength = text("s") }
            default: break
            }
        }

        func parser(
            _ parser: XMLParser, didEndElement name: String, namespaceURI: String?, qualifiedName: String?
        ) {
            if name == "M" { isInMedicine = false }
        }
    }
}

/// A German prescription (E-Rezept). The code holds no medicine, only the key to each prescription.
struct Prescription: Equatable, Sendable {
    var count: Int

    init?(_ payload: String) {
        struct Keys: Decodable { var urls: [String] }
        guard payload.hasPrefix("{"), let keys = try? JSONDecoder().decode(Keys.self, from: Data(payload.utf8)),
            !keys.urls.isEmpty,
            keys.urls.allSatisfy({ $0.wholeMatch(of: /Task\/[0-9.]+\/\$accept\?ac=[0-9a-fA-F]+/) != nil })
        else { return nil }
        count = keys.urls.count
    }
}
