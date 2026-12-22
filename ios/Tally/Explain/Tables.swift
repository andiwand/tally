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
    var everydayPrefixes: Set<String>
    var shortLinks: Set<String>
    var lookalikes: [Lookalikes]
    var privateSchemes: Set<String>
    var privateFirstLines: Set<String>
    var privateStarts: [String]
    /// How long a GS1 field is, by the first two digits of its name. All others end at a separator.
    var gs1Lengths: [String: Int]
    var issuers: [Issuer]

    static let shared: Tables = {
        let url = Bundle.main.url(forResource: "tables", withExtension: "json")!
        return try! JSONDecoder().decode(Tables.self, from: Data(contentsOf: url))
    }()
}
