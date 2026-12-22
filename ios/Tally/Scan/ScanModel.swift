import Observation
import SwiftUI

/// What the first screen shows: the live picture, a frozen one or a photo, and the open label.
@MainActor @Observable
final class ScanModel {
    enum Mode: String, CaseIterable { case scan, count }

    /// Set with `change(to:)`.
    private(set) var mode = Mode.scan
    /// Where codes are counted in the mode `count`.
    @ObservationIgnored var counts: CountStore?
    @ObservationIgnored private var gate = CountGate()
    var tracker = TagTracker()
    var photo: Photo?
    /// For the store pictures: a photo stands in for the camera (screenshots/README.md).
    var isDemo = false
    var isFrozen = false
    /// The tag whose label is open.
    var selected: Int?
    /// The label is up, or on its way: the code flies while this changes.
    var isLabelUp = false
    var isLightOn = false
    /// How much of the screen the label covers, from the bottom.
    var labelHeight: CGFloat = 0

    @ObservationIgnored private var readings: [Code: Reading] = [:]
    @ObservationIgnored private var readingsAreClean = true
    @ObservationIgnored private var readingsNames: [String: String] = [:]
    @ObservationIgnored private var announced: Set<Code> = []
    @ObservationIgnored private var expiry: Task<Void, Never>?

    /// The codes of a frame. iOS may report nothing more once the last code is out of view, so the
    /// tags also go by themselves.
    func see(_ seen: [SeenCode]) {
        guard !isFrozen, photo == nil else { return }
        tracker.update(seen, at: Self.now)
        expireSoon()
        if mode == .count {
            for tag in gate.new(tracker.tags, at: Self.now) { counts?.add(tag.code.code) }
        }
    }

    func change(to mode: Mode) {
        guard mode != self.mode else { return }
        self.mode = mode
        gate = CountGate()
        if photo == nil { isFrozen = false }
        countPhoto()
    }

    private func countPhoto() {
        guard mode == .count, let photo else { return }
        for seen in photo.codes { counts?.add(seen.code) }
    }

    private func expireSoon() {
        expiry?.cancel()
        guard !tracker.tags.isEmpty else { return }
        expiry = Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(400))
            guard !Task.isCancelled, let self, !self.isFrozen else { return }
            self.tracker.expire(at: Self.now)
        }
    }

    private static var now: TimeInterval { ProcessInfo.processInfo.systemUptime }

    /// The words for a code. Every frame asks for them, so they are kept.
    func reading(_ code: Code, cleansLinks: Bool, names: [String: String]) -> Reading {
        if cleansLinks != readingsAreClean || names != readingsNames || readings.count > 200 { readings = [:] }
        (readingsAreClean, readingsNames) = (cleansLinks, names)
        if let reading = readings[code] { return reading }
        let reading = Reading(code, cleansLinks: cleansLinks, names: names)
        readings[code] = reading
        return reading
    }

    /// On a new day, "in 3 days" is no longer right.
    func forgetReadings() { readings = [:] }

    /// The tags in a view of this size.
    func tags(in size: CGSize) -> [TagTracker.Tag] {
        guard let photo else { return tracker.tags }
        let frame = Self.fit(photo.image.size, into: size, fills: isDemo)
        return photo.codes.enumerated().map { index, seen in
            var seen = seen
            seen.corners = seen.corners.map {
                CGPoint(x: frame.minX + $0.x * frame.width, y: frame.minY + $0.y * frame.height)
            }
            return TagTracker.Tag(id: index, code: seen, lastSeen: 0)
        }
    }

    static func fit(_ image: CGSize, into size: CGSize, fills: Bool = false) -> CGRect {
        let ratios = [size.width / image.width, size.height / image.height]
        let scale = fills ? ratios.max()! : ratios.min()!
        let fitted = CGSize(width: image.width * scale, height: image.height * scale)
        return CGRect(
            x: (size.width - fitted.width) / 2, y: (size.height - fitted.height) / 2,
            width: fitted.width, height: fitted.height)
    }

    /// Codes of the live picture that VoiceOver has not spoken yet.
    func unspoken() -> [Code] {
        let new = tracker.tags.map(\.code.code).filter { !announced.contains($0) }
        announced.formUnion(new)
        return new
    }

    func open(_ id: Int) {
        isFrozen = true
        selected = id
    }

    /// Back to the live picture, or to the photo when it has other codes to read.
    func close() {
        selected = nil
        isLabelUp = false
        if photo == nil {
            isFrozen = false
            expireSoon()
        } else if photo!.codes.count < 2 {
            photo = nil
        }
    }

    func show(_ photo: Photo) {
        selected = nil
        isLabelUp = false
        isFrozen = false
        isLightOn = false
        self.photo = photo
        countPhoto()
    }

    func leavePhoto() {
        photo = nil
        selected = nil
        isLabelUp = false
    }
}
