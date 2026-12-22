import Foundation
import SwiftUI
import AVFoundation

/// Referencia ligera y thread-safe del nivel de voz (0...1) para animar a 60 fps
/// sin disparar diffs ni recompilaciones de SwiftUI.
final class LiveAudioLevelMeter {
    private let lock = NSLock()
    private var _targetLevel: CGFloat = 0.0
    private var _lastUpdate: CFAbsoluteTime = 0

    func update(rawLevel: CGFloat) {
        let clamped = max(0.0, min(1.0, rawLevel))
        lock.lock()
        if clamped >= _targetLevel {
            _targetLevel = _targetLevel * 0.25 + clamped * 0.75
        } else {
            _targetLevel = _targetLevel * 0.65 + clamped * 0.35
        }
        _lastUpdate = CFAbsoluteTimeGetCurrent()
        lock.unlock()
    }

    func reset() {
        lock.lock()
        _targetLevel = 0.0
        _lastUpdate = CFAbsoluteTimeGetCurrent()
        lock.unlock()
    }

    func readDecayed() -> CGFloat {
        lock.lock()
        let age = CFAbsoluteTimeGetCurrent() - _lastUpdate
        if age > 0.14 {
            _targetLevel *= 0.88
            if _targetLevel < 0.005 { _targetLevel = 0.0 }
        }
        let val = _targetLevel
        lock.unlock()
        return val
    }
}

/// Gestor de voz bidireccional en tiempo real para **Áurea**.
/// Arquitectura thread-safe: todo el audio, conversión PCM, cola de reproducción
/// y envíos WebSocket ocurren en `audioQueue` (nunca bloquean el hilo principal ni CoreAudio).
final class NexusLiveVoiceManager: NSObject, ObservableObject {
    @Published var isConnected = false
    @Published var isConnecting = false
    @Published var isMuted = false
    @Published var isAiSpeaking = false
    @Published var statusText = "Listo para hablar con Áurea"
    @Published var userTranscript = ""
    @Published var aiTranscript = ""
    @Published var errorMessage: String? = nil

    /// Medidor en tiempo real leído directamente por el Canvas a 60 fps.
    let levelMeter = LiveAudioLevelMeter()

    private let audioQueue = DispatchQueue(label: "com.nexus.aurea.audio", qos: .userInteractive)
    private let stateLock = NSLock()

    private var webSocketTask: URLSessionWebSocketTask?
    private var urlSession: URLSession?
    private var audioEngine: AVAudioEngine?
    private var playerNode: AVAudioPlayerNode?
    private var pcmPlaybackFormat: AVAudioFormat?
    private var pendingMicPCM = Data()

