import Foundation

/// What a scanner reads: the text in the code, and the kind of code it was in.
struct Code: Codable, Hashable, Sendable {
    var payload: String
    var symbology: Symbology

    /// As a camera reports it. ITF-14 is Interleaved 2 of 5 with a product number in it, and iOS
    /// uses either name.
    static func scanned(_ payload: String, _ symbology: Symbology) -> Code {
        let isProduct = symbology == .interleaved2of5 && payload.count == 14 && Gtin.isValid(payload)
        return Code(payload: payload, symbology: isProduct ? .itf14 : symbology)
    }
}

enum Symbology: String, Codable, Sendable {
    case qr, microQR, dataMatrix, aztec, pdf417, microPDF417
    case ean13, ean8, upce, itf14, interleaved2of5, code128, code39, code93, codabar
    case gs1DataBar, gs1DataBarExpanded

    /// The name people can search for. It is only ever a detail, never a title.
    var name: String {
        switch self {
        case .qr: "QR"
        case .microQR: "Micro QR"
        case .dataMatrix: "Data Matrix"
        case .aztec: "Aztec"
        case .pdf417: "PDF417"
        case .microPDF417: "MicroPDF417"
        case .ean13: "EAN-13"
        case .ean8: "EAN-8"
        case .upce: "UPC-E"
        case .itf14: "ITF-14"
        case .interleaved2of5: "Interleaved 2 of 5"
        case .code128: "Code 128"
        case .code39: "Code 39"
        case .code93: "Code 93"
        case .codabar: "Codabar"
        case .gs1DataBar: "GS1 DataBar"
        case .gs1DataBarExpanded: "GS1 DataBar Expanded"
        }
    }

    /// Wide and flat, as opposed to a square.
    var isLinear: Bool {
        switch self {
        case .qr, .microQR, .dataMatrix, .aztec: false
        default: true
        }
    }
}
