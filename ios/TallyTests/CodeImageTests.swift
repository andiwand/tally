import UIKit
import XCTest

@testable import Tally

/// Codes that the app draws are read again from a picture, as from a photo.
final class CodeImageTests: XCTestCase {
    func testDrawnCodesCanBeRead() async throws {
        let codes = [
            Code(payload: "https://pay-ticket.example/z3", symbology: .qr),
            Code(payload: "Größe: 5 €", symbology: .qr),
            Code(payload: "4012345678901", symbology: .ean13),
            Code(payload: "96385074", symbology: .ean8),
            Code(payload: "04252614", symbology: .upce),
            Code(payload: "10012345678902", symbology: .itf14),
            Code(payload: "KP204817360AT", symbology: .code128),
            Code(payload: "M1MUSTER/ANNA         EABC123 VIEFRAOS 0123 356Y012A0042 100", symbology: .aztec),
            Code(payload: "M1MUSTER/ANNA         EABC123 VIEFRAOS 0123 356Y012A0042 100", symbology: .pdf417),
        ]
        for code in codes {
            let small = try XCTUnwrap(CodeImage.make(code), code.payload)
            let large = try XCTUnwrap(CodeImage.large(small, isLinear: code.symbology.isLinear))
            // With a white margin, as on paper.
            let size = CGSize(width: large.size.width + 300, height: large.size.height + 300)
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1
            let page = UIGraphicsImageRenderer(size: size, format: format).pngData { context in
                UIColor.white.setFill()
                context.fill(CGRect(origin: .zero, size: size))
                large.draw(at: CGPoint(x: 150, y: 150))
            }
            let photo = await PhotoReader.read(page)
            XCTAssertEqual(photo?.codes.map(\.code), [code], code.symbology.name)
            let box = try XCTUnwrap(photo?.codes.first?.box)
            XCTAssertTrue(box.minX > 0 && box.maxX < 1 && box.minY > 0 && box.maxY < 1)
        }
    }

    func testAPictureWithoutACode() async throws {
        let blank = UIGraphicsImageRenderer(size: CGSize(width: 100, height: 100)).pngData { _ in }
        let photo = await PhotoReader.read(blank)
        XCTAssertEqual(photo?.codes.count, 0)
        let broken = await PhotoReader.read(Data([1, 2, 3]))
        XCTAssertNil(broken)
    }
}
