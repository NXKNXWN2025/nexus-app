import SwiftUI
import UIKit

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
                .onAppear {
                    NexusCrashReporter.shared.install()
                    api.checkForAppUpdate()
                    NexusSmartAlertManager.shared.pollAccountAlerts(api: api)
                    NexusSmart4HourNotificationManager.shared.ensureScheduledIfEnabled()
                    NexusSoundEngine.shared.playAppOpen()
                }
        }
    }
}

/// Habilita el gesto nativo de iPhone para retroceder deslizando dentro de cualquier pantalla.
extension UINavigationController: UIGestureRecognizerDelegate {
    override open func viewDidLoad() {
        super.viewDidLoad()
        interactivePopGestureRecognizer?.delegate = self
    }

    public func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        return viewControllers.count > 1
    }
}
