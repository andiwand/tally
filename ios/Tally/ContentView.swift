import AVFoundation
import PhotosUI
import SwiftUI
import UniformTypeIdentifiers

/// The first screen: the camera, or why there is none; a photo; and the label over them.
struct ContentView: View {
    private enum Access {
        case notAsked, ready, denied, missing
    }

    @Environment(\.scenePhase) private var scenePhase
    @Environment(Preferences.self) private var preferences
    @Environment(RecentStore.self) private var recent
    @Environment(CountStore.self) private var counts
    @Environment(ProductNames.self) private var names
    @State private var model = ScanModel()
    @State private var access = Self.currentAccess()
    @State private var showsRecent = false
    @State private var showsCount = false
    @State private var showsPhotos = false
    @State private var showsFiles = false
    @State private var pickedItem: PhotosPickerItem?

    var body: some View {
        Group {
            if model.photo != nil || access == .ready {
                ScannerView(
                    model: model, isCovered: showsRecent || showsCount, choosePhoto: { showsPhotos = true },
                    chooseFile: { showsFiles = true }, openRecent: { showsRecent = true }, openCount: { showsCount = true })
            } else {
                welcome
            }
        }
        .photosPicker(isPresented: $showsPhotos, selection: $pickedItem, matching: .images)
        .onChange(of: pickedItem) { _, item in
            guard let item else { return }
            pickedItem = nil
            Task {
                let data = try? await item.loadTransferable(type: Data.self)
                await show(data)
            }
        }
        .fileImporter(isPresented: $showsFiles, allowedContentTypes: [.image, .pdf]) { result in
            guard let url = try? result.get() else { return }
            Task {
                // A large file takes a moment, so not on the main thread.
                let data = await Task.detached { () -> Data? in
                    let mayRead = url.startAccessingSecurityScopedResource()
                    defer { if mayRead { url.stopAccessingSecurityScopedResource() } }
                    return try? Data(contentsOf: url)
                }.value
                await show(data)
            }
        }
        .sheet(isPresented: $showsRecent) { RecentView() }
        .sheet(isPresented: $showsCount) { CountView() }
        .onOpenURL { url in open(url) }
        .onChange(of: QuickStart.shared.place, initial: true) { _, place in
            guard let place else { return }
            QuickStart.shared.place = nil
            (showsRecent, showsCount, showsPhotos, showsFiles) = (false, false, false, false)
            model.leavePhoto()
            model.close()
            model.change(to: place == .count ? .count : .scan)
        }
        .onChange(of: scenePhase, initial: true) { _, phase in
            if phase == .active {
                access = Self.currentAccess()
                recent.load()
                names.load()
                counts.load()
                model.counts = counts
                model.forgetReadings()
                recent.deleteOld(days: preferences.keepDays)
            } else {
                // The system turns the light off as well.
                model.isLightOn = false
            }
        }
        #if DEBUG
            // The simulator has no camera: the UI tests hand over a picture.
            .task {
                let environment = ProcessInfo.processInfo.environment
                if let path = environment["TALLY_PHOTO"] {
                    model.isDemo = environment["TALLY_DEMO"] != nil
                    await show(FileManager.default.contents(atPath: path))
                }
            }
        #endif
    }

    /// A picture or a PDF from the share sheet. iOS hands over a copy, which is deleted at once.
    private func open(_ url: URL) {
        guard url.isFileURL else { return }
        let data = try? Data(contentsOf: url)
        if url.path().contains("/Documents/Inbox/") { try? FileManager.default.removeItem(at: url) }
        (showsRecent, showsCount, showsPhotos, showsFiles) = (false, false, false, false)
        Task { await show(data) }
    }

    /// A picture that cannot be opened has no code either, and gets the same answer.
    private func show(_ data: Data?) async {
        let photo = await PhotoReader.read(data ?? Data())
        model.show(photo ?? Photo(image: UIImage(), codes: []))
    }

    @ViewBuilder private var welcome: some View {
        switch access {
        case .notAsked, .ready:
            MessageScreen(
                title: "See what a code says before it does anything",
                text: "The camera reads codes on this phone. Nothing is recorded or sent.",
                photoTitle: "Choose a photo instead", choosePhoto: { showsPhotos = true },
                chooseFile: { showsFiles = true }, openRecent: nil
            ) {
                Image("Logo").resizable().frame(width: 124, height: 124)
            } action: {
                Button("Use the camera") {
                    Task {
                        _ = await AVCaptureDevice.requestAccess(for: .video)
                        access = Self.currentAccess()
                    }
                }
            }
        case .denied:
            MessageScreen(
                title: "The camera is off for this app",
                text: "Turn it on in Settings to scan. Photos work without it.",
                photoTitle: "Choose a photo", choosePhoto: { showsPhotos = true },
                chooseFile: { showsFiles = true }, openRecent: { showsRecent = true }
            ) {
                Image(systemName: "camera").font(.system(size: 54, weight: .light))
                    .foregroundStyle(Color.berry)
            } action: {
                Button("Open Settings") {
                    UIApplication.shared.open(URL(string: UIApplication.openSettingsURLString)!)
                }
            }
        case .missing:
            MessageScreen(
                title: "This device has no camera", text: "Codes in photos can still be read.",
                photoTitle: nil, choosePhoto: { showsPhotos = true },
                chooseFile: { showsFiles = true }, openRecent: { showsRecent = true }
            ) {
                Image(systemName: "camera").font(.system(size: 54, weight: .light))
                    .foregroundStyle(Color.berry)
            } action: {
                Button("Choose a photo") { showsPhotos = true }
            }
        }
    }

    private static func currentAccess() -> Access {
        guard CameraPreview.camera != nil else { return .missing }
        return switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .notDetermined: .notAsked
        case .authorized: .ready
        default: .denied
        }
    }
}

/// A picture, a sentence, one button, and the way to a photo.
private struct MessageScreen<Picture: View, Action: View>: View {
    var title: LocalizedStringKey
    var text: LocalizedStringKey
    var photoTitle: LocalizedStringKey?
    var choosePhoto: () -> Void
    var chooseFile: () -> Void
    var openRecent: (() -> Void)?
    @ViewBuilder var picture: Picture
    @ViewBuilder var action: Action

    var body: some View {
        ViewThatFits(in: .vertical) {
            content
            ScrollView { content }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.ground)
        .overlay(alignment: .topTrailing) {
            if let openRecent {
                Button("Recent", systemImage: "clock", action: openRecent)
                    .labelStyle(.iconOnly)
                    .font(.title3)
                    .frame(width: 44, height: 44)
                    .padding(.trailing, 12)
                    .tint(Color.berry)
            }
        }
    }

    private var content: some View {
        VStack(spacing: 0) {
            picture.accessibilityHidden(true)
            Text(title).font(.title.bold()).foregroundStyle(Color.ink)
                .padding(.top, 22).padding(.bottom, 10)
                .accessibilityAddTraits(.isHeader)
            Text(text).foregroundStyle(Color.quiet)
            action.buttonStyle(MainButtonStyle()).padding(.top, 26)
            if let photoTitle {
                Button(photoTitle, action: choosePhoto)
                    .font(.headline)
                    .tint(Color.berry)
                    .frame(minHeight: 48)
                    .padding(.top, 4)
            }
            Button("Choose a file", action: chooseFile)
                .font(.headline)
                .tint(Color.berry)
                .frame(minHeight: 48)
                .padding(.top, photoTitle == nil ? 4 : 0)
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: 420)
        .padding(.horizontal, 34)
        .padding(.vertical, 50)
    }
}
