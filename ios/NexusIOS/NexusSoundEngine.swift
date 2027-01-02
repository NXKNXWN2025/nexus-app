import Foundation
import AVFoundation

/// Motor de sonidos de interfaz minimalistas estilo Apple (síntesis armónica cristalina en memoria).
/// Respeta el interruptor de silencio físico del iPhone y nunca interfiere con el audio de Live Voice.
final class NexusSoundEngine {
    static let shared = NexusSoundEngine()

    private let enabledKey = "nexus_ui_sounds_enabled"
    private let queue = DispatchQueue(label: "com.nexus.sound.engine", qos: .userInitiated)
    private var players: [String: AVAudioPlayer] = [:]

    var isEnabled: Bool {
        get {
            if UserDefaults.standard.object(forKey: enabledKey) == nil { return true }
            return UserDefaults.standard.bool(forKey: enabledKey)
        }
        set {
            UserDefaults.standard.set(newValue, forKey: enabledKey)
        }
    }

    private init() {}

    /// Acorde cristalino cálido al abrir la app (estilo Apple).
    func playAppOpen() {
        playTone(key: "open", notes: [(523.25, 0.0, 0.28, 0.14), (659.25, 0.05, 0.30, 0.12), (1046.50, 0.10, 0.36, 0.09)])
    }

    /// Pop suave y moderno al enviar un mensaje.
    func playMessageSent() {
        playTone(key: "send", notes: [(620.0, 0.0, 0.075, 0.13), (880.0, 0.025, 0.085, 0.10)])
    }

    /// Doble nota cristalina discreta cuando Nexus responde.
    func playReplyReady() {
        playTone(key: "reply", notes: [(783.99, 0.0, 0.14, 0.10), (1046.50, 0.07, 0.18, 0.09)])
    }

    /// Sonido ascendente sereno al conectar Nexus Live.
    func playLiveConnect() {
        playTone(key: "live_on", notes: [(440.0, 0.0, 0.18, 0.12), (659.25, 0.07, 0.22, 0.11), (880.0, 0.14, 0.28, 0.10)])
    }

    /// Sonido descendente suave al cerrar Nexus Live.
    func playLiveEnd() {
        playTone(key: "live_off", notes: [(659.25, 0.0, 0.14, 0.11), (440.0, 0.07, 0.20, 0.10)])
    }

    /// Sonido delicado al cambiar de pestaña o sección.
    func playTabSwitch() {
        playTone(key: "tab", notes: [(587.33, 0.0, 0.048, 0.07), (783.99, 0.02, 0.055, 0.06)])
    }

    /// Acorde cristalino de confirmación / guardado exitoso.
    func playSuccess() {
        playTone(key: "success", notes: [(587.33, 0.0, 0.12, 0.10), (880.0, 0.05, 0.18, 0.11), (1174.66, 0.10, 0.22, 0.08)])
    }

    /// Timbre discreto para notificación inteligente.
    func playNotificationChime() {
        playTone(key: "notif", notes: [(880.0, 0.0, 0.14, 0.11), (1318.51, 0.08, 0.22, 0.09)])
    }

    /// Micro-clic táctil delicado para abrir menú o cambiar vista.
    func playSoftTap() {
        playTone(key: "tap", notes: [(740.0, 0.0, 0.042, 0.08)])
    }

    private func playTone(key: String, notes: [(freq: Double, start: Double, dur: Double, amp: Double)]) {
        guard isEnabled else { return }
        queue.async { [weak self] in
            guard let self = self else { return }
            let player: AVAudioPlayer
            if let cached = self.players[key] {
                player = cached
            } else {
                let wav = self.synthesizeWav(notes: notes, sampleRate: 24000)
                guard let created = try? AVAudioPlayer(data: wav) else { return }
                created.prepareToPlay()
                self.players[key] = created
                player = created
            }
            // Solo cambia categoría si no estamos en playAndRecord (para nunca cortar Live Voice)
            let session = AVAudioSession.sharedInstance()
            if session.category != .playAndRecord {
                try? session.setCategory(.ambient, options: [.mixWithOthers])
            }
            player.currentTime = 0
            player.play()
        }
    }

    private func synthesizeWav(notes: [(freq: Double, start: Double, dur: Double, amp: Double)], sampleRate: Int) -> Data {
        let totalSec = (notes.map { $0.start + $0.dur }.max() ?? 0.2) + 0.04
        let frameCount = max(1, Int(Double(sampleRate) * totalSec))
        var samples = [Float](repeating: 0.0, count: frameCount)

        for n in notes {
            let startIdx = max(0, Int(n.start * Double(sampleRate)))
            let count = max(1, Int(n.dur * Double(sampleRate)))
            let endIdx = min(frameCount, startIdx + count)
            for i in startIdx..<endIdx {
                let localT = Double(i - startIdx) / Double(sampleRate)
                let progress = localT / max(0.001, n.dur)
                // Envolvente suave estilo Apple (ataque rápido de 8ms + decaimiento exponencial cálido)
                let attack = min(1.0, localT / 0.008)
                let decay = pow(1.0 - progress, 2.2)
                let env = attack * decay
                let fundamental = sin(2.0 * Double.pi * n.freq * localT)
                let harmonic = 0.22 * sin(2.0 * Double.pi * n.freq * 2.0 * localT) * pow(1.0 - progress, 1.5)
                samples[i] += Float((fundamental + harmonic) * n.amp * env)
            }
        }

        // Construir WAV PCM 16-bit mono
        let dataSize = frameCount * 2
        var wav = Data(capacity: 44 + dataSize)
        func appendLE32(_ v: UInt32) {
            var le = v.littleEndian
            wav.append(Data(bytes: &le, count: 4))
        }
        func appendLE16(_ v: UInt16) {
            var le = v.littleEndian
            wav.append(Data(bytes: &le, count: 2))
        }

        wav.append(contentsOf: "RIFF".utf8)
        appendLE32(UInt32(36 + dataSize))
        wav.append(contentsOf: "WAVE".utf8)
        wav.append(contentsOf: "fmt ".utf8)
        appendLE32(16)
        appendLE16(1) // PCM
        appendLE16(1) // Mono
        appendLE32(UInt32(sampleRate))
        appendLE32(UInt32(sampleRate * 2))
        appendLE16(2)
        appendLE16(16)
        wav.append(contentsOf: "data".utf8)
        appendLE32(UInt32(dataSize))

        for s in samples {
            let clamped = max(-0.98, min(0.98, s))
            let int16 = Int16(clamped * 32767.0)
            appendLE16(UInt16(bitPattern: int16))
        }
        return wav
    }
}
