import Foundation

/// Somebody to call or write to, or a place to go to.
enum Reach: Equatable, Sendable {
    case call(number: String)
    case message(number: String, text: String)
    case mail(address: String, subject: String, text: String)
    case place(latitude: Double, longitude: Double, name: String)

    init?(_ payload: String) {
        if let fields = Fields.read(payload, after: "MATMSG:") {
            func value(_ name: String) -> String { fields.first { $0.name == name }?.value ?? "" }
            self.init(mail: value("TO"), subject: value("SUB"), text: value("BODY"))
            return
        }
        guard let match = payload.wholeMatch(of: /(?i)(tel|sms|smsto|mailto|geo):([^?]*)(?:\?(.*))?/.dotMatchesNewlines())
        else { return nil }
        let body = Self.decode(match.2)
        let items = (match.3 ?? "").split(separator: "&").map {
            $0.split(separator: "=", maxSplits: 1, omittingEmptySubsequences: false)
        }
        func item(_ name: String) -> String {
            items.first { $0[0].lowercased() == name && $0.count > 1 }.map { Self.decode($0[1]) } ?? ""
        }
        switch match.1.lowercased() {
        case "tel":
            guard let number = Self.number(body) else { return nil }
            self = .call(number: number)
        case "sms", "smsto":
            // "SMSTO:number:text" is the older form. There, a "?" belongs to the text.
            let isOlder = match.2.contains(":")
            let parts = payload.split(separator: ":", maxSplits: 2, omittingEmptySubsequences: false)
            guard let number = Self.number(isOlder ? Self.decode(parts[1]) : body) else { return nil }
            self = .message(number: number, text: isOlder ? Self.decode(parts[2]) : item("body"))
        case "mailto": self.init(mail: body, subject: item("subject"), text: item("body"))
        default:
            // "48.2,16.37;u=35?q=name"
            let numbers = body.prefix { $0 != ";" }.split(separator: ",").compactMap { Double($0) }
            guard numbers.count >= 2, abs(numbers[0]) <= 90, abs(numbers[1]) <= 180 else { return nil }
            self = .place(latitude: numbers[0], longitude: numbers[1], name: item("q"))
        }
    }

    private init?(mail address: String, subject: String, text: String) {
        guard address.wholeMatch(of: /[^\s@]+@[^\s@]+/) != nil else { return nil }
        self = .mail(address: address, subject: subject, text: text)
    }

    /// The digits, with what people put between them.
    private static func number(_ text: String) -> String? {
        let number = text.prefix { $0 != ";" }.trimmingCharacters(in: .whitespaces)
        return number.wholeMatch(of: /[+0-9*#][0-9*# ().\/\-]{1,30}/) == nil ? nil : number
    }

    private static func decode(_ text: some StringProtocol) -> String {
        String(text).removingPercentEncoding ?? String(text)
    }

    /// A number with * or # can change settings of the phone or of its contract.
    static func isCommand(_ number: String) -> Bool { number.contains { "*#".contains($0) } }

    /// Short numbers belong to paid services and to emergency calls.
    static func isShort(_ number: String) -> Bool { number.filter(\.isNumber).count <= 6 }

    /// The address for the app that does it. Nil when iOS would not take it.
    var url: URL? {
        func encode(_ text: String) -> String {
            text.addingPercentEncoding(withAllowedCharacters: .alphanumerics) ?? ""
        }
        func plain(_ number: String) -> String { number.filter { "+0123456789".contains($0) } }
        switch self {
        case .call(let number): return Self.isCommand(number) ? nil : URL(string: "tel:" + plain(number))
        case .message(let number, let text):
            return Self.isCommand(number)
                ? nil : URL(string: "sms:" + plain(number) + (text.isEmpty ? "" : "&body=" + encode(text)))
        case .mail(let address, let subject, let text):
            let items = [("subject", subject), ("body", text)].filter { !$0.1.isEmpty }
                .map { $0.0 + "=" + encode($0.1) }
            let to = address.addingPercentEncoding(withAllowedCharacters: .urlUserAllowed.union(["@"])) ?? address
            return URL(string: "mailto:" + to + (items.isEmpty ? "" : "?" + items.joined(separator: "&")))
        case .place(let latitude, let longitude, let name):
            return URL(
                string: "https://maps.apple.com/?ll=\(latitude),\(longitude)&q="
                    + (name.isEmpty ? "\(latitude),\(longitude)" : encode(name)))
        }
    }
}

/// The key of a one-time password, for the second step of a sign-in.
struct OneTimeKey: Equatable, Sendable {
    var issuer: String
    var account: String
    var secret: String
    var url: URL

    init?(_ payload: String) {
        guard let match = payload.wholeMatch(of: /(?i)otpauth:\/\/(?:totp|hotp)\/([^?]*)\?.+/),
            let url = URL(string: payload),
            let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems,
            let secret = items.first(where: { $0.name.lowercased() == "secret" })?.value, !secret.isEmpty
        else { return nil }
        let label = String(match.1).removingPercentEncoding ?? String(match.1)
        let parts = label.split(separator: ":", maxSplits: 1).map { $0.trimmingCharacters(in: .whitespaces) }
        account = parts.last ?? ""
        issuer =
            items.first { $0.name.lowercased() == "issuer" }?.value ?? (parts.count > 1 ? parts[0] : "")
        self.secret = secret
        self.url = url
    }
}

/// The code that puts a phone contract on an eSIM: "LPA:1$address$activation code".
struct SimCode: Equatable, Sendable {
    var address: String
    var activation: String

    init?(_ payload: String) {
        let parts = payload.split(separator: "$", omittingEmptySubsequences: false).map(String.init)
        guard parts.count >= 3, parts[0].uppercased() == "LPA:1", !parts[1].isEmpty else { return nil }
        (address, activation) = (parts[1], parts[2])
    }
}