    // Jitter pre-buffer y control real de reproducción (evita cortes y auto-interrupciones)
    private var pendingPlaybackPCM = Data()
    private var isBufferingTurn = true
    private var pendingPlaybackBuffers = 0
    private let prebufferMinBytes = 24000 * 2 * 220 / 1000 // ~220 ms de PCM 24 kHz 16-bit mono
    private let echoGuardSeconds: CFAbsoluteTime = 0.55
    private var _lastPlaybackFinishedAtState: CFAbsoluteTime = 0
    private var lastPlaybackFinishedAt: CFAbsoluteTime {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _lastPlaybackFinishedAtState }
        set { stateLock.lock(); _lastPlaybackFinishedAtState = newValue; stateLock.unlock() }
    }
    private var prebufferFlushWorkItem: DispatchWorkItem?
    private var turnSpeakingResetWorkItem: DispatchWorkItem?
    private var _usingExternalHeadsetState = false
    private var _stoppedState = true
    private var _mutedState = false
    private var _setupCompleteState = false
    private var _aiSpeakingState = false
    private var _shouldResetAiTranscript = false

    private let pcmSendChunkBytes = 3200 // 100 ms de PCM 16 kHz, 16-bit LE, mono

    private var usingExternalHeadset: Bool {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _usingExternalHeadsetState }
        set { stateLock.lock(); _usingExternalHeadsetState = newValue; stateLock.unlock() }
    }

    private var isStopped: Bool {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _stoppedState }
        set { stateLock.lock(); _stoppedState = newValue; stateLock.unlock() }
    }

    private var mutedFlag: Bool {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _mutedState }
        set { stateLock.lock(); _mutedState = newValue; stateLock.unlock() }
    }

    private var setupCompleteFlag: Bool {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _setupCompleteState }
        set { stateLock.lock(); _setupCompleteState = newValue; stateLock.unlock() }
    }

    private var aiSpeakingFlag: Bool {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _aiSpeakingState }
        set { stateLock.lock(); _aiSpeakingState = newValue; stateLock.unlock() }
    }

    deinit {
        stopSession()
    }

    func startSession(api: NexusAPIClient) {
        guard !isConnecting && !isConnected else { return }
        isStopped = false
        mutedFlag = false
        setupCompleteFlag = false
        aiSpeakingFlag = false
        _shouldResetAiTranscript = false
        levelMeter.reset()

        DispatchQueue.main.async {
            self.errorMessage = nil
            self.isConnecting = true
            self.isMuted = false
            self.isAiSpeaking = false
            self.userTranscript = ""
            self.aiTranscript = ""
            self.statusText = "Solicitando micrófono..."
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

                self.audioQueue.async {
                    guard !self.isStopped else { return }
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
        guard !isStopped else { return }
        do {
            let audioSession = AVAudioSession.sharedInstance()
            do {
                try audioSession.setCategory(
                    .playAndRecord,
                    mode: .voiceChat,
                    options: [.defaultToSpeaker, .allowBluetooth, .allowBluetoothA2DP]
                )
            } catch {
                try audioSession.setCategory(
                    .playAndRecord,
                    mode: .default,
                    options: [.defaultToSpeaker, .allowBluetooth]
                )
            }
            try audioSession.setActive(true)

            // Si no hay audífonos conectados, prioriza el altavoz para voz clara
            let currentOutputs = audioSession.currentRoute.outputs
            let hasExternalOutput = currentOutputs.contains {
                $0.portType == .headphones ||
                $0.portType == .bluetoothA2DP ||
                $0.portType == .bluetoothHFP ||
                $0.portType == .bluetoothLE ||
                $0.portType == .usbAudio
            }
            self.usingExternalHeadset = hasExternalOutput
            if !hasExternalOutput {
                try? audioSession.overrideOutputAudioPort(.speaker)
            }

            // Configurar buffer de hardware estable para reproducción sin cortes (~20 ms)
            try? audioSession.setPreferredIOBufferDuration(0.02)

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

            // Activar cancelación de eco por hardware (AEC) de Apple cuando esté disponible
            let inputNode = engine.inputNode
            do {
                try inputNode.setVoiceProcessingEnabled(true)
            } catch {
                // Algunos entornos/rutas no permiten VP; el gate acústico de altavoz evita eco igual
            }

            engine.attach(player)
            engine.connect(player, to: engine.mainMixerNode, format: playbackFormat)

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
            pendingPlaybackPCM.removeAll(keepingCapacity: true)
            isBufferingTurn = true
            pendingPlaybackBuffers = 0
            lastPlaybackFinishedAt = 0

            inputNode.removeTap(onBus: 0)
            inputNode.installTap(onBus: 0, bufferSize: 2048, format: inputFormat) { [weak self] buffer, _ in
                guard let self = self, !self.isStopped else { return }

                // Extraer nivel RMS rápido (sin locks pesados ni DispatchQueue.main)
                var rms: Float = 0
                if let channelData = buffer.floatChannelData?[0] {
                    let count = Int(buffer.frameLength)
                    if count > 0 {
                        var sum: Float = 0
                        var i = 0
                        while i < count {
                            let s = channelData[i]
                            sum += s * s
                            i += 1
                        }
                        rms = sqrt(sum / Float(count))
                    }
                }

                // Protección anti-eco en altavoz: mientras Áurea habla o durante la cola de eco,
                // no devolvemos su propia voz al servidor (evita cortes y auto-interrupciones).
                let inSpeakerEchoGuard = !self.usingExternalHeadset &&
                    (self.aiSpeakingFlag || (CFAbsoluteTimeGetCurrent() - self.lastPlaybackFinishedAt) < self.echoGuardSeconds)

                if !self.mutedFlag && !self.aiSpeakingFlag && !inSpeakerEchoGuard {
                    let visualLevel = min(1.0, max(0.0, CGFloat(rms) * 7.5))
                    self.levelMeter.update(rawLevel: visualLevel)
                }

                // No enviar PCM hasta completar setupComplete, ni silenciado, ni durante cola de eco en altavoz
                guard self.setupCompleteFlag && !self.mutedFlag && !inSpeakerEchoGuard else { return }

                // Copia liviana para convertir/enviar fuera del hilo de tiempo real de CoreAudio
                guard let copy = AVAudioPCMBuffer(pcmFormat: buffer.format, frameCapacity: buffer.frameLength),
                      let srcPtr = buffer.floatChannelData,
                      let dstPtr = copy.floatChannelData else { return }
                copy.frameLength = buffer.frameLength
                let channels = Int(buffer.format.channelCount)
                let frameBytes = Int(buffer.frameLength) * MemoryLayout<Float>.size
                for ch in 0..<channels {
                    memcpy(dstPtr[ch], srcPtr[ch], frameBytes)
                }

                self.audioQueue.async { [weak self] in
                    guard let self = self, !self.isStopped, self.setupCompleteFlag, !self.mutedFlag else { return }
                    let stillInEchoGuard = !self.usingExternalHeadset &&
                        (self.aiSpeakingFlag || (CFAbsoluteTimeGetCurrent() - self.lastPlaybackFinishedAt) < self.echoGuardSeconds)
                    if stillInEchoGuard {
                        self.pendingMicPCM.removeAll(keepingCapacity: true)
                        return
                    }
                    let ratio = targetFormat.sampleRate / inputFormat.sampleRate
                    let capacity = AVAudioFrameCount(Double(copy.frameLength) * ratio + 64)
                    guard let converted = AVAudioPCMBuffer(pcmFormat: targetFormat, frameCapacity: capacity) else { return }

                    var supplied = false
                    var convErr: NSError? = nil
                    let status = converter.convert(to: converted, error: &convErr) { _, outStatus in
                        if supplied {
                            outStatus.pointee = .noDataNow
                            return nil
                        }
                        supplied = true
                        outStatus.pointee = .haveData
                        return copy
                    }
                    guard convErr == nil, status != .error, converted.frameLength > 0,
                          let int16Ptr = converted.int16ChannelData?[0] else { return }

                    let bytes = Int(converted.frameLength) * MemoryLayout<Int16>.size
                    self.enqueueAndSendMicPCM(Data(bytes: int16Ptr, count: bytes))
                }
            }

            // Re-verificar si se conectan/desconectan audífonos durante la sesión
            NotificationCenter.default.removeObserver(self, name: AVAudioSession.routeChangeNotification, object: nil)
            NotificationCenter.default.addObserver(
                self,
                selector: #selector(handleAudioRouteChange),
                name: AVAudioSession.routeChangeNotification,
                object: nil
            )

            engine.prepare()
            try engine.start()
            player.play()

            self.audioEngine = engine
            self.playerNode = player
            self.pcmPlaybackFormat = playbackFormat
        } catch {
            handleConnectionError("Error de audio: \(error.localizedDescription)")
        }
    }

    @objc private func handleAudioRouteChange(_ notification: Notification) {
        let outputs = AVAudioSession.sharedInstance().currentRoute.outputs
        let hasExternal = outputs.contains {
            $0.portType == .headphones ||
            $0.portType == .bluetoothA2DP ||
            $0.portType == .bluetoothHFP ||
            $0.portType == .bluetoothLE ||
            $0.portType == .usbAudio
        }
        audioQueue.async { [weak self] in
            guard let self = self, !self.isStopped else { return }
            self.usingExternalHeadset = hasExternal
            if !hasExternal {
                try? AVAudioSession.sharedInstance().overrideOutputAudioPort(.speaker)
            }
            if let engine = self.audioEngine, !engine.isRunning {
                try? engine.start()
            }
            if let player = self.playerNode, !player.isPlaying {
                player.play()
            }
        }
    }

    private func enqueueAndSendMicPCM(_ data: Data) {
        pendingMicPCM.append(data)
        while pendingMicPCM.count >= pcmSendChunkBytes {
            let chunk = Data(pendingMicPCM.prefix(pcmSendChunkBytes))
            pendingMicPCM.removeFirst(pcmSendChunkBytes)
            let b64 = chunk.base64EncodedString()
            let jsonText = "{\"realtimeInput\":{\"audio\":{\"mimeType\":\"audio/pcm;rate=16000\",\"data\":\"\(b64)\"}}}"
            webSocketTask?.send(.string(jsonText)) { _ in }
        }
    }

    private func receiveLoop() {
        guard let task = webSocketTask, !isStopped else { return }
        task.receive { [weak self] result in
            guard let self = self, !self.isStopped else { return }
            switch result {
            case .success(let message):
                let payloadData: Data?
                switch message {
                case .string(let text):
                    payloadData = text.data(using: .utf8)
                case .data(let data):
                    payloadData = data
                @unknown default:
                    payloadData = nil
                }
                if let data = payloadData {
                    self.audioQueue.async {
                        self.handleIncomingJSON(data)
                    }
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
        guard !isStopped,
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }

        if json["setupComplete"] != nil {
            setupCompleteFlag = true
            DispatchQueue.main.async {
                self.isConnecting = false
                self.isConnected = true
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "Áurea te escucha"
            }
            return
        }

        guard let serverContent = json["serverContent"] as? [String: Any] else { return }

        if let interrupted = serverContent["interrupted"] as? Bool, interrupted {
            // Si estamos en altavoz y aún quedan buffers reales sonando, es eco propio de Áurea:
            // ignoramos la falsa interrupción para no cortar su frase a la mitad.
            if !usingExternalHeadset && pendingPlaybackBuffers > 0 {
                return
            }
            prebufferFlushWorkItem?.cancel()
            turnSpeakingResetWorkItem?.cancel()
            pendingPlaybackPCM.removeAll(keepingCapacity: true)
            isBufferingTurn = true
            pendingPlaybackBuffers = 0
            lastPlaybackFinishedAt = CFAbsoluteTimeGetCurrent()
            playerNode?.stop()
            playerNode?.play()
            aiSpeakingFlag = false
            DispatchQueue.main.async {
                self.isAiSpeaking = false
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "Áurea te escucha"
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
            let shouldReset = _shouldResetAiTranscript
            if shouldReset { _shouldResetAiTranscript = false }
            DispatchQueue.main.async {
                if shouldReset {
                    self.aiTranscript = text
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
                   let pcmData = Data(base64Encoded: b64),
                   pcmData.count >= 4 {
                    playIncomingPCM24k(pcmData)
                }
            }
        }

        if let turnComplete = serverContent["turnComplete"] as? Bool, turnComplete {
            _shouldResetAiTranscript = true
            flushPendingPlaybackBuffer()
            if pendingPlaybackBuffers == 0 {
                scheduleAiSpeakingDoneCheck()
            }
        }
    }

    private func playIncomingPCM24k(_ pcmData: Data) {
        guard !isStopped, pcmData.count >= 4 else { return }

        // Alinear a muestras de 16 bits (2 bytes) y acumular en jitter buffer
        let evenCount = pcmData.count - (pcmData.count % 2)
        guard evenCount >= 2 else { return }
        pendingPlaybackPCM.append(pcmData.prefix(evenCount))

        prebufferFlushWorkItem?.cancel()

        let minChunkToEmit = isBufferingTurn ? prebufferMinBytes : 4800 // 220 ms al arrancar, luego 100 ms suaves
        if pendingPlaybackPCM.count >= minChunkToEmit {
            isBufferingTurn = false
            flushPendingPlaybackBuffer()
        } else {
            let flushItem = DispatchWorkItem { [weak self] in
                guard let self = self, !self.isStopped else { return }
                self.isBufferingTurn = false
                self.flushPendingPlaybackBuffer()
            }
            prebufferFlushWorkItem = flushItem
            audioQueue.asyncAfter(deadline: .now() + 0.16, execute: flushItem)
        }
    }

    private func flushPendingPlaybackBuffer() {
        guard !isStopped,
              let player = playerNode,
              let format = pcmPlaybackFormat,
              pendingPlaybackPCM.count >= 4 else { return }

        let pcmData = pendingPlaybackPCM
        pendingPlaybackPCM.removeAll(keepingCapacity: true)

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
        let level = min(1.0, max(0.0, CGFloat(rms) * 5.2))
        levelMeter.update(rawLevel: level)

        let wasSpeaking = aiSpeakingFlag
        aiSpeakingFlag = true
        turnSpeakingResetWorkItem?.cancel()
        if !wasSpeaking {
            DispatchQueue.main.async {
                if !self.isConnected {
                    self.isConnected = true
                    self.isConnecting = false
                }
                self.isAiSpeaking = true
                self.statusText = "Áurea está hablando"
            }
        }

        if let engine = self.audioEngine, !engine.isRunning {
            try? engine.start()
        }

        pendingPlaybackBuffers += 1
        player.scheduleBuffer(buffer) { [weak self] in
            guard let self = self else { return }
            self.audioQueue.async {
                self.pendingPlaybackBuffers = max(0, self.pendingPlaybackBuffers - 1)
                if self.pendingPlaybackBuffers == 0 && self.pendingPlaybackPCM.isEmpty {
                    self.lastPlaybackFinishedAt = CFAbsoluteTimeGetCurrent()
                    self.scheduleAiSpeakingDoneCheck()
                }
            }
        }
        if !player.isPlaying {
            player.play()
        }
    }

    private func scheduleAiSpeakingDoneCheck() {
        turnSpeakingResetWorkItem?.cancel()
        let resetItem = DispatchWorkItem { [weak self] in
            guard let self = self, !self.isStopped else { return }
            guard self.pendingPlaybackBuffers == 0 && self.pendingPlaybackPCM.isEmpty else { return }
            self.aiSpeakingFlag = false
            self.isBufferingTurn = true
            self.lastPlaybackFinishedAt = CFAbsoluteTimeGetCurrent()
            DispatchQueue.main.async {
                self.isAiSpeaking = false
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "Áurea te escucha"
            }
        }
        turnSpeakingResetWorkItem = resetItem
        audioQueue.asyncAfter(deadline: .now() + 0.35, execute: resetItem)
    }

    func toggleMute() {
        let nextMuted = !mutedFlag
        mutedFlag = nextMuted
        isMuted = nextMuted
        if nextMuted {
            levelMeter.reset()
            audioQueue.async { [weak self] in
                let endMsg = "{\"realtimeInput\":{\"audioStreamEnd\":true}}"
                self?.webSocketTask?.send(.string(endMsg)) { _ in }
            }
            statusText = aiSpeakingFlag ? "Áurea está hablando" : "Micrófono en silencio"
        } else {
            statusText = aiSpeakingFlag ? "Áurea está hablando" : "Áurea te escucha"
        }
        NexusHaptics.light()
    }

    private func handleConnectionError(_ message: String) {
        setupCompleteFlag = false
        aiSpeakingFlag = false
        levelMeter.reset()
        DispatchQueue.main.async {
            self.isConnecting = false
            self.isConnected = false
            self.isAiSpeaking = false
            self.errorMessage = message
            self.statusText = "Sesión interrumpida"
        }
    }

    func stopSession() {
        isStopped = true
        setupCompleteFlag = false
        aiSpeakingFlag = false
        mutedFlag = false
        levelMeter.reset()

        DispatchQueue.main.async {
            self.isConnected = false
            self.isConnecting = false
            self.isAiSpeaking = false
            self.isMuted = false
            self.statusText = "Listo para hablar con Áurea"
        }

        audioQueue.async { [weak self] in
            guard let self = self else { return }
            NotificationCenter.default.removeObserver(self, name: AVAudioSession.routeChangeNotification, object: nil)
            self.prebufferFlushWorkItem?.cancel()
            self.prebufferFlushWorkItem = nil
            self.turnSpeakingResetWorkItem?.cancel()
            self.turnSpeakingResetWorkItem = nil
            self.pendingPlaybackPCM.removeAll()
            self.pendingPlaybackBuffers = 0
            self.isBufferingTurn = true

            if let engine = self.audioEngine {
                engine.inputNode.removeTap(onBus: 0)
                self.playerNode?.stop()
                engine.stop()
            }
            self.audioEngine = nil
            self.playerNode = nil
            self.pcmPlaybackFormat = nil
            self.pendingMicPCM.removeAll()

            self.webSocketTask?.cancel(with: .normalClosure, reason: nil)
            self.webSocketTask = nil
            self.urlSession?.invalidateAndCancel()
            self.urlSession = nil

            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
    }
}

private struct AureaParticleSeed {
    let radiusFactor: CGFloat
    let angleOffset: Double
    let speed: Double
    let tiltX: Double
    let tiltY: Double
    let baseSize: CGFloat
    let brightness: Double
}

/// Visualizador moderno de partículas 3D + halo armónico en blanco y negro puro a 60 fps.
/// No dispara diffs ni recomposiciones de SwiftUI (render directo en `Canvas`).
struct AureaParticleOrbVisualizerView: View {
    let levelMeter: LiveAudioLevelMeter
    let isMuted: Bool
    let isAiSpeaking: Bool
    let isConnecting: Bool

    private let particles: [AureaParticleSeed] = (0..<115).map { i in
        let seed = Double(i) * 1.61803398875
        let frac1 = (sin(seed * 12.9898) * 43758.5453).truncatingRemainder(dividingBy: 1.0)
        let frac2 = (sin(seed * 78.233) * 24634.6345).truncatingRemainder(dividingBy: 1.0)
        let frac3 = (sin(seed * 39.425) * 19283.4712).truncatingRemainder(dividingBy: 1.0)
        let abs1 = abs(frac1)
        let abs2 = abs(frac2)
        let abs3 = abs(frac3)
        let direction = i % 2 == 0 ? 1.0 : -1.0
        return AureaParticleSeed(
            radiusFactor: 0.56 + CGFloat(abs1) * 0.42,
            angleOffset: abs2 * Double.pi * 2.0,
            speed: (0.28 + abs3 * 0.72) * direction,
            tiltX: (abs1 - 0.5) * 1.55,
            tiltY: (abs2 - 0.5) * 1.15,
            baseSize: 1.1 + CGFloat(abs3) * 2.2,
            brightness: 0.35 + abs1 * 0.65
        )
    }

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 60.0)) { timeline in
            let t = timeline.date.timeIntervalSinceReferenceDate
            let rawLevel = isMuted ? 0.0 : levelMeter.readDecayed()
            let energy = min(1.0, max(0.0, rawLevel))

            Canvas { context, size in
                let cx = size.width * 0.5
                let cy = size.height * 0.5
                let center = CGPoint(x: cx, y: cy)
                let baseR = min(size.width, size.height) * 0.42
                let breathe = sin(t * (isAiSpeaking ? 3.2 : 1.7)) * 0.035
                let pulseScale = CGFloat(1.0 + breathe) + energy * (isAiSpeaking ? 0.24 : 0.30)

                // 1. Resplandor monocromático suave alrededor del núcleo
                let glowRadius = baseR * (1.05 + energy * 0.55)
                let glowGradient = Gradient(colors: [
                    Color.white.opacity(Double(0.14 + energy * 0.22)),
                    Color.white.opacity(Double(0.05 + energy * 0.08)),
                    Color.clear
                ])
                context.fill(
                    Path(ellipseIn: CGRect(x: cx - glowRadius, y: cy - glowRadius, width: glowRadius * 2, height: glowRadius * 2)),
                    with: .radialGradient(glowGradient, center: center, startRadius: baseR * 0.15, endRadius: glowRadius)
                )

                // 2. Anillos armónicos sutiles que reaccionan a la voz
                let ringCount = 2
                for rIdx in 0..<ringCount {
                    let phase = t * (isAiSpeaking ? 2.4 : 1.3) + Double(rIdx) * 1.4
                    var ringPath = Path()
                    let steps = 72
                    for s in 0...steps {
                        let a = (Double(s) / Double(steps)) * Double.pi * 2.0
                        let wave = sin(a * (rIdx == 0 ? 6.0 : 4.0) + phase) * (0.02 + Double(energy) * 0.11)
                        let rr = Double(baseR) * (rIdx == 0 ? 0.56 : 0.72) * (1.0 + wave) * (1.0 + Double(energy) * 0.14)
                        let pt = CGPoint(x: cx + CGFloat(cos(a) * rr), y: cy + CGFloat(sin(a) * rr))
                        if s == 0 {
                            ringPath.move(to: pt)
                        } else {
                            ringPath.addLine(to: pt)
                        }
                    }
                    ringPath.closeSubpath()
                    let ringAlpha = rIdx == 0 ? (0.28 + Double(energy) * 0.45) : (0.12 + Double(energy) * 0.25)
                    context.stroke(ringPath, with: .color(Color.white.opacity(ringAlpha)), lineWidth: rIdx == 0 ? 1.2 : 0.8)
                }

                // 3. Partículas orbitales 3D en blanco puro con profundidad
                let speedMult = isConnecting ? 0.55 : (isMuted ? 0.35 : (1.0 + Double(energy) * 1.85))
                let spread = isMuted ? 0.78 : (1.0 + Double(energy) * 0.34)
                let baseRD = Double(baseR)
                for p in particles {
                    let ang = p.angleOffset + t * p.speed * speedMult
                    let rr = baseRD * Double(p.radiusFactor) * spread
                    let x0 = cos(ang) * rr
                    let z0 = sin(ang) * rr
                    let y0 = sin(ang * 2.0 + p.tiltX) * rr * 0.22

                    // Rotación 3D en X y Y
                    let cy1 = cos(p.tiltX)
                    let sy1 = sin(p.tiltX)
                    let y1 = y0 * cy1 - z0 * sy1
                    let z1 = y0 * sy1 + z0 * cy1

                    let cx2 = cos(p.tiltY)
                    let sx2 = sin(p.tiltY)
                    let x2 = x0 * cx2 + z1 * sx2
                    let z2 = -x0 * sx2 + z1 * cx2

                    let depth = max(0.0, min(1.0, (z2 / max(1.0, baseRD)) * 0.5 + 0.5))
                    let ptSize = p.baseSize * CGFloat(0.62 + depth * 0.85) * (1.0 + energy * 0.42)
                    let alpha = p.brightness * (0.16 + depth * 0.84) * (isMuted ? 0.45 : (0.72 + Double(energy) * 0.28))

                    let px = cx + CGFloat(x2)
                    let py = cy + CGFloat(y1)
                    let rect = CGRect(x: px - ptSize * 0.5, y: py - ptSize * 0.5, width: ptSize, height: ptSize)
                    context.fill(Path(ellipseIn: rect), with: .color(Color.white.opacity(alpha)))
                }

                // 4. Núcleo central luminoso minimalista
                let coreR = baseR * 0.21 * pulseScale
                let coreGradient = Gradient(colors: [
                    Color.white.opacity(isMuted ? 0.35 : 0.98),
                    Color.white.opacity(isMuted ? 0.14 : 0.45),
                    Color.clear
                ])
                context.fill(
                    Path(ellipseIn: CGRect(x: cx - coreR * 1.4, y: cy - coreR * 1.4, width: coreR * 2.8, height: coreR * 2.8)),
                    with: .radialGradient(coreGradient, center: center, startRadius: coreR * 0.1, endRadius: coreR * 1.4)
                )
                context.fill(
                    Path(ellipseIn: CGRect(x: cx - coreR * 0.52, y: cy - coreR * 0.52, width: coreR * 1.04, height: coreR * 1.04)),
                    with: .color(Color.white.opacity(isMuted ? 0.45 : 1.0))
                )
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: 260)
    }
}

/// Pantalla completa de conversación de voz en tiempo real con Áurea (partículas B&N de alto contraste).
struct AureaLiveVoiceView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @StateObject private var manager = NexusLiveVoiceManager()
    @State private var dragOffset: CGSize = .zero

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
                        Text(tr(api.appLanguage, "Asistente de voz · Tiempo real", "Voice assistant · Real-time", "Sprachassistentin · Echtzeit", "Assistante vocale · Temps réel", "Assistente de voz · Tempo real", "Assistente vocale · Tempo reale"))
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

                // Orbe de partículas interactivo a 60 fps
                VStack(spacing: 20) {
                    AureaParticleOrbVisualizerView(
                        levelMeter: manager.levelMeter,
                        isMuted: manager.isMuted,
                        isAiSpeaking: manager.isAiSpeaking,
                        isConnecting: manager.isConnecting
                    )
                    .padding(.horizontal, 12)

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
                        Text(
                            manager.isConnecting
                                ? tr(api.appLanguage, "Conectando con Áurea...", "Connecting to Áurea...", "Verbinde mit Áurea...", "Connexion à Áurea...", "Conectando à Áurea...", "Connessione ad Áurea...")
                                : manager.isAiSpeaking
                                    ? tr(api.appLanguage, "Áurea está hablando", "Áurea is speaking", "Áurea spricht", "Áurea parle", "Áurea está falando", "Áurea sta parlando")
                                    : manager.isMuted
                                        ? tr(api.appLanguage, "Micrófono en silencio", "Microphone muted", "Mikrofon stumm", "Micro coupé", "Microfone mudo", "Microfono muto")
                                        : manager.isConnected
                                            ? tr(api.appLanguage, "Áurea te escucha", "Áurea is listening", "Áurea hört zu", "Áurea vous écoute", "Áurea está ouvindo", "Áurea ti ascolta")
                                            : tr(api.appLanguage, manager.statusText, "Ready to talk to Áurea", "Bereit für Áurea", "Prêt pour Áurea", "Pronto para Áurea", "Pronto per Áurea")
                        )
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(.white.opacity(0.84))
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
                                Text(tr(api.appLanguage, "Reintentar", "Retry", "Erneut", "Réessayer", "Tentar novamente", "Riprova"))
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
                .padding(.top, 24)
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
                            Text(
                                manager.isMuted
                                    ? tr(api.appLanguage, "Silenciado", "Muted", "Stumm", "Muet", "Mudo", "Muto")
                                    : tr(api.appLanguage, "Silenciar", "Mute", "Stummschalten", "Couper", "Silenciar", "Silenzia")
                            )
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
                            Text(tr(api.appLanguage, "Finalizar", "End", "Beenden", "Terminer", "Encerrar", "Termina"))
                                .font(.caption2)
                                .foregroundColor(.white.opacity(0.65))
                        }
                    }
                }
                .padding(.bottom, 42)
            }
            .offset(x: dragOffset.width * 0.65, y: max(0, dragOffset.height * 0.65))
            .opacity(Double(max(0.45, 1.0 - max(abs(dragOffset.width), max(0, dragOffset.height)) / 420.0)))
        }
        .gesture(
            DragGesture(minimumDistance: 24)
                .onChanged { value in
                    dragOffset = value.translation
                }
                .onEnded { value in
                    let dx = value.translation.width
                    let dy = value.translation.height
                    if abs(dx) > 85 || dy > 95 {
                        NexusHaptics.light()
                        manager.stopSession()
                        dismiss()
                    } else {
                        withAnimation(.spring(response: 0.28, dampingFraction: 0.85)) {
                            dragOffset = .zero
                        }
                    }
                }
        )
        .onAppear {
            manager.startSession(api: api)
        }
        .onDisappear {
            manager.stopSession()
        }
    }
}
