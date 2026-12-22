import Foundation
import SwiftUI
import AVFoundation

/// Gestor de voz bidireccional en tiempo real para **Áurea**.
/// Se conecta mediante token efímero v1beta emitido por el backend de Nexus,
/// sin exponer nunca claves privadas en el dispositivo.
final class NexusLiveVoiceManager: NSObject, ObservableObject {
    @Published var isConnected = false
    @Published var isConnecting = false
    @Published var isMuted = false
    @Published var isAiSpeaking = false
    @Published var statusText = "Listo para hablar con Áurea"
    @Published var userTranscript = ""
    @Published var aiTranscript = ""
    @Published var errorMessage: String? = nil
    @Published var visualizerBars: [CGFloat] = Array(repeating: 0.08, count: 32)

    private var webSocketTask: URLSessionWebSocketTask?
    private var urlSession: URLSession?
    private var audioEngine: AVAudioEngine?
    private var playerNode: AVAudioPlayerNode?
    private var pcmPlaybackFormat: AVAudioFormat?
    private var pendingMicPCM = Data()
    private var isStopped = true
    private var aiSpeakingResetWorkItem: DispatchWorkItem?
    private var shouldResetAiTranscript = false

    private let barCount = 32
    private let pcmSendChunkBytes = 3200 // 100 ms de PCM 16 kHz, 16-bit LE, mono
    private var smoothedLevel: CGFloat = 0.08
    private var idleDecayTimer: Timer?

    deinit {
        idleDecayTimer?.invalidate()
        stopSession()
    }

    private func startIdleDecayTimer() {
        idleDecayTimer?.invalidate()
        idleDecayTimer = Timer.scheduledTimer(withTimeInterval: 0.033, repeats: true) { [weak self] _ in
            guard let self = self, !self.isStopped else { return }
            let isQuiet = self.isMuted || (!self.isAiSpeaking && self.smoothedLevel <= 0.09)
            if isQuiet {
                self.smoothedLevel = max(0.06, self.smoothedLevel * 0.84)
                let decay = self.smoothedLevel
                DispatchQueue.main.async {
                    var next = self.visualizerBars
                    for i in 0..<next.count {
                        next[i] = max(0.06, next[i] * 0.86)
                    }
                    if decay > 0.065 {
                        next[next.count - 1] = decay
                    }
                    self.visualizerBars = next
                }
            }
        }
    }

    func startSession(api: NexusAPIClient) {
        guard !isConnecting && !isConnected else { return }
        isStopped = false
        DispatchQueue.main.async {
            self.errorMessage = nil
            self.isConnecting = true
            self.isMuted = false
            self.isAiSpeaking = false
            self.userTranscript = ""
            self.aiTranscript = ""
            self.statusText = "Solicitando micrófono..."
            self.visualizerBars = Array(repeating: 0.08, count: self.barCount)
        }

        requestMicrophonePermission { [weak self] granted in
            guard let self = self, !self.isStopped else { return }
            guard granted else {
                DispatchQueue.main.async {
                    self.isConnecting = false
                    self.statusText = "Permiso de micrófono requerido"
                    self.errorMessage = "Activa el micrófono en Ajustes > Nexus para hablar con Áurea."
                }
                return
            }

            DispatchQueue.main.async {
                self.statusText = "Conectando con Áurea..."
            }

            Task {
                let result = await api.requestLiveVoiceToken()
                guard !self.isStopped else { return }
                if let err = result.error, !err.isEmpty {
                    await MainActor.run {
                        self.isConnecting = false
                        self.statusText = "No se pudo conectar"
                        self.errorMessage = err
                    }
                    return
                }
                guard let url = URL(string: result.wsUrl), !result.wsUrl.isEmpty else {
                    await MainActor.run {
                        self.isConnecting = false
                        self.statusText = "No se pudo conectar"
                        self.errorMessage = "Respuesta inválida del servidor de voz."
                    }
                    return
                }

                await MainActor.run {
                    self.openWebSocketAndAudio(url: url, setupMessage: result.setupMessage)
                }
            }
        }
    }

