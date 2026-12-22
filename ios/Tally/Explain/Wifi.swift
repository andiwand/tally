import Foundation

/// A Wi-Fi network: "WIFI:T:WPA;S:name;P:password;;".
struct Wifi: Equatable, Sendable {
    var name: String
    var password: String?
    /// As the code names it, such as "WPA". Nil for an open network.
    var security: String?
    var isHidden: Bool

    init?(_ payload: String) {
        guard let fields = Fields.read(payload, after: "WIFI:") else { return nil }
        func value(_ name: String) -> String? {
            fields.first { $0.name == name }.map(\.value).flatMap { $0.isEmpty ? nil : $0 }
        }
        guard let name = value("S") else { return nil }
        self.name = name
        let type = value("T").flatMap { $0.lowercased() == "nopass" ? nil : $0.uppercased() }
        password = value("T")?.lowercased() == "nopass" ? nil : value("P")
        security = type ?? (password == nil ? nil : "WPA")
        isHidden = value("H")?.lowercased() == "true"
    }

    /// Networks of companies ask for a user as well, which the app cannot fill in.
    var needsUser: Bool { security?.contains("EAP") ?? false }
}
