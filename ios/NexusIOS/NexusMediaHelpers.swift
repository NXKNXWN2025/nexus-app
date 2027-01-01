import Foundation
import AVFoundation
import UIKit
import UserNotifications

enum NexusNotificationManager {
    static let dailyId = "nexus_daily_wellness_checkin"

    static func setDailyReminder(enabled: Bool, completion: @escaping (Bool) -> Void) {
        let center = UNUserNotificationCenter.current()
        if !enabled {
            center.removePendingNotificationRequests(withIdentifiers: [dailyId])
            UserDefaults.standard.set(false, forKey: "nexus_daily_reminder")
            DispatchQueue.main.async { completion(false) }
            return
        }

        center.requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            guard granted else {
                UserDefaults.standard.set(false, forKey: "nexus_daily_reminder")
                DispatchQueue.main.async { completion(false) }
                return
            }
            let content = UNMutableNotificationContent()
            content.title = "Nexus · Bienestar"
            content.body = "¿Cómo te sientes hoy? Tómate un minuto para respirar o escribir en tu diario."
            content.sound = .default

            var dateComponents = DateComponents()
            dateComponents.hour = 20
            dateComponents.minute = 0

            let trigger = UNCalendarNotificationTrigger(dateMatching: dateComponents, repeats: true)
            let request = UNNotificationRequest(identifier: dailyId, content: content, trigger: trigger)
            center.removePendingNotificationRequests(withIdentifiers: [dailyId])
            center.add(request)
            UserDefaults.standard.set(true, forKey: "nexus_daily_reminder")
            DispatchQueue.main.async { completion(true) }
        }
    }
}

enum NexusHaptics {
    static func light() {
        let gen = UIImpactFeedbackGenerator(style: .light)
        gen.impactOccurred()
    }

    static func medium() {
        let gen = UIImpactFeedbackGenerator(style: .medium)
        gen.impactOccurred()
    }

    static func success() {
        let gen = UINotificationFeedbackGenerator()
        gen.notificationOccurred(.success)
    }

    static func warning() {
        let gen = UINotificationFeedbackGenerator()
        gen.notificationOccurred(.warning)
    }
}

final class VoiceNoteRecorder: ObservableObject {
    @Published var isRecording = false
    @Published var errorMessage: String? = nil
    @Published var meteringLevels: [CGFloat] = Array(repeating: 0.12, count: 24)
    @Published var recordingDuration: Int = 0
    private var recorder: AVAudioRecorder?
    private var fileURL: URL?
    private var meterTimer: Timer?
    private var recordingStartDate: Date?

    deinit {
        meterTimer?.invalidate()
        meterTimer = nil
        recorder?.stop()
        recorder = nil
    }

    private func stopMeteringTimer() {
        meterTimer?.invalidate()
        meterTimer = nil
        recordingStartDate = nil
    }

    private func startMeteringTimer() {
        stopMeteringTimer()
        recordingStartDate = Date()
        meteringLevels = Array(repeating: 0.10, count: 24)
        recordingDuration = 0
        meterTimer = Timer.scheduledTimer(withTimeInterval: 0.06, repeats: true) { [weak self] _ in
            guard let self = self, let rec = self.recorder, rec.isRecording else { return }
            rec.updateMeters()
            let power = rec.averagePower(forChannel: 0) // -160...0 dB
            let clamped = max(-55.0, min(0.0, Double(power)))
            let normalized = CGFloat((clamped + 55.0) / 55.0)
            let level = max(0.08, min(1.0, normalized * normalized * 0.55 + normalized * 0.45))
            let elapsed = self.recordingStartDate.map { Int(Date().timeIntervalSince($0)) } ?? 0
            DispatchQueue.main.async {
                var next = self.meteringLevels
                next.append(level)
                if next.count > 24 {
                    next.removeFirst(next.count - 24)
                }
                self.meteringLevels = next
                self.recordingDuration = elapsed
            }
        }
    }

