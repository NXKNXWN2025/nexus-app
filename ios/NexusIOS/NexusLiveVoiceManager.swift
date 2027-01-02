import Foundation
import SwiftUI
import AVFoundation
import Accelerate
import UIKit
import CoreImage

// MARK: - Cámara Emocional Opcional (Live Vision)

/// Controlador de cámara opcional en modo Live Voice: envía 1 fotograma JPEG cada 1.5 s
/// (máx. 480 px, calidad 0.55) para que la IA observe expresiones faciales y gestos.
final class NexusLiveCameraController: NSObject, AVCaptureVideoDataOutputSampleBufferDelegate {
    let session = AVCaptureSession()
    private let queue = DispatchQueue(label: "com.nexus.live.camera", qos: .userInitiated)
    private let ciContext = CIContext()
    private var currentPosition: AVCaptureDevice.Position = .front
    private var lastFrameSentAt: CFAbsoluteTime = 0
    private var isRunning = false
    private var pendingHighResCapture = false
    var onFrame: ((Data) -> Void)?

    func start(front: Bool, completion: @escaping (Bool, String?) -> Void) {
        currentPosition = front ? .front : .back
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        switch status {
        case .authorized:
            configureAndStart(completion: completion)
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                if granted {
                    self?.configureAndStart(completion: completion)
                } else {
                    DispatchQueue.main.async {
                        completion(false, "Permiso de cámara denegado.")
                    }
                }
            }
        default:
            DispatchQueue.main.async {
                completion(false, "Activa el permiso de cámara en Ajustes del iPhone.")
            }
        }
    }

    private func configureAndStart(completion: @escaping (Bool, String?) -> Void) {
        queue.async { [weak self] in
            guard let self = self else { return }
            self.session.beginConfiguration()
            self.session.sessionPreset = .medium

            self.session.inputs.forEach { self.session.removeInput($0) }
            self.session.outputs.forEach { self.session.removeOutput($0) }

            guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: self.currentPosition),
                  let input = try? AVCaptureDeviceInput(device: device),
                  self.session.canAddInput(input) else {
                self.session.commitConfiguration()
                DispatchQueue.main.async { completion(false, "Cámara no disponible.") }
                return
            }
            self.session.addInput(input)

            let output = AVCaptureVideoDataOutput()
            output.alwaysDiscardsLateVideoFrames = true
            output.videoSettings = [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA]
            output.setSampleBufferDelegate(self, queue: self.queue)
            if self.session.canAddOutput(output) {
                self.session.addOutput(output)
            }
            if let conn = output.connection(with: .video), conn.isVideoOrientationSupported {
                conn.videoOrientation = .portrait
            }
            // Para que la IA lea textos, tareas y ecuaciones al derecho (sin espejo invertido)
            if let conn = output.connection(with: .video), conn.isVideoMirroringSupported {
                conn.automaticallyAdjustsVideoMirroring = false
                conn.isVideoMirrored = false
            }
            self.session.commitConfiguration()
            if !self.session.isRunning {
                self.session.startRunning()
            }
            self.isRunning = true
            self.lastFrameSentAt = 0
            DispatchQueue.main.async { completion(true, nil) }
        }
    }

    func flipCamera(front: Bool) {
        currentPosition = front ? .front : .back
        guard isRunning else { return }
        configureAndStart { _, _ in }
    }

    func captureHighResFrame() {
        queue.async { [weak self] in
            self?.pendingHighResCapture = true
        }
    }

    func stop() {
        queue.async { [weak self] in
            guard let self = self else { return }
            self.isRunning = false
            if self.session.isRunning {
                self.session.stopRunning()
            }
        }
    }

    func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        guard isRunning else { return }
        let now = CFAbsoluteTimeGetCurrent()
        let isHD = pendingHighResCapture
        guard isHD || (now - lastFrameSentAt >= 1.5) else { return }
        guard let pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
        if isHD { pendingHighResCapture = false }
        lastFrameSentAt = now

        let ciImage = CIImage(cvPixelBuffer: pixelBuffer)
        let extent = ciImage.extent
        let maxSide: CGFloat = isHD ? 1440.0 : 768.0
        let quality: CGFloat = isHD ? 0.85 : 0.72
        let scale = min(1.0, maxSide / max(extent.width, extent.height))
        let scaled = scale < 1.0 ? ciImage.transformed(by: CGAffineTransform(scaleX: scale, y: scale)) : ciImage

        guard let cgImage = ciContext.createCGImage(scaled, from: scaled.extent) else { return }
        let uiImage = UIImage(cgImage: cgImage)
        guard let jpegData = uiImage.jpegData(compressionQuality: quality) else { return }
        onFrame?(jpegData)
    }
}

struct NexusLiveCameraPreviewView: UIViewRepresentable {
    let session: AVCaptureSession
    let isMirrored: Bool

    final class PreviewUIView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var previewLayer: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
        var desiredMirrored: Bool = true

        override func layoutSubviews() {
            super.layoutSubviews()
            applyOrientationAndMirroring()
        }

        func applyOrientationAndMirroring() {
            guard let conn = previewLayer.connection else { return }
            if conn.isVideoOrientationSupported {
                conn.videoOrientation = .portrait
            }
            if conn.isVideoMirroringSupported {
                conn.automaticallyAdjustsVideoMirroring = false
                conn.isVideoMirrored = desiredMirrored
            }
        }
    }

    func makeUIView(context: Context) -> PreviewUIView {
        let view = PreviewUIView()
        view.backgroundColor = .black
        view.desiredMirrored = isMirrored
        view.previewLayer.session = session
        view.previewLayer.videoGravity = .resizeAspectFill
        view.applyOrientationAndMirroring()
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.18) {
            view.applyOrientationAndMirroring()
        }
        return view
    }

    func updateUIView(_ uiView: PreviewUIView, context: Context) {
        if uiView.previewLayer.session !== session {
            uiView.previewLayer.session = session
        }
        uiView.desiredMirrored = isMirrored
        uiView.applyOrientationAndMirroring()
        // Re-aplica orientación vertical tras flipCamera() para que nunca quede al revés
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.20) {
            uiView.applyOrientationAndMirroring()
        }
    }
}

/// Referencia ligera y thread-safe del espectro vocal (nivel + graves/medios/agudos 0...1)
/// calculado con FFT (`Accelerate / vDSP`) para animar el shader Metal a 60–120 fps sin diffs SwiftUI.
final class LiveAudioLevelMeter {
    private let lock = NSLock()
    private var _targetLevel: CGFloat = 0.0
    private var _low: Float = 0.0
    private var _mid: Float = 0.0
    private var _high: Float = 0.0
    private var _voiceCentroidHz: Float = 0.0
    private var _lastUpdate: CFAbsoluteTime = 0

    func update(rawLevel: CGFloat) {
        let clamped = max(0.0, min(1.0, rawLevel))
        let f = Float(clamped)
        lock.lock()
        if clamped >= _targetLevel {
            _targetLevel = _targetLevel * 0.25 + clamped * 0.75
        } else {
            _targetLevel = _targetLevel * 0.65 + clamped * 0.35
        }
        _low = _low * 0.5 + (f * 0.95) * 0.5
        _mid = _mid * 0.5 + (f * 0.85) * 0.5
        _high = _high * 0.5 + (f * 0.65) * 0.5
        _lastUpdate = CFAbsoluteTimeGetCurrent()
        lock.unlock()
    }

    /// Calcula RMS + 3 bandas espectrales (graves/medios/agudos) vía FFT real de `vDSP`.
    func updateFromSamples(floatSamples: [Float], sampleRate: Double, boost: Float = 6.5) {
        let n = floatSamples.count
        guard n > 0, sampleRate > 0 else { return }

        var rms: Float = 0
        vDSP_rmsqv(floatSamples, 1, &rms, vDSP_Length(n))
        let level = min(1.0, max(0.0, rms * boost))

        // FFT en ventana potencia de 2 (256 o 512)
        let fftSize = n >= 512 ? 512 : 256
        var lowBand: Float = level * 0.7
        var midBand: Float = level * 0.6
        var highBand: Float = level * 0.4
        var vocalCentroidHz: Float = 0.0

        if n >= fftSize {
            let log2n = vDSP_Length(log2(Double(fftSize)))
            if let fftSetup = vDSP_create_fftsetup(log2n, FFTRadix(kFFTRadix2)) {
                let halfN = fftSize / 2
                var real = [Float](repeating: 0, count: halfN)
                var imag = [Float](repeating: 0, count: halfN)
                var windowed = [Float](repeating: 0, count: fftSize)
                var window = [Float](repeating: 0, count: fftSize)

                vDSP_hann_window(&window, vDSP_Length(fftSize), Int32(vDSP_HANN_NORM))
                let slice = Array(floatSamples.prefix(fftSize))
                vDSP_vmul(slice, 1, window, 1, &windowed, 1, vDSP_Length(fftSize))

                real.withUnsafeMutableBufferPointer { realBuf in
                    imag.withUnsafeMutableBufferPointer { imagBuf in
                        var split = DSPSplitComplex(realp: realBuf.baseAddress!, imagp: imagBuf.baseAddress!)
                        windowed.withUnsafeBufferPointer { winBuf in
                            winBuf.baseAddress!.withMemoryRebound(to: DSPComplex.self, capacity: halfN) { cpxPtr in
                                vDSP_ctoz(cpxPtr, 2, &split, 1, vDSP_Length(halfN))
                            }
                        }
                        vDSP_fft_zrip(fftSetup, &split, 1, log2n, FFTDirection(FFT_FORWARD))
                        var mags = [Float](repeating: 0, count: halfN)
                        vDSP_zvmags(&split, 1, &mags, 1, vDSP_Length(halfN))

                        let binHz = Float(sampleRate) / Float(fftSize)
                        var lSum: Float = 0; var lCnt: Float = 0
                        var mSum: Float = 0; var mCnt: Float = 0
                        var hSum: Float = 0; var hCnt: Float = 0
                        var vocalWeightedSum: Float = 0
                        var vocalMagSum: Float = 0

                        for b in 1..<halfN {
                            let hz = Float(b) * binHz
                            let m = sqrt(mags[b]) / Float(fftSize)
                            if hz >= 85 && hz <= 1200 {
                                vocalWeightedSum += hz * m
                                vocalMagSum += m
                            }
                            if hz >= 80 && hz < 300 {
                                lSum += m; lCnt += 1
                            } else if hz >= 300 && hz < 1800 {
                                mSum += m; mCnt += 1
                            } else if hz >= 1800 && hz < 6500 {
                                hSum += m; hCnt += 1
                            }
                        }

                        if vocalMagSum > 0.0004 && level > 0.08 {
                            vocalCentroidHz = vocalWeightedSum / vocalMagSum
                        }
                        if lCnt > 0 { lowBand = min(1.0, (lSum / lCnt) * boost * 4.2) }
                        if mCnt > 0 { midBand = min(1.0, (mSum / mCnt) * boost * 5.8) }
                        if hCnt > 0 { highBand = min(1.0, (hSum / hCnt) * boost * 8.5) }
                    }
                }
                vDSP_destroy_fftsetup(fftSetup)
            }
        }

        lock.lock()
        let cgLevel = CGFloat(level)
        _targetLevel = cgLevel >= _targetLevel ? (_targetLevel * 0.25 + cgLevel * 0.75) : (_targetLevel * 0.68 + cgLevel * 0.32)
        _low = lowBand >= _low ? (_low * 0.25 + lowBand * 0.75) : (_low * 0.68 + lowBand * 0.32)
        _mid = midBand >= _mid ? (_mid * 0.22 + midBand * 0.78) : (_mid * 0.65 + midBand * 0.35)
        _high = highBand >= _high ? (_high * 0.20 + highBand * 0.80) : (_high * 0.62 + highBand * 0.38)
        if vocalCentroidHz >= 85 {
            _voiceCentroidHz = _voiceCentroidHz > 0 ? (_voiceCentroidHz * 0.65 + vocalCentroidHz * 0.35) : vocalCentroidHz
        }
        _lastUpdate = CFAbsoluteTimeGetCurrent()
        lock.unlock()
    }

    func reset() {
        lock.lock()
        _targetLevel = 0.0
        _low = 0.0
        _mid = 0.0
        _high = 0.0
        _voiceCentroidHz = 0.0
        _lastUpdate = CFAbsoluteTimeGetCurrent()
        lock.unlock()
    }

    func readVoiceCentroidHz() -> Float {
        lock.lock()
        let hz = _voiceCentroidHz
        lock.unlock()
        return hz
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

    func readSpectrumDecayed() -> AudioSpectrumSnapshot {
        lock.lock()
        let age = CFAbsoluteTimeGetCurrent() - _lastUpdate
        if age > 0.12 {
            _targetLevel *= 0.88
            _low *= 0.88
            _mid *= 0.86
            _high *= 0.84
            if _targetLevel < 0.005 { _targetLevel = 0.0 }
            if _low < 0.005 { _low = 0.0 }
            if _mid < 0.005 { _mid = 0.0 }
            if _high < 0.005 { _high = 0.0 }
        }
        let snap = AudioSpectrumSnapshot(level: Float(_targetLevel), low: _low, mid: _mid, high: _high)
        lock.unlock()
        return snap
    }
}

/// Gestor de voz bidireccional en tiempo real (con memoria, reanudación automática,
/// cambio de nombre de IA, título de chat editable, FFT multibanda y CoreHaptics).
final class NexusLiveVoiceManager: NSObject, ObservableObject {
    @Published var isConnected = false
    @Published var isConnecting = false
    @Published var isReconnecting = false
    @Published var isMuted = false
    @Published var isAiSpeaking = false
    @Published var liveState: Int = 0 // 0 conectando, 1 escuchando, 2 pensando, 3 hablando
    @Published var statusText = "Listo para hablar"
    @Published var sessionTitle = "Sesión de voz"
    @Published var userTranscript = ""
    @Published var aiTranscript = ""
    @Published var errorMessage: String? = nil
    @Published var isCameraEnabled = false
    @Published var isFrontCamera = true
    @Published var cameraError: String? = nil
    @Published var crisisDetected = false
    @Published var isMediationMode = false
    @Published var otherPersonName = "Otra persona"
    @Published var relationshipContext = "Pareja"
    @Published var debateListenMode = false
    @Published var speakerSelectionMode: Int = 0 // 0 Auto, 1 Usuario, 2 Otra persona
    @Published var detectedSpeakerLabel = ""
    @Published var isCalibratingVoice = false
    @Published var calibrationProgress: Double = 0.0
    @Published var calibrationStatusMessage: String? = nil
    @Published var hasVoiceCalibration: Bool = UserDefaults.standard.float(forKey: "nexus_user_voice_centroid_hz") > 80
    @Published var debateTensionLevel: Float = 0.0
    @Published var calmPauseSecondsRemaining: Int = 0
    @Published var vocalProsodyLabel: String = ""
    @Published var turnPace: String = UserDefaults.standard.string(forKey: "nexus_live_turn_pace") ?? "natural" // fast | natural | reflective
    @Published var isPushToTalkMode: Bool = false
    @Published var isHoldingToTalk: Bool = false
    @Published var showSubtitles: Bool = true
    @Published var useOrbVisualizer: Bool = false

    private var _sessionCommittedTurns: [(role: String, text: String)] = []
    private var _recentSwitchTimes: [CFAbsoluteTime] = []
    private var _tensionScore: Float = 0.0
    private var _lastProsodyUpdateAt: CFAbsoluteTime = 0
    private var _calmPauseTimer: Timer? = nil
    private var _wasMutedBeforeCalmPause = false

    private let voiceBaselineKey = "nexus_user_voice_centroid_hz"
    private var _userVoiceBaselineHz: Float = UserDefaults.standard.float(forKey: "nexus_user_voice_centroid_hz")
    private var _calibrationSamples: [Float] = []
    private var _calibrationStartTime: CFAbsoluteTime = 0
    private var _calibrationDeadline: CFAbsoluteTime = 0
    private var _isCalibratingFlag = false
    private var _mediationEnabledFlag = false
    private var _debateListenFlag = false
    private var _speakerSelectionFlag: Int = 0
    private var _userDisplayName = "Usuario"
    private var _otherDisplayName = "Otra persona"
    private var _relationshipFlag = "Pareja"
    private var _lastAutoSpeaker = ""
    private var _candidateSpeaker = ""
    private var _candidateSince: CFAbsoluteTime = 0
    private var _lastSentSpeakerCue = ""
    private var _currentSpeakerName = ""

