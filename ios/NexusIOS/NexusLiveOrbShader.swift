import SwiftUI
import MetalKit
import CoreHaptics

/// Estado espectral ligero (0...1) alimentado por FFT en tiempo real.
struct AudioSpectrumSnapshot {
    var level: Float = 0.0
    var low: Float = 0.0
    var mid: Float = 0.0
    var high: Float = 0.0
}

/// Motor háptico de alta precisión con CoreHaptics y respaldo automático a UIImpactFeedbackGenerator.
final class NexusLiveHaptics {
    static let shared = NexusLiveHaptics()
    private var engine: CHHapticEngine?

    private init() {
        guard CHHapticEngine.capabilitiesForHardware().supportsHaptics else { return }
        do {
            engine = try CHHapticEngine()
            engine?.playsHapticsOnly = true
            try engine?.start()
            engine?.stoppedHandler = { [weak self] _ in
                try? self?.engine?.start()
            }
        } catch {
            engine = nil
        }
    }

    func playConnect() {
        playPattern(intensity: 0.48, sharpness: 0.65, duration: 0.09)
    }

    func playTurnSwitch() {
        playPattern(intensity: 0.34, sharpness: 0.45, duration: 0.06)
    }

    func playInterrupt() {
        playPattern(intensity: 0.68, sharpness: 0.85, duration: 0.08)
    }

    private func playPattern(intensity: Float, sharpness: Float, duration: TimeInterval) {
        guard CHHapticEngine.capabilitiesForHardware().supportsHaptics, let engine = engine else {
            DispatchQueue.main.async {
                UIImpactFeedbackGenerator(style: intensity > 0.55 ? .medium : .light).impactOccurred()
            }
            return
        }
        do {
            let event = CHHapticEvent(
                eventType: .hapticTransient,
                parameters: [
                    CHHapticEventParameter(parameterID: .hapticIntensity, value: intensity),
                    CHHapticEventParameter(parameterID: .hapticSharpness, value: sharpness)
                ],
                relativeTime: 0,
                duration: duration
            )
            let pattern = try CHHapticPattern(events: [event], parameters: [])
            let player = try engine.makePlayer(with: pattern)
            try engine.start()
            try player.start(atTime: 0)
        } catch {
            DispatchQueue.main.async {
                UIImpactFeedbackGenerator(style: .light).impactOccurred()
            }
        }
    }
}

private struct OrbUniforms {
    var time: Float
    var level: Float
    var low: Float
    var mid: Float
    var high: Float
    var stateMode: Float // 0: conectando, 1: escuchando, 2: pensando, 3: hablando
    var muted: Float
    var padding: Float
    var resX: Float
    var resY: Float
}