    private func requestMicrophonePermission(completion: @escaping (Bool) -> Void) {
        if #available(iOS 17.0, *) {
            switch AVAudioApplication.shared.recordPermission {
            case .granted:
                completion(true)
            case .undetermined:
                AVAudioApplication.requestRecordPermission { granted in
                    DispatchQueue.main.async { completion(granted) }
                }
            case .denied:
                completion(false)
            @unknown default:
                completion(false)
            }
        } else {
            let session = AVAudioSession.sharedInstance()
            switch session.recordPermission {
            case .granted:
                completion(true)
            case .undetermined:
                session.requestRecordPermission { granted in
                    DispatchQueue.main.async { completion(granted) }
                }
            case .denied:
                completion(false)
            @unknown default:
                completion(false)
            }
        }
    }

    private func openWebSocketAndAudio(url: URL, setupMessage: String?) {
        guard !isStopped else { return }
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 30
        config.timeoutIntervalForResource = 0
        let session = URLSession(configuration: config)
        self.urlSession = session

        let task = session.webSocketTask(with: url)
        self.webSocketTask = task
        task.resume()

        if let setup = setupMessage, !setup.isEmpty {
            task.send(.string(setup)) { [weak self] error in
                if let error = error {
                    self?.handleConnectionError("Error iniciando sesión: \(error.localizedDescription)")
                }
            }
        }

        receiveLoop()
        setupAndStartAudio()
    }

    private func setupAndStartAudio() {
        do {
            let audioSession = AVAudioSession.sharedInstance()
            try audioSession.setCategory(
                .playAndRecord,
                mode: .voiceChat,
                options: [.defaultToSpeaker, .allowBluetooth]
            )
            try audioSession.setActive(true)

            let engine = AVAudioEngine()
            let player = AVAudioPlayerNode()
            guard let playbackFormat = AVAudioFormat(
                commonFormat: .pcmFormatFloat32,
                sampleRate: 24000,
                channels: 1,
                interleaved: false
            ) else {
                handleConnectionError("No se pudo inicializar el formato de salida de audio.")
                return
            }

            engine.attach(player)
            engine.connect(player, to: engine.mainMixerNode, format: playbackFormat)

            let inputNode = engine.inputNode
            let inputFormat = inputNode.outputFormat(forBus: 0)
            guard inputFormat.sampleRate > 0 && inputFormat.channelCount > 0 else {
                handleConnectionError("El micrófono no está disponible en este momento.")
                return
            }

            guard let targetFormat = AVAudioFormat(
                commonFormat: .pcmFormatInt16,
                sampleRate: 16000,
                channels: 1,
                interleaved: true
            ),
            let converter = AVAudioConverter(from: inputFormat, to: targetFormat) else {
                handleConnectionError("No se pudo configurar el conversor de audio.")
                return
            }

            pendingMicPCM.removeAll(keepingCapacity: true)

            inputNode.removeTap(onBus: 0)
            inputNode.installTap(onBus: 0, bufferSize: 2048, format: inputFormat) { [weak self] buffer, _ in
                guard let self = self, !self.isStopped else { return }

                // Nivel RMS en tiempo real del usuario para el visualizador monocromático
                if let channelData = buffer.floatChannelData?[0] {
                    let count = Int(buffer.frameLength)
                    if count > 0 {
                        var sum: Float = 0
                        for i in 0..<count {
                            let sample = channelData[i]
                            sum += sample * sample
                        }
                        let rms = sqrt(sum / Float(count))
                        let level = min(1.0, max(0.06, CGFloat(rms) * 6.5))
                        if !self.isMuted && !self.isAiSpeaking {
                            self.pushVisualizerLevel(level)
                        }
                    }
                }

                guard !self.isMuted else { return }

                let ratio = targetFormat.sampleRate / inputFormat.sampleRate
                let capacity = AVAudioFrameCount(Double(buffer.frameLength) * ratio + 32)
                guard let convertedBuffer = AVAudioPCMBuffer(pcmFormat: targetFormat, frameCapacity: capacity) else {
                    return
                }

                var didSupplyInput = false
                var convError: NSError? = nil
                let status = converter.convert(to: convertedBuffer, error: &convError) { _, outStatus in
                    if didSupplyInput {
                        outStatus.pointee = .noDataNow
                        return nil
                    }
                    didSupplyInput = true
                    outStatus.pointee = .haveData
                    return buffer
                }

                guard convError == nil, status != .error, convertedBuffer.frameLength > 0,
                      let int16Ptr = convertedBuffer.int16ChannelData?[0] else {
                    return
                }

                let byteCount = Int(convertedBuffer.frameLength) * MemoryLayout<Int16>.size
                let chunkData = Data(bytes: int16Ptr, count: byteCount)
                self.enqueueAndSendMicPCM(chunkData)
            }

            engine.prepare()
            try engine.start()
            player.play()

            self.audioEngine = engine
            self.playerNode = player
            self.pcmPlaybackFormat = playbackFormat
            DispatchQueue.main.async {
                self.startIdleDecayTimer()
            }
        } catch {
            handleConnectionError("Error de audio: \(error.localizedDescription)")
        }
    }

    private func enqueueAndSendMicPCM(_ data: Data) {
        pendingMicPCM.append(data)
        while pendingMicPCM.count >= pcmSendChunkBytes {
            let chunk = pendingMicPCM.prefix(pcmSendChunkBytes)
            pendingMicPCM.removeFirst(pcmSendChunkBytes)
            let b64 = Data(chunk).base64EncodedString()
            let jsonObj: [String: Any] = [
                "realtimeInput": [
                    "audio": [
                        "mimeType": "audio/pcm;rate=16000",
                        "data": b64
                    ]
                ]
            ]
            if let encoded = try? JSONSerialization.data(withJSONObject: jsonObj),
               let text = String(data: encoded, encoding: .utf8) {
                webSocketTask?.send(.string(text)) { _ in }
            }
        }
    }

    private func receiveLoop() {
        guard let task = webSocketTask, !isStopped else { return }
        task.receive { [weak self] result in
            guard let self = self, !self.isStopped else { return }
            switch result {
            case .success(let message):
                switch message {
                case .string(let text):
                    if let data = text.data(using: .utf8) {
                        self.handleIncomingJSON(data)
                    }
                case .data(let data):
                    self.handleIncomingJSON(data)
                @unknown default:
                    break
                }
                self.receiveLoop()
            case .failure(let error):
                if !self.isStopped {
                    self.handleConnectionError("Conexión finalizada: \(error.localizedDescription)")
                }
            }
        }
    }

    private func handleIncomingJSON(_ data: Data) {
        guard let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }

        if json["setupComplete"] != nil {
            DispatchQueue.main.async {
                self.isConnecting = false
                self.isConnected = true
                self.statusText = "Áurea te escucha"
            }
            return
        }

        guard let serverContent = json["serverContent"] as? [String: Any] else { return }

        if let interrupted = serverContent["interrupted"] as? Bool, interrupted {
            playerNode?.stop()
            playerNode?.play()
            aiSpeakingResetWorkItem?.cancel()
            DispatchQueue.main.async {
                self.isAiSpeaking = false
                self.statusText = self.isMuted ? "Micrófono en silencio" : "Áurea te escucha"
            }
            return
        }

        if let inputTx = serverContent["inputTranscription"] as? [String: Any],
           let text = inputTx["text"] as? String, !text.isEmpty {
            DispatchQueue.main.async {
                self.userTranscript = text
            }
        }

        if let outputTx = serverContent["outputTranscription"] as? [String: Any],
           let text = outputTx["text"] as? String, !text.isEmpty {
            DispatchQueue.main.async {
                if self.shouldResetAiTranscript {
                    self.aiTranscript = text
                    self.shouldResetAiTranscript = false
                } else {
                    self.aiTranscript += text
                }
            }
        }

        if let modelTurn = serverContent["modelTurn"] as? [String: Any],
           let parts = modelTurn["parts"] as? [[String: Any]] {
            for part in parts {
                if let inlineData = part["inlineData"] as? [String: Any],
                   let mime = inlineData["mimeType"] as? String,
                   mime.lowercased().hasPrefix("audio/pcm"),
                   let b64 = inlineData["data"] as? String,
                   let pcmData = Data(base64Encoded: b64) {
                    playIncomingPCM24k(pcmData)
                }
            }
        }

        if let turnComplete = serverContent["turnComplete"] as? Bool, turnComplete {
            shouldResetAiTranscript = true
        }
    }

    private func playIncomingPCM24k(_ pcmData: Data) {
        guard let player = playerNode,
              let format = pcmPlaybackFormat,
              pcmData.count >= 2 else { return }

        let sampleCount = pcmData.count / MemoryLayout<Int16>.size
        guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: AVAudioFrameCount(sampleCount)),
              let floatPtr = buffer.floatChannelData?[0] else { return }
        buffer.frameLength = AVAudioFrameCount(sampleCount)

        var sum: Float = 0
        pcmData.withUnsafeBytes { rawBuffer in
            let samples = rawBuffer.bindMemory(to: Int16.self)
            for i in 0..<sampleCount {
                let leSample = Int16(littleEndian: samples[i])
                let floatSample = Float(leSample) / 32768.0
                floatPtr[i] = floatSample
                sum += floatSample * floatSample
            }
        }

        let rms = sqrt(sum / Float(max(1, sampleCount)))
        let level = min(1.0, max(0.08, CGFloat(rms) * 4.5))
        pushVisualizerLevel(level)

        DispatchQueue.main.async {
            if !self.isConnected {
                self.isConnected = true
                self.isConnecting = false
            }
            self.isAiSpeaking = true
            self.statusText = "Áurea está hablando"
        }

        player.scheduleBuffer(buffer, completionHandler: nil)
        if !player.isPlaying {
            player.play()
        }

        aiSpeakingResetWorkItem?.cancel()
        let resetItem = DispatchWorkItem { [weak self] in
            guard let self = self, !self.isStopped else { return }
            self.isAiSpeaking = false
            self.statusText = self.isMuted ? "Micrófono en silencio" : "Áurea te escucha"
        }
        aiSpeakingResetWorkItem = resetItem
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.65, execute: resetItem)
    }

    private func pushVisualizerLevel(_ level: CGFloat) {
        DispatchQueue.main.async {
            // Ataque rápido y caída orgánica para movimiento sedoso a 60 fps
            let target = max(0.06, min(1.0, level))
            if target > self.smoothedLevel {
                self.smoothedLevel = self.smoothedLevel * 0.35 + target * 0.65
            } else {
                self.smoothedLevel = self.smoothedLevel * 0.72 + target * 0.28
            }
            var next = self.visualizerBars
            next.append(self.smoothedLevel)
            if next.count > self.barCount {
                next.removeFirst(next.count - self.barCount)
            }
            // Suavizado ligero entre barras vecinas para espectro continuo
            var blended = next
            if next.count >= 3 {
                for i in 1..<(next.count - 1) {
                    blended[i] = next[i - 1] * 0.18 + next[i] * 0.64 + next[i + 1] * 0.18
                }
            }
            self.visualizerBars = blended
        }
    }

    func toggleMute() {
        let nextMuted = !isMuted
        isMuted = nextMuted
        if nextMuted {
            let endMsg = "{\"realtimeInput\":{\"audioStreamEnd\":true}}"
            webSocketTask?.send(.string(endMsg)) { _ in }
            statusText = isAiSpeaking ? "Áurea está hablando" : "Micrófono en silencio"
        } else {
            statusText = isAiSpeaking ? "Áurea está hablando" : "Áurea te escucha"
        }
        NexusHaptics.light()
    }

    private func handleConnectionError(_ message: String) {
        DispatchQueue.main.async {
            self.isConnecting = false
            self.isConnected = false
            self.isAiSpeaking = false
            self.errorMessage = message
            self.statusText = "Sesión interrumpida"
        }
    }

    func stopSession() {
        guard !isStopped || webSocketTask != nil || audioEngine != nil else { return }
        isStopped = true
        idleDecayTimer?.invalidate()
        idleDecayTimer = nil
        aiSpeakingResetWorkItem?.cancel()
        aiSpeakingResetWorkItem = nil

        if let engine = audioEngine {
            engine.inputNode.removeTap(onBus: 0)
            playerNode?.stop()
            engine.stop()
        }
        audioEngine = nil
        playerNode = nil
        pcmPlaybackFormat = nil
        pendingMicPCM.removeAll()

        webSocketTask?.cancel(with: .normalClosure, reason: nil)
        webSocketTask = nil
        urlSession?.invalidateAndCancel()
        urlSession = nil

        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)

        DispatchQueue.main.async {
            self.isConnected = false
            self.isConnecting = false
            self.isAiSpeaking = false
            self.isMuted = false
            self.statusText = "Listo para hablar con Áurea"
            self.visualizerBars = Array(repeating: 0.08, count: self.barCount)
        }
    }
}

