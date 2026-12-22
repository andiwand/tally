import SwiftUI
import WidgetKit

/// The quick ways into the app: a round button on the Lock Screen, and controls for Control Center,
/// the Action button and the corners of the Lock Screen. None of them shows anything from a code.
@main
struct TallyWidgets: WidgetBundle {
    var body: some Widget {
        ScanWidget()
        if #available(iOS 18, *) {
            ScanControl()
            CountControl()
        }
    }
}

struct ScanWidget: Widget {
    private struct Entry: TimelineEntry { let date = Date.distantPast }

    private struct Provider: TimelineProvider {
        func placeholder(in context: Context) -> Entry { Entry() }
        func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) { completion(Entry()) }
        func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
            completion(Timeline(entries: [Entry()], policy: .never))
        }
    }

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "at.stefl.tally.scan", provider: Provider()) { _ in
            ZStack {
                AccessoryWidgetBackground()
                Image(systemName: "barcode.viewfinder").font(.title2.weight(.medium))
            }
            .accessibilityLabel("Scan a code")
            .containerBackground(.clear, for: .widget)
        }
        .configurationDisplayName("Scan a code")
        .description("Opens the camera to read a code.")
        .supportedFamilies([.accessoryCircular])
    }
}

@available(iOS 18, *)
struct ScanControl: ControlWidget {
    var body: some ControlWidgetConfiguration {
        StaticControlConfiguration(kind: "at.stefl.tally.control.scan") {
            ControlWidgetButton(action: ScanIntent()) { Label("Scan a code", systemImage: "barcode.viewfinder") }
        }
        .displayName("Scan a code")
        .description("Opens the camera to read a code.")
    }
}

@available(iOS 18, *)
struct CountControl: ControlWidget {
    var body: some ControlWidgetConfiguration {
        StaticControlConfiguration(kind: "at.stefl.tally.control.count") {
            ControlWidgetButton(action: CountIntent()) { Label("Count codes", systemImage: "number") }
        }
        .displayName("Count codes")
        .description("Opens the camera to count many codes in a row.")
    }
}
