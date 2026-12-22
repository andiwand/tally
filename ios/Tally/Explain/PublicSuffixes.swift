import Foundation

/// The endings under which people register names, such as "co.uk" and "github.io":
/// spec/public-suffixes.txt, from https://publicsuffix.org.
struct PublicSuffixes: Sendable {
    static let shared = PublicSuffixes(
        try! String(
            contentsOf: Bundle.main.url(forResource: "public-suffixes", withExtension: "txt")!, encoding: .utf8))

    private let rules: Set<String>

    init(_ text: String) {
        rules = Set(
            text.split(separator: "\n").filter { !$0.hasPrefix("//") }.map(String.init))
    }

    /// How many labels at the end belong to the site: the ending and one more. The host itself when
    /// it is only an ending.
    func siteLength(_ labels: [String]) -> Int {
        // The longest rule wins, so the search starts with the whole host.
        for start in labels.indices {
            let name = labels[start...].joined(separator: ".")
            let length = labels.count - start
            // "!www.ck" is an exception to "*.ck": the name itself can be registered.
            if rules.contains("!" + name) { return length }
            let parent = labels[(start + 1)...].joined(separator: ".")
            if rules.contains(name) || (!parent.isEmpty && rules.contains("*." + parent)) {
                return min(length + 1, labels.count)
            }
        }
        // An unknown ending has one label.
        return min(2, labels.count)
    }
}