    let cameraController = NexusLiveCameraController()

    /// Medidor espectral en tiempo real leído por Metal / Canvas a 60–120 fps.
    let levelMeter = LiveAudioLevelMeter()

    /// Callback disparado al consolidar cada turno completo (usuario, asistente).
    var onTurnCommitted: ((String, String) -> Void)?

    private let audioQueue = DispatchQueue(label: "com.nexus.aurea.audio", qos: .userInteractive)
    private let stateLock = NSLock()

    private var activeApi: NexusAPIClient?
    private var initialHistoryTurns: [(role: String, text: String)] = []
    private var memoryContextText: String = ""
    private var currentAssistantName: String = "Áurea"
    private var didInjectInitialHistory = false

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
    private var reconnectWorkItem: DispatchWorkItem?
    private var inactivityCheckTimer: DispatchSourceTimer?
    private var pingTimer: DispatchSourceTimer?

    private let prebufferMinBytes = 24000 * 2 * 160 / 1000 // ~160 ms PCM 24 kHz 16-bit mono
    private let pcmSendChunkBytes = 3200 // 100 ms PCM 16 kHz 16-bit mono
    private let echoTailSeconds: CFAbsoluteTime = 0.14

    private var _sessionGeneration: Int = 0
    private var _socketGeneration: Int = 0
    private var _pushToTalkFlag = false
    private var _holdingToTalkFlag = false
    private var _turnPaceFlag: String = UserDefaults.standard.string(forKey: "nexus_live_turn_pace") ?? "natural"
    private var _isReconnectingFlag = false
    private var _stoppedState = true
    private var _mutedState = false
    private var _setupCompleteState = false
    private var _usingExternalHeadsetState = false
    private var _playbackEndTimeState: CFAbsoluteTime = 0
    private var _audioStarted = false
    private var _resamplePhase: Double = 0.0
    private var _resumptionHandle: String? = nil
    private var _lastClientActivityAt: CFAbsoluteTime = CFAbsoluteTimeGetCurrent()
    private var _reconnectAttempts: Int = 0
    private var _currentUserUtterance: String = ""
    private var _currentAiUtterance: String = ""
    private var _lastCommittedUser: String = ""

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

    func startSession(
        api: NexusAPIClient,
        title: String? = nil,
        history: [(role: String, text: String)] = [],
        memoryContext: String = ""
    ) {
        if isConnecting || isConnected { return }

        stateLock.lock()
        _sessionGeneration += 1
        let gen = _sessionGeneration
        _stoppedState = false
        _mutedState = false
        _setupCompleteState = false
        _playbackEndTimeState = 0
        _audioStarted = false
        _resamplePhase = 0.0
        _resumptionHandle = nil
        _reconnectAttempts = 0
        _currentUserUtterance = ""
        _currentAiUtterance = ""
        _lastCommittedUser = ""
        _lastClientActivityAt = CFAbsoluteTimeGetCurrent()
        stateLock.unlock()

        self.activeApi = api
        self.initialHistoryTurns = Array(history.suffix(10))
        self.memoryContextText = memoryContext
        self.currentAssistantName = api.aiAssistantName
        let cleanUserName = api.currentUserName.trimmingCharacters(in: .whitespacesAndNewlines)
        stateLock.lock()
        _userDisplayName = cleanUserName.isEmpty ? "Usuario" : String(cleanUserName.prefix(40))
        if _currentSpeakerName.isEmpty { _currentSpeakerName = _userDisplayName }
        stateLock.unlock()
        self.didInjectInitialHistory = false
        if let t = title?.trimmingCharacters(in: .whitespacesAndNewlines), !t.isEmpty {
            self.sessionTitle = t
        }
        levelMeter.reset()

        DispatchQueue.main.async {
            self.errorMessage = nil
            self.isConnecting = true
            self.isReconnecting = false
            self.isMuted = false
            self.isAiSpeaking = false
            self.liveState = 0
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
                    self.liveState = 0
                    self.statusText = "Permiso de micrófono requerido"
                    self.errorMessage = "Activa el micrófono en Ajustes > Nexus para hablar."
                }
                return
            }

