import CoreImage.CIFilterBuiltins
import UIKit
import XCTest

@testable import Tally

final class PhotoDocumentTests: XCTestCase {
    /// A ticket as a PDF: the code is on the second page.
    func testACodeInAPdf() async throws {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data("Kasten 14".utf8)
        let output = try XCTUnwrap(filter.outputImage)
        let code = try XCTUnwrap(CIContext().createCGImage(output, from: output.extent))
        let page = CGRect(x: 0, y: 0, width: 595, height: 842)
        let pdf = UIGraphicsPDFRenderer(bounds: page).pdfData { context in
            context.beginPage()
            context.beginPage()
            context.cgContext.interpolationQuality = .none
            UIImage(cgImage: code).draw(in: CGRect(x: 80, y: 90, width: 180, height: 180))
        }
        let read = await PhotoReader.read(pdf)
        let photo = try XCTUnwrap(read)
        XCTAssertEqual(photo.codes.map(\.code.payload), ["Kasten 14"])
        // At the top left, the right way up.
        let box = try XCTUnwrap(photo.codes.first?.box)
        XCTAssertEqual(box.midX, 170 / 595, accuracy: 0.02)
        XCTAssertEqual(box.midY, 180 / 842, accuracy: 0.02)
    }
}
