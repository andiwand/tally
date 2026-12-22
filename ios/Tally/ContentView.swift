import AVFoundation
import SwiftUI

/// The first screen: the camera, or why there is none.
struct ContentView: View {
    private enum Access {
        case unknown, ready, denied, missing
    }

    @State private var access = Access.unknown

    var body: some View {
        switch access {
        case .unknown:
            Color.black.ignoresSafeArea().task { access = await ask() }
        case .ready:
            ScannerView()
        case .denied:
            ContentUnavailableView {
                Label("No access to the camera", systemImage: "barcode.viewfinder")
            } description: {
                Text("Allow the camera in Settings to scan codes.")
            } actions: {
                Link("Open Settings", destination: URL(string: UIApplication.openSettingsURLString)!)
            }
        case .missing:
            ContentUnavailableView(
                "No camera", systemImage: "barcode.viewfinder",
                description: Text("This device has no camera to scan with."))
        }
    }

    private func ask() async -> Access {
        guard AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back) != nil
        else { return .missing }
        return await AVCaptureDevice.requestAccess(for: .video) ? .ready : .denied
    }
}

#Preview {
    ContentView()
}