            self.connectWithToken(api: api, resumeHandle: nil, gen: gen)
        }
    }

    private func connectWithToken(api: NexusAPIClient, resumeHandle: String?, gen: Int) {
        guard isActive(gen: gen) else { return }
        DispatchQueue.main.async {
            guard self.isActive(gen: gen) else { return }
            self.statusText = resumeHandle == nil ? "Conectando con \(self.currentAssistantName)..." : "Reconectando..."
            self.liveState = 0
        }

        Task {
            let memCtx = self.memoryContextText.isEmpty
                ? NexusMemoryStore.buildMemoryContext(query: self.sessionTitle, limit: 6)
                : self.memoryContextText
            let result = await api.requestLiveVoiceToken(
                assistantName: self.currentAssistantName,
                sessionTitle: self.sessionTitle,
                memoryContext: memCtx,
                resumeHandle: resumeHandle,
                visionEnabled: self.isCameraEnabled,
                sessionMode: self.isMediationMode ? "mediation" : "individual",
                otherPersonName: self.otherPersonName,
                relationshipContext: self.relationshipContext,
                debateListenMode: self.debateListenMode,
                turnPace: self._turnPaceFlag
            )
            guard self.isActive(gen: gen) else { return }
            if let err = result.error, !err.isEmpty {
                await MainActor.run {
                    guard self.isActive(gen: gen) else { return }
                    self.isConnecting = false
                    self.isReconnecting = false
                    self.statusText = "No se pudo conectar"
                    self.errorMessage = err
                }
                return
            }
            guard let url = URL(string: result.wsUrl), !result.wsUrl.isEmpty else {
                await MainActor.run {
                    guard self.isActive(gen: gen) else { return }
                    self.isConnecting = false
                    self.isReconnecting = false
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

    private func scheduleReconnect(gen: Int, reason: String) {
        guard isActive(gen: gen), let api = activeApi else { return }
        // Evitar múltiples reconexiones simultáneas en cascada
        if _isReconnectingFlag { return }
        let attempts = _reconnectAttempts
        if attempts >= 4 {
            handleConnectionError(reason, gen: gen)
            return
        }
        _isReconnectingFlag = true
        _reconnectAttempts += 1
        // Invalidar el socket anterior inmediatamente para que su cancelación nunca vuelva a disparar reconexión
        _socketGeneration += 1
        pingTimer?.cancel()
        pingTimer = nil
        webSocketTask?.cancel(with: .normalClosure, reason: nil)
        webSocketTask = nil
        urlSession?.invalidateAndCancel()
        urlSession = nil

        let handle = _resumptionHandle
        let delaySec = min(4.0, 0.9 * Double(attempts + 1))

        DispatchQueue.main.async {
            guard self.isActive(gen: gen) else { return }
            self.isReconnecting = true
            self.isConnecting = true
            self.isAiSpeaking = false
            self.liveState = 0
            self.statusText = "Reconectando..."
        }

        reconnectWorkItem?.cancel()
        let work = DispatchWorkItem { [weak self] in
            guard let self = self, self.isActive(gen: gen) else { return }
            self.connectWithToken(api: api, resumeHandle: handle, gen: gen)
        }
        reconnectWorkItem = work
        audioQueue.asyncAfter(deadline: .now() + delaySec, execute: work)
    }

    func setTurnPace(_ pace: String) {
        let valid = ["fast", "natural", "reflective"].contains(pace) ? pace : "natural"
        UserDefaults.standard.set(valid, forKey: "nexus_live_turn_pace")
        stateLock.lock()
        _turnPaceFlag = valid
        stateLock.unlock()
        DispatchQueue.main.async {
            self.turnPace = valid
        }
        // Si ya está conectado, reconectar silenciosamente con el nuevo tiempo de silencio
        let gen = sessionGeneration
        if isActive(gen: gen) && setupCompleteFlag {
            audioQueue.async { [weak self] in
                self?.scheduleReconnect(gen: gen, reason: "Ajustando ritmo de conversación")
            }
        }
    }

    func setPushToTalkMode(_ enabled: Bool) {
        stateLock.lock()
        _pushToTalkFlag = enabled
        _holdingToTalkFlag = false
        stateLock.unlock()
        DispatchQueue.main.async {
            self.isPushToTalkMode = enabled
            self.isHoldingToTalk = false
        }
    }

    func setHoldingToTalk(_ holding: Bool) {
        stateLock.lock()
        _holdingToTalkFlag = holding
        stateLock.unlock()
        DispatchQueue.main.async {
            self.isHoldingToTalk = holding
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

    private func teardownResourcesOnAudioQueue(keepAudioEngine: Bool = false) {
        _socketGeneration += 1
        reconnectWorkItem?.cancel()
        reconnectWorkItem = nil
        inactivityCheckTimer?.cancel()
        inactivityCheckTimer = nil
        pingTimer?.cancel()
        pingTimer = nil
        prebufferFlushWorkItem?.cancel()
        prebufferFlushWorkItem = nil
        aiSpeakingDoneWorkItem?.cancel()
        aiSpeakingDoneWorkItem = nil
        pendingPlaybackPCM.removeAll(keepingCapacity: false)
        pendingMicPCM.removeAll(keepingCapacity: false)
        isBufferingTurn = true

        if !keepAudioEngine {
            NotificationCenter.default.removeObserver(self, name: AVAudioSession.routeChangeNotification, object: nil)
            NotificationCenter.default.removeObserver(self, name: AVAudioSession.interruptionNotification, object: nil)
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
        }

        webSocketTask?.cancel(with: .normalClosure, reason: nil)
        webSocketTask = nil
        urlSession?.invalidateAndCancel()
        urlSession = nil
    }

    private func openWebSocketAndAudio(url: URL, setupMessage: String?, gen: Int) {
        guard isActive(gen: gen) else { return }
        teardownResourcesOnAudioQueue(keepAudioEngine: _audioStarted)
        _isReconnectingFlag = false
        _socketGeneration += 1
        let sockGen = _socketGeneration

        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 60
        config.timeoutIntervalForResource = 0
        config.waitsForConnectivity = true
        let session = URLSession(configuration: config)
        self.urlSession = session

        let task = session.webSocketTask(with: url)
        self.webSocketTask = task
        task.resume()

        if let setup = setupMessage, !setup.isEmpty {
            task.send(.string(setup)) { [weak self] error in
                guard let self = self, self.isActive(gen: gen) else { return }
                self.audioQueue.async {
                    guard self.isActive(gen: gen), self._socketGeneration == sockGen else { return }
                    if let error = error {
                        self.scheduleReconnect(gen: gen, reason: "Error iniciando sesión: \(error.localizedDescription)")
                    }
                }
            }
        }

        startPingKeepalive(gen: gen, sockGen: sockGen)
        startInactivityWatchdog(gen: gen)
        receiveLoop(gen: gen, sockGen: sockGen)
        if !_audioStarted {
            setupAndStartAudio(gen: gen)
        }
    }

    private func startPingKeepalive(gen: Int, sockGen: Int) {
        pingTimer?.cancel()
        let timer = DispatchSource.makeTimerSource(queue: audioQueue)
        timer.schedule(deadline: .now() + 15, repeating: 15)
        timer.setEventHandler { [weak self] in
            guard let self = self, self.isActive(gen: gen), self._socketGeneration == sockGen else { return }
            self.webSocketTask?.sendPing { [weak self] error in
                guard let self = self, error != nil else { return }
                self.audioQueue.async {
                    guard self.isActive(gen: gen), self._socketGeneration == sockGen else { return }
                    self.scheduleReconnect(gen: gen, reason: "Conexión interrumpida")
                }
            }
        }
        timer.resume()
        pingTimer = timer
    }

    private func startInactivityWatchdog(gen: Int) {
        inactivityCheckTimer?.cancel()
        let timer = DispatchSource.makeTimerSource(queue: audioQueue)
        timer.schedule(deadline: .now() + 20, repeating: 20)
        timer.setEventHandler { [weak self] in
            guard let self = self, self.isActive(gen: gen), self.setupCompleteFlag else { return }
            let idleSec = CFAbsoluteTimeGetCurrent() - self._lastClientActivityAt
            // Evitar el cierre silencioso del servidor tras 120s de inactividad
            if idleSec > 102 {
                self._lastClientActivityAt = CFAbsoluteTimeGetCurrent()
                self.scheduleReconnect(gen: gen, reason: "Pausa prolongada")
            }
        }
        timer.resume()
        inactivityCheckTimer = timer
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
            // Cancelación de eco por hardware (Apple Voice Processing AEC) para evitar que el altavoz se filtre al micrófono
            if #available(iOS 13.0, *) {
                try? inputNode.setVoiceProcessingEnabled(true)
            }
            inputNode.removeTap(onBus: 0)
            let hwFormat = inputNode.outputFormat(forBus: 0)
            guard hwFormat.sampleRate > 0 && hwFormat.channelCount > 0 else {
                handleConnectionError("El micrófono no está disponible en este momento.", gen: gen)
                return
            }

            inputNode.installTap(onBus: 0, bufferSize: 1024, format: nil) { [weak self] buffer, _ in
                guard let self = self, self.isActive(gen: gen) else { return }
                let count = Int(buffer.frameLength)
                let srcRate = buffer.format.sampleRate
                guard count > 0, srcRate > 0, let channelData = buffer.floatChannelData?[0] else { return }

                var monoSamples = [Float](repeating: 0, count: count)
                for i in 0..<count {
                    monoSamples[i] = channelData[i]
                }

                let now = CFAbsoluteTimeGetCurrent()
                let isAiPlaying = now < (self.playbackEndTime + self.echoTailSeconds)

                var rawMicRms: Float = 0
                vDSP_rmsqv(monoSamples, 1, &rawMicRms, vDSP_Length(count))
                let rawMicLevel = min(1.0, rawMicRms * 7.5)

                if !self.mutedFlag {
                    if !isAiPlaying {
                        self.levelMeter.updateFromSamples(floatSamples: monoSamples, sampleRate: srcRate, boost: 7.5)
                    }
                    let snap = self.levelMeter.readSpectrumDecayed()
                    if !isAiPlaying {
                        let hz = self.levelMeter.readVoiceCentroidHz()
                        if hz >= 85 {
                            self.processVoiceFrame(centroidHz: hz, level: snap.level)
                        }
                        if snap.level > 0.14 && (now - self._lastProsodyUpdateAt) > 1.2 {
                            self._lastProsodyUpdateAt = now
                            let label: String
                            if snap.high > 0.58 && snap.level > 0.52 {
                                label = "Tono tenso"
                            } else if snap.mid > 0.60 && snap.level > 0.44 {
                                label = "Ritmo acelerado"
                            } else if snap.level < 0.25 {
                                label = "Voz pausada"
                            } else {
                                label = "Tono sereno"
                            }
                            DispatchQueue.main.async {
                                if self.vocalProsodyLabel != label {
                                    self.vocalProsodyLabel = label
                                }
                            }
                        }
                    }
                }

                guard self.setupCompleteFlag && !self.mutedFlag else { return }
                self.stateLock.lock()
                let pttMode = self._pushToTalkFlag
                let pttHolding = self._holdingToTalkFlag
                self.stateLock.unlock()

                // Si Push-to-Talk está activo y no está presionando, enviar silencio limpio
                let pttBlocked = pttMode && !pttHolding
                // Barge-in real medido únicamente desde el micrófono físico (no desde el audio de la IA)
                let allowBargeIn = rawMicLevel > 0.42
                let sendSilence = pttBlocked || (!self.usingExternalHeadset && isAiPlaying && !allowBargeIn)

                self.audioQueue.async { [weak self] in
                    guard let self = self, self.isActive(gen: gen), self.setupCompleteFlag, !self.mutedFlag else { return }
                    if sendSilence {
                        let outSamples = max(1, Int((Double(count) * 16000.0 / max(1.0, srcRate)).rounded()))
                        self.enqueueAndSendMicPCM(Data(count: outSamples * 2), gen: gen)
                    } else {
                        let pcm = self.resampleFloatMonoToInt16_16k(samples: monoSamples, sourceRate: srcRate)
                        if !pcm.isEmpty {
                            self.enqueueAndSendMicPCM(pcm, gen: gen)
                        }
                    }
                }
            }

            NotificationCenter.default.removeObserver(self, name: AVAudioSession.routeChangeNotification, object: nil)
            NotificationCenter.default.removeObserver(self, name: AVAudioSession.interruptionNotification, object: nil)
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
            if !hasExternal {
                try? audioSession.overrideOutputAudioPort(.speaker)
            }
            player.play()

            self.audioEngine = engine
            self.playerNode = player
            self.pcmPlaybackFormat = playbackFormat
            self._audioStarted = true
        } catch {
            handleConnectionError("Error de audio: \(error.localizedDescription)", gen: gen)
        }
    }

    private func resampleFloatMonoToInt16_16k(samples: [Float], sourceRate: Double) -> Data {
        let srcCount = samples.count
        guard srcCount > 0, sourceRate > 0 else { return Data() }

        let targetRate = 16000.0
        let step = sourceRate / targetRate
        let applyAntiAlias = sourceRate > 20000.0
        var phase = max(0.0, _resamplePhase)
        var out = Data()
        out.reserveCapacity(Int(Double(srcCount) / max(0.5, step)) * 2 + 16)

        // Filtro paso-bajos FIR simétrico de 5 taps [0.1, 0.2, 0.4, 0.2, 0.1] para evitar aliasing 48->16 kHz
        func filteredSample(_ idx: Int) -> Float {
            guard applyAntiAlias && srcCount >= 5 else { return samples[idx] }
            let i0 = max(0, idx - 2)
            let i1 = max(0, idx - 1)
            let i3 = min(srcCount - 1, idx + 1)
            let i4 = min(srcCount - 1, idx + 2)
            return samples[i0] * 0.1 + samples[i1] * 0.2 + samples[idx] * 0.4 + samples[i3] * 0.2 + samples[i4] * 0.1
        }

        while phase < Double(srcCount) {
            let idx0 = Int(phase)
            let frac = Float(phase - Double(idx0))
            let s0 = filteredSample(idx0)
            let s1 = (idx0 + 1 < srcCount) ? filteredSample(idx0 + 1) : s0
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
        // Nunca llamar overrideOutputAudioPort aquí (dispara bucle infinito).
        let hasExternal = detectExternalOutput(session: AVAudioSession.sharedInstance())
        let prevExternal = usingExternalHeadset
        usingExternalHeadset = hasExternal

        guard let reasonRaw = notification.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt,
              let reason = AVAudioSession.RouteChangeReason(rawValue: reasonRaw) else { return }

        if (reason == .newDeviceAvailable || reason == .oldDeviceUnavailable) || prevExternal != hasExternal {
            let gen = sessionGeneration
            audioQueue.async { [weak self] in
                guard let self = self, self.isActive(gen: gen) else { return }
                if let oldEngine = self.audioEngine {
                    oldEngine.inputNode.removeTap(onBus: 0)
                    self.playerNode?.stop()
                    oldEngine.stop()
                }
                self.audioEngine = nil
                self.playerNode = nil
                self._audioStarted = false
                self.setupAndStartAudio(gen: gen)
            }
        }
    }

    @objc private func handleAudioInterruption(_ notification: Notification) {
        guard let info = notification.userInfo,
              let typeVal = info[AVAudioSessionInterruptionTypeKey] as? UInt,
              let type = AVAudioSession.InterruptionType(rawValue: typeVal) else { return }
        if type == .ended {
            let gen = sessionGeneration
            audioQueue.async { [weak self] in
                guard let self = self, self.isActive(gen: gen) else { return }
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
            _lastClientActivityAt = CFAbsoluteTimeGetCurrent()
            webSocketTask?.send(.string(jsonText)) { _ in }
        }
    }

    private func sendInitialHistoryIfNeeded(gen: Int) {
        guard !didInjectInitialHistory, !initialHistoryTurns.isEmpty else { return }
        didInjectInitialHistory = true

        let turnsPayload: [[String: Any]] = initialHistoryTurns.compactMap { item in
            let text = item.text.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !text.isEmpty else { return nil }
            return [
                "role": item.role == "model" ? "model" : "user",
                "parts": [["text": String(text.prefix(1000))]]
            ]
        }
        guard !turnsPayload.isEmpty else { return }

        let body: [String: Any] = [
            "clientContent": [
                "turns": turnsPayload,
                "turnComplete": false
            ]
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: body),
              let jsonStr = String(data: data, encoding: .utf8) else { return }
        _lastClientActivityAt = CFAbsoluteTimeGetCurrent()
        webSocketTask?.send(.string(jsonStr)) { _ in }
    }

    private func receiveLoop(gen: Int, sockGen: Int) {
        guard let task = webSocketTask, isActive(gen: gen), _socketGeneration == sockGen else { return }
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
                self.audioQueue.async {
                    guard self.isActive(gen: gen), self._socketGeneration == sockGen else { return }
                    if let data = payloadData {
                        self.handleIncomingJSON(data, gen: gen)
                    }
                    self.receiveLoop(gen: gen, sockGen: sockGen)
                }
            case .failure(let error):
                let nsErr = error as NSError
                // Ignorar cancelaciones intencionales al cerrar/renovar el socket
                if nsErr.domain == NSURLErrorDomain && nsErr.code == NSURLErrorCancelled {
                    return
                }
                self.audioQueue.async {
                    guard self.isActive(gen: gen), self._socketGeneration == sockGen else { return }
                    self.scheduleReconnect(gen: gen, reason: "Conexión interrumpida: \(error.localizedDescription)")
                }
            }
        }
    }

    private func appendTranscriptChunk(_ current: inout String, chunk: String) {
        guard !chunk.isEmpty else { return }
        if current.isEmpty {
            current = chunk
            return
        }
        let lastChar = current.last!
        let firstChar = chunk.first!
        let needsSpace = !lastChar.isWhitespace && !firstChar.isWhitespace &&
            lastChar != "-" && firstChar != "-" &&
            !".!?,;:)]}".contains(firstChar)
        if needsSpace && (lastChar.isLetter || lastChar.isNumber || ".!?,;:".contains(lastChar)) &&
            (firstChar.isLetter || firstChar.isNumber) {
            // Solo añade espacio si el chunk no es continuación obvia de sílaba (los chunks de Live suelen traer espacio inicial)
            if ".!?,;:".contains(lastChar) {
                current += " "
            }
        }
        current += chunk
    }

    private func flushCurrentSpeakerUtteranceIfMediation(previousSpeaker: String) {
        audioQueue.async { [weak self] in
            guard let self = self else { return }
            self.stateLock.lock()
            let medOn = self._mediationEnabledFlag
            self.stateLock.unlock()
            guard medOn else { return }
            let raw = self._currentUserUtterance.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !raw.isEmpty else { return }
            let tagged = raw.hasPrefix("[") ? raw : "[\(previousSpeaker)]: \(raw)"
            self._currentUserUtterance = ""
            self._lastCommittedUser = tagged
            DispatchQueue.main.async {
                self.userTranscript = ""
                self.onTurnCommitted?(tagged, "")
            }
        }
    }

    private func commitCurrentTurnIfNeeded(userOverride: String? = nil) {
        let rawUserText = (userOverride ?? _currentUserUtterance).trimmingCharacters(in: .whitespacesAndNewlines)
        let aiText = _currentAiUtterance.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !rawUserText.isEmpty || !aiText.isEmpty else { return }

        stateLock.lock()
        let medOn = _mediationEnabledFlag
        let speaker = _currentSpeakerName.isEmpty ? _userDisplayName : _currentSpeakerName
        stateLock.unlock()

        let userText: String
        if medOn && !rawUserText.isEmpty && !rawUserText.hasPrefix("[") {
            userText = "[\(speaker)]: \(rawUserText)"
        } else {
            userText = rawUserText
        }

        if !userText.isEmpty { _lastCommittedUser = userText }
        if !userText.isEmpty { _sessionCommittedTurns.append((role: "user", text: userText)) }
        if !aiText.isEmpty { _sessionCommittedTurns.append((role: "model", text: aiText)) }
        if _sessionCommittedTurns.count > 24 { _sessionCommittedTurns.removeFirst(_sessionCommittedTurns.count - 24) }
        _currentUserUtterance = ""
        _currentAiUtterance = ""

        DispatchQueue.main.async {
            self.onTurnCommitted?(userText, aiText)
        }
    }

    private func handleIncomingJSON(_ data: Data, gen: Int) {
        guard isActive(gen: gen),
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }

        if let sru = json["sessionResumptionUpdate"] as? [String: Any],
           let newHandle = sru["newHandle"] as? String, !newHandle.isEmpty {
            _resumptionHandle = newHandle
        }

        if json["goAway"] != nil {
            scheduleReconnect(gen: gen, reason: "Renovando sesión de voz...")
            return
        }

        if json["setupComplete"] != nil {
            setupCompleteFlag = true
            _reconnectAttempts = 0
            _isReconnectingFlag = false
            _lastClientActivityAt = CFAbsoluteTimeGetCurrent()
            if !_audioStarted {
                setupAndStartAudio(gen: gen)
            }
            if _resumptionHandle == nil {
                sendInitialHistoryIfNeeded(gen: gen)
            }
            NexusLiveHaptics.shared.playConnect()
            NexusSoundEngine.shared.playLiveConnect()
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.isConnecting = false
                self.isReconnecting = false
                self.isConnected = true
                self.liveState = self.mutedFlag ? 1 : 1
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "\(self.currentAssistantName) te escucha"
            }
            return
        }

        guard let serverContent = json["serverContent"] as? [String: Any] else { return }

        if let interrupted = serverContent["interrupted"] as? Bool, interrupted {
            let now = CFAbsoluteTimeGetCurrent()
            prebufferFlushWorkItem?.cancel()
            aiSpeakingDoneWorkItem?.cancel()
            pendingPlaybackPCM.removeAll(keepingCapacity: true)
            isBufferingTurn = true
            playbackEndTime = now
            playerNode?.stop()
            playerNode?.play()
            commitCurrentTurnIfNeeded()
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.isAiSpeaking = false
                self.liveState = 1
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "\(self.currentAssistantName) te escucha"
            }
            return
        }

        if let inputTx = serverContent["inputTranscription"] as? [String: Any],
           let text = inputTx["text"] as? String, !text.isEmpty {
            appendTranscriptChunk(&_currentUserUtterance, chunk: text)
            let display = _currentUserUtterance.trimmingCharacters(in: .whitespacesAndNewlines)
            let hasCrisis = NexusCrisisDetector.containsCrisisSignal(display)
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.userTranscript = display
                if hasCrisis {
                    self.crisisDetected = true
                }
                if !self.isAiSpeaking {
                    self.liveState = 2 // pensando
                }
            }
        }

        if let outputTx = serverContent["outputTranscription"] as? [String: Any],
           let text = outputTx["text"] as? String, !text.isEmpty {
            appendTranscriptChunk(&_currentAiUtterance, chunk: text)
            let display = _currentAiUtterance.trimmingCharacters(in: .whitespacesAndNewlines)
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.aiTranscript = display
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
            flushPendingPlaybackBuffer(gen: gen)
            commitCurrentTurnIfNeeded()
            scheduleAiSpeakingDone(gen: gen)
        }
    }

    private func playIncomingPCM24k(_ pcmData: Data, gen: Int) {
        guard isActive(gen: gen), pcmData.count >= 4 else { return }
        let evenCount = pcmData.count - (pcmData.count % 2)
        guard evenCount >= 2 else { return }
        pendingPlaybackPCM.append(pcmData.prefix(evenCount))

        prebufferFlushWorkItem?.cancel()

        let minChunkToEmit = isBufferingTurn ? prebufferMinBytes : 4800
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

        var floatSamples = [Float](repeating: 0, count: sampleCount)
        for i in 0..<sampleCount {
            let lo = UInt16(pcmBytes[i * 2])
            let hi = UInt16(pcmBytes[i * 2 + 1])
            let leSample = Int16(bitPattern: lo | (hi << 8))
            let floatSample = Float(leSample) / 32768.0
            floatPtr[i] = floatSample
            floatSamples[i] = floatSample
        }

        levelMeter.updateFromSamples(floatSamples: floatSamples, sampleRate: 24000.0, boost: 5.5)

        let now = CFAbsoluteTimeGetCurrent()
        let wasSpeaking = now < playbackEndTime
        let duration = Double(sampleCount) / 24000.0
        playbackEndTime = max(now, playbackEndTime) + duration

        if !wasSpeaking {
            NexusLiveHaptics.shared.playTurnSwitch()
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                if !self.isConnected {
                    self.isConnected = true
                    self.isConnecting = false
                }
                self.isAiSpeaking = true
                self.liveState = 3
                self.statusText = "\(self.currentAssistantName) está hablando"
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
                self.liveState = 1
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "\(self.currentAssistantName) te escucha"
            }
        }
        aiSpeakingDoneWorkItem = doneItem
        audioQueue.asyncAfter(deadline: .now() + remaining, execute: doneItem)
    }

    /// Permite interrumpir a la IA inmediatamente con un toque (ideal sin audífonos / altavoz).
    func interruptAiNow() {
        let gen = sessionGeneration
        NexusLiveHaptics.shared.playInterrupt()
        audioQueue.async { [weak self] in
            guard let self = self, self.isActive(gen: gen) else { return }
            self.prebufferFlushWorkItem?.cancel()
            self.aiSpeakingDoneWorkItem?.cancel()
            self.pendingPlaybackPCM.removeAll(keepingCapacity: true)
            self.isBufferingTurn = true
            self.playbackEndTime = 0
            self.playerNode?.stop()
            self.playerNode?.play()
            self.commitCurrentTurnIfNeeded()
            DispatchQueue.main.async {
                guard self.isActive(gen: gen) else { return }
                self.isAiSpeaking = false
                self.liveState = 1
                self.statusText = self.mutedFlag ? "Micrófono en silencio" : "\(self.currentAssistantName) te escucha"
            }
        }
    }

    private func sendSessionContextCue(_ text: String, turnComplete: Bool = false) {
        let gen = sessionGeneration
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        let payload: [String: Any] = [
            "clientContent": [
                "turns": [
                    ["role": "user", "parts": [["text": clean]]]
                ],
                "turnComplete": turnComplete
            ]
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: payload),
              let jsonStr = String(data: data, encoding: .utf8) else { return }
        audioQueue.async { [weak self] in
            guard let self = self, self.isActive(gen: gen), self.setupCompleteFlag else { return }
            self._lastClientActivityAt = CFAbsoluteTimeGetCurrent()
            self.webSocketTask?.send(.string(jsonStr)) { _ in }
        }
    }

    private func processVoiceFrame(centroidHz: Float, level: Float) {
        let now = CFAbsoluteTimeGetCurrent()
        var progressToEmit: Double? = nil
        var finishedCalibrationHz: Float? = nil
        var timedOutCalibration = false
        var speakerToEmit: String? = nil
        var previousSpeakerToFlush: String? = nil

        stateLock.lock()
        if _isCalibratingFlag {
            if level > 0.10 && centroidHz >= 85 && centroidHz <= 1150 {
                _calibrationSamples.append(centroidHz)
            }
            let elapsed = max(0, now - _calibrationStartTime)
            let countFrac = Double(_calibrationSamples.count) / 22.0
            let timeFrac = elapsed / 2.2
            progressToEmit = min(1.0, max(countFrac, timeFrac))

            if _calibrationSamples.count >= 22 || (elapsed >= 2.2 && _calibrationSamples.count >= 6) {
                let sorted = _calibrationSamples.sorted()
                let trim = sorted.count >= 6 ? max(1, sorted.count / 6) : 0
                let core = Array(sorted[trim..<(sorted.count - trim)])
                let avg = core.reduce(0, +) / Float(max(1, core.count))
                _userVoiceBaselineHz = avg
                _isCalibratingFlag = false
                _calibrationSamples.removeAll()
                finishedCalibrationHz = avg
            } else if now >= _calibrationDeadline {
                _isCalibratingFlag = false
                _calibrationSamples.removeAll()
                timedOutCalibration = true
            }
        } else if _mediationEnabledFlag && _speakerSelectionFlag == 0 && _userVoiceBaselineHz > 80 && level > 0.14 && centroidHz >= 85 {
            // Actualizar termómetro de tensión por energía vocal sostenida
            let energyBump: Float = level > 0.58 ? 0.055 : (level > 0.42 ? 0.015 : -0.025)
            _tensionScore = max(0.0, min(1.0, _tensionScore + energyBump))
            let tensionSnap = _tensionScore
            DispatchQueue.main.async { self.debateTensionLevel = tensionSnap }

            let tolerance = max(Float(48.0), _userVoiceBaselineHz * 0.22)
            let candidate = abs(centroidHz - _userVoiceBaselineHz) <= tolerance ? _userDisplayName : _otherDisplayName
            if candidate != _candidateSpeaker {
                _candidateSpeaker = candidate
                _candidateSince = now
            } else if candidate != _lastAutoSpeaker && (now - _candidateSince) >= 0.65 {
                let prev = _currentSpeakerName.isEmpty ? _userDisplayName : _currentSpeakerName
                if prev != candidate && !_lastAutoSpeaker.isEmpty {
                    previousSpeakerToFlush = prev
                    _recentSwitchTimes.append(now)
                    _recentSwitchTimes = _recentSwitchTimes.filter { now - $0 < 20.0 }
                    if _recentSwitchTimes.count >= 4 {
                        _tensionScore = min(1.0, _tensionScore + 0.18)
                    }
                }
                _lastAutoSpeaker = candidate
                _currentSpeakerName = candidate
                if _lastSentSpeakerCue != candidate {
                    _lastSentSpeakerCue = candidate
                    speakerToEmit = candidate
                }
            }
        }
        stateLock.unlock()

        if let avg = finishedCalibrationHz {
            UserDefaults.standard.set(avg, forKey: voiceBaselineKey)
            DispatchQueue.main.async {
                self.isCalibratingVoice = false
                self.calibrationProgress = 1.0
                self.hasVoiceCalibration = true
                self.calibrationStatusMessage = "Voz calibrada correctamente."
                NexusHaptics.light()
            }
        } else if timedOutCalibration {
            DispatchQueue.main.async {
                self.isCalibratingVoice = false
                self.calibrationProgress = 0.0
                self.calibrationStatusMessage = "No se detectó tu voz; habla más cerca e inténtalo de nuevo."
            }
        } else if let p = progressToEmit {
            DispatchQueue.main.async {
                self.calibrationProgress = p
            }
        }

        if let prevSpeaker = previousSpeakerToFlush {
            flushCurrentSpeakerUtteranceIfMediation(previousSpeaker: prevSpeaker)
        }
        if let speaker = speakerToEmit {
            DispatchQueue.main.async {
                self.detectedSpeakerLabel = speaker
            }
            sendSessionContextCue("[Hablante activo ahora: \(speaker)]", turnComplete: false)
        }
    }

    func startVoiceCalibration() {
        guard isConnected else {
            DispatchQueue.main.async {
                self.calibrationStatusMessage = "Inicia la sesión de voz primero para calibrar."
            }
            return
        }
        if isMuted {
            toggleMute()
        }
        let now = CFAbsoluteTimeGetCurrent()
        stateLock.lock()
        _isCalibratingFlag = true
        _calibrationSamples.removeAll()
        _calibrationStartTime = now
        _calibrationDeadline = now + 3.6
        stateLock.unlock()

        DispatchQueue.main.async {
            self.isCalibratingVoice = true
            self.calibrationProgress = 0.05
            self.calibrationStatusMessage = "Habla con normalidad durante 2 segundos..."
        }
        NexusHaptics.light()
    }

    func setSpeakerSelection(_ mode: Int) {
        let clamped = max(0, min(2, mode))
        stateLock.lock()
        let prevSpeaker = _currentSpeakerName.isEmpty ? _userDisplayName : _currentSpeakerName
        _speakerSelectionFlag = clamped
        let label: String
        let cueName: String?
        if clamped == 1 {
            label = _userDisplayName
            _currentSpeakerName = _userDisplayName
            _lastSentSpeakerCue = _userDisplayName
            cueName = _userDisplayName
        } else if clamped == 2 {
            label = _otherDisplayName
            _currentSpeakerName = _otherDisplayName
            _lastSentSpeakerCue = _otherDisplayName
            cueName = _otherDisplayName
        } else {
            label = _lastAutoSpeaker.isEmpty ? "" : _lastAutoSpeaker
            cueName = nil
        }
        stateLock.unlock()

        if let newSpeaker = cueName, newSpeaker != prevSpeaker {
            flushCurrentSpeakerUtteranceIfMediation(previousSpeaker: prevSpeaker)
        }
        DispatchQueue.main.async {
            self.speakerSelectionMode = clamped
            self.detectedSpeakerLabel = label
        }
        if let name = cueName {
            sendSessionContextCue("[Hablante activo ahora: \(name)]", turnComplete: false)
        }
        NexusHaptics.light()
    }

    func configureMediation(enabled: Bool, otherName: String, relationship: String, debateMode: Bool) {
        let cleanOther = String(otherName.trimmingCharacters(in: .whitespacesAndNewlines).prefix(40))
        let finalOther = cleanOther.isEmpty ? "Otra persona" : cleanOther
        let cleanRel = String(relationship.trimmingCharacters(in: .whitespacesAndNewlines).prefix(40))
        let finalRel = cleanRel.isEmpty ? "Pareja" : cleanRel

        stateLock.lock()
        let wasEnabled = _mediationEnabledFlag
        _mediationEnabledFlag = enabled
        _otherDisplayName = finalOther
        _relationshipFlag = finalRel
        _debateListenFlag = enabled && debateMode
        _lastAutoSpeaker = ""
        _candidateSpeaker = ""
        _lastSentSpeakerCue = ""
        if !enabled {
            _speakerSelectionFlag = 0
            _currentSpeakerName = _userDisplayName
        }
        let userLabel = _userDisplayName
        stateLock.unlock()

        DispatchQueue.main.async {
            self.isMediationMode = enabled
            self.otherPersonName = finalOther
            self.relationshipContext = finalRel
            self.debateListenMode = enabled && debateMode
            if !enabled {
                self.speakerSelectionMode = 0
                self.detectedSpeakerLabel = ""
            }
        }

        if isConnected {
            if enabled {
                let debateNote = debateMode
                    ? " [MODO DEBATE: ESCUCHA ACTIVA SIN INTERRUMPIR hasta recibir solicitud de intervención]"
                    : " [MODO MEDIACIÓN INTERACTIVA: responde con ritmo pausado y neutral]"
                sendSessionContextCue("[MODO MEDIACIÓN 2 VOCES ACTIVADO] Participantes: \"\(userLabel)\" y \"\(finalOther)\" (\(finalRel)). Diferencia ambas voces y trabaja el caso con terapia sistémica neutral (EFT, Gottman y CNV).\(debateNote)", turnComplete: false)
            } else if wasEnabled {
                sendSessionContextCue("[MODO MEDIACIÓN 2 VOCES DESACTIVADO] Vuelve a conversación individual cálida y enfocada en \(userLabel).", turnComplete: false)
            }
        }
        NexusHaptics.light()
    }

    func toggleDebateListenMode() {
        guard isMediationMode else { return }
        let next = !debateListenMode
        stateLock.lock()
        _debateListenFlag = next
        stateLock.unlock()
        debateListenMode = next
        let cue = next
            ? "[MODO DEBATE: ESCUCHA ACTIVA] Quédate en silencio analizando ambas posturas, emociones y patrones SIN interrumpir hasta que te lo pidamos."
            : "[MODO MEDIACIÓN INTERACTIVA] Puedes intervenir de forma breve, neutral y equilibrada entre ambos."
        sendSessionContextCue(cue, turnComplete: false)
        NexusHaptics.light()
    }

    func requestTherapeuticMediationNow() {
        if isAiSpeaking {
            interruptAiNow()
        }
        stateLock.lock()
        let uName = _userDisplayName
        let oName = _otherDisplayName
        let rel = _relationshipFlag
        stateLock.unlock()
        let prompt = "[SOLICITUD DE INTERVENCIÓN TERAPÉUTICA] Intervén ahora como terapeuta sistémico neutral entre \(uName) y \(oName) (\(rel)). 1) Valida brevemente la emoción central de ambos por nombre. 2) Señala con tacto la dinámica o ciclo relacional que observas. 3) Formula una pregunta circular de empatía para avanzar y desescalar."
        sendSessionContextCue(prompt, turnComplete: true)
        NexusLiveHaptics.shared.playTurnSwitch()
    }

    func requestCaseSummaryAndPlan() {
        if isAiSpeaking {
            interruptAiNow()
        }
        stateLock.lock()
        let uName = _userDisplayName
        let oName = _otherDisplayName
        let rel = _relationshipFlag
        stateLock.unlock()
        let prompt = "[SOLICITUD DE RESUMEN Y PLAN DEL CASO] Realiza un resumen terapéutico claro del caso entre \(uName) y \(oName) (\(rel)): postura y necesidad de cada uno, patrón relacional detectado, y 2 micro-acuerdos concretos y verificables para trabajar esta semana."
        sendSessionContextCue(prompt, turnComplete: true)
        NexusLiveHaptics.shared.playTurnSwitch()
    }

    func startCalmPause30s() {
        _calmPauseTimer?.invalidate()
        _wasMutedBeforeCalmPause = isMuted
        if !isMuted { toggleMute() }
        if isAiSpeaking { interruptAiNow() }
        calmPauseSecondsRemaining = 30
        NexusHaptics.light()
        _calmPauseTimer = Timer.scheduledTimer(withTimeInterval: 1.0, repeats: true) { [weak self] timer in
            guard let self = self else { timer.invalidate(); return }
            if self.calmPauseSecondsRemaining <= 1 {
                timer.invalidate()
                self._calmPauseTimer = nil
                self.calmPauseSecondsRemaining = 0
                self._tensionScore = 0.0
                self.debateTensionLevel = 0.0
                if !self._wasMutedBeforeCalmPause && self.isMuted {
                    self.toggleMute()
                }
                NexusHaptics.success()
            } else {
                self.calmPauseSecondsRemaining -= 1
            }
        }
    }

    func cancelCalmPause() {
        _calmPauseTimer?.invalidate()
        _calmPauseTimer = nil
        calmPauseSecondsRemaining = 0
        if !_wasMutedBeforeCalmPause && isMuted {
            toggleMute()
        }
    }

    func switchVoiceAndReconnect(_ newVoice: String) {
        let clean = newVoice.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty, let api = activeApi else { return }
        if api.aiVoiceName == clean { return }
        api.aiVoiceName = clean
        NexusHaptics.light()
        if isConnected || isConnecting {
            let gen = sessionGeneration
            DispatchQueue.main.async {
                self.isReconnecting = true
                self.isConnecting = true
                self.statusText = "Cambiando voz a \(clean)..."
            }
            audioQueue.async { [weak self] in
                guard let self = self, self.isActive(gen: gen) else { return }
                self.teardownResourcesOnAudioQueue(keepAudioEngine: self._audioStarted)
                self._resumptionHandle = nil
                self.didInjectInitialHistory = false
                self.connectWithToken(api: api, resumeHandle: nil, gen: gen)
            }
        }
    }

    func updateAssistantName(_ newName: String) {
        let clean = String(newName.trimmingCharacters(in: .whitespacesAndNewlines).prefix(32))
        guard !clean.isEmpty else { return }
        currentAssistantName = clean
        DispatchQueue.main.async {
            if self.isConnected && !self.isMuted && !self.isAiSpeaking {
                self.statusText = "\(clean) te escucha"
            } else if self.isAiSpeaking {
                self.statusText = "\(clean) está hablando"
            }
        }
        if isConnected && setupCompleteFlag {
            sendSessionContextCue("[ACTUALIZACIÓN DE IDENTIDAD]: El usuario acaba de cambiar tu nombre. A partir de este momento tu ÚNICO nombre es \"\(clean)\". Olvida cualquier nombre anterior (como Áurea o Nexus) y preséntate siempre como \(clean).", turnComplete: false)
        }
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
            statusText = speaking ? "\(currentAssistantName) está hablando" : "Micrófono en silencio"
        } else {
            _lastClientActivityAt = CFAbsoluteTimeGetCurrent()
            statusText = speaking ? "\(currentAssistantName) está hablando" : "\(currentAssistantName) te escucha"
        }
        NexusHaptics.light()
    }

    func toggleCamera() {
        if isCameraEnabled {
            isCameraEnabled = false
            cameraError = nil
            cameraController.stop()
            NexusHaptics.light()
            return
        }
        cameraController.onFrame = { [weak self] jpegData in
            self?.sendVideoFrame(jpegData)
        }
        cameraController.start(front: isFrontCamera) { [weak self] ok, errMsg in
            guard let self = self else { return }
            if ok {
                self.isCameraEnabled = true
                self.cameraError = nil
                self.notifyVisionModeChanged(enabled: true)
            } else {
                self.isCameraEnabled = false
                self.cameraError = errMsg
            }
        }
        NexusHaptics.light()
    }

    func flipCamera() {
        isFrontCamera.toggle()
        cameraController.flipCamera(front: isFrontCamera)
        NexusHaptics.light()
    }

    func switchLiveTaskMode(_ mode: String) {
        NexusHaptics.light()
        NexusSoundEngine.shared.playSoftTap()
        let instruction: String
        switch mode {
        case "solver":
            instruction = "[CAMBIO DE MODO EN VIVO: RESOLUTOR DE TAREAS Y CÁMARA] A partir de ahora actúa como resolutor experto directo: lee lo que aparezca en cámara o se dicte por voz y entrega primero la respuesta exacta verificada y luego el paso a paso."
        case "exam":
            instruction = "[CAMBIO DE MODO EN VIVO: PONME A PRUEBA / CASO EN VIVO] Inicia de inmediato una evaluación oral interactiva. Pregunta qué tema o caso psicológico quiere practicar (o propón uno clínico realista ahora mismo), haz una pregunta a la vez, repregunta si es superficial y al final da nota del 1 al 10."
        default:
            instruction = "[CAMBIO DE MODO EN VIVO: CONVERSACIÓN LIBRE] Vuelve a conversación natural fluida, cercana y reflexiva."
        }
        let payload: [String: Any] = [
            "clientContent": [
                "turns": [
                    ["role": "user", "parts": [["text": instruction]]]
                ],
                "turnComplete": true
            ]
        ]
        sendRawJSON(payload, gen: sessionGeneration)
    }

    func captureCameraHDNow() {
        guard isCameraEnabled else { return }
        NexusHaptics.medium()
        NexusSoundEngine.shared.playSoftTap()
        cameraController.captureHighResFrame()
        let payload: [String: Any] = [
            "clientContent": [
                "turns": [
                    [
                        "role": "user",
                        "parts": [["text": "[CAPTURA HD EN VIVO]: Acabo de capturar una foto en alta definición con la cámara. Lee todo el texto, ejercicio o caso visible y dame la solución exacta paso a paso."]]
                    ]
                ],
                "turnComplete": true
            ]
        ]
        sendRawJSON(payload, gen: sessionGeneration)
    }

    private func notifyVisionModeChanged(enabled: Bool) {
        let gen = sessionGeneration
        guard enabled else { return }
        let note = "Nota de sesión: El usuario acaba de activar su cámara emocional opcional para que puedas observar sus expresiones faciales, mirada, postura y gestos con calidez y empatía."
        let payload: [String: Any] = [
            "clientContent": [
                "turns": [
                    ["role": "user", "parts": [["text": note]]]
                ],
                "turnComplete": false
            ]
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: payload),
              let jsonStr = String(data: data, encoding: .utf8) else { return }
        audioQueue.async { [weak self] in
            guard let self = self, self.isActive(gen: gen), self.setupCompleteFlag else { return }
            self.webSocketTask?.send(.string(jsonStr)) { _ in }
        }
    }

    func sendVideoFrame(_ jpegData: Data) {
        let gen = sessionGeneration
        guard isActive(gen: gen), setupCompleteFlag else { return }
        let b64 = jpegData.base64EncodedString()
        let jsonStr = "{\"realtimeInput\":{\"video\":{\"mimeType\":\"image/jpeg\",\"data\":\"\(b64)\"}}}"
        audioQueue.async { [weak self] in
            guard let self = self, self.isActive(gen: gen), self.setupCompleteFlag else { return }
            self.webSocketTask?.send(.string(jsonStr)) { _ in }
        }
    }

    private func handleConnectionError(_ message: String, gen: Int) {
        guard isActive(gen: gen) else { return }
        setupCompleteFlag = false
        playbackEndTime = 0
        levelMeter.reset()
        DispatchQueue.main.async {
            guard self.isActive(gen: gen) else { return }
            self.isConnecting = false
            self.isReconnecting = false
            self.isConnected = false
            self.isAiSpeaking = false
            self.liveState = 0
            self.errorMessage = message
            self.statusText = "Sesión interrumpida"
        }
    }

    func stopSession() {
        _calmPauseTimer?.invalidate()
        _calmPauseTimer = nil
        let finalUser = _currentUserUtterance
        let finalAi = _currentAiUtterance
        var turnsSnapshot = _sessionCommittedTurns
        let wasMediation = isMediationMode
        let partnerSnapshot = otherPersonName
        let relSnapshot = relationshipContext
        let titleSnapshot = sessionTitle
        let apiRef = activeApi
        if !finalUser.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            turnsSnapshot.append((role: "user", text: finalUser))
        }
        if !finalAi.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            turnsSnapshot.append((role: "model", text: finalAi))
        }

        stateLock.lock()
        _sessionGeneration += 1
        _stoppedState = true
        _setupCompleteState = false
        _mutedState = false
        _playbackEndTimeState = 0
        _currentUserUtterance = ""
        _currentAiUtterance = ""
        _sessionCommittedTurns.removeAll()
        _recentSwitchTimes.removeAll()
        _tensionScore = 0.0
        stateLock.unlock()

        levelMeter.reset()
        cameraController.stop()

        if !finalUser.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
            !finalAi.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            DispatchQueue.main.async {
                self.onTurnCommitted?(finalUser, finalAi)
            }
        }

        if let apiClient = apiRef, turnsSnapshot.count >= 2 {
            Task.detached(priority: .utility) {
                if let summary = await apiClient.generateSessionSummary(
                    sessionTitle: titleSnapshot,
                    turns: turnsSnapshot,
                    otherPersonName: wasMediation ? partnerSnapshot : ""
                ) {
                    SessionContinuityStore.save(summary)
                    if wasMediation {
                        RelationshipCaseDossierStore.upsert(
                            otherPersonName: partnerSnapshot,
                            relationship: relSnapshot,
                            summary: summary
                        )
                    }
                }
            }
        }

        DispatchQueue.main.async {
            self.isConnected = false
            self.isCameraEnabled = false
            self.cameraError = nil
            self.isConnecting = false
            self.isReconnecting = false
            self.isAiSpeaking = false
            self.isMuted = false
            self.debateTensionLevel = 0.0
            self.calmPauseSecondsRemaining = 0
            self.vocalProsodyLabel = ""
            self.liveState = 0
            self.statusText = "Listo para hablar"
        }

        audioQueue.async { [weak self] in
            guard let self = self else { return }
            self.teardownResourcesOnAudioQueue(keepAudioEngine: false)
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

/// Respaldo Canvas monocromático en caso de que el dispositivo no soporte Metal.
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

                for rIdx in 0..<2 {
                    let phase = t * (isAiSpeaking ? 2.4 : 1.3) + Double(rIdx) * 1.4
                    var ringPath = Path()
                    let steps = 72
                    for s in 0...steps {
                        let a = (Double(s) / Double(steps)) * Double.pi * 2.0
                        let wave = sin(a * (rIdx == 0 ? 6.0 : 4.0) + phase) * (0.02 + Double(energy) * 0.11)
                        let rr = Double(baseR) * (rIdx == 0 ? 0.56 : 0.72) * (1.0 + wave) * (1.0 + Double(energy) * 0.14)
                        let pt = CGPoint(x: cx + CGFloat(cos(a) * rr), y: cy + CGFloat(sin(a) * rr))
                        if s == 0 { ringPath.move(to: pt) } else { ringPath.addLine(to: pt) }
                    }
                    ringPath.closeSubpath()
                    let ringAlpha = rIdx == 0 ? (0.28 + Double(energy) * 0.45) : (0.12 + Double(energy) * 0.25)
                    context.stroke(ringPath, with: .color(Color.white.opacity(ringAlpha)), lineWidth: rIdx == 0 ? 1.2 : 0.8)
                }

                let speedMult = isConnecting ? 0.55 : (isMuted ? 0.35 : (1.0 + Double(energy) * 1.85))
                let spread = isMuted ? 0.78 : (1.0 + Double(energy) * 0.34)
                let baseRD = Double(baseR)
                for p in particles {
                    let ang = p.angleOffset + t * p.speed * speedMult
                    let rr = baseRD * Double(p.radiusFactor) * spread
                    let x0 = cos(ang) * rr
                    let z0 = sin(ang) * rr
                    let y0 = sin(ang * 2.0 + p.tiltX) * rr * 0.22
                    let y1 = y0 * cos(p.tiltX) - z0 * sin(p.tiltX)
                    let z1 = y0 * sin(p.tiltX) + z0 * cos(p.tiltX)
                    let x2 = x0 * cos(p.tiltY) + z1 * sin(p.tiltY)
                    let z2 = -x0 * sin(p.tiltY) + z1 * cos(p.tiltY)
                    let depth = max(0.0, min(1.0, (z2 / max(1.0, baseRD)) * 0.5 + 0.5))
                    let ptSize = p.baseSize * CGFloat(0.62 + depth * 0.85) * (1.0 + energy * 0.42)
                    let alpha = p.brightness * (0.16 + depth * 0.84) * (isMuted ? 0.45 : (0.72 + Double(energy) * 0.28))
                    let rect = CGRect(x: cx + CGFloat(x2) - ptSize * 0.5, y: cy + CGFloat(y1) - ptSize * 0.5, width: ptSize, height: ptSize)
                    context.fill(Path(ellipseIn: rect), with: .color(Color.white.opacity(alpha)))
                }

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
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: 290)
    }
}

