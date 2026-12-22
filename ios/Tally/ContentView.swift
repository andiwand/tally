import SwiftUI

/// The first screen. A placeholder until the scanner exists (PLAN.md, Next 3).
struct ContentView: View {
    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "barcode.viewfinder")
                .font(.system(size: 56))
            Text("Open Barcode Scanner")
                .font(.title)
        }
        .padding()
    }
}

#Preview {
    ContentView()
}
