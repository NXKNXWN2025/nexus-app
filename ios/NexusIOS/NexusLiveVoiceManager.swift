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
/// Diseñado para estabilidad total en iPhone:
/// - Sin `setVoiceProcessingEnabled` manual (`.voiceChat` ya provee AEC/AGC seguro).
/// - Sin `AVAudioConverter` ni `bindMemory` (remuestreo lineal puro Swift, cero traps de alineación).
/// - Sin `overrideOutputAudioPort` dentro de `routeChangeNotification` (evita bucle infinito/watchdog).
/// - Control temporal monotónico `playbackEndTime` (el micrófono nunca se queda mudo).
/// - `sessionGeneration` para aislar sesiones anteriores y permitir reintentos seguros.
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
    private var pendingPlaybackPCM = Data()
    private var isBufferingTurn = true
    private var prebufferFlushWorkItem: DispatchWorkItem?
    private var aiSpeakingDoneWorkItem: DispatchWorkItem?

    private let prebufferMinBytes = 24000 * 2 * 160 / 1000 // ~160 ms de PCM 24 kHz 16-bit mono
    private let pcmSendChunkBytes = 3200 // 100 ms de PCM 16 kHz, 16-bit LE, mono
    private let echoTailSeconds: CFAbsoluteTime = 0.22

    private var _sessionGeneration: Int = 0
    private var _stoppedState = true
    private var _mutedState = false
    private var _setupCompleteState = false
    private var _usingExternalHeadsetState = false
    private var _playbackEndTimeState: CFAbsoluteTime = 0
    private var _shouldResetAiTranscript = false
    private var _audioStarted = false
    private var _resamplePhase: Double = 0.0

    private var sessionGeneration: Int {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _sessionGeneration }
        set { stateLock.lock(); _sessionGeneration = newValue; stateLock.unlock() }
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

    private var usingExternalHeadset: Bool {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _usingExternalHeadsetState }
        set { stateLock.lock(); _usingExternalHeadsetState = newValue; stateLock.unlock() }
    }

    private var playbackEndTime: CFAbsoluteTime {
        get { stateLock.lock(); defer { stateLock.unlock() }; return _playbackEndTimeState }
        set { stateLock.lock(); _playbackEndTimeState = newValue; stateLock.unlock() }
    }

    private func isActive(gen: Int) -> Bool {
        stateLock.lock()
        let active = !_stoppedState && _sessionGeneration == gen
        stateLock.unlock()
        return active
    }

    deinit {
        NotificationCenter.default.removeObserver(self)
        stopSession()
    }

    func startSession(api: NexusAPIClient) {
        if isConnecting || isConnected { return }

        stateLock.lock()
        _sessionGeneration += 1
        let gen = _sessionGeneration
        _stoppedState = false
        _mutedState = false
        _setupCompleteState = false
        _playbackEndTimeState = 0
        _shouldResetAiTranscript = false
        _audioStarted = false
        _resamplePhase = 0.0
        stateLock.unlock()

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
            guard let self = self, self.isActive(gen: gen) else { return }
            guard granted else {
                DispatchQueue.main.async {
                    guard self.isActive(gen: gen) else { return }
                    self.isConnecting = false
                    self.statusText = "Permiso de micrófono requerido"
                    self.errorMessage = "Activa el micrófono en Ajustes > Nexus para hablar con Áurea."
                }
                return
            }

            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.statusText = "Conectando con Áurea..."
            }

            Task {
                let result = await api.requestLiveVoiceToken()
                guard self.isActive(gen: gen) else { return }
                if let err = result.error, !err.isEmpty {
                    await MainActor.run {
                        guard self.isActive(gen: gen) else { return }
                        self.isConnecting = false
                        self.statusText = "No se pudo conectar"
                        self.errorMessage = err
                    }
                    return
                }
                guard let url = URL(string: result.wsUrl), !result.wsUrl.isEmpty else {
                    await MainActor.run {
                        guard self.isActive(gen: gen) else { return }
                        self.isConnecting = false
                        self.statusText = "No se pudo conectar"
                        self.errorMessage = "Respuesta inválida del servidor de voz."
                    }
                    return
                }

                self.audioQueue.async {
                    guard self.isActive(gen: gen) else { return }
                    self.openWebSocketAndAudio(url: url, setupMessage: result.setupMessage, gen: gen)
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

    private func teardownResourcesOnAudioQueue() {
        NotificationCenter.default.removeObserver(self, name: AVAudioSession.routeChangeNotification, object: nil)
        NotificationCenter.default.removeObserver(self, name: AVAudioSession.interruptionNotification, object: nil)
        prebufferFlushWorkItem?.cancel()
        prebufferFlushWorkItem = nil
        aiSpeakingDoneWorkItem?.cancel()
        aiSpeakingDoneWorkItem = nil
        pendingPlaybackPCM.removeAll(keepingCapacity: false)
        pendingMicPCM.removeAll(keepingCapacity: false)
        isBufferingTurn = true
        _audioStarted = false
        _resamplePhase = 0.0

        if let engine = audioEngine {
            engine.inputNode.removeTap(onBus: 0)
            playerNode?.stop()
            engine.stop()
        }
        audioEngine = nil
        playerNode = nil
        pcmPlaybackFormat = nil

        webSocketTask?.cancel(with: .normalClosure, reason: nil)
        webSocketTask = nil
        urlSession?.invalidateAndCancel()
        urlSession = nil
    }

    private func openWebSocketAndAudio(url: URL, setupMessage: String?, gen: Int) {
        guard isActive(gen: gen) else { return }
        teardownResourcesOnAudioQueue()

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
                guard let self = self, self.isActive(gen: gen) else { return }
                if let error = error {
                    self.handleConnectionError("Error iniciando sesión: \(error.localizedDescription)", gen: gen)
                }
            }
        }

        receiveLoop(gen: gen)
        setupAndStartAudio(gen: gen)
    }

    private func detectExternalOutput(session: AVAudioSession) -> Bool {
        return session.currentRoute.outputs.contains {
            $0.portType == .headphones ||
            $0.portType == .bluetoothA2DP ||
            $0.portType == .bluetoothHFP ||
            $0.portType == .bluetoothLE ||
            $0.portType == .usbAudio
        }
    }

    private func setupAndStartAudio(gen: Int) {
        guard isActive(gen: gen) else { return }
        do {
            let audioSession = AVAudioSession.sharedInstance()
            // .voiceChat provee AEC y AGC nativos por hardware sin necesitar setVoiceProcessingEnabled manual.
            // Solo .defaultToSpeaker + .allowBluetooth (NO .allowBluetoothA2DP que bloquea micrófono HFP).
            do {
                try audioSession.setCategory(
                    .playAndRecord,
                    mode: .voiceChat,
                    options: [.defaultToSpeaker, .allowBluetooth]
                )
            } catch {
                try audioSession.setCategory(
                    .playAndRecord,
                    mode: .default,
                    options: [.defaultToSpeaker, .allowBluetooth]
                )
            }
            try audioSession.setActive(true)

            let hasExternal = detectExternalOutput(session: audioSession)
            usingExternalHeadset = hasExternal
            if !hasExternal {
                try? audioSession.overrideOutputAudioPort(.speaker)
            }

            let engine = AVAudioEngine()
            let player = AVAudioPlayerNode()
            guard let playbackFormat = AVAudioFormat(
                commonFormat: .pcmFormatFloat32,
                sampleRate: 24000,
                channels: 1,
                interleaved: false
            ) else {
                handleConnectionError("No se pudo inicializar el formato de salida de audio.", gen: gen)
                return
            }

            engine.attach(player)
            engine.connect(player, to: engine.mainMixerNode, format: playbackFormat)

            let inputNode = engine.inputNode
            inputNode.removeTap(onBus: 0)
            let hwFormat = inputNode.outputFormat(forBus: 0)
            guard hwFormat.sampleRate > 0 && hwFormat.channelCount > 0 else {
                handleConnectionError("El micrófono no está disponible en este momento.", gen: gen)
                return
            }
            // format: nil usa siempre el formato real del hardware evitando NSException por mismatch
            inputNode.installTap(onBus: 0, bufferSize: 1024, format: nil) { [weak self] buffer, _ in
                guard let self = self, self.isActive(gen: gen) else { return }
                let count = Int(buffer.frameLength)
                let srcRate = buffer.format.sampleRate
                guard count > 0, srcRate > 0, let channelData = buffer.floatChannelData?[0] else { return }

                // Extraer nivel RMS + copiar solo muestras mono en un Array<Float> seguro
                var sum: Float = 0
                var monoSamples = [Float](repeating: 0, count: count)
                for i in 0..<count {
                    let s = channelData[i]
                    monoSamples[i] = s
                    sum += s * s
                }
                let rms = sqrt(sum / Float(count))

                let now = CFAbsoluteTimeGetCurrent()
                let isAiPlaying = now < (self.playbackEndTime + self.echoTailSeconds)

                if !self.mutedFlag && !isAiPlaying {
                    let visualLevel = min(1.0, max(0.0, CGFloat(rms) * 8.0))
                    self.levelMeter.update(rawLevel: visualLevel)
                }

                // Solo enviar voz del usuario cuando setupComplete esté listo y el micrófono no esté silenciado.
                // En altavoz, evitamos devolver el eco de Áurea durante su habla + 220 ms de cola.
                guard self.setupCompleteFlag && !self.mutedFlag else { return }
                if !self.usingExternalHeadset && isAiPlaying {
                    return
                }

                self.audioQueue.async { [weak self] in
                    guard let self = self, self.isActive(gen: gen), self.setupCompleteFlag, !self.mutedFlag else { return }
                    let pcm = self.resampleFloatMonoToInt16_16k(samples: monoSamples, sourceRate: srcRate)
                    if !pcm.isEmpty {
                        self.enqueueAndSendMicPCM(pcm, gen: gen)
                    }
                }
            }

            NotificationCenter.default.addObserver(
                self,
                selector: #selector(handleAudioRouteChange),
                name: AVAudioSession.routeChangeNotification,
                object: nil
            )
            NotificationCenter.default.addObserver(
                self,
                selector: #selector(handleAudioInterruption),
                name: AVAudioSession.interruptionNotification,
                object: nil
            )

            engine.prepare()
            try engine.start()
            player.play()

            self.audioEngine = engine
            self.playerNode = player
            self.pcmPlaybackFormat = playbackFormat
            self._audioStarted = true
        } catch {
            handleConnectionError("Error de audio: \(error.localizedDescription)", gen: gen)
        }
    }

    /// Remuestreo lineal puro en Swift: cualquier frecuencia -> PCM 16 kHz, 16-bit LE, mono.
    /// No depende de AVAudioConverter ni genera excepciones de CoreAudio.
    private func resampleFloatMonoToInt16_16k(samples: [Float], sourceRate: Double) -> Data {
        let srcCount = samples.count
        guard srcCount > 0, sourceRate > 0 else { return Data() }

        let targetRate = 16000.0
        let step = sourceRate / targetRate
        var phase = max(0.0, _resamplePhase)
        var out = Data()
        out.reserveCapacity(Int(Double(srcCount) / max(0.5, step)) * 2 + 16)

        while phase < Double(srcCount) {
            let idx0 = Int(phase)
            let frac = Float(phase - Double(idx0))
            let s0 = samples[idx0]
            let s1 = (idx0 + 1 < srcCount) ? samples[idx0 + 1] : s0
            let interp = s0 + (s1 - s0) * frac
            let clamped = max(-1.0, min(1.0, interp))
            let intSample = Int16(clamped * 32767.0)
            let u = UInt16(bitPattern: intSample)
            out.append(UInt8(u & 0xFF))
            out.append(UInt8((u >> 8) & 0xFF))
            phase += step
        }
        _resamplePhase = phase - Double(srcCount)
        if _resamplePhase < 0 { _resamplePhase = 0 }
        return out
    }

    @objc private func handleAudioRouteChange(_ notification: Notification) {
        // IMPORTANTE: Nunca llamar overrideOutputAudioPort aquí (dispara bucle infinito de notificaciones).
        let hasExternal = detectExternalOutput(session: AVAudioSession.sharedInstance())
        usingExternalHeadset = hasExternal
    }

    @objc private func handleAudioInterruption(_ notification: Notification) {
        guard let info = notification.userInfo,
              let typeVal = info[AVAudioSessionInterruptionTypeKey] as? UInt,
              let type = AVAudioSession.InterruptionType(rawValue: typeVal) else { return }
        if type == .ended {
            audioQueue.async { [weak self] in
                guard let self = self, !self.isStopped else { return }
                try? AVAudioSession.sharedInstance().setActive(true)
                if let engine = self.audioEngine, !engine.isRunning {
                    try? engine.start()
                }
                if let player = self.playerNode, !player.isPlaying {
                    player.play()
                }
            }
        }
    }

    private func enqueueAndSendMicPCM(_ data: Data, gen: Int) {
        guard isActive(gen: gen) else { return }
        pendingMicPCM.append(data)
        while pendingMicPCM.count >= pcmSendChunkBytes {
            let chunk = Data(pendingMicPCM.prefix(pcmSendChunkBytes))
            pendingMicPCM = Data(pendingMicPCM.dropFirst(pcmSendChunkBytes))
            let b64 = chunk.base64EncodedString()
            let jsonText = "{\"realtimeInput\":{\"audio\":{\"mimeType\":\"audio/pcm;rate=16000\",\"data\":\"\(b64)\"}}}"
            webSocketTask?.send(.string(jsonText)) { _ in }
        }
    }

    private func receiveLoop(gen: Int) {
        guard let task = webSocketTask, isActive(gen: gen) else { return }
        task.receive { [weak self] result in
            guard let self = self, self.isActive(gen: gen) else { return }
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
                        guard self.isActive(gen: gen) else { return }
                        self.handleIncomingJSON(data, gen: gen)
                    }
                }
                self.receiveLoop(gen: gen)
            case .failure(let error):
                if self.isActive(gen: gen) {
                    self.handleConnectionError("Conexión finalizada: \(error.localizedDescription)", gen: gen)
                }
            }
        }
    }

    private func handleIncomingJSON(_ data: Data, gen: Int) {
        guard isActive(gen: gen),
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }

        if json["setupComplete"] != nil {
            setupCompleteFlag = true
            if !_audioStarted {
                setupAndStartAudio(gen: gen)
            }
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.isConnecting = false
                self.isConnected = true
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "Áurea te escucha"
            }
            return
        }

        guard let serverContent = json["serverContent"] as? [String: Any] else { return }

        if let interrupted = serverContent["interrupted"] as? Bool, interrupted {
            let now = CFAbsoluteTimeGetCurrent()
            // Si estamos en altavoz y realmente queda voz de Áurea sonando, ignora falsa interrupción por eco
            if !usingExternalHeadset && now < playbackEndTime {
                return
            }
            prebufferFlushWorkItem?.cancel()
            aiSpeakingDoneWorkItem?.cancel()
            pendingPlaybackPCM.removeAll(keepingCapacity: true)
            isBufferingTurn = true
            playbackEndTime = now
            playerNode?.stop()
            playerNode?.play()
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.isAiSpeaking = false
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "Áurea te escucha"
            }
            return
        }

        if let inputTx = serverContent["inputTranscription"] as? [String: Any],
           let text = inputTx["text"] as? String, !text.isEmpty {
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.userTranscript = text
            }
        }

        if let outputTx = serverContent["outputTranscription"] as? [String: Any],
           let text = outputTx["text"] as? String, !text.isEmpty {
            let shouldReset = _shouldResetAiTranscript
            if shouldReset { _shouldResetAiTranscript = false }
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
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
                    playIncomingPCM24k(pcmData, gen: gen)
                }
            }
        }

        if let turnComplete = serverContent["turnComplete"] as? Bool, turnComplete {
            _shouldResetAiTranscript = true
            flushPendingPlaybackBuffer(gen: gen)
            scheduleAiSpeakingDone(gen: gen)
        }
    }

    private func playIncomingPCM24k(_ pcmData: Data, gen: Int) {
        guard isActive(gen: gen), pcmData.count >= 4 else { return }
        let evenCount = pcmData.count - (pcmData.count % 2)
        guard evenCount >= 2 else { return }
        pendingPlaybackPCM.append(pcmData.prefix(evenCount))

        prebufferFlushWorkItem?.cancel()

        let minChunkToEmit = isBufferingTurn ? prebufferMinBytes : 4800 // 160 ms al iniciar, luego 100 ms
        if pendingPlaybackPCM.count >= minChunkToEmit {
            isBufferingTurn = false
            flushPendingPlaybackBuffer(gen: gen)
        } else {
            let flushItem = DispatchWorkItem { [weak self] in
                guard let self = self, self.isActive(gen: gen) else { return }
                self.isBufferingTurn = false
                self.flushPendingPlaybackBuffer(gen: gen)
            }
            prebufferFlushWorkItem = flushItem
            audioQueue.asyncAfter(deadline: .now() + 0.14, execute: flushItem)
        }
    }

    private func flushPendingPlaybackBuffer(gen: Int) {
        guard isActive(gen: gen),
              let player = playerNode,
              let format = pcmPlaybackFormat,
              let engine = audioEngine,
              engine.isRunning,
              pendingPlaybackPCM.count >= 4 else { return }

        let pcmBytes = [UInt8](pendingPlaybackPCM)
        pendingPlaybackPCM.removeAll(keepingCapacity: true)

        let sampleCount = pcmBytes.count / 2
        guard sampleCount > 0,
              let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: AVAudioFrameCount(sampleCount)),
              let floatPtr = buffer.floatChannelData?[0] else { return }
        buffer.frameLength = AVAudioFrameCount(sampleCount)

        // Decodificación LE segura byte a byte (sin bindMemory / cero riesgo de desalineación arm64)
        var sum: Float = 0
        for i in 0..<sampleCount {
            let lo = UInt16(pcmBytes[i * 2])
            let hi = UInt16(pcmBytes[i * 2 + 1])
            let leSample = Int16(bitPattern: lo | (hi << 8))
            let floatSample = Float(leSample) / 32768.0
            floatPtr[i] = floatSample
            sum += floatSample * floatSample
        }

        let rms = sqrt(sum / Float(sampleCount))
        let level = min(1.0, max(0.0, CGFloat(rms) * 5.2))
        levelMeter.update(rawLevel: level)

        let now = CFAbsoluteTimeGetCurrent()
        let wasSpeaking = now < playbackEndTime
        let duration = Double(sampleCount) / 24000.0
        playbackEndTime = max(now, playbackEndTime) + duration

        if !wasSpeaking {
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                if !self.isConnected {
                    self.isConnected = true
                    self.isConnecting = false
                }
                self.isAiSpeaking = true
                self.statusText = "Áurea está hablando"
            }
        }

        player.scheduleBuffer(buffer, completionHandler: nil)
        if !player.isPlaying {
            player.play()
        }

        scheduleAiSpeakingDone(gen: gen)
    }

    private func scheduleAiSpeakingDone(gen: Int) {
        aiSpeakingDoneWorkItem?.cancel()
        let remaining = max(0.15, (playbackEndTime - CFAbsoluteTimeGetCurrent()) + 0.18)
        let doneItem = DispatchWorkItem { [weak self] in
            guard let self = self, self.isActive(gen: gen) else { return }
            let now = CFAbsoluteTimeGetCurrent()
            if now < self.playbackEndTime {
                self.scheduleAiSpeakingDone(gen: gen)
                return
            }
            self.isBufferingTurn = true
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.isAiSpeaking = false
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "Áurea te escucha"
            }
        }
        aiSpeakingDoneWorkItem = doneItem
        audioQueue.asyncAfter(deadline: .now() + remaining, execute: doneItem)
    }

    func toggleMute() {
        let nextMuted = !mutedFlag
        mutedFlag = nextMuted
        isMuted = nextMuted
        let speaking = CFAbsoluteTimeGetCurrent() < playbackEndTime
        if nextMuted {
            levelMeter.reset()
            let gen = sessionGeneration
            audioQueue.async { [weak self] in
                guard let self = self, self.isActive(gen: gen) else { return }
                let endMsg = "{\"realtimeInput\":{\"audioStreamEnd\":true}}"
                self.webSocketTask?.send(.string(endMsg)) { _ in }
            }
            statusText = speaking ? "Áurea está hablando" : "Micrófono en silencio"
        } else {
            statusText = speaking ? "Áurea está hablando" : "Áurea te escucha"
        }
        NexusHaptics.light()
    }

    private func handleConnectionError(_ message: String, gen: Int) {
        guard isActive(gen: gen) else { return }
        setupCompleteFlag = false
        playbackEndTime = 0
        levelMeter.reset()
        DispatchQueue.main.async {
            guard self.isActive(gen: gen) else { return }
            self.isConnecting = false
            self.isConnected = false
            self.isAiSpeaking = false
            self.errorMessage = message
            self.statusText = "Sesión interrumpida"
        }
    }

    func stopSession() {
        stateLock.lock()
        _sessionGeneration += 1
        _stoppedState = true
        _setupCompleteState = false
        _mutedState = false
        _playbackEndTimeState = 0
        stateLock.unlock()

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
            self.teardownResourcesOnAudioQueue()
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
            DragGesture(minimumDistance: 36)
                .onChanged { value in
                    dragOffset = value.translation
                }
                .onEnded { value in
                    let dx = value.translation.width
                    let dy = value.translation.height
                    if abs(dx) > 90 || dy > 100 {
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
