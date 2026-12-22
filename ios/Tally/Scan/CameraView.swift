@preconcurrency import AVFoundation
import SwiftUI

/// The live picture. It reports the codes of every frame, and stands still while `isFrozen`.
struct CameraView: UIViewRepresentable {
    var isFrozen: Bool
    /// Off while another screen covers the picture.
    var isRunning: Bool
    var isLightOn: Bool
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
        view.isRunning = isRunning
        view.isLightOn = isLightOn
    }

    static func dismantleUIView(_ view: CameraPreview, coordinator: ()) {
        view.isRunning = false
    }
}

final class CameraPreview: UIView {
    static let kinds: [(type: AVMetadataObject.ObjectType, symbology: Symbology)] = [
        (.qr, .qr), (.microQR, .microQR), (.dataMatrix, .dataMatrix), (.aztec, .aztec),
        (.pdf417, .pdf417), (.microPDF417, .microPDF417), (.ean13, .ean13), (.ean8, .ean8),
        (.upce, .upce), (.itf14, .itf14), (.interleaved2of5, .interleaved2of5), (.code128, .code128),
        (.code39, .code39), (.code93, .code93), (.codabar, .codabar), (.gs1DataBar, .gs1DataBar),
        (.gs1DataBarLimited, .gs1DataBar), (.gs1DataBarExpanded, .gs1DataBarExpanded),
    ]
    static let camera = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back)

    var onSeen: ([SeenCode]) -> Void = { _ in }
    var isFrozen = false {
        didSet { if isFrozen != oldValue { preview.connection?.isEnabled = !isFrozen } }
    }
    var isRunning = true {
        didSet {
            guard isRunning != oldValue else { return }
            queue.async { [session, isRunning] in
                if isRunning { session.startRunning() } else { session.stopRunning() }
            }
        }
    }
    var isLightOn = false {
        didSet {
            guard isLightOn != oldValue, let camera = Self.camera, camera.hasTorch,
                (try? camera.lockForConfiguration()) != nil
            else { return }
            camera.torchMode = isLightOn ? .on : .off
            camera.unlockForConfiguration()
        }
    }

    // Starting and stopping block, so they run on this queue and never on the main thread.
    private let queue = DispatchQueue(label: "at.stefl.tally.camera")
    private let session = AVCaptureSession()
    private var rotation: AVCaptureDevice.RotationCoordinator?
    private var rotationChange: NSKeyValueObservation?

    override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
    private var preview: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }

    func start() {
        guard let camera = Self.camera, let input = try? AVCaptureDeviceInput(device: camera),
            session.canAddInput(input)
        else { return }
        let output = AVCaptureMetadataOutput()
        session.beginConfiguration()
        session.sessionPreset = .high
        session.addInput(input)
        if session.canAddOutput(output) {
            session.addOutput(output)
            output.setMetadataObjectsDelegate(self, queue: .main)
            output.metadataObjectTypes = Self.kinds.map(\.type)
                .filter(output.availableMetadataObjectTypes.contains)
        }
        session.commitConfiguration()
        preview.session = session
        preview.videoGravity = .resizeAspectFill
        followRotation(of: camera)
        queue.async { [session] in session.startRunning() }
    }

    /// An iPad turns; the picture has to stay upright.
    private func followRotation(of camera: AVCaptureDevice) {
        let rotation = AVCaptureDevice.RotationCoordinator(device: camera, previewLayer: preview)
        self.rotation = rotation
        rotationChange = rotation.observe(
            \.videoRotationAngleForHorizonLevelPreview, options: [.initial, .new]
        ) { [weak self] _, change in
            guard let angle = change.newValue else { return }
            Task { @MainActor in
                guard let connection = self?.preview.connection,
                    connection.isVideoRotationAngleSupported(angle)
                else { return }
                connection.videoRotationAngle = angle
            }
        }
    }
}

extension CameraPreview: @preconcurrency AVCaptureMetadataOutputObjectsDelegate {
    func metadataOutput(
        _ output: AVCaptureMetadataOutput, didOutput objects: [AVMetadataObject],
        from connection: AVCaptureConnection
    ) {
        guard !isFrozen, isRunning else { return }
        var seen: [SeenCode] = []
        for object in objects {
            guard
                let code = preview.transformedMetadataObject(for: object)
                    as? AVMetadataMachineReadableCodeObject,
                let payload = code.stringValue, !payload.isEmpty,
                let symbology = Self.kinds.first(where: { $0.type == code.type })?.symbology
            else { continue }
            SeenCode.add(
                SeenCode(
                    code: .scanned(payload, symbology), corners: code.corners,
                    descriptor: code.descriptor),
                to: &seen)
        }
        onSeen(seen)
    }
}