/// Visualizador de espectro de onda en tiempo real — exclusivamente blanco y negro de alto contraste.
struct MonochromeAudioVisualizerView: View {
    let levels: [CGFloat]
    var barWidth: CGFloat = 4
    var spacing: CGFloat = 3.5
    var maxHeight: CGFloat = 132

    var body: some View {
        HStack(alignment: .center, spacing: spacing) {
            ForEach(Array(levels.enumerated()), id: \.offset) { idx, rawLevel in
                let count = max(1, levels.count - 1)
                let normalizedPos = CGFloat(idx) / CGFloat(count)
                let bell = sin(normalizedPos * .pi)
                let envelope = 0.22 + 0.78 * bell
                let clamped = max(0.06, min(1.0, rawLevel))
                let height = max(6, clamped * envelope * maxHeight)
                let opacity = Double(0.35 + 0.65 * min(1.0, clamped * 1.2))

                Capsule(style: .continuous)
                    .fill(Color.white.opacity(opacity))
                    .frame(width: barWidth, height: height)
            }
        }
        .frame(maxWidth: .infinity, minHeight: maxHeight, maxHeight: maxHeight, alignment: .center)
        .drawingGroup()
        .animation(.interpolatingSpring(stiffness: 220, damping: 22), value: levels)
    }
}