    func startRecording() {
        let beginRecord: () -> Void = { [weak self] in
            guard let self = self else { return }
            let session = AVAudioSession.sharedInstance()
            do {
                try session.setCategory(.playAndRecord, mode: .default, options: [.defaultToSpeaker, .allowBluetooth])
                try session.setActive(true)

                let url = FileManager.default.temporaryDirectory.appendingPathComponent("nexus_voice_\(UUID().uuidString).m4a")
                let settings: [String: Any] = [
                    AVFormatIDKey: Int(kAudioFormatMPEG4AAC),
                    AVSampleRateKey: 44100,
                    AVNumberOfChannelsKey: 1,
                    AVEncoderBitRateKey: 32000,
                    AVEncoderAudioQualityKey: AVAudioQuality.medium.rawValue
                ]

                let rec = try AVAudioRecorder(url: url, settings: settings)
                rec.isMeteringEnabled = true
                rec.prepareToRecord()
                guard rec.record() else {
                    try? FileManager.default.removeItem(at: url)
                    try? session.setActive(false, options: .notifyOthersOnDeactivation)
                    DispatchQueue.main.async {
                        self.isRecording = false
                        self.errorMessage = "No se pudo iniciar la grabación de audio en este dispositivo."
                    }
                    return
                }
                self.recorder = rec
                self.fileURL = url
                DispatchQueue.main.async {
                    self.errorMessage = nil
                    self.isRecording = true
                    self.startMeteringTimer()
                }
            } catch {
                try? session.setActive(false, options: .notifyOthersOnDeactivation)
                DispatchQueue.main.async {
                    self.isRecording = false
                    self.errorMessage = "Error de micrófono: \(error.localizedDescription)"
                }
            }
        }

        if #available(iOS 17.0, *) {
            switch AVAudioApplication.shared.recordPermission {
            case .granted:
                DispatchQueue.main.async { beginRecord() }
            case .undetermined:
                AVAudioApplication.requestRecordPermission { granted in
                    DispatchQueue.main.async {
                        if granted {
                            beginRecord()
                        } else {
                            self.isRecording = false
                            self.errorMessage = "Permite el acceso al micrófono en Ajustes > Nexus para grabar notas de voz."
                        }
                    }
                }
            case .denied:
                DispatchQueue.main.async {
                    self.isRecording = false
                    self.errorMessage = "Permite el acceso al micrófono en Ajustes > Nexus para grabar notas de voz."
                }
            @unknown default:
                DispatchQueue.main.async {
                    self.isRecording = false
                }
            }
        } else {
            let session = AVAudioSession.sharedInstance()
            switch session.recordPermission {
            case .granted:
                DispatchQueue.main.async { beginRecord() }
            case .undetermined:
                session.requestRecordPermission { granted in
                    DispatchQueue.main.async {
                        if granted {
                            beginRecord()
                        } else {
                            self.isRecording = false
                            self.errorMessage = "Permite el acceso al micrófono en Ajustes > Nexus para grabar notas de voz."
                        }
                    }
                }
            case .denied:
                DispatchQueue.main.async {
                    self.isRecording = false
                    self.errorMessage = "Permite el acceso al micrófono en Ajustes > Nexus para grabar notas de voz."
                }
            @unknown default:
                DispatchQueue.main.async {
                    self.isRecording = false
                }
            }
        }
    }

    func cancelRecording() {
        stopMeteringTimer()
        recorder?.stop()
        recorder = nil
        if let url = fileURL {
            try? FileManager.default.removeItem(at: url)
            fileURL = nil
        }
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        DispatchQueue.main.async {
            self.isRecording = false
            self.recordingDuration = 0
            self.meteringLevels = Array(repeating: 0.12, count: 24)
        }
    }

    func stopAndGetBase64() -> String? {
        stopMeteringTimer()
        recorder?.stop()
        recorder = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        DispatchQueue.main.async {
            self.isRecording = false
            self.recordingDuration = 0
            self.meteringLevels = Array(repeating: 0.12, count: 24)
        }
        guard let url = fileURL else { return nil }
        defer {
            try? FileManager.default.removeItem(at: url)
            fileURL = nil
        }
        guard let attrs = try? FileManager.default.attributesOfItem(atPath: url.path),
              let fileSize = attrs[.size] as? Int,
              fileSize > 0 else {
            return nil
        }
        if fileSize > 10 * 1024 * 1024 {
            DispatchQueue.main.async {
                self.errorMessage = "La nota de voz supera el límite de 10 MB."
            }
            return nil
        }
        guard let data = try? Data(contentsOf: url), !data.isEmpty else { return nil }
        return data.base64EncodedString()
    }
}

func nexusCompressImageToData(_ rawData: Data, maxDimension: CGFloat = 360, quality: CGFloat = 0.72) -> Data {
    guard let image = UIImage(data: rawData) else {
        return rawData
    }
    let size = image.size
    let maxSide = max(size.width, size.height)
    let scale = maxSide > maxDimension ? (maxDimension / maxSide) : 1.0
    let targetSize = CGSize(width: max(1, floor(size.width * scale)), height: max(1, floor(size.height * scale)))
    let renderer = UIGraphicsImageRenderer(size: targetSize)
    let resized = renderer.image { _ in
        image.draw(in: CGRect(origin: .zero, size: targetSize))
    }
    return resized.jpegData(compressionQuality: quality) ?? rawData
}

func nexusCompressImageToBase64(_ rawData: Data, maxDimension: CGFloat = 1024, quality: CGFloat = 0.72) -> String {
    return nexusCompressImageToData(rawData, maxDimension: maxDimension, quality: quality).base64EncodedString()
}


/// Caché en memoria thread-safe para evitar re-decodificar fotos en cada frame de scroll (60–120 fps).
enum NexusImageCache {
    private static let cache: NSCache<NSNumber, UIImage> = {
        let c = NSCache<NSNumber, UIImage>()
        c.countLimit = 48
        c.totalCostLimit = 24 * 1024 * 1024
        return c
    }()

    static func image(for data: Data) -> UIImage? {
        let key = NSNumber(value: data.hashValue)
        if let cached = cache.object(forKey: key) {
            return cached
        }
        guard let img = UIImage(data: data) else { return nil }
        let cost = Int(img.size.width * img.size.height * img.scale * img.scale * 4)
        cache.setObject(img, forKey: key, cost: max(1, cost))
        return img
    }
}
