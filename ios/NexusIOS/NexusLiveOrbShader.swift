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
    float2 p = (in.uv - 0.5) * float2(res.x / res.y, 1.0) * 2.15;
    float t = u.time;
    float energy = clamp(u.level, 0.0, 1.0);
    float low = clamp(u.low, 0.0, 1.0);
    float mid = clamp(u.mid, 0.0, 1.0);
    float high = clamp(u.high, 0.0, 1.0);
    float muteFactor = mix(1.0, 0.36, clamp(u.muted, 0.0, 1.0));

    float stateSpeed = (u.stateMode > 2.5) ? 1.45 : (u.stateMode > 1.5 ? 2.05 : (u.stateMode > 0.5 ? 1.05 : 0.65));
    float speed = stateSpeed + energy * 0.9;
    float breathe = sin(t * (u.stateMode > 2.5 ? 2.9 : 1.5)) * 0.035;
    float thinkTight = (u.stateMode > 1.5 && u.stateMode < 2.5) ? -0.06 : 0.0;

    float baseRadius = 0.54 + breathe + thinkTight + low * 0.14 + energy * 0.07;

    float angle = atan2(p.y, p.x);
    float r = length(p);

    // Deformación líquida orgánica (domain-warped fBM)
    float2 warpP = p * (1.85 + mid * 0.65) + float2(t * 0.28 * speed, -t * 0.22 * speed);
    float n1 = fbm(warpP);
    float n2 = fbm(warpP + float2(n1 * 1.45 + sin(t * 0.6), n1 * 1.2 - cos(t * 0.5)));
    float ripple = sin(angle * 5.0 + t * 1.9 * speed) * (0.014 + mid * 0.048);
    float hiRipple = sin(angle * 11.0 - t * 3.1 * speed) * (0.006 + high * 0.03);
    float deformedR = r - (n2 - 0.5) * (0.14 + mid * 0.22 + low * 0.08) - ripple - hiRipple;

    // Máscara suave de la esfera fluida
    float orbMask = smoothstep(baseRadius + 0.035, baseRadius - 0.035, deformedR);
    float halo = exp(-pow(max(0.0, deformedR - baseRadius * 0.72) * 3.1, 1.85)) * (0.28 + energy * 0.42);

    // Sombreado esférico tipo mercurio / vidrio monocromático con Fresnel
    float nz = sqrt(max(0.0, 1.0 - clamp(deformedR / max(baseRadius, 0.05), 0.0, 1.0)));
    float fresnel = pow(1.0 - nz, 2.75);
    float fluidSheen = pow(clamp(n2 * 1.15, 0.0, 1.0), 1.8);
    float innerCore = smoothstep(baseRadius * 0.92, 0.02, r) * (0.28 + low * 0.36 + energy * 0.22);

    // Micro-anillo orbital delicado que reacciona a agudos
    float ringDist = abs(r - (baseRadius + 0.14 + sin(angle * 3.0 + t * 1.2) * 0.022 + high * 0.06));
    float ringAlpha = smoothstep(0.016, 0.002, ringDist) * (0.18 + high * 0.45 + energy * 0.2);

    // Solo blanco, plata y negro puro
    float lum = 0.0;
    lum += orbMask * (0.10 + innerCore * 0.85 + fluidSheen * (0.58 + mid * 0.35) + fresnel * (0.72 + high * 0.35));
    lum += halo * 0.78;
    lum += ringAlpha;

    // Destello sutil en el borde cuando habla o escucha
    float spec = pow(clamp(dot(normalize(float2(p.x + 0.18, p.y - 0.22)), float2(0.0, -1.0)) * nz, 0.0, 1.0), 10.0);
    lum += orbMask * spec * (0.45 + high * 0.55);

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
            .frame(height: 290)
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
