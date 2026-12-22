import CoreImage.CIFilterBuiltins
import UIKit

/// Draws a code again as a clean picture, one point for each module, as PNG.
enum CodeImage {
    static func make(_ code: Code, descriptor: CIBarcodeDescriptor? = nil) -> Data? {
        if let descriptor {
            // The very same code that was scanned.
            let filter = CIFilter.barcodeGenerator()
            filter.barcodeDescriptor = descriptor
            if let data = png(filter.outputImage) { return data }
        }
        switch code.symbology {
        case .qr:
            let filter = CIFilter.qrCodeGenerator()
            filter.message = Data(code.payload.utf8)
            filter.correctionLevel = "M"
            return png(filter.outputImage)
        case .aztec:
            guard let message = code.payload.data(using: .isoLatin1) else { return nil }
            let filter = CIFilter.aztecCodeGenerator()
            filter.message = message
            return png(filter.outputImage)
        case .pdf417:
            guard let message = code.payload.data(using: .isoLatin1) else { return nil }
            let filter = CIFilter.pdf417BarcodeGenerator()
            filter.message = message
            return png(filter.outputImage)
        case .code128:
            guard let message = code.payload.data(using: .ascii) else { return nil }
            let filter = CIFilter.code128BarcodeGenerator()
            filter.message = message
            filter.barcodeHeight = 1
            filter.quietSpace = 10
            return png(filter.outputImage)
        case .ean13, .ean8, .upce, .itf14:
            return Bars.modules(code).flatMap(png)
        default: return nil
        }
    }

    /// The same picture, large enough to send to somebody.
    static func large(_ data: Data, isLinear: Bool) -> UIImage? {
        guard let image = UIImage(data: data)?.cgImage else { return nil }
        let scale = max(1, 1000 / image.width)
        let width = image.width * scale
        let size = CGSize(width: width, height: isLinear ? width * 2 / 5 : image.height * scale)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: size, format: format).image { context in
            context.cgContext.interpolationQuality = .none
            UIImage(cgImage: image).draw(in: CGRect(origin: .zero, size: size))
        }
    }

    private static func png(_ image: CIImage?) -> Data? {
        guard let image, !image.extent.isInfinite, !image.extent.isEmpty,
            let result = CIContext().createCGImage(image, from: image.extent)
        else { return nil }
        return UIImage(cgImage: result).pngData()
    }

    private static func png(_ modules: String) -> Data? {
        let quiet = String(repeating: "0", count: 10)
        let all = Array(quiet + modules + quiet)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: CGSize(width: all.count, height: 1), format: format)
            .pngData { context in
                UIColor.white.setFill()
                context.fill(CGRect(x: 0, y: 0, width: all.count, height: 1))
                UIColor.black.setFill()
                for (x, module) in all.enumerated() where module == "1" {
                    context.fill(CGRect(x: x, y: 0, width: 1, height: 1))
                }
            }
    }
}

/// The bars of product codes, "1" for a dark module.
enum Bars {
    private static let odd = [
        "0001101", "0011001", "0010011", "0111101", "0100011", "0110001", "0101111", "0111011",
        "0110111", "0001011",
    ]
    private static let right = odd.map { String($0.map { $0 == "0" ? "1" : "0" }) }
    private static let even = right.map { String($0.reversed()) }
    /// Which of the first six digits are even (1): it encodes the thirteenth.
    private static let first = [
        "000000", "001011", "001101", "001110", "010011", "011001", "011100", "010101", "010110", "011010",
    ]
    private static let checkOfUpce = [
        "111000", "110100", "110010", "110001", "101100", "100110", "100011", "101010", "101001", "100101",
    ]
    private static let wide = [
        "00110", "10001", "01001", "11000", "00101", "10100", "01100", "00011", "10010", "01010",
    ]

    static func modules(_ code: Code) -> String? {
        let d = code.payload.compactMap(\.wholeNumberValue)
        guard d.count == code.payload.count else { return nil }
        func left(_ digits: ArraySlice<Int>, _ parity: String) -> String {
            zip(digits, parity).map { $1 == "1" ? even[$0] : odd[$0] }.joined()
        }
        switch (code.symbology, d.count) {
        case (.ean13, 13):
            return "101" + left(d[1...6], first[d[0]]) + "01010" + d[7...].map { right[$0] }.joined() + "101"
        case (.ean8, 8):
            return "101" + left(d[..<4], "0000") + "01010" + d[4...].map { right[$0] }.joined() + "101"
        case (.upce, 8) where d[0] < 2:
            let parity = checkOfUpce[d[7]]
            let flipped = String(parity.map { $0 == "0" ? "1" : "0" })
            return "101" + left(d[1...6], d[0] == 0 ? parity : flipped) + "010101"
        case (.itf14, 14):
            var result = "1010"
            for index in stride(from: 0, to: 14, by: 2) {
                for (bar, space) in zip(wide[d[index]], wide[d[index + 1]]) {
                    result += (bar == "1" ? "111" : "1") + (space == "1" ? "000" : "0")
                }
            }
            return result + "11101"
        default: return nil
        }
    }
}
