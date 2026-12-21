import Foundation
import AVFoundation

final class VoiceNoteRecorder: ObservableObject {
    @Published var isRecording = false
    private var recorder: AVAudioRecorder?
    private var fileURL: URL?

    func startRecording() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playAndRecord, mode: .default, options: [.defaultToSpeaker])
        try? session.setActive(true)

        let url = FileManager.default.temporaryDirectory.appendingPathComponent("nexus_voice_\(UUID().uuidString).m4a")
        let settings: [String: Any] = [
            AVFormatIDKey: Int(kAudioFormatMPEG4AAC),
            AVSampleRateKey: 16000,
            AVNumberOfChannelsKey: 1,
            AVEncoderAudioQualityKey: AVAudioQuality.medium.rawValue
        ]

        if let rec = try? AVAudioRecorder(url: url, settings: settings) {
            rec.record()
            self.recorder = rec
            self.fileURL = url
            DispatchQueue.main.async { self.isRecording = true }
        }
    }

    func stopAndGetBase64() -> String? {
        recorder?.stop()
        recorder = nil
        DispatchQueue.main.async { self.isRecording = false }
        guard let url = fileURL, let data = try? Data(contentsOf: url) else { return nil }
        try? FileManager.default.removeItem(at: url)
        fileURL = nil
        return data.base64EncodedString()
    }
}
