import UIKit
import Vision

/// A photo and the codes in it. Their corners go from 0 to 1 along the sides of the picture.
struct Photo: @unchecked Sendable {
    // The image and the descriptors in the codes never change, so they may cross threads.
    var image: UIImage
    var codes: [SeenCode]
}

enum PhotoReader {
    /// Larger photos are made smaller first, which still leaves small codes readable.
    private static let longestSide: CGFloat = 4000

    nonisolated static func read(_ data: Data) async -> Photo? {
        guard let original = UIImage(data: data), original.size.width > 0, original.size.height > 0
        else { return nil }
        // Drawing it also turns it upright.
        let pixels = max(original.size.width, original.size.height) * original.scale
        let scale = min(1, longestSide / pixels) * original.scale
        let size = CGSize(
            width: (original.size.width * scale).rounded(), height: (original.size.height * scale).rounded())
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let image = UIGraphicsImageRenderer(size: size, format: format).image { _ in
            original.draw(in: CGRect(origin: .zero, size: size))
        }
        guard let picture = image.cgImage else { return nil }
        return Photo(image: image, codes: codes(in: picture))
    }

    #if targetEnvironment(simulator)
        private static func smaller(_ picture: CGImage) -> CGImage {
            let scale = min(1, 1400 / CGFloat(max(picture.width, picture.height)))
            let size = CGSize(width: CGFloat(picture.width) * scale, height: CGFloat(picture.height) * scale)
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1
            return UIGraphicsImageRenderer(size: size, format: format).image { _ in
                UIImage(cgImage: picture).draw(in: CGRect(origin: .zero, size: size))
            }.cgImage ?? picture
        }
    #endif

    static func codes(in picture: CGImage) -> [SeenCode] {
        var picture = picture
        let request = VNDetectBarcodesRequest()
        #if targetEnvironment(simulator)
            // The newest one finds nothing there: its model does not load.
            request.revision = VNDetectBarcodesRequest.supportedRevisions.dropFirst().first!
            // Only the processor works there.
            for case .cpu(let cpu) in (try? request.supportedComputeStageDevices[.main]) ?? [] {
                request.setComputeDevice(.cpu(cpu), for: .main)
            }
            // This one misses large bars.
            picture = smaller(picture)
        #endif
        try? VNImageRequestHandler(cgImage: picture).perform([request])
        let size = CGSize(width: picture.width, height: picture.height)
        var seen: [SeenCode] = []
        for result in request.results ?? [] {
            guard let payload = result.payloadStringValue, !payload.isEmpty,
                let symbology = Symbology(result.symbology)
            else { continue }
            // Vision counts from the bottom, and from 0 to 1. Pixels keep the shape of the code.
            let corners = [result.topLeft, result.topRight, result.bottomRight, result.bottomLeft]
                .map { CGPoint(x: $0.x * size.width, y: (1 - $0.y) * size.height) }
            SeenCode.add(
                SeenCode(
                    code: .scanned(payload, symbology), corners: corners,
                    descriptor: result.barcodeDescriptor),
                to: &seen)
        }
        for index in seen.indices {
            seen[index].corners = seen[index].corners.map {
                CGPoint(x: $0.x / size.width, y: $0.y / size.height)
            }
        }
        // From top to bottom, as people read.
        return seen.sorted { ($0.box.minY, $0.box.minX) < ($1.box.minY, $1.box.minX) }
    }
}

extension Symbology {
    fileprivate init?(_ symbology: VNBarcodeSymbology) {
        switch symbology {
        case .qr: self = .qr
        case .microQR: self = .microQR
        case .dataMatrix: self = .dataMatrix
        case .aztec: self = .aztec
        case .pdf417: self = .pdf417
        case .microPDF417: self = .microPDF417
        case .ean13: self = .ean13
        case .ean8: self = .ean8
        case .upce: self = .upce
        case .itf14: self = .itf14
        case .i2of5, .i2of5Checksum: self = .interleaved2of5
        case .code128: self = .code128
        case .code39, .code39Checksum, .code39FullASCII, .code39FullASCIIChecksum: self = .code39
        case .code93, .code93i: self = .code93
        case .codabar: self = .codabar
        case .gs1DataBar, .gs1DataBarLimited: self = .gs1DataBar
        case .gs1DataBarExpanded: self = .gs1DataBarExpanded
        default: return nil
        }
    }
}
