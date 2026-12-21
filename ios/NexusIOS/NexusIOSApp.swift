import SwiftUI

@main
struct NexusIOSApp: App {
    @StateObject private var faceID = FaceIDManager()
    @StateObject private var api = NexusAPIClient()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(faceID)
                .environmentObject(api)
                .preferredColorScheme(.dark)
        }
    }
}