private let kAureaOrbMSL: String = """
#include <metal_stdlib>
using namespace metal;

struct OrbUniforms {
    float time;
    float level;
    float low;
    float mid;
    float high;
    float stateMode;
    float muted;
    float padding;
    float resX;
    float resY;
};

struct VertexOut {
    float4 position [[position]];
    float2 uv;
};

vertex VertexOut aureaOrbVertex(uint vid [[vertex_id]]) {
    float2 positions[3] = {
        float2(-1.0, -1.0),
        float2( 3.0, -1.0),
        float2(-1.0,  3.0)
    };
    VertexOut out;
    out.position = float4(positions[vid], 0.0, 1.0);
    out.uv = positions[vid] * 0.5 + 0.5;
    return out;
}

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(float2 p) {
    float value = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 4; i++) {
        value += amp * vnoise(p);
        p = float2(p.x * 1.65 - p.y * 1.15, p.x * 1.15 + p.y * 1.65);
        amp *= 0.5;
    }
    return value;
}

fragment float4 aureaOrbFragment(VertexOut in [[stage_in]], constant OrbUniforms &u [[buffer(0)]]) {
    float2 res = max(float2(u.resX, u.resY), float2(1.0));
    float2 p = (in.uv - 0.5) * float2(res.x / res.y, 1.0) * 2.28;
    float t = u.time;
    float energy = clamp(u.level, 0.0, 1.0);
    float low = clamp(u.low, 0.0, 1.0);
    float mid = clamp(u.mid, 0.0, 1.0);
    float high = clamp(u.high, 0.0, 1.0);
    float muteFactor = mix(1.0, 0.34, clamp(u.muted, 0.0, 1.0));

    float isSpeaking = smoothstep(2.2, 2.9, u.stateMode);
    float isThinking = smoothstep(1.2, 1.9, u.stateMode) * (1.0 - isSpeaking);
    float isListening = smoothstep(0.3, 0.9, u.stateMode) * (1.0 - isThinking) * (1.0 - isSpeaking);

    float stateSpeed = mix(0.65, 1.05, isListening) + isThinking * 1.45 + isSpeaking * 0.95;
    float speed = stateSpeed + energy * 1.05;

    float breathe = sin(t * (1.45 + isSpeaking * 1.55)) * (0.022 + isListening * 0.014);
    float thinkContract = -0.055 * isThinking;
    float baseRadius = 0.56 + breathe + thinkContract + low * 0.13 + energy * 0.065;

    float r = length(p);
    float angle = atan2(p.y, p.x);

    // 3D spherical projection for volumetric core & liquid filaments
    float normR = clamp(r / max(baseRadius, 0.05), 0.0, 1.0);
    float nz = sqrt(max(0.0, 1.0 - normR * normR));
    float3 normal3D = normalize(float3(p / max(baseRadius, 0.05), max(nz, 0.001)));

    // Organic domain-warped liquid plasma on 3D surface
    float2 sphUV = p / (0.65 + nz * 0.85);
    float2 warpP = sphUV * (2.15 + mid * 0.8) + float2(t * 0.24 * speed, -t * 0.19 * speed);
    float n1 = fbm(warpP);
    float n2 = fbm(warpP * 1.35 + float2(n1 * 1.6 + sin(t * 0.55), n1 * 1.35 - cos(t * 0.48)));
    float filaments = pow(clamp(1.0 - abs(n2 - 0.5) * 2.8, 0.0, 1.0), 2.4);

    // Subtle organic edge displacement driven by audio bands
    float edgeDisp = (n2 - 0.5) * (0.065 + mid * 0.14 + isSpeaking * 0.05)
                   + sin(angle * 4.0 + t * 1.8 * speed) * (0.008 + mid * 0.028)
                   + sin(angle * 9.0 - t * 2.9 * speed) * (0.004 + high * 0.018);
    float deformedR = r - edgeDisp;

    // Crisp glass-core sphere mask & soft atmospheric bloom
    float orbMask = smoothstep(baseRadius + 0.018, baseRadius - 0.018, deformedR);
    float innerGlass = smoothstep(baseRadius - 0.01, baseRadius - 0.14, deformedR);
    float halo = exp(-pow(max(0.0, deformedR - baseRadius * 0.78) * 3.3, 1.75)) * (0.24 + energy * 0.44 + isSpeaking * 0.14);

    // Volumetric 3D lighting: key specular + Fresnel rim + luminous core
    float fresnel = pow(1.0 - nz, 3.1);
    float3 lightDir = normalize(float3(-0.38, 0.52, 0.76));
    float3 viewDir = float3(0.0, 0.0, 1.0);
    float3 halfVec = normalize(lightDir + viewDir);
    float diffuse = max(0.0, dot(normal3D, lightDir));
    float specular = pow(max(0.0, dot(normal3D, halfVec)), 28.0);
    float corePulse = smoothstep(baseRadius * 0.88, 0.0, r) * (0.30 + low * 0.38 + energy * 0.25);

    // Dual precision 3D-tilted orbital energy rings (visible subtly, amplified when thinking/speaking)
    float rotA = t * (0.55 + isThinking * 1.15 + energy * 0.45);
    float2 rp1 = float2(p.x * cos(rotA) - p.y * sin(rotA), (p.x * sin(rotA) + p.y * cos(rotA)) * 2.45);
    float ring1Dist = abs(length(rp1) - (baseRadius + 0.16 + high * 0.045));
    float ring1 = smoothstep(0.014, 0.002, ring1Dist) * (0.14 + isThinking * 0.36 + high * 0.34 + energy * 0.16);

    float rotB = -t * (0.42 + isThinking * 0.95) + 1.1;
    float2 rp2 = float2((p.x * cos(rotB) - p.y * sin(rotB)) * 2.3, p.x * sin(rotB) + p.y * cos(rotB));
    float ring2Dist = abs(length(rp2) - (baseRadius + 0.21 + mid * 0.04));
    float ring2 = smoothstep(0.012, 0.002, ring2Dist) * (0.10 + isThinking * 0.28 + mid * 0.26);

    // Pure monochrome platinum / liquid silver / obsidian palette
    float sphereLum = 0.05
        + corePulse * 0.72
        + diffuse * 0.22 * innerGlass
        + filaments * (0.46 + mid * 0.42 + isSpeaking * 0.24) * (0.35 + nz * 0.65)
        + fresnel * (0.88 + high * 0.32)
        + specular * (0.78 + high * 0.35);

    float lum = orbMask * sphereLum + halo * 0.68 + ring1 + ring2;
    lum = clamp(lum * muteFactor, 0.0, 1.0);
    return float4(lum, lum, lum, 1.0);
}
"""

/// Renderizador GPU Metal real para iOS (60–120 fps, bajo consumo, 100% monocromático).
final class AureaMetalOrbCoordinator: NSObject, MTKViewDelegate {
    let levelMeter: LiveAudioLevelMeter
    var stateMode: Float = 0
    var muted: Float = 0