private struct NexusWaveParticleSeed {
    let xNorm: Double
    let phase: Double
    let riseSpeed: Double
    let driftAmp: Double
    let driftFreq: Double
    let size: CGFloat
    let brightness: Double
}

/// Visualizador dinámico monocromático de cintas de seda luminosas de borde a borde
/// con resplandor atmosférico ascendente y micro-partículas reactivas al espectro FFT.
struct NexusSilkWaveVisualizerView: View {
    let levelMeter: LiveAudioLevelMeter
    let stateMode: Int // 0 conectando, 1 escuchando, 2 pensando, 3 hablando
    let isMuted: Bool

    private let particles: [NexusWaveParticleSeed] = (0..<136).map { i in
        let s = Double(i) * 1.61803398875 + 0.37
        let f1 = abs((sin(s * 12.9898) * 43758.5453).truncatingRemainder(dividingBy: 1.0))
        let f2 = abs((sin(s * 78.233) * 24634.6345).truncatingRemainder(dividingBy: 1.0))
        let f3 = abs((sin(s * 39.425) * 19283.4712).truncatingRemainder(dividingBy: 1.0))
        return NexusWaveParticleSeed(
            xNorm: 0.02 + f1 * 0.96,
            phase: f2,
            riseSpeed: 0.028 + f3 * 0.058,
            driftAmp: 6.0 + f1 * 16.0,
            driftFreq: 0.55 + f2 * 1.15,
            size: i < 16 ? (2.1 + CGFloat(f3) * 1.8) : (0.7 + CGFloat(f3) * 1.45),
            brightness: i < 16 ? (0.75 + f1 * 0.25) : (0.22 + f1 * 0.68)
        )
    }

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 60.0)) { timeline in
            let t = timeline.date.timeIntervalSinceReferenceDate
            Canvas { context, size in
                drawSilkWaves(in: context, size: size, t: t)
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: 310)
    }
}

