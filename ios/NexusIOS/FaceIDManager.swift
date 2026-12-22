import Foundation
import LocalAuthentication

final class FaceIDManager: ObservableObject {
    @Published var isUnlocked: Bool = false
    @Published var errorMessage: String? = nil
    private var isAuthenticating: Bool = false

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
        guard !isAuthenticating, !isUnlocked else { return }
        isAuthenticating = true

        let context = LAContext()
        context.localizedFallbackTitle = "Usar código"
        var error: NSError?
        let reason = "Desbloquea Nexus de forma privada con Face ID."

        if context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &error) {
            context.evaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, localizedReason: reason) { success, authError in
                DispatchQueue.main.async {
                    self.isAuthenticating = false
                    if success {
                        NexusHaptics.success()
                        self.isUnlocked = true
                        self.errorMessage = nil
                    } else if let laErr = authError as? LAError,
                              laErr.code == .userFallback || laErr.code == .biometryLockout {
                        self.authenticateWithPasscodeFallback(reason: reason)
                    } else {
                        NexusHaptics.warning()
                        self.errorMessage = authError?.localizedDescription ?? "No se pudo verificar con Face ID."
                    }
                }
            }
        } else {
            if let laErr = error as? LAError {
                switch laErr.code {
                case .biometryLockout:
                    authenticateWithPasscodeFallback(reason: reason)
                case .biometryNotAvailable:
                    DispatchQueue.main.async {
                        self.isAuthenticating = false
                        self.errorMessage = "Face ID está desactivado para Nexus. Actívalo en Ajustes > Nexus > Face ID o usa tu código del iPhone."
                    }
                default:
                    authenticateWithPasscodeFallback(reason: reason)
                }
            } else {
                authenticateWithPasscodeFallback(reason: reason)
            }
        }
    }

    func authenticateWithPasscode() {
        guard !isAuthenticating, !isUnlocked else { return }
        authenticateWithPasscodeFallback(reason: "Desbloquea Nexus con el código de tu iPhone.")
    }

    private func authenticateWithPasscodeFallback(reason: String) {
        let context = LAContext()
        var error: NSError?
        if context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &error) {
            isAuthenticating = true
            context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: reason) { success, authError in
                DispatchQueue.main.async {
                    self.isAuthenticating = false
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
                self.isAuthenticating = false
                self.isUnlocked = true
            }
        }
    }
}
