import Foundation
import LocalAuthentication

final class FaceIDManager: ObservableObject {
    @Published var isUnlocked: Bool = false
    @Published var errorMessage: String? = nil

    var biometryLabel: String {
        let context = LAContext()
        var error: NSError?
        if context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &error) {
            switch context.biometryType {
            case .faceID:
                return "Face ID"
            case .touchID:
                return "Touch ID"
            default:
                return "Biometría"
            }
        }
        return "Código del iPhone"
    }

    func authenticate() {
        let context = LAContext()
        var error: NSError?
        let reason = "Desbloquea Nexus de forma privada con Face ID."

        if context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &error) {
            context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: reason) { success, authError in
                DispatchQueue.main.async {
                    if success {
                        NexusHaptics.success()
                        self.isUnlocked = true
                        self.errorMessage = nil
                    } else {
                        NexusHaptics.warning()
                        self.errorMessage = authError?.localizedDescription ?? "No se pudo verificar tu identidad."
                    }
                }
            }
        } else {
            DispatchQueue.main.async {
                self.isUnlocked = true
            }
        }
    }
}