/// Resplandor blanco dinámico en el borde inferior estilo Gemini Live (aurora + onda inferior + micro-destellos).
struct NexusBottomHorizonGlowView: View {
    let levelMeter: LiveAudioLevelMeter
    let stateMode: Int
    let isMuted: Bool

    private let sparks: [NexusWaveParticleSeed] = (0..<36).map { i in
        let s = Double(i) * 2.137 + 0.51
        let f1 = abs((sin(s * 17.31) * 43758.5453).truncatingRemainder(dividingBy: 1.0))
        let f2 = abs((sin(s * 63.17) * 24634.6345).truncatingRemainder(dividingBy: 1.0))
        let f3 = abs((sin(s * 31.73) * 19283.4712).truncatingRemainder(dividingBy: 1.0))
        return NexusWaveParticleSeed(
            xNorm: 0.04 + f1 * 0.92,
            phase: f2,
            riseSpeed: 0.045 + f3 * 0.075,
            driftAmp: 5.0 + f1 * 12.0,
            driftFreq: 0.7 + f2 * 1.1,
            size: 0.85 + CGFloat(f3) * 1.45,
            brightness: 0.30 + f1 * 0.65
        )
    }

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 60.0)) { timeline in
            let t = timeline.date.timeIntervalSinceReferenceDate
            Canvas { context, size in
                drawBottomGlow(in: context, size: size, t: t)
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: 185)
        .allowsHitTesting(false)
    }

    private func drawBottomGlow(in context: GraphicsContext, size: CGSize, t: Double) {
        let spec = isMuted
            ? AudioSpectrumSnapshot(level: 0, low: 0, mid: 0, high: 0)
            : levelMeter.readSpectrumDecayed()
        let energy = Double(min(1.0, max(0.0, spec.level)))
        let low = Double(min(1.0, max(0.0, spec.low)))
        let mid = Double(min(1.0, max(0.0, spec.mid)))
        let high = Double(min(1.0, max(0.0, spec.high)))
        let muteScale = isMuted ? 0.35 : 1.0
        let w = Double(size.width)
        let h = Double(size.height)

        let speed: Double = stateMode == 3 ? 1.15 : (stateMode == 2 ? 1.50 : (stateMode == 1 ? 0.72 : 0.52))
        let boost: Double = stateMode == 3 ? 1.25 : (stateMode == 2 ? 0.90 : (stateMode == 1 ? 1.00 : 0.70))
        let mistSilver = Color(red: 0.824, green: 0.839, blue: 0.875)

        let lobes: [(Double, Double, Double)] = [
            (0.26 + 0.14 * sin(t * speed * 0.65), 0.44, 0.08 + low * 0.10 + energy * 0.06),
            (0.50 + 0.16 * sin(t * speed * 0.80 + 2.1), 0.56, 0.11 + mid * 0.12 + energy * 0.08),
            (0.74 + 0.14 * sin(t * speed * 0.58 + 4.2), 0.46, 0.07 + high * 0.10 + energy * 0.06)
        ]
        for (xFrac, radFrac, rawAlpha) in lobes {
            let alpha = min(0.24, max(0.0, rawAlpha * boost * muteScale))
            let cx = w * xFrac
            let cy = h * 1.08
            let r = max(w * radFrac, h * (0.90 + energy * 0.28))
            let grad = Gradient(colors: [
                mistSilver.opacity(alpha),
                mistSilver.opacity(alpha * 0.36),
                Color.clear
            ])
            context.fill(
                Path(ellipseIn: CGRect(x: cx - r, y: cy - r, width: r * 2.0, height: r * 2.0)),
                with: .radialGradient(grad, center: CGPoint(x: cx, y: cy), startRadius: 2, endRadius: r)
            )
        }

        let steps = 64
        var edgeWave = Path()
        var edgeFill = Path()
        let baseLift = (6.0 + energy * 12.0 + low * 8.0) * muteScale
        for s in 0...steps {
            let u = Double(s) / Double(steps)
            let x = u * w
            let env = max(0.0, sin(u * Double.pi))
            let ripple = sin(u * 2.2 * Double.pi * 2.0 + t * speed * 1.3) * 0.6
                + sin(u * 3.8 * Double.pi * 2.0 - t * speed * 0.9) * 0.4
            let y = h - (baseLift * (0.40 + 0.60 * env) + ripple * (4.0 + mid * 9.0) * env * muteScale)
            if s == 0 {
                edgeWave.move(to: CGPoint(x: x, y: y))
                edgeFill.move(to: CGPoint(x: x, y: h))
                edgeFill.addLine(to: CGPoint(x: x, y: y))
            } else {
                edgeWave.addLine(to: CGPoint(x: x, y: y))
                edgeFill.addLine(to: CGPoint(x: x, y: y))
            }
        }
        edgeFill.addLine(to: CGPoint(x: w, y: h))
        edgeFill.closeSubpath()

        let fillGrad = Gradient(colors: [
            Color.clear,
            mistSilver.opacity(min(0.16, (0.06 + energy * 0.08) * muteScale)),
            mistSilver.opacity(min(0.28, (0.14 + energy * 0.12) * muteScale))
        ])
        context.fill(
            edgeFill,
            with: .linearGradient(fillGrad, startPoint: CGPoint(x: w * 0.5, y: h - 38.0), endPoint: CGPoint(x: w * 0.5, y: h))
        )
        context.stroke(
            edgeWave,
            with: .color(mistSilver.opacity(min(0.36, (0.15 + energy * 0.18) * muteScale))),
            style: StrokeStyle(lineWidth: 1.15, lineCap: .round)
        )

        for p in sparks {
            let life = (p.phase + t * (p.riseSpeed * 0.8 + energy * 0.04)).truncatingRemainder(dividingBy: 1.0)
            let px = p.xNorm * w + sin(t * p.driftFreq + p.phase * 6.28318) * p.driftAmp
            let py = h - 4.0 - life * (h * (0.62 + energy * 0.16))
            let fade = max(0.0, sin(life * Double.pi))
            let twinkle = 0.50 + 0.50 * sin(t * (2.2 + p.driftFreq) + p.phase * 17.0)
            let alpha = min(0.45, p.brightness * fade * twinkle * (0.28 + energy * 0.32) * muteScale)
            let d = p.size * CGFloat(0.78 + energy * 0.24)
            context.fill(
                Path(ellipseIn: CGRect(x: px - Double(d) * 0.5, y: py - Double(d) * 0.5, width: Double(d), height: Double(d))),
                with: .color(mistSilver.opacity(alpha))
            )
        }
    }
}

extension NexusSilkWaveVisualizerView {
    private func _unusedPlaceholder() {}