    private var device: MTLDevice?
    private var commandQueue: MTLCommandQueue?
    private var pipelineState: MTLRenderPipelineState?
    private var startTime: CFAbsoluteTime = CFAbsoluteTimeGetCurrent()
    private var smoothState: Float = 0
    private var smoothMuted: Float = 0

    init(levelMeter: LiveAudioLevelMeter) {
        self.levelMeter = levelMeter
        super.init()
    }

    func configure(view: MTKView) -> Bool {
        guard let dev = MTLCreateSystemDefaultDevice(),
              let queue = dev.makeCommandQueue() else {
            return false
        }
        do {
            let library = try dev.makeLibrary(source: kAureaOrbMSL, options: nil)
            guard let vFunc = library.makeFunction(name: "aureaOrbVertex"),
                  let fFunc = library.makeFunction(name: "aureaOrbFragment") else {
                return false
            }
            let desc = MTLRenderPipelineDescriptor()
            desc.vertexFunction = vFunc
            desc.fragmentFunction = fFunc
            desc.colorAttachments[0].pixelFormat = view.colorPixelFormat
            pipelineState = try dev.makeRenderPipelineState(descriptor: desc)
            device = dev
            commandQueue = queue
            view.device = dev
            view.clearColor = MTLClearColor(red: 0, green: 0, blue: 0, alpha: 1)
            view.framebufferOnly = true
            view.preferredFramesPerSecond = 60
            view.delegate = self
            return true
        } catch {
            return false
        }
    }

    func mtkView(_ view: MTKView, drawableSizeWillChange size: CGSize) {}

    func draw(in view: MTKView) {
        guard let pipeline = pipelineState,
              let queue = commandQueue,
              let drawable = view.currentDrawable,
              let passDesc = view.currentRenderPassDescriptor,
              let cmdBuffer = queue.makeCommandBuffer(),
              let encoder = cmdBuffer.makeRenderCommandEncoder(descriptor: passDesc) else { return }

        let spec = levelMeter.readSpectrumDecayed()
        smoothState = smoothState * 0.88 + stateMode * 0.12
        smoothMuted = smoothMuted * 0.86 + muted * 0.14

        var uniforms = OrbUniforms(
            time: Float(CFAbsoluteTimeGetCurrent() - startTime),
            level: spec.level,
            low: spec.low,
            mid: spec.mid,
            high: spec.high,
            stateMode: smoothState,
            muted: smoothMuted,
            padding: 0,
            resX: Float(view.drawableSize.width),
            resY: Float(view.drawableSize.height)
        )

        encoder.setRenderPipelineState(pipeline)
        encoder.setFragmentBytes(&uniforms, length: MemoryLayout<OrbUniforms>.stride, index: 0)
        encoder.drawPrimitives(type: .triangle, vertexStart: 0, vertexCount: 3)
        encoder.endEncoding()
        cmdBuffer.present(drawable)
        cmdBuffer.commit()
    }
}

private struct AureaMetalOrbRepresentable: UIViewRepresentable {
    let levelMeter: LiveAudioLevelMeter
    let stateMode: Int
    let isMuted: Bool

    func makeCoordinator() -> AureaMetalOrbCoordinator {
        AureaMetalOrbCoordinator(levelMeter: levelMeter)
    }

    func makeUIView(context: Context) -> MTKView {
        let view = MTKView()
        view.backgroundColor = .black
        view.isOpaque = true
        context.coordinator.stateMode = Float(stateMode)
        context.coordinator.muted = isMuted ? 1.0 : 0.0
        _ = context.coordinator.configure(view: view)
        return view
    }

    func updateUIView(_ uiView: MTKView, context: Context) {
        context.coordinator.stateMode = Float(stateMode)
        context.coordinator.muted = isMuted ? 1.0 : 0.0
    }
}

/// Orbe fluido monocromático: usa shader GPU Metal cuando está disponible y cae a Canvas orgánico si no.
struct AureaFluidMetalOrbView: View {
    let levelMeter: LiveAudioLevelMeter
    let stateMode: Int // 0 conectando, 1 escuchando, 2 pensando, 3 hablando
    let isMuted: Bool

    private let metalSupported: Bool = (MTLCreateSystemDefaultDevice() != nil)

    var body: some View {
        if metalSupported {
            AureaMetalOrbRepresentable(
                levelMeter: levelMeter,
                stateMode: stateMode,
                isMuted: isMuted
            )
            .frame(maxWidth: .infinity)
            .frame(height: 320)
        } else {
            AureaParticleOrbVisualizerView(
                levelMeter: levelMeter,
                isMuted: isMuted,
                isAiSpeaking: stateMode == 3,
                isConnecting: stateMode == 0
            )
        }
    }
}