/// Pantalla completa de conversación de voz en tiempo real con Áurea (estética B&N de alto contraste).
struct AureaLiveVoiceView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @StateObject private var manager = NexusLiveVoiceManager()

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            VStack(spacing: 0) {
                // Barra superior limpia
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("ÁUREA")
                            .font(.system(size: 16, weight: .semibold))
                            .tracking(6)
                            .foregroundColor(.white)
                        Text("Asistente de voz · Tiempo real")
                            .font(.caption2)
                            .foregroundColor(.white.opacity(0.55))
                    }
                    Spacer()
                    Button(action: {
                        manager.stopSession()
                        dismiss()
                    }) {
                        Image(systemName: "xmark")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundColor(.white)
                            .frame(width: 36, height: 36)
                            .background(Color(white: 0.14))
                            .clipShape(Circle())
                    }
                }
                .padding(.horizontal, 24)
                .padding(.top, 18)

                Spacer()

                // Visualizador monocromático reactivo
                VStack(spacing: 28) {
                    MonochromeAudioVisualizerView(
                        levels: manager.visualizerBars,
                        barWidth: 4.5,
                        spacing: 4,
                        maxHeight: 148
                    )
                    .padding(.horizontal, 20)

                    HStack(spacing: 8) {
                        if manager.isConnecting {
                            ProgressView()
                                .progressViewStyle(.circular)
                                .tint(.white)
                                .scaleEffect(0.75)
                        } else {
                            Circle()
                                .fill(manager.isConnected ? Color.white : Color.white.opacity(0.35))
                                .frame(width: 6, height: 6)
                        }
                        Text(manager.statusText)
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(.white.opacity(0.82))
                    }
                }

                // Subtítulos en vivo discretos
                VStack(spacing: 12) {
                    if !manager.userTranscript.isEmpty {
                        Text(manager.userTranscript)
                            .font(.footnote)
                            .foregroundColor(.white.opacity(0.55))
                            .multilineTextAlignment(.center)
                            .lineLimit(2)
                    }
                    if !manager.aiTranscript.isEmpty {
                        Text(manager.aiTranscript)
                            .font(.body)
                            .foregroundColor(.white)
                            .multilineTextAlignment(.center)
                            .lineLimit(4)
                    }
                    if let err = manager.errorMessage, !err.isEmpty {
                        VStack(spacing: 10) {
                            Text(err)
                                .font(.caption)
                                .foregroundColor(.white.opacity(0.75))
                                .multilineTextAlignment(.center)
                            Button(action: {
                                manager.startSession(api: api)
                            }) {
                                Text("Reintentar")
                                    .font(.caption.bold())
                                    .padding(.horizontal, 18)
                                    .padding(.vertical, 8)
                                    .background(Color.white)
                                    .foregroundColor(.black)
                                    .clipShape(Capsule())
                            }
                        }
                        .padding(.top, 8)
                    }
                }
                .padding(.horizontal, 28)
                .padding(.top, 36)
                .frame(minHeight: 110)

                Spacer()

                // Controles inferiores minimalistas (Silenciar / Finalizar)
                HStack(spacing: 40) {
                    Button(action: {
                        manager.toggleMute()
                    }) {
                        VStack(spacing: 8) {
                            Image(systemName: manager.isMuted ? "mic.slash.fill" : "mic.fill")
                                .font(.system(size: 22, weight: .semibold))
                                .foregroundColor(manager.isMuted ? .black : .white)
                                .frame(width: 64, height: 64)
                                .background(manager.isMuted ? Color.white : Color(white: 0.14))
                                .overlay(
                                    Circle().stroke(Color.white.opacity(0.22), lineWidth: 1)
                                )
                                .clipShape(Circle())
                            Text(manager.isMuted ? "Silenciado" : "Silenciar")
                                .font(.caption2)
                                .foregroundColor(.white.opacity(0.65))
                        }
                    }

                    Button(action: {
                        NexusHaptics.medium()
                        manager.stopSession()
                        dismiss()
                    }) {
                        VStack(spacing: 8) {
                            Image(systemName: "xmark")
                                .font(.system(size: 22, weight: .bold))
                                .foregroundColor(.black)
                                .frame(width: 64, height: 64)
                                .background(Color.white)
                                .clipShape(Circle())
                            Text("Finalizar")
                                .font(.caption2)
                                .foregroundColor(.white.opacity(0.65))
                        }
                    }
                }
                .padding(.bottom, 42)
            }
        }
        .onAppear {
            manager.startSession(api: api)
        }
        .onDisappear {
            manager.stopSession()
        }
    }
}
