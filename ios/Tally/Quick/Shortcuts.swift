import AppIntents

/// Reads the codes in a picture inside a shortcut, without opening the app.
struct ReadPictureIntent: AppIntent {
    static let title: LocalizedStringResource = "Read the codes in a picture"
    static let description = IntentDescription(
        "Gives the text of every code in a picture or a PDF, from top to bottom. Nothing is opened or kept.")

    @Parameter(title: "Picture", supportedTypeIdentifiers: ["public.image", "com.adobe.pdf"])
    var picture: IntentFile

    static var parameterSummary: some ParameterSummary { Summary("Read the codes in \(\.$picture)") }

    func perform() async throws -> some IntentResult & ReturnsValue<[String]> {
        let photo = await PhotoReader.read(picture.data)
        return .result(value: photo?.codes.map(\.code.payload) ?? [])
    }
}

struct TallyShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: ScanIntent(), phrases: ["Scan a code with \(.applicationName)"],
            shortTitle: "Scan a code", systemImageName: "barcode.viewfinder")
        AppShortcut(
            intent: CountIntent(), phrases: ["Count codes with \(.applicationName)"],
            shortTitle: "Count codes", systemImageName: "number")
    }
}