    private func drawSilkWaves(in context: GraphicsContext, size: CGSize, t: Double) {
        let spec = isMuted
            ? AudioSpectrumSnapshot(level: 0, low: 0, mid: 0, high: 0)
            : levelMeter.readSpectrumDecayed()
        let energy = Double(min(1.0, max(0.0, spec.level)))
        let low = Double(min(1.0, max(0.0, spec.low)))
        let mid = Double(min(1.0, max(0.0, spec.mid)))
        let high = Double(min(1.0, max(0.0, spec.high)))
        let muteScale = isMuted ? 0.30 : 1.0

        let stateSpeed: Double
        let stateBoost: Double
        switch stateMode {
        case 3: stateSpeed = 1.75; stateBoost = 1.32
        case 2: stateSpeed = 2.35; stateBoost = 0.85
        case 1: stateSpeed = 1.15; stateBoost = 1.05
        default: stateSpeed = 0.75; stateBoost = 0.72
        }

        let w = Double(size.width)
        let h = Double(size.height)
        let baseline = h * 0.50
        let glowCenter = CGPoint(x: size.width * 0.5, y: size.height * 0.50)
        let glowRadius = max(size.width * 0.54, size.height * (0.68 + energy * 0.26))

        // Halo atmosférico suave centrado en la onda
        let glowAlpha = (0.11 + energy * 0.16 + low * 0.08) * muteScale
        let glowGradient = Gradient(colors: [
            Color.white.opacity(glowAlpha),
            Color.white.opacity(glowAlpha * 0.38),
            Color.clear
        ])
        context.fill(
            Path(ellipseIn: CGRect(
                x: glowCenter.x - glowRadius,
                y: glowCenter.y - glowRadius * 0.62,
                width: glowRadius * 2.0,
                height: glowRadius * 1.24
            )),
            with: .radialGradient(
                glowGradient,
                center: glowCenter,
                startRadius: 4,
                endRadius: glowRadius
            )
        )

        // Polvo estelar / micro-partículas luminosas + destellos con halo flotando arriba y abajo de la onda
        for (idx, p) in particles.enumerated() {
            let life = (p.phase + t * (p.riseSpeed + energy * 0.055)).truncatingRemainder(dividingBy: 1.0)
            let dir: Double = idx % 2 == 0 ? -1.0 : 1.0
            let isGlint = idx < 16
            let spreadRange = isGlint ? h * (0.20 + energy * 0.08) : h * (0.42 + energy * 0.12)
            let px = p.xNorm * w + sin(t * p.driftFreq + p.phase * 6.28318) * p.driftAmp
            let waveBias = sin(p.xNorm * 2.5 * Double.pi * 2.0 + t * stateSpeed * 0.9) * (24.0 * muteScale)
            let py = baseline + waveBias * 0.45 + dir * (3.0 + life * spreadRange)
            let fade = max(0.0, sin(life * Double.pi))
            let twinkle = 0.52 + 0.48 * sin(t * (2.6 + p.driftFreq) + p.phase * 19.0)
            let alpha = min(1.0, p.brightness * fade * twinkle * (0.62 + energy * 0.58) * (isMuted ? 0.38 : 1.0))
            let d = p.size * CGFloat(0.85 + energy * 0.38)
            if isGlint && alpha > 0.12 {
                let haloR = Double(d) * 2.4
                let haloRect = CGRect(x: px - haloR, y: py - haloR, width: haloR * 2.0, height: haloR * 2.0)
                let haloGrad = Gradient(colors: [
                    Color.white.opacity(alpha * 0.85),
                    Color.white.opacity(alpha * 0.24),
                    Color.clear
                ])
                context.fill(
                    Path(ellipseIn: haloRect),
                    with: .radialGradient(haloGrad, center: CGPoint(x: px, y: py), startRadius: 0.5, endRadius: haloR)
                )
            }
            let rect = CGRect(x: px - Double(d) * 0.5, y: py - Double(d) * 0.5, width: Double(d), height: Double(d))
            context.fill(Path(ellipseIn: rect), with: .color(Color.white.opacity(alpha)))
        }

        // 6 cintas de seda luminosas entrelazadas de borde a borde (estilo malla cuántica fluida)
        let layers: [(freq1: Double, freq2: Double, phaseMul: Double, phaseOff: Double, amp: Double, band: Double, topAlpha: Double, strokeAlpha: Double)] = [
            (1.6, 2.9, 0.85, 0.00, 22.0, 26.0, 0.16, 0.52),
            (2.2, 3.8, -1.05, 1.35, 30.0, 32.0, 0.22, 0.74),
            (2.8, 4.7, 1.25, 2.65, 36.0, 28.0, 0.28, 0.88),
            (3.4, 5.5, -0.92, 3.95, 28.0, 20.0, 0.24, 0.94),
            (4.1, 6.4, 1.42, 5.10, 18.0, 12.0, 0.18, 0.98),
            (2.5, 4.1, -1.32, 0.75, 42.0, 10.0, 0.12, 0.62)
        ]

                let steps = 96
                for layer in layers {
                    var topPoints: [CGPoint] = []
                    var botPoints: [CGPoint] = []
                    topPoints.reserveCapacity(steps + 1)
                    botPoints.reserveCapacity(steps + 1)

                    let phase = t * stateSpeed * layer.phaseMul + layer.phaseOff
                    let ampTotal = (layer.amp * stateBoost + mid * 24.0 + low * 16.0) * muteScale
                    let bandBase = layer.band * (0.72 + low * 0.42 + energy * 0.28) * (isMuted ? 0.58 : 1.0)

                    for s in 0...steps {
                        let u = Double(s) / Double(steps)
                        let x = u * w
                        let edge = sin(u * Double.pi)
                        let envelope = 0.22 + 0.78 * pow(max(0.0, edge), 0.65)
                        let waveMain = sin(u * layer.freq1 * Double.pi * 2.0 + phase) * 0.66
                            + sin(u * layer.freq2 * Double.pi * 2.0 - phase * 0.72) * 0.34
                        let ripple = sin(u * (layer.freq2 * 2.1) * Double.pi * 2.0 + t * 2.8 + layer.phaseOff)
                            * (high * 7.5 * muteScale)
                        let breathe = sin(t * 1.35 + layer.phaseOff) * (2.5 + low * 4.5) * muteScale

                        let centerOffset = (waveMain * ampTotal + ripple + breathe) * envelope
                        let halfThickness = (bandBase * (0.48 + 0.52 * abs(sin(u * Double.pi * 2.0 + phase * 0.48)))) * envelope
                        let yTop = baseline + centerOffset - halfThickness * 0.68
                        let yBot = baseline + centerOffset + halfThickness * 0.58
                        topPoints.append(CGPoint(x: x, y: yTop))
                        botPoints.append(CGPoint(x: x, y: yBot))
                    }

                    var ribbonPath = Path()
                    var crestPath = Path()
                    var lowerPath = Path()
                    for s in 0...steps {
                        let pt = topPoints[s]
                        if s == 0 {
                            ribbonPath.move(to: pt)
                            crestPath.move(to: pt)
                        } else {
                            ribbonPath.addLine(to: pt)
                            crestPath.addLine(to: pt)
                        }
                    }
                    for s in stride(from: steps, through: 0, by: -1) {
                        let bp = botPoints[s]
                        ribbonPath.addLine(to: bp)
                    }
                    ribbonPath.closeSubpath()

                    for s in 0...steps {
                        let bp = botPoints[s]
                        if s == 0 { lowerPath.move(to: bp) } else { lowerPath.addLine(to: bp) }
                    }

                    let silkGradient = Gradient(colors: [
                        Color.white.opacity((layer.topAlpha + energy * 0.14) * muteScale),
                        Color.white.opacity((layer.topAlpha * 0.36 + low * 0.05) * muteScale),
                        Color.white.opacity(0.015 * muteScale)
                    ])
                    context.fill(
                        ribbonPath,
                        with: .linearGradient(
                            silkGradient,
                            startPoint: CGPoint(x: size.width * 0.5, y: baseline - 75.0),
                            endPoint: CGPoint(x: size.width * 0.5, y: baseline + 75.0)
                        )
                    )

                    // 4 filamentos internos tejidos (malla fina de seda)
                    let strandFactors: [CGFloat] = [0.20, 0.40, 0.60, 0.80]
                    let meshAlpha = (0.16 + energy * 0.12) * (isMuted ? 0.45 : 1.0)
                    for (k, f) in strandFactors.enumerated() {
                        var strandPath = Path()
                        for s in 0...steps {
                            let tp = topPoints[s]
                            let bp = botPoints[s]
                            let pt = CGPoint(x: tp.x, y: tp.y + (bp.y - tp.y) * f)
                            if s == 0 { strandPath.move(to: pt) } else { strandPath.addLine(to: pt) }
                        }
                        context.stroke(
                            strandPath,
                            with: .color(Color.white.opacity(meshAlpha * (1.0 - Double(k) * 0.12))),
                            style: StrokeStyle(lineWidth: 0.55)
                        )
                    }

                    let bloomAlpha = (0.14 + high * 0.10 + energy * 0.08) * muteScale
                    context.stroke(
                        crestPath,
                        with: .color(Color.white.opacity(bloomAlpha)),
                        style: StrokeStyle(lineWidth: 5.5, lineCap: .round, lineJoin: .round)
                    )
                    context.stroke(
                        crestPath,
                        with: .color(Color.white.opacity(min(1.0, (layer.strokeAlpha + high * 0.12) * (isMuted ? 0.52 : 1.0)))),
                        style: StrokeStyle(lineWidth: 1.6, lineCap: .round, lineJoin: .round)
                    )
                    context.stroke(
                        lowerPath,
                        with: .color(Color.white.opacity((0.22 + energy * 0.14) * (isMuted ? 0.42 : 1.0))),
                        style: StrokeStyle(lineWidth: 0.85, lineCap: .round, lineJoin: .round)
                    )
                }
    }
}

/// Indicador compacto de 3 barras (`|ı|`) junto al texto de estado.
struct NexusMiniSoundBarsView: View {
    let levelMeter: LiveAudioLevelMeter
    let isMuted: Bool
    let isActive: Bool

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30.0)) { timeline in
            let t = timeline.date.timeIntervalSinceReferenceDate
            let spec = (isMuted || !isActive)
                ? AudioSpectrumSnapshot(level: 0, low: 0, mid: 0, high: 0)
                : levelMeter.readSpectrumDecayed()
            let vals: [Double] = [
                isMuted || !isActive ? 0.28 : max(0.28, min(1.0, 0.30 + Double(spec.low) * 0.72 + abs(sin(t * 4.2)) * 0.16)),
                isMuted || !isActive ? 0.42 : max(0.38, min(1.0, 0.45 + Double(spec.mid) * 0.65 + abs(sin(t * 5.6 + 1.1)) * 0.20)),
                isMuted || !isActive ? 0.28 : max(0.28, min(1.0, 0.30 + Double(spec.high) * 0.75 + abs(sin(t * 4.9 + 2.3)) * 0.16))
            ]
            HStack(spacing: 2.5) {
                ForEach(0..<3, id: \.self) { i in
                    Capsule()
                        .fill(Color.white.opacity(isMuted ? 0.28 : (isActive ? 0.68 : 0.35)))
                        .frame(width: 2.2, height: CGFloat(13.0 * vals[i]))
                }
            }
            .frame(height: 14)
        }
    }
}

