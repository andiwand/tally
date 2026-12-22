import Foundation

/// The lists behind the rules, shared with the Android app: spec/tables.json.
struct Tables: Decodable, Sendable {
    struct Lookalikes: Decodable {
        var script: String
        var letters: [String: String]
    }
    struct Issuer: Decodable {
        var from: Int
        var to: Int
        var region: String
    }

    var trackerNames: Set<String>
    var trackerPrefixes: [String]
    var sharedEndings: [String]
    var countrySecondLevels: Set<String>
    var everydayPrefixes: Set<String>
    var shortLinks: Set<String>
    var lookalikes: [Lookalikes]
    var privateSchemes: Set<String>
    var privateFirstLines: Set<String>
    var issuers: [Issuer]

    static let shared: Tables = {
        let url = Bundle.main.url(forResource: "tables", withExtension: "json")!
        return try! JSONDecoder().decode(Tables.self, from: Data(contentsOf: url))
    }()
}
