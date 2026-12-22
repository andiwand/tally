import AVFoundation
import SwiftUI

/// The live picture. It reports the codes of every frame, and stands still while `isFrozen`.
struct CameraView: UIViewRepresentable {
    var isFrozen: Bool
    var onSeen: ([SeenCode]) -> Void

    func makeUIView(context: Context) -> CameraPreview {
        let view = CameraPreview()
        view.onSeen = onSeen
        view.start()
        return view
    }

    func updateUIView(_ view: CameraPreview, context: Context) {
        view.onSeen = onSeen
        view.isFrozen = isFrozen
    }

    static func dismantleUIView(_ view: CameraPreview, coordinator: ()) {
        view.stop()
    }
}

final class CameraPreview: UIView {
    static let kinds: [AVMetadataObject.ObjectType] = [
        .qr, .microQR, .dataMatrix, .aztec, .pdf417, .microPDF417, .ean13, .ean8, .upce, .code128,
        .code39, .code93, .itf14, .interleaved2of5, .codabar, .gs1DataBar, .gs1DataBarExpanded,
    ]

    var onSeen: ([SeenCode]) -> Void = { _ in }
    var isFrozen = false {
        didSet { preview.connection?.isEnabled = !isFrozen }
    }

    // Starting and stopping block, so they run on this queue and never on the main thread.
    private let queue = DispatchQueue(label: "at.stefl.tally.camera")
    private nonisolated(unsafe) let session = AVCaptureSession()

    override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
    private var preview: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }

    func start() {
        guard let camera = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back),
            let input = try? AVCaptureDeviceInput(device: camera), session.canAddInput(input)
        else { return }
        let output = AVCaptureMetadataOutput()
        session.beginConfiguration()
        session.sessionPreset = .high
        session.addInput(input)
        if session.canAddOutput(output) {
            session.addOutput(output)
            output.setMetadataObjectsDelegate(self, queue: .main)
            output.metadataObjectTypes = Self.kinds.filter(output.availableMetadataObjectTypes.contains)
        }
        session.commitConfiguration()
        preview.session = session
        preview.videoGravity = .resizeAspectFill
        queue.async { [self] in session.startRunning() }
    }

    func stop() {
        queue.async { [self] in session.stopRunning() }
    }
}

extension CameraPreview: @preconcurrency AVCaptureMetadataOutputObjectsDelegate {
    func metadataOutput(
        _ output: AVCaptureMetadataOutput, didOutput objects: [AVMetadataObject],
        from connection: AVCaptureConnection
    ) {
        guard !isFrozen else { return }
        onSeen(
            objects.compactMap { object in
                guard
                    let code = preview.transformedMetadataObject(for: object)
                        as? AVMetadataMachineReadableCodeObject,
                    let payload = code.stringValue
                else { return nil }
                return SeenCode(payload: payload, corners: code.corners)
            })
    }
}