/// Pantalla completa de voz en tiempo real con ondas de seda dinámicas, FFT, memoria,
/// nombre personalizable de la IA y título editable del chat Live.
struct AureaLiveVoiceView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @StateObject private var manager = NexusLiveVoiceManager()

    var initialTitle: String = "Sesión de voz"
    var initialHistory: [(role: String, text: String)] = []
    var onTitleChanged: ((String) -> Void)? = nil
    var onTurnCommitted: ((String, String) -> Void)? = nil

    @State private var dragOffset: CGSize = .zero
    @State private var showRenameAiAlert = false
    @State private var aiNameDraft = ""
    @State private var showRenameChatAlert = false
    @State private var chatTitleDraft = ""
    @State private var showMediationSheet = false
    @State private var mediationEnabledDraft = false
    @State private var otherNameDraft = "Otra persona"
    @State private var relationDraft = "Pareja"
    @State private var debateDraft = false
    @State private var orbTapBounce = false

    private var activeStatusLabel: String {
        if manager.isReconnecting {
            return tr(api.appLanguage, "Reconectando...", "Reconnecting...", "Verbinde neu...", "Reconnexion...", "Reconectando...", "Riconnessione...")
        }
        if manager.isConnecting {
            return tr(api.appLanguage, "Conectando...", "Connecting...", "Verbinde...", "Connexion...", "Conectando...", "Connessione...")
        }
        if manager.isAiSpeaking {
            return tr(api.appLanguage, "Hablando", "Speaking", "Spricht", "Parle", "Falando", "Sta parlando")
        }
        if manager.isMuted {
            return tr(api.appLanguage, "En pausa", "Paused", "Pausiert", "En pause", "Em pausa", "In pausa")
        }
        if manager.liveState == 2 {
            return tr(api.appLanguage, "Pensando...", "Thinking...", "Denkt nach...", "Réfléchit...", "Pensando...", "Sta pensando...")
        }
        if manager.isConnected {
            return tr(api.appLanguage, "Escuchando", "Listening", "Hört zu", "Écoute", "Ouvindo", "In ascolto")
        }
        return tr(api.appLanguage, manager.statusText, "Ready to talk", "Bereit", "Prêt", "Pronto", "Pronto")
    }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            VStack {
                Spacer()
                NexusBottomHorizonGlowView(
                    levelMeter: manager.levelMeter,
                    stateMode: manager.liveState,
                    isMuted: manager.isMuted
                )
            }
            .ignoresSafeArea(edges: .bottom)

            VStack(spacing: 0) {
                headerBar
                if manager.crisisDetected {
                    NexusCrisisBannerView {
                        manager.crisisDetected = false
                    }
                    .padding(.horizontal, 18)
                    .padding(.top, 10)
                }
                Spacer(minLength: 18)
                waveHeroSection
                Spacer(minLength: 14)
                statusSection
                if manager.isMediationMode {
                    mediationSpeakerBar
                }
                if manager.showSubtitles {
                    transcriptSection
                }
                if manager.isMediationMode {
                    mediationActionRow
                }
                controlsBar
            }
            .offset(x: dragOffset.width * 0.65, y: max(0, dragOffset.height * 0.65))
            .opacity(Double(max(0.45, 1.0 - max(abs(dragOffset.width), max(0, dragOffset.height)) / 420.0)))

            if manager.isCameraEnabled {
                VStack {
                    HStack {
                        Spacer()
                        ZStack(alignment: .bottom) {
                            NexusLiveCameraPreviewView(
                                session: manager.cameraController.session,
                                isMirrored: manager.isFrontCamera
                            )
                            .frame(width: 112, height: 150)
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                            .overlay(
                                RoundedRectangle(cornerRadius: 16)
                                    .stroke(Color.white.opacity(0.65), lineWidth: 1.2)
                            )
                            .shadow(color: .black.opacity(0.6), radius: 8, x: 0, y: 4)

                            HStack(spacing: 7) {
                                Button(action: { manager.captureCameraHDNow() }) {
                                    Text("HD")
                                        .font(.system(size: 10, weight: .bold))
                                        .foregroundColor(.black)
                                        .padding(.horizontal, 6)
                                        .padding(.vertical, 2)
                                        .background(Color.white)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                                Button(action: { manager.flipCamera() }) {
                                    Image(systemName: "arrow.triangle.2.circlepath.camera")
                                        .font(.system(size: 11, weight: .bold))
                                        .foregroundColor(.white)
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(Color.black.opacity(0.68))
                            .clipShape(Capsule())
                            .padding(.bottom, 6)
                        }
                        .padding(.trailing, 20)
                        .padding(.top, 78)
                    }
                    Spacer()
                }
            }
        }
        .gesture(
            DragGesture(minimumDistance: 36)
                .onChanged { value in dragOffset = value.translation }
                .onEnded { value in
                    if abs(value.translation.width) > 90 || value.translation.height > 100 {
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
        .alert(tr(api.appLanguage, "Nombre de tu IA", "Your AI Name", "KI-Name", "Nom de votre IA", "Nome da sua IA", "Nome della tua IA"), isPresented: $showRenameAiAlert) {
            TextField(tr(api.appLanguage, "Ej. Sofía, Elena, Áurea", "E.g. Sofia, Elena, Áurea", "Z.B. Sofia, Elena", "Ex. Sofia, Elena", "Ex. Sofia, Elena", "Es. Sofia, Elena"), text: $aiNameDraft)
            Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                let clean = aiNameDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                if !clean.isEmpty {
                    api.aiAssistantName = String(clean.prefix(32))
                    manager.updateAssistantName(api.aiAssistantName)
                }
            }
            Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
        }
        .alert(tr(api.appLanguage, "Nombre de este chat", "Live chat name", "Chat-Name", "Nom de cette session", "Nome desta conversa", "Nome di questa chat"), isPresented: $showRenameChatAlert) {
            TextField(tr(api.appLanguage, "Ej. Estrés laboral, Charla nocturna", "E.g. Work stress, Evening check-in", "Z.B. Arbeitsstress", "Ex. Stress au travail", "Ex. Estresse no trabalho", "Es. Stress lavorativo"), text: $chatTitleDraft)
            Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                let clean = chatTitleDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                if !clean.isEmpty {
                    let finalTitle = String(clean.prefix(60))
                    manager.sessionTitle = finalTitle
                    onTitleChanged?(finalTitle)
                }
            }
            Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
        }
        .sheet(isPresented: $showMediationSheet) {
            mediationSetupSheet
        }
        .onAppear {
            manager.onTurnCommitted = { userText, aiText in
                onTurnCommitted?(userText, aiText)
                NexusMemoryStore.extractAndStoreFromTurn(userText: userText, aiText: aiText, topic: manager.sessionTitle)
                api.recordLiveTurn(sessionTitle: manager.sessionTitle, userMessage: userText, assistantReply: aiText)
            }
            manager.startSession(
                api: api,
                title: initialTitle,
                history: initialHistory,
                memoryContext: NexusMemoryStore.buildMemoryContext(query: initialTitle, limit: 6)
            )
        }
        .onDisappear {
            manager.stopSession()
        }
    }

    private var headerBar: some View {
        let rawName = api.aiAssistantName.trimmingCharacters(in: .whitespacesAndNewlines)
        let titleLabel = (rawName.isEmpty || rawName.lowercased() == "áurea" || rawName.lowercased() == "nexus")
            ? "Nexus Live"
            : "\(rawName) Live"
        return HStack(alignment: .center, spacing: 10) {
            Button(action: {
                aiNameDraft = api.aiAssistantName
                showRenameAiAlert = true
            }) {
                Text(titleLabel)
                    .font(.system(size: 22, weight: .medium))
                    .foregroundColor(.white)
                    .lineLimit(1)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(tr(api.appLanguage, "Renombrar asistente", "Rename assistant", "Assistent umbenennen", "Renommer l'assistant", "Renomear assistente", "Rinomina assistente"))

            Spacer()

            Button(action: {
                NexusHaptics.light()
                NexusSoundEngine.shared.playSoftTap()
                manager.showSubtitles.toggle()
            }) {
                Text("CC")
                    .font(.system(size: 11.5, weight: .bold))
                    .foregroundColor(manager.showSubtitles ? .black : .white.opacity(0.80))
                    .padding(.horizontal, 9)
                    .padding(.vertical, 5)
                    .background(manager.showSubtitles ? Color.white : Color.white.opacity(0.10))
                    .overlay(Capsule().stroke(Color.white.opacity(0.16), lineWidth: 0.75))
                    .clipShape(Capsule())
            }
            .buttonStyle(.plain)

            Menu {
                Button(action: { manager.switchLiveTaskMode("free") }) {
                    Label(tr(api.appLanguage, "Conversación libre", "Free conversation"), systemImage: "waveform")
                }
                Button(action: { manager.switchLiveTaskMode("solver") }) {
                    Label(tr(api.appLanguage, "Resolutor de tareas / cámara", "Task & camera solver"), systemImage: "doc.text.magnifyingglass")
                }
                Button(action: { manager.switchLiveTaskMode("exam") }) {
                    Label(tr(api.appLanguage, "Ponme a prueba (Caso en vivo)", "Test me (Live case)"), systemImage: "checkmark.seal")
                }
                Divider()
                Button(action: {
                    NexusSoundEngine.shared.playSoftTap()
                    mediationEnabledDraft = manager.isMediationMode
                    otherNameDraft = manager.otherPersonName
                    relationDraft = manager.relationshipContext
                    debateDraft = manager.debateListenMode
                    showMediationSheet = true
                }) {
                    Label(tr(api.appLanguage, "Voz, nombre y ajustes", "Voice, name & settings"), systemImage: "gearshape")
                }
            } label: {
                Image(systemName: "gearshape")
                    .font(.system(size: 21, weight: .light))
                    .foregroundColor(.white.opacity(0.88))
                    .frame(width: 40, height: 40)
            }
            .accessibilityLabel(tr(api.appLanguage, "Ajustes en vivo", "Live settings", "Live-Einstellungen", "Paramètres live", "Ajustes ao vivo", "Impostazioni live"))
        }
        .padding(.horizontal, 22)
        .padding(.top, 14)
    }

    private var statusSection: some View {
        VStack(spacing: 8) {
            HStack(spacing: 10) {
                Text("\(activeStatusLabel)...")
                    .font(.system(size: 22, weight: .regular))
                    .tracking(0.2)
                    .foregroundColor(.white.opacity(0.92))

                if manager.isConnecting || manager.isReconnecting {
                    ProgressView()
                        .progressViewStyle(.circular)
                        .tint(.white.opacity(0.8))
                        .scaleEffect(0.8)
                } else {
                    TimelineView(.animation(minimumInterval: 1.0 / 20.0)) { tl in
                        let t = tl.date.timeIntervalSinceReferenceDate
                        HStack(spacing: 5) {
                            ForEach(0..<3, id: \.self) { idx in
                                let wave = manager.isMuted ? 0.25 : (0.30 + 0.70 * max(0, sin(t * 4.2 - Double(idx) * 0.9)))
                                Circle()
                                    .fill(Color.white.opacity(wave))
                                    .frame(width: 5.5, height: 5.5)
                            }
                        }
                    }
                }
            }

            if manager.isAiSpeaking {
                Text(tr(api.appLanguage, "Toca la onda para interrumpir", "Tap the wave to interrupt", "Welle tippen zum Unterbrechen", "Touchez l'onde pour interrompre", "Toque na onda para interromper", "Tocca l'onda per interrompere"))
                    .font(.system(size: 11.5, weight: .regular))
                    .foregroundColor(.white.opacity(0.38))
            }
        }
    }

    private var waveHeroSection: some View {
        Group {
            if manager.useOrbVisualizer {
                AureaFluidMetalOrbView(
                    levelMeter: manager.levelMeter,
                    stateMode: manager.liveState,
                    isMuted: manager.isMuted || (manager.isPushToTalkMode && !manager.isHoldingToTalk)
                )
            } else {
                NexusSilkWaveVisualizerView(
                    levelMeter: manager.levelMeter,
                    stateMode: manager.liveState,
                    isMuted: manager.isMuted || (manager.isPushToTalkMode && !manager.isHoldingToTalk)
                )
            }
        }
        .scaleEffect(orbTapBounce ? 0.93 : 1.0)
        .animation(.spring(response: 0.24, dampingFraction: 0.62), value: orbTapBounce)
        .contentShape(Rectangle())
        .onTapGesture {
            if manager.isAiSpeaking {
                NexusHaptics.light()
                orbTapBounce = true
                manager.interruptAiNow()
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.16) {
                    orbTapBounce = false
                }
            }
        }
        .padding(.bottom, 4)
    }

    private var pushToTalkButton: some View {
        let lang = api.appLanguage
        return HStack(spacing: 8) {
            Image(systemName: manager.isHoldingToTalk ? "mic.fill" : "mic")
                .font(.system(size: 14, weight: .semibold))
            Text(manager.isHoldingToTalk
                 ? tr(lang, "Escuchando…", "Listening…")
                 : tr(lang, "Mantén presionado para hablar", "Hold to speak"))
                .font(.subheadline.weight(.semibold))
        }
        .foregroundColor(manager.isHoldingToTalk ? .black : .white)
        .padding(.horizontal, 24)
        .padding(.vertical, 13)
        .background(manager.isHoldingToTalk ? Color.white : Color(white: 0.14))
        .overlay(Capsule().stroke(Color.white.opacity(manager.isHoldingToTalk ? 1.0 : 0.25), lineWidth: 1))
        .clipShape(Capsule())
        .scaleEffect(manager.isHoldingToTalk ? 1.04 : 1.0)
        .animation(.spring(response: 0.2, dampingFraction: 0.7), value: manager.isHoldingToTalk)
        .gesture(
            DragGesture(minimumDistance: 0)
                .onChanged { _ in
                    if !manager.isHoldingToTalk {
                        NexusHaptics.light()
                        if manager.isAiSpeaking { manager.interruptAiNow() }
                        manager.setHoldingToTalk(true)
                    }
                }
                .onEnded { _ in
                    manager.setHoldingToTalk(false)
                }
        )
        .padding(.bottom, 14)
    }

    private var transcriptSection: some View {
        VStack(spacing: 10) {
            if !manager.userTranscript.isEmpty {
                Text(manager.userTranscript)
                    .font(.footnote)
                    .foregroundColor(.white.opacity(0.46))
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
            }
            if !manager.aiTranscript.isEmpty {
                Text(manager.aiTranscript)
                    .font(.subheadline)
                    .foregroundColor(.white.opacity(0.84))
                    .multilineTextAlignment(.center)
                    .lineLimit(4)
            }
            if let camErr = manager.cameraError, !camErr.isEmpty {
                Text(camErr)
                    .font(.caption2)
                    .foregroundColor(.white.opacity(0.65))
                    .multilineTextAlignment(.center)
            }
            if let err = manager.errorMessage, !err.isEmpty {
                VStack(spacing: 10) {
                    Text(err)
                        .font(.caption)
                        .foregroundColor(.white.opacity(0.75))
                        .multilineTextAlignment(.center)
                    Button(action: {
                        manager.startSession(
                            api: api,
                            title: manager.sessionTitle,
                            history: initialHistory,
                            memoryContext: NexusMemoryStore.buildMemoryContext(query: manager.sessionTitle, limit: 6)
                        )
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
        .padding(.top, 12)
        .frame(minHeight: 72)
        .mask(
            LinearGradient(
                stops: [
                    .init(color: .clear, location: 0.0),
                    .init(color: .white, location: 0.12),
                    .init(color: .white, location: 0.88),
                    .init(color: .clear, location: 1.0)
                ],
                startPoint: .top,
                endPoint: .bottom
            )
        )
    }

    private var controlsBar: some View {
        let lang = api.appLanguage
        return HStack(spacing: 14) {
            // 1. Cámara
            Button(action: {
                NexusHaptics.light()
                manager.toggleCamera()
            }) {
                Image(systemName: manager.isCameraEnabled ? "video.fill" : "video")
                    .font(.system(size: 19, weight: .light))
                    .foregroundColor(manager.isCameraEnabled ? .black : .white.opacity(0.92))
                    .frame(width: 54, height: 54)
                    .background(manager.isCameraEnabled ? Color.white : Color.white.opacity(0.07))
                    .overlay(Circle().stroke(Color.white.opacity(manager.isCameraEnabled ? 0.95 : 0.12), lineWidth: 1))
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(
                manager.isCameraEnabled
                    ? tr(lang, "Desactivar cámara", "Turn camera off", "Kamera aus", "Désactiver caméra", "Desativar câmera", "Disattiva fotocamera")
                    : tr(lang, "Activar cámara", "Turn camera on", "Kamera an", "Activer caméra", "Ativar câmera", "Attiva fotocamera")
            )

            // 2. Pausa / Interrumpir
            Button(action: {
                NexusHaptics.light()
                if manager.isAiSpeaking {
                    manager.interruptAiNow()
                } else {
                    manager.toggleMute()
                }
            }) {
                let isPausedState = !manager.isAiSpeaking && manager.isMuted
                Image(systemName: isPausedState ? "play.fill" : "pause")
                    .font(.system(size: isPausedState ? 17 : 19, weight: isPausedState ? .medium : .regular))
                    .foregroundColor(isPausedState ? .black : .white.opacity(0.92))
                    .frame(width: 54, height: 54)
                    .background(
                        isPausedState
                            ? Color.white
                            : (manager.isAiSpeaking ? Color.white.opacity(0.16) : Color.white.opacity(0.07))
                    )
                    .overlay(
                        Circle().stroke(
                            Color.white.opacity(isPausedState ? 0.95 : (manager.isAiSpeaking ? 0.34 : 0.12)),
                            lineWidth: 1
                        )
                    )
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(
                manager.isAiSpeaking
                    ? tr(lang, "Interrumpir", "Interrupt", "Stopp", "Interrompre", "Interromper", "Interrompi")
                    : (manager.isMuted
                        ? tr(lang, "Reanudar", "Resume", "Fortsetzen", "Reprendre", "Retomar", "Riprendi")
                        : tr(lang, "Pausar", "Pause", "Pausieren", "Pause", "Pausar", "Pausa"))
            )

            // 3. Micrófono (con halo luminoso sutil cuando está activo, estilo referencia)
            Button(action: {
                NexusHaptics.light()
                manager.toggleMute()
            }) {
                ZStack {
                    if !manager.isMuted {
                        Circle()
                            .fill(
                                RadialGradient(
                                    colors: [Color.white.opacity(0.38), Color.white.opacity(0.0)],
                                    center: .center,
                                    startRadius: 2,
                                    endRadius: 28
                                )
                            )
                            .frame(width: 56, height: 56)
                    }
                    Image(systemName: manager.isMuted ? "mic.slash" : "mic.fill")
                        .font(.system(size: 19, weight: .regular))
                        .foregroundColor(manager.isMuted ? .white.opacity(0.42) : .white)
                        .frame(width: 50, height: 50)
                }
            }
            .buttonStyle(.plain)
            .accessibilityLabel(
                manager.isMuted
                    ? tr(lang, "Activar micrófono", "Unmute microphone", "Mikrofon an", "Activer le micro", "Ativar microfone", "Attiva microfono")
                    : tr(lang, "Silenciar micrófono", "Mute microphone", "Mikrofon stumm", "Couper le micro", "Silenciar microfone", "Silenzia microfono")
            )

            // 4. Finalizar (botón circular oscuro translúcido elegante)
            Button(action: {
                NexusHaptics.medium()
                NexusSoundEngine.shared.playLiveEnd()
                manager.stopSession()
                dismiss()
            }) {
                Image(systemName: "xmark")
                    .font(.system(size: 18, weight: .medium))
                    .foregroundColor(.white)
                    .frame(width: 48, height: 48)
                    .background(Color.white.opacity(0.16))
                    .overlay(Circle().stroke(Color.white.opacity(0.14), lineWidth: 0.5))
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(tr(lang, "Finalizar", "End", "Beenden", "Terminer", "Encerrar", "Termina"))
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(.ultraThinMaterial)
        .background(Color(white: 0.06).opacity(0.65))
        .clipShape(Capsule())
        .overlay(Capsule().stroke(Color.white.opacity(0.16), lineWidth: 0.5))
        .shadow(color: .black.opacity(0.55), radius: 18, x: 0, y: 8)
        .padding(.bottom, 28)
    }

    private var mediationSpeakerBar: some View {
        let lang = api.appLanguage
        let youLabel = tr(lang, "Tú", "You", "Du", "Toi", "Você", "Tu")
        let autoLabel = tr(lang, "Auto", "Auto", "Auto", "Auto", "Auto", "Auto")
        let options: [(Int, String)] = [(0, autoLabel), (1, youLabel), (2, manager.otherPersonName)]
        return VStack(spacing: 6) {
            HStack(spacing: 6) {
                ForEach(options, id: \.0) { item in
                    let active = manager.speakerSelectionMode == item.0
                    Button(action: { manager.setSpeakerSelection(item.0) }) {
                        Text(item.1)
                            .font(.caption2.weight(active ? .bold : .medium))
                            .lineLimit(1)
                            .foregroundColor(active ? .black : .white.opacity(0.8))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(active ? Color.white : Color(white: 0.13))
                            .overlay(Capsule().stroke(Color.white.opacity(active ? 1.0 : 0.18), lineWidth: 1))
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                }
            }
            if !manager.detectedSpeakerLabel.isEmpty {
                Text(
                    tr(lang, "Hablando: \(manager.detectedSpeakerLabel)", "Speaking: \(manager.detectedSpeakerLabel)", "Spricht: \(manager.detectedSpeakerLabel)", "Parle : \(manager.detectedSpeakerLabel)", "Falando: \(manager.detectedSpeakerLabel)", "Parla: \(manager.detectedSpeakerLabel)")
                )
                .font(.caption2)
                .foregroundColor(.white.opacity(0.55))
            }
            if manager.calmPauseSecondsRemaining > 0 {
                let phase = (manager.calmPauseSecondsRemaining % 12) >= 6
                    ? tr(lang, "Inhala lento...", "Inhale slowly...", "Langsam einatmen...", "Inspirez lentement...", "Inspire devagar...", "Inspira lentamente...")
                    : tr(lang, "Exhala suave...", "Exhale gently...", "Sanft ausatmen...", "Expirez doucement...", "Expire suave...", "Espira dolcemente...")
                HStack(spacing: 8) {
                    Text("\(phase) \(manager.calmPauseSecondsRemaining)s")
                        .font(.caption.bold())
                        .foregroundColor(.black)
                    Button(tr(lang, "Saltar", "Skip", "Überspringen", "Passer", "Pular", "Salta")) {
                        manager.cancelCalmPause()
                    }
                    .font(.caption2.bold())
                    .foregroundColor(.black.opacity(0.75))
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 6)
                .background(Color.white)
                .clipShape(Capsule())
            } else if manager.debateTensionLevel >= 0.42 {
                Button(action: { manager.startCalmPause30s() }) {
                    HStack(spacing: 6) {
                        Image(systemName: "wind")
                            .font(.system(size: 11, weight: .bold))
                        Text(tr(lang, "Ritmo intenso · Pausa guiada 30s", "High pace · 30s calm pause", "Hohes Tempo · 30s Pause", "Rythme élevé · Pause 30s", "Ritmo alto · Pausa 30s", "Ritmo alto · Pausa 30s"))
                            .font(.caption2.bold())
                    }
                    .foregroundColor(.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(Color(white: 0.16))
                    .overlay(Capsule().stroke(Color.white.opacity(0.45), lineWidth: 1))
                    .clipShape(Capsule())
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.top, 12)
        .padding(.horizontal, 20)
    }

    private var mediationActionRow: some View {
        let lang = api.appLanguage
        return HStack(spacing: 8) {
            Button(action: { manager.requestTherapeuticMediationNow() }) {
                HStack(spacing: 5) {
                    Image(systemName: "scale.3d")
                        .font(.system(size: 11, weight: .bold))
                    Text(tr(lang, "Mediar ahora", "Mediate now", "Jetzt vermitteln", "Médier", "Mediar agora", "Media ora"))
                        .font(.caption.weight(.bold))
                }
                .foregroundColor(.black)
                .padding(.horizontal, 14)
                .padding(.vertical, 9)
                .background(Color.white)
                .clipShape(Capsule())
            }
            .buttonStyle(.plain)

            Button(action: { manager.requestCaseSummaryAndPlan() }) {
                HStack(spacing: 5) {
                    Image(systemName: "checklist")
                        .font(.system(size: 11, weight: .semibold))
                    Text(tr(lang, "Plan del caso", "Case plan", "Fallplan", "Plan du cas", "Plano do caso", "Piano del caso"))
                        .font(.caption.weight(.semibold))
                }
                .foregroundColor(.white)
                .padding(.horizontal, 12)
                .padding(.vertical, 9)
                .background(Color(white: 0.14))
                .overlay(Capsule().stroke(Color.white.opacity(0.28), lineWidth: 1))
                .clipShape(Capsule())
            }
            .buttonStyle(.plain)

            Button(action: { manager.toggleDebateListenMode() }) {
                Text(tr(lang, "Debate", "Debate", "Debatte", "Débat", "Debate", "Dibattito"))
                    .font(.caption.weight(.semibold))
                    .foregroundColor(manager.debateListenMode ? .black : .white.opacity(0.85))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 9)
                    .background(manager.debateListenMode ? Color.white : Color(white: 0.14))
                    .overlay(Capsule().stroke(Color.white.opacity(manager.debateListenMode ? 1.0 : 0.24), lineWidth: 1))
                    .clipShape(Capsule())
            }
            .buttonStyle(.plain)

            Button(action: {
                if manager.calmPauseSecondsRemaining > 0 { manager.cancelCalmPause() } else { manager.startCalmPause30s() }
            }) {
                Image(systemName: "wind")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(manager.calmPauseSecondsRemaining > 0 ? .black : .white)
                    .frame(width: 34, height: 34)
                    .background(manager.calmPauseSecondsRemaining > 0 ? Color.white : Color(white: 0.14))
                    .overlay(Circle().stroke(Color.white.opacity(0.24), lineWidth: 1))
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Pausa guiada 30s")
        }
        .padding(.bottom, 16)
    }

    private var mediationSetupSheet: some View {
        let lang = api.appLanguage
        let relations = [
            tr(lang, "Pareja", "Partner", "Partner", "Partenaire", "Parceiro(a)", "Partner"),
            tr(lang, "Familiar", "Family", "Familie", "Famille", "Família", "Famiglia"),
            tr(lang, "Amigo/a", "Friend", "Freund/in", "Ami(e)", "Amigo(a)", "Amico/a"),
            tr(lang, "Socio/a", "Business partner", "Geschäftspartner", "Associé(e)", "Sócio(a)", "Socio/a")
        ]
        return NavigationView {
            ZStack {
                Color.black.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 18) {
                        HStack(spacing: 8) {
                            Button(action: {
                                showMediationSheet = false
                                aiNameDraft = api.aiAssistantName
                                DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) {
                                    showRenameAiAlert = true
                                }
                            }) {
                                HStack(spacing: 5) {
                                    Image(systemName: "pencil")
                                        .font(.system(size: 11, weight: .medium))
                                    Text(tr(lang, "Renombrar IA", "Rename AI", "KI umbenennen", "Renommer l'IA", "Renomear IA", "Rinomina IA"))
                                        .font(.caption.weight(.semibold))
                                        .lineLimit(1)
                                }
                                .foregroundColor(.white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(Color(white: 0.12))
                                .overlay(Capsule().stroke(Color.white.opacity(0.18), lineWidth: 1))
                                .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)

                            Button(action: {
                                showMediationSheet = false
                                chatTitleDraft = manager.sessionTitle
                                DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) {
                                    showRenameChatAlert = true
                                }
                            }) {
                                HStack(spacing: 5) {
                                    Image(systemName: "text.cursor")
                                        .font(.system(size: 11, weight: .medium))
                                    Text(tr(lang, "Título de sesión", "Session title", "Sitzungstitel", "Titre session", "Título da sessão", "Titolo sessione"))
                                        .font(.caption.weight(.semibold))
                                        .lineLimit(1)
                                }
                                .foregroundColor(.white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(Color(white: 0.12))
                                .overlay(Capsule().stroke(Color.white.opacity(0.18), lineWidth: 1))
                                .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }

                        VStack(alignment: .leading, spacing: 8) {
                            Text(tr(lang, "Voz en vivo", "Live voice", "Live-Stimme", "Voix en direct", "Voz ao vivo", "Voce live"))
                                .font(.caption.weight(.semibold))
                                .foregroundColor(.white.opacity(0.72))
                            let voices: [(String, String)] = [
                                ("Aoede", "Aoede · Cálida"),
                                ("Kore", "Kore · Serena"),
                                ("Leda", "Leda · Suave"),
                                ("Zephyr", "Zephyr · Clara"),
                                ("Puck", "Puck · Ágil"),
                                ("Fenrir", "Fenrir · Grave"),
                                ("Orus", "Orus · Firme"),
                                ("Charon", "Charon · Profunda")
                            ]
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(voices, id: \.0) { v in
                                        let active = api.aiVoiceName == v.0
                                        Button(action: { manager.switchVoiceAndReconnect(v.0) }) {
                                            Text(v.1)
                                                .font(.caption.weight(.semibold))
                                                .foregroundColor(active ? .black : .white)
                                                .padding(.horizontal, 12)
                                                .padding(.vertical, 8)
                                                .background(active ? Color.white : Color(white: 0.12))
                                                .overlay(Capsule().stroke(Color.white.opacity(active ? 1.0 : 0.2), lineWidth: 1))
                                                .clipShape(Capsule())
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }
                            }
                        }

                        VStack(alignment: .leading, spacing: 8) {
                            Text(tr(lang, "Ritmo de pausa al hablar", "Turn-taking pace", "Sprechpause", "Rythme de pause", "Ritmo de pausa", "Ritmo di pausa"))
                                .font(.caption.weight(.semibold))
                                .foregroundColor(.white.opacity(0.72))
                            let paces: [(String, String)] = [
                                ("fast", tr(lang, "Rápido (1.0s)", "Fast (1.0s)")),
                                ("natural", tr(lang, "Natural (1.5s)", "Natural (1.5s)")),
                                ("reflective", tr(lang, "Reflexivo (2.3s)", "Reflective (2.3s)"))
                            ]
                            HStack(spacing: 8) {
                                ForEach(paces, id: \.0) { p in
                                    let active = manager.turnPace == p.0
                                    Button(action: { manager.setTurnPace(p.0) }) {
                                        Text(p.1)
                                            .font(.caption.weight(.semibold))
                                            .foregroundColor(active ? .black : .white)
                                            .frame(maxWidth: .infinity)
                                            .padding(.vertical, 9)
                                            .background(active ? Color.white : Color(white: 0.12))
                                            .overlay(Capsule().stroke(Color.white.opacity(active ? 1.0 : 0.2), lineWidth: 1))
                                            .clipShape(Capsule())
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }

                        VStack(spacing: 10) {
                            Toggle(isOn: Binding(
                                get: { manager.isPushToTalkMode },
                                set: { manager.setPushToTalkMode($0) }
                            )) {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(tr(lang, "Mantener para hablar (Push-to-Talk)", "Hold to speak (Push-to-Talk)"))
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(.white)
                                    Text(tr(lang, "Ideal en sitios con ruido para evitar activaciones accidentales.", "Ideal in noisy places to avoid accidental triggers."))
                                        .font(.caption)
                                        .foregroundColor(.white.opacity(0.58))
                                }
                            }
                            .tint(.white)

                            Divider().background(Color.white.opacity(0.1))

                            Toggle(isOn: $manager.showSubtitles) {
                                Text(tr(lang, "Mostrar subtítulos en vivo", "Show live captions"))
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(.white)
                            }
                            .tint(.white)

                            Divider().background(Color.white.opacity(0.1))

                            Toggle(isOn: $manager.useOrbVisualizer) {
                                Text(tr(lang, "Esfera núcleo 3D (desactivar para ondas)", "3D Core Orb (off for waves)"))
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(.white)
                            }
                            .tint(.white)
                        }
                        .padding(14)
                        .background(Color(white: 0.1))
                        .clipShape(RoundedRectangle(cornerRadius: 14))

                        Toggle(isOn: $mediationEnabledDraft) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(tr(lang, "Mediación y terapia a 2 voces", "2-voice mediation & therapy", "2-Stimmen-Mediation", "Médiation à 2 voix", "Mediação a 2 vozes", "Mediazione a 2 voci"))
                                    .font(.headline)
                                    .foregroundColor(.white)
                                Text(tr(lang, "Diferencia tu voz de la otra persona, analiza el debate y guía terapia neutral.", "Distinguishes both voices, analyzes the debate and guides neutral therapy.", "Unterscheidet beide Stimmen und führt neutrale Therapie.", "Distingue les deux voix et guide une thérapie neutre.", "Diferencia ambas as vozes e guia terapia neutra.", "Distingue entrambe le voci e guida terapia neutra."))
                                    .font(.caption)
                                    .foregroundColor(.white.opacity(0.6))
                            }
                        }
                        .tint(.white)
                        .padding(14)
                        .background(Color(white: 0.1))
                        .clipShape(RoundedRectangle(cornerRadius: 14))

                        if mediationEnabledDraft {
                            VStack(alignment: .leading, spacing: 8) {
                                Text(tr(lang, "Nombre de la otra persona", "Other person's name", "Name der anderen Person", "Nom de l'autre personne", "Nome da outra pessoa", "Nome dell'altra persona"))
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(.white.opacity(0.72))
                                TextField(tr(lang, "Ej. Camila, Marcos", "E.g. Sarah, Mark", "Z.B. Anna, Max", "Ex. Claire, Marc", "Ex. Ana, Lucas", "Es. Chiara, Marco"), text: $otherNameDraft)
                                    .foregroundColor(.white)
                                    .padding(12)
                                    .background(Color(white: 0.12))
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.white.opacity(0.18), lineWidth: 1))
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                            }

                            VStack(alignment: .leading, spacing: 8) {
                                Text(tr(lang, "Vínculo / relación", "Relationship", "Beziehung", "Relation", "Vínculo", "Relazione"))
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(.white.opacity(0.72))
                                ScrollView(.horizontal, showsIndicators: false) {
                                    HStack(spacing: 8) {
                                        ForEach(relations, id: \.self) { rel in
                                            let selected = relationDraft == rel
                                            Button(action: { relationDraft = rel }) {
                                                Text(rel)
                                                    .font(.caption.weight(.semibold))
                                                    .foregroundColor(selected ? .black : .white)
                                                    .padding(.horizontal, 12)
                                                    .padding(.vertical, 8)
                                                    .background(selected ? Color.white : Color(white: 0.12))
                                                    .overlay(Capsule().stroke(Color.white.opacity(selected ? 1.0 : 0.2), lineWidth: 1))
                                                    .clipShape(Capsule())
                                            }
                                            .buttonStyle(.plain)
                                        }
                                    }
                                }
                            }

                            Toggle(isOn: $debateDraft) {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(tr(lang, "Modo debate (escucha sin interrumpir)", "Debate mode (silent listening)", "Debattenmodus (zuhören)", "Mode débat (écoute active)", "Modo debate (escuta ativa)", "Modalità dibattito (ascolto attivo)"))
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(.white)
                                    Text(tr(lang, "Escucha ambos lados hasta que presiones «Mediar ahora».", "Listens to both sides until you tap “Mediate now”.", "Hört beiden Seiten zu, bis du „Jetzt vermitteln“ tippst.", "Écoute les deux jusqu'à ce que vous appuyiez sur « Médier ».", "Ouve ambos os lados até tocar em «Mediar agora».", "Ascolta entrambi finché non tocchi «Media ora»."))
                                        .font(.caption2)
                                        .foregroundColor(.white.opacity(0.6))
                                }
                            }
                            .tint(.white)
                            .padding(14)
                            .background(Color(white: 0.1))
                            .clipShape(RoundedRectangle(cornerRadius: 14))

                            VStack(alignment: .leading, spacing: 10) {
                                HStack {
                                    Image(systemName: manager.hasVoiceCalibration ? "checkmark.seal.fill" : "waveform.circle")
                                        .foregroundColor(.white)
                                    Text(
                                        manager.hasVoiceCalibration
                                            ? tr(lang, "Tu voz está calibrada", "Your voice is calibrated", "Deine Stimme ist kalibriert", "Votre voix est calibrée", "Sua voz está calibrada", "La tua voce è calibrata")
                                            : tr(lang, "Calibrar tu voz (2s)", "Calibrate your voice (2s)", "Stimme kalibrieren (2s)", "Calibrer votre voix (2s)", "Calibrar sua voz (2s)", "Calibra la tua voce (2s)")
                                    )
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(.white)
                                }
                                Text(tr(lang, "Habla naturalmente durante 2 segundos para mejorar la detección automática en vivo.", "Speak naturally for 2 seconds to improve automatic speaker detection.", "Sprich 2 Sekunden natürlich für bessere Erkennung.", "Parlez naturellement 2 secondes pour affiner la détection.", "Fale naturalmente por 2 segundos para melhorar a detecção.", "Parla naturalmente per 2 secondi per migliorare il rilevamento."))
                                    .font(.caption2)
                                    .foregroundColor(.white.opacity(0.6))

                                if manager.isCalibratingVoice {
                                    ProgressView(value: manager.calibrationProgress)
                                        .tint(.white)
                                }

                                if let calMsg = manager.calibrationStatusMessage, !calMsg.isEmpty {
                                    Text(calMsg)
                                        .font(.caption2.weight(.medium))
                                        .foregroundColor(.white.opacity(0.85))
                                }

                                Button(action: { manager.startVoiceCalibration() }) {
                                    Text(
                                        manager.isCalibratingVoice
                                            ? tr(lang, "Escuchando tu voz...", "Listening to your voice...", "Höre deine Stimme...", "Écoute de votre voix...", "Ouvindo sua voz...", "Ascolto della tua voce...")
                                            : tr(lang, "Calibrar mi voz (2s)", "Calibrate my voice (2s)", "Meine Stimme kalibrieren (2s)", "Calibrer ma voix (2s)", "Calibrar minha voz (2s)", "Calibra la mia voce (2s)")
                                    )
                                    .font(.caption.bold())
                                    .foregroundColor(.black)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                                    .background(Color.white)
                                    .clipShape(Capsule())
                                }
                                .disabled(manager.isCalibratingVoice)
                            }
                            .padding(14)
                            .background(Color(white: 0.1))
                            .clipShape(RoundedRectangle(cornerRadius: 14))
                        }

                        Button(action: {
                            manager.configureMediation(
                                enabled: mediationEnabledDraft,
                                otherName: otherNameDraft,
                                relationship: relationDraft,
                                debateMode: debateDraft
                            )
                            showMediationSheet = false
                        }) {
                            Text(tr(lang, "Aplicar modo", "Apply mode", "Modus anwenden", "Appliquer", "Aplicar modo", "Applica modalità"))
                                .font(.subheadline.bold())
                                .foregroundColor(.black)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 14)
                                .background(Color.white)
                                .clipShape(Capsule())
                        }
                        .padding(.top, 6)
                    }
                    .padding(20)
                }
            }
            .navigationTitle(tr(lang, "Sesión en vivo", "Live session", "Live-Sitzung", "Session en direct", "Sessão ao vivo", "Sessione live"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(tr(lang, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) {
                        showMediationSheet = false
                    }
                    .foregroundColor(.white)
                }
            }
            .preferredColorScheme(.dark)
        }
    }
}
