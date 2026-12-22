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
    private var recorder: AVAudioRecorder?
    private var fileURL: URL?

    func startRecording() {
        let session = AVAudioSession.sharedInstance()
        let beginRecord = { [weak self] in
            guard let self = self else { return }
            try? session.setCategory(.playAndRecord, mode: .default, options: [.defaultToSpeaker, .allowBluetooth])
            try? session.setActive(true)

            let url = FileManager.default.temporaryDirectory.appendingPathComponent("nexus_voice_\(UUID().uuidString).m4a")
            let settings: [String: Any] = [
                AVFormatIDKey: Int(kAudioFormatMPEG4AAC),
                AVSampleRateKey: 16000,
                AVNumberOfChannelsKey: 1,
                AVEncoderBitRateKey: 24000,
                AVEncoderAudioQualityKey: AVAudioQuality.medium.rawValue
            ]

            if let rec = try? AVAudioRecorder(url: url, settings: settings), rec.record() {
                self.recorder = rec
                self.fileURL = url
                DispatchQueue.main.async { self.isRecording = true }
            } else {
                DispatchQueue.main.async { self.isRecording = false }
            }
        }

        switch session.recordPermission {
        case .granted:
            beginRecord()
        case .undetermined:
            session.requestRecordPermission { granted in
                if granted {
                    DispatchQueue.main.async { beginRecord() }
                } else {
                    DispatchQueue.main.async { self.isRecording = false }
                }
            }
        case .denied:
            DispatchQueue.main.async { self.isRecording = false }
        @unknown default:
            DispatchQueue.main.async { self.isRecording = false }
        }
    }

    func stopAndGetBase64() -> String? {
        recorder?.stop()
        recorder = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        DispatchQueue.main.async { self.isRecording = false }
        guard let url = fileURL, let data = try? Data(contentsOf: url), !data.isEmpty else { return nil }
        try? FileManager.default.removeItem(at: url)
        fileURL = nil
        return data.base64EncodedString()
    }
}

func nexusCompressImageToBase64(_ rawData: Data, maxDimension: CGFloat = 1024, quality: CGFloat = 0.72) -> String {
    guard let image = UIImage(data: rawData) else {
        return rawData.base64EncodedString()
    }
    let size = image.size
    let maxSide = max(size.width, size.height)
    let scale = maxSide > maxDimension ? (maxDimension / maxSide) : 1.0
    let targetSize = CGSize(width: floor(size.width * scale), height: floor(size.height * scale))
    let renderer = UIGraphicsImageRenderer(size: targetSize)
    let resized = renderer.image { _ in
        image.draw(in: CGRect(origin: .zero, size: targetSize))
    }
    let jpeg = resized.jpegData(compressionQuality: quality) ?? rawData
    return jpeg.base64EncodedString()
}
