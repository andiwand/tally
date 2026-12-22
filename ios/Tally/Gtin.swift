import Foundation

/// The number under a product barcode (EAN-8, UPC-A, EAN-13, GTIN-14). Its last digit checks the
/// others. The same rule is in android/app/src/main/kotlin/at/stefl/tally/Gtin.kt.
enum Gtin {
    static func isValid(_ code: String) -> Bool {
        [8, 12, 13, 14].contains(code.utf8.count) && checks(code)
    }

    /// The same check digit ends other GS1 numbers, such as the 18 digits of a parcel.
    static func checks(_ code: String) -> Bool {
        let digits = code.utf8.map { Int($0) - 48 }
        guard digits.count > 1, digits.allSatisfy({ (0...9).contains($0) }) else { return false }
        // From the right, the check digit counts once, the next three times, and so on.
        let sum = digits.reversed().enumerated().reduce(0) { sum, digit in
            sum + digit.element * (digit.offset % 2 == 0 ? 1 : 3)
        }
        return sum % 10 == 0
    }
}
