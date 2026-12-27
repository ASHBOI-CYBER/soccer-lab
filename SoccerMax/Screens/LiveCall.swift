// LIVE CALL WITH SOCCO, test stage (2026-12-27). A video call: Socco sees the player through the camera, hears them
// and talks back. The server (supabase/functions/live-call) opens the call with OpenAI; after that, sound and video go
// straight from the phone to OpenAI over WebRTC. Nothing is recorded.
//   LiveWire        the WebRTC connection: camera, microphone, Socco's voice, and the "oai-events" message channel
//   LiveCall        the call itself: permissions, start, time limit, captions, what it cost, hanging up
//   LiveCallView    the yes from the player (and a parent), the call screen
//   CallBrief       the written summary after a call: what was discussed, strengths, what to work on, drills from the
//                   app. Kept on the phone (last 20). Its drills go on the Fix List, and Socco reads the last ones
//                   before the next call, so each session builds on the one before.
// Only in test builds for now (`LiveCall.testing`): Settings > Test > Call Socco. English only until it ships.
// Test builds: `-route livecall:demo` shows the call screen without calling, `livecall:ask` the question before it,
// `livecall:brief` a summary.
import AVFoundation
import SwiftUI
import WebRTC

// MARK: - the connection

final class LiveWire: NSObject {
    private static let factory: RTCPeerConnectionFactory = {
        RTCInitializeSSL()
        let enc = RTCDefaultVideoEncoderFactory()
        enc.preferredCodec = RTCVideoCodecInfo(name: "H264")   // the only video OpenAI takes
        return RTCPeerConnectionFactory(encoderFactory: enc, decoderFactory: RTCDefaultVideoDecoderFactory())
    }()

    /// Always called on the main thread.
    var onEvent: (([String: Any]) -> Void)?
    var onLost: (() -> Void)?

    private(set) var video: RTCVideoTrack?
    private var pc: RTCPeerConnection?
    private var channel: RTCDataChannel?
    private var mic: RTCAudioTrack?
    private var camera: RTCCameraVideoCapturer?
    private(set) var front = true

    /// Sets everything up and returns the offer to send to the server.
    func offer() async throws -> String {
        // loudspeaker, echo cancelling on: the phone stands a few metres away
        let audio = RTCAudioSessionConfiguration.webRTC()
        audio.category = AVAudioSession.Category.playAndRecord.rawValue
        audio.mode = AVAudioSession.Mode.videoChat.rawValue
        audio.categoryOptions = [.defaultToSpeaker, .allowBluetooth]
        RTCAudioSessionConfiguration.setWebRTC(audio)

        let config = RTCConfiguration()
        config.sdpSemantics = .unifiedPlan
        let none = RTCMediaConstraints(mandatoryConstraints: nil, optionalConstraints: nil)
        guard let pc = Self.factory.peerConnection(with: config, constraints: none, delegate: self) else { throw Problem() }
        self.pc = pc

        let mic = Self.factory.audioTrack(with: Self.factory.audioSource(with: none), trackId: "mic")
        pc.add(mic, streamIds: ["player"])
        self.mic = mic

        let source = Self.factory.videoSource()
        let track = Self.factory.videoTrack(with: source, trackId: "camera")
        let sendOnly = RTCRtpTransceiverInit()
        sendOnly.direction = .sendOnly
        pc.addTransceiver(with: track, init: sendOnly)
        video = track
        camera = RTCCameraVideoCapturer(delegate: source)
        await startCamera()

        channel = pc.dataChannel(forLabel: "oai-events", configuration: RTCDataChannelConfiguration())
        channel?.delegate = self

        let offer = try await pc.offer(for: none)
        try await pc.setLocalDescription(offer)
        // the offer has to carry the phone's network addresses: wait for them, 3 seconds at most
        for _ in 0..<30 where pc.iceGatheringState != .complete { try? await Task.sleep(for: .milliseconds(100)) }
        guard let sdp = pc.localDescription?.sdp else { throw Problem() }
        return sdp
    }

    func answer(_ sdp: String) async throws {
        try await pc?.setRemoteDescription(RTCSessionDescription(type: .answer, sdp: sdp))
    }

    func send(_ event: [String: Any]) {
        guard channel?.readyState == .open, let d = try? JSONSerialization.data(withJSONObject: event) else { return }
        channel?.sendData(RTCDataBuffer(data: d, isBinary: false))
    }

    func mute(_ on: Bool) { mic?.isEnabled = !on }

    func flip() async {
        front.toggle()
        await startCamera()
    }

    private func startCamera() async {
        let want: AVCaptureDevice.Position = front ? .front : .back
        guard let cam = RTCCameraVideoCapturer.captureDevices().first(where: { $0.position == want }) else { return }   // the simulator has none
        // 720p is plenty: OpenAI makes the pictures smaller anyway
        let formats = RTCCameraVideoCapturer.supportedFormats(for: cam)
        let best = formats.min { a, b in
            let x = CMVideoFormatDescriptionGetDimensions(a.formatDescription), y = CMVideoFormatDescriptionGetDimensions(b.formatDescription)
            let dx: Int32 = abs(x.width - 1280) + abs(x.height - 720)
            let dy: Int32 = abs(y.width - 1280) + abs(y.height - 720)
            return dx < dy
        }
        guard let best else { return }
        await withCheckedContinuation { (c: CheckedContinuation<Void, Never>) in
            camera?.startCapture(with: cam, format: best, fps: 30) { _ in c.resume() }
        }
    }

    func close() {
        camera?.stopCapture()
        channel?.delegate = nil
        channel?.close()
        pc?.delegate = nil
        pc?.close()
        camera = nil; channel = nil; pc = nil; mic = nil; video = nil
        onEvent = nil; onLost = nil
    }

    struct Problem: Error {}
}

extension LiveWire: RTCDataChannelDelegate {
    func dataChannelDidChangeState(_ dataChannel: RTCDataChannel) {}
    func dataChannel(_ dataChannel: RTCDataChannel, didReceiveMessageWith buffer: RTCDataBuffer) {
        guard let e = (try? JSONSerialization.jsonObject(with: buffer.data)) as? [String: Any] else { return }
        DispatchQueue.main.async { self.onEvent?(e) }
    }
}

extension LiveWire: RTCPeerConnectionDelegate {
    func peerConnection(_ peerConnection: RTCPeerConnection, didChange stateChanged: RTCSignalingState) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didAdd stream: RTCMediaStream) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didRemove stream: RTCMediaStream) {}
    func peerConnectionShouldNegotiate(_ peerConnection: RTCPeerConnection) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCIceConnectionState) {
        if newState == .failed || newState == .closed { DispatchQueue.main.async { self.onLost?() } }
    }
    func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCIceGatheringState) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didGenerate candidate: RTCIceCandidate) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didRemove candidates: [RTCIceCandidate]) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didOpen dataChannel: RTCDataChannel) {}
}

// MARK: - the summary

struct CallPoint: Codable, Hashable {
    var title: String
    var detail: String
    var drill_ids: [String]
    /// Only drills this app has.
    var drills: [String] { drill_ids.filter { Library.shared.has($0) } }
}

struct CallBrief: Codable, Hashable, Identifiable {
    var id = UUID()
    var date = Date()
    var seconds = 0
    var enough: Bool
    var title: String
    var summary: String
    var discussed: [String]
    var strengths: [CallPoint]
    var weaknesses: [CallPoint]
    var next: String

    private enum CodingKeys: String, CodingKey { case id, date, seconds, enough, title, summary, discussed, strengths, weaknesses, next }
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        date = try c.decodeIfPresent(Date.self, forKey: .date) ?? Date()
        seconds = try c.decodeIfPresent(Int.self, forKey: .seconds) ?? 0
        enough = try c.decode(Bool.self, forKey: .enough)
        title = try c.decode(String.self, forKey: .title)
        summary = try c.decode(String.self, forKey: .summary)
        discussed = try c.decode([String].self, forKey: .discussed)
        strengths = try c.decode([CallPoint].self, forKey: .strengths)
        weaknesses = try c.decode([CallPoint].self, forKey: .weaknesses)
        next = try c.decode(String.self, forKey: .next)
    }
}

/// A call whose summary hasn't been written yet (no connection, or the app was closed): tried again next time.
private struct WaitingBrief: Codable { var call: String; var transcript: String; var seconds: Int; var date: Date }

@MainActor @Observable
final class CallBriefs {
    static let shared = CallBriefs()
    private(set) var all: [CallBrief] = []
    private(set) var writing = false
    private(set) var problem: String?
    private static let key = "live.briefs.v1"
    private static let waitKey = "live.briefs.waiting.v1"

    private init() {
        if let d = UserDefaults.standard.data(forKey: Self.key), let b = try? JSONDecoder().decode([CallBrief].self, from: d) { all = b }
    }

    var waiting: Bool { UserDefaults.standard.data(forKey: Self.waitKey) != nil }

    func ask(call: String, transcript: String, seconds: Int, store: AppStore) async {
        let w = WaitingBrief(call: call, transcript: transcript, seconds: seconds, date: Date())
        UserDefaults.standard.set(try? JSONEncoder().encode(w), forKey: Self.waitKey)
        await write(store)
    }

    /// Writes the summary that is waiting, if there is one. The words of the call leave the phone's storage after that.
    func write(_ store: AppStore) async {
        guard !writing, let d = UserDefaults.standard.data(forKey: Self.waitKey), let w = try? JSONDecoder().decode(WaitingBrief.self, from: d) else { return }
        writing = true; problem = nil
        defer { writing = false }
        do {
            let (code, data) = try await Team.shared.api.function("live-call", ["action": "brief", "call": w.call, "transcript": w.transcript, "context": LiveCall.context(store), "lang": Lang.englishName])
            struct Reply: Decodable { let brief: CallBrief?; let error: String? }
            let r = try? JSONDecoder().decode(Reply.self, from: data)
            if var b = r?.brief {
                UserDefaults.standard.removeObject(forKey: Self.waitKey)
                b.seconds = w.seconds; b.date = w.date
                all = Array(([b] + all).prefix(20))
                save()
                Lab.shared.toFixList(b.weaknesses.flatMap(\.drills))
                Haptics.play(.goal)
            } else {
                // too short, or already written: asking again won't help
                if code == 400 || code == 409 { UserDefaults.standard.removeObject(forKey: Self.waitKey) }
                problem = r?.error ?? "Couldn't write your summary. Try again."
            }
        } catch {
            problem = "Couldn't write your summary. Check your connection."
        }
    }

    func delete(_ b: CallBrief) { all.removeAll { $0.id == b.id }; save() }

    /// Account deleted: the summaries go too.
    func reset() {
        all = []; problem = nil
        UserDefaults.standard.removeObject(forKey: Self.key)
        UserDefaults.standard.removeObject(forKey: Self.waitKey)
    }

    private func save() { UserDefaults.standard.set(try? JSONEncoder().encode(all), forKey: Self.key) }

    /// What Socco should remember of the last calls, in plain lines. Empty when there was no call yet.
    func memory(_ n: Int) -> String {
        all.filter(\.enough).prefix(n).map { b in
            let when = b.date.formatted(.dateTime.day().month(.abbreviated))
            let work = b.weaknesses.map { p in
                let names = p.drills.map { Library.shared.drill($0).name }.joined(separator: ", ")
                return p.title + (names.isEmpty ? "" : " (drills given: \(names))")
            }.joined(separator: "; ")
            return "Live call with Socco on \(when), \(max(1, b.seconds / 60)) min, \(b.title): \(b.summary) Good at: \(b.strengths.map(\.title).joined(separator: "; ")). To work on: \(work). Before the next call: \(b.next)"
        }.joined(separator: "\n")
    }

    #if DEBUG
    static let demo: CallBrief? = try? JSONDecoder().decode(CallBrief.self, from: Data(#"{"enough":true,"seconds":1260,"title":"Finishing with your weaker foot","summary":"We worked on shooting with your left foot. By the end your standing foot was next to the ball almost every time, and your shots stayed lower.","discussed":["You asked why your left-foot shots go over the bar: you were leaning back.","We warmed up with toe taps, then shot from close range at half speed.","You tried ten shots with your chest over the ball. The last four stayed low."],"strengths":[{"title":"Quick feet","detail":"Your small touches before the shot are light and close.","drill_ids":["toe-taps"]}],"weaknesses":[{"title":"Leaning back when you shoot","detail":"Your chest goes back and the ball goes up. Put your standing foot beside the ball and keep your chest over it.","drill_ids":["wall-first-touch"]},{"title":"Looking up too late","detail":"Check the goal before your last touch, not after it.","drill_ids":["scan-and-turn"]}],"next":"Do your two drills three times this week, slowly at first, and tell me how it felt."}"#.utf8))
    #endif
}

// MARK: - the call

@MainActor @Observable
final class LiveCall {
    enum Phase: Equatable { case ready, calling, live, ending, done, failed(String) }

    /// Debug and TestFlight builds only. App Store players never see it.
    static var testing: Bool {
        #if DEBUG
        return true
        #else
        return Bundle.main.appStoreReceiptURL?.lastPathComponent == "sandboxReceipt"
        #endif
    }
    /// What OpenAI charges for a minute with video.
    static let perMinute = 0.07

    private(set) var phase: Phase = .ready
    private(set) var caption = ""
    private(set) var talking = false
    private(set) var muted = false
    /// Seconds since Socco joined, and the longest this call may run.
    private(set) var seconds = 0
    private(set) var limit = 2700
    /// Seconds billed, as OpenAI last said.
    private(set) var billed = 0
    private(set) var video: RTCVideoTrack?
    private(set) var front = true

    private var wire: LiveWire?
    private var callID: String?
    private var clock: Task<Void, Never>?
    private var lastWord = Date.distantPast
    private var warned = false
    private var closed = false
    /// The words of the call, for the summary: who spoke, and what they said.
    private var lines: [(who: String, text: String)] = []
    private var heard = Date()
    private var nudged = false

    var cost: Double { Double(max(billed, seconds)) / 60 * Self.perMinute }

    func start(_ store: AppStore) async {
        guard phase != .calling, phase != .live, phase != .ending else { return }
        phase = .calling
        caption = ""; seconds = 0; billed = 0; warned = false; closed = false; muted = false; callID = nil; lines = []; heard = Date(); nudged = false
        guard await AVCaptureDevice.requestAccess(for: .video), await AVAudioApplication.requestRecordPermission() else {
            phase = .failed("Socco needs the camera and the microphone. Turn them on in Settings > Soccer Lab.")
            return
        }
        let w = LiveWire()
        wire = w
        w.onEvent = { [weak self] e in self?.got(e) }
        w.onLost = { [weak self] in Task { await self?.end("lost") } }
        do {
            let sdp = try await w.offer()
            video = w.video
            guard phase == .calling else { return }   // hung up while it was ringing
            let (code, data) = try await Team.shared.api.function("live-call", ["action": "start", "sdp": sdp, "context": Self.context(store), "lang": Lang.englishName])
            struct Reply: Decodable { let sdp: String?; let call: String?; let seconds: Int?; let error: String? }
            let r = try? JSONDecoder().decode(Reply.self, from: data)
            callID = r?.call
            guard (200..<300).contains(code), let answer = r?.sdp else { return fail(r?.error ?? "Couldn't start the call. Try again.") }
            limit = r?.seconds ?? 2700
            guard phase == .calling else { await report("hung up while calling"); return }
            try await w.answer(answer)
        } catch let e as SupabaseError {
            await report("error"); fail(e.message)
        } catch {
            await report("error"); fail("Couldn't start the call. Check your connection.")
        }
        // Socco never joined
        try? await Task.sleep(for: .seconds(20))
        if phase == .calling, wire === w { await report("never joined"); fail("Socco didn't pick up. Try again.") }
    }

    /// What Socco knows about the player: what the chat knows, plus the skill ratings, earlier calls and drill ids.
    static func context(_ store: AppStore) -> String {
        let now = SkillMap.compute(store)
        let ratings = SkillMap.keys.map { "\(SkillMap.attr($0).name) \(now.rating($0))" }.joined(separator: ", ")
        // the list with ids replaces the chat's list of names
        var l = Coach.context(store).components(separatedBy: "\n").filter { !$0.hasPrefix("Drills in the app, by skill:") && !$0.hasPrefix("Live call with Socco") }
        l.append("Skill ratings in the app, out of 99 (they start from the player's own answers): \(ratings)")
        let past = CallBriefs.shared.memory(3)
        l.append(past.isEmpty ? "No live calls before this one." : past)
        let groups = Dictionary(grouping: Library.shared.drills, by: \.skill)
        l.append("Drills in the app, by skill, as id=name: " + groups.keys.sorted().map { s in
            "\(s): " + (groups[s] ?? []).map { "\($0.id)=\($0.name)" }.joined(separator: ", ")
        }.joined(separator: " | "))
        return l.joined(separator: "\n")
    }

    private func said(_ who: String, _ t: String) {
        heard = Date(); nudged = false
        if lines.last?.who == who { lines[lines.count - 1].text += t } else { lines.append((who, t)) }
    }

    private func fail(_ why: String) {
        hangUp()
        phase = .failed(why)
    }

    private func got(_ e: [String: Any]) {
        switch e["type"] as? String ?? "" {
        case "session.started":
            guard phase == .calling else { return }
            phase = .live
            UIApplication.shared.isIdleTimerDisabled = true
            Haptics.play(.latch)
            clock = Task { [weak self] in
                while !Task.isCancelled {
                    try? await Task.sleep(for: .seconds(1))
                    if Task.isCancelled { return }
                    await self?.tick()
                }
            }
        case "session.output_transcript.delta":
            guard let t = e["delta"] as? String else { return }
            said("Socco", t)
            if Date().timeIntervalSince(lastWord) > 1.6 { caption = "" }   // a new thought starts a new caption
            caption = String((caption + t).suffix(220))
            lastWord = Date()
            talking = true
        case "session.input_transcript.delta":
            if let t = e["delta"] as? String { said("Player", t) }
        case "session.usage.updated":
            if let s = (e["usage"] as? [String: Any])?["seconds"] as? NSNumber { billed = s.intValue }
        case "session.closed":
            if let s = (e["usage"] as? [String: Any])?["seconds"] as? NSNumber { billed = s.intValue }
            closed = true
            if phase == .live { Task { await end(e["reason"] as? String ?? "closed") } }
        case "session.delegation.created":
            // there is no backend: tell Socco to answer from what it sees
            guard let id = (e["delegation"] as? [String: Any])?["id"] as? String else { return }
            wire?.send(["type": "session.instructions.append", "delegation_id": id, "content": "No backend is available. Answer yourself, from what you see and hear."])
        case "error":
            print("live call error:", e)
        default: break
        }
    }

    private func tick() async {
        guard phase == .live else { return }
        seconds += 1
        if talking, Date().timeIntervalSince(lastWord) > 0.9 { talking = false }
        if seconds % 30 == 0, let id = callID {
            let s = max(billed, seconds)
            Task { _ = try? await Team.shared.api.function("live-call", ["action": "beat", "call": id, "seconds": s]) }
        }
        // nobody has said a word for a while: Socco checks in, then hangs up, because every minute costs money
        let quiet = Date().timeIntervalSince(heard)
        if quiet > 100, !nudged {
            nudged = true
            wire?.send(["type": "session.instructions.append", "delegation_id": NSNull(), "content": "Nobody has spoken for a while. If the player is training, tell them what you see. If you can't see them, ask if they're still there."])
        }
        if quiet > 240 { await end("quiet"); return }
        if !warned, limit - seconds <= 90 {
            warned = true
            wire?.send(["type": "session.instructions.append", "delegation_id": NSNull(), "content": "About a minute and a half is left on this call. Finish what you are doing, then recap: what improved, the one thing to work on, which drill from the app to do, and that the written summary comes after the call. Say goodbye."])
        }
        if seconds >= limit { await end("time limit") }
    }

    func mute() { muted.toggle(); wire?.mute(muted) }
    func flip() async { await wire?.flip(); front = wire?.front ?? true }

    /// The call's id and words, for the summary. Nil when there was nothing to sum up.
    private(set) var ended: (call: String, transcript: String, seconds: Int)?

    func end(_ reason: String = "player") async {
        guard phase == .live || phase == .calling else { return }
        let was = phase
        phase = .ending
        clock?.cancel()
        if was == .live, !closed {
            wire?.mute(true)
            wire?.send(["type": "session.close"])
            // the last count of seconds comes with the goodbye
            for _ in 0..<30 where !closed { try? await Task.sleep(for: .milliseconds(100)) }
        }
        hangUp()
        let words = lines.map { "\($0.who): \($0.text.trimmingCharacters(in: .whitespacesAndNewlines))" }.joined(separator: "\n")
        ended = was == .live && lines.contains { $0.who == "Player" } ? callID.map { ($0, words, seconds) } : nil
        await report(reason)
        phase = was == .live ? .done : .ready
    }

    private func hangUp() {
        clock?.cancel(); clock = nil
        wire?.close(); wire = nil
        video = nil; talking = false
        UIApplication.shared.isIdleTimerDisabled = false
    }

    /// Tells the server how long it was (the cost log).
    private func report(_ reason: String) async {
        guard let id = callID else { return }
        callID = nil
        _ = try? await Team.shared.api.function("live-call", ["action": "end", "call": id, "seconds": max(billed, seconds), "reason": reason])
    }

    #if DEBUG
    func demo() { phase = .live; seconds = 754; caption = "Nice, your standing foot was right beside the ball that time. Now lean over it a little more."; talking = true }
    #endif
}

// MARK: - the screen

private struct CameraPicture: UIViewRepresentable {
    let track: RTCVideoTrack
    let mirrored: Bool
    func makeCoordinator() -> Holder { Holder() }
    func makeUIView(context: Context) -> RTCMTLVideoView {
        let v = RTCMTLVideoView()
        v.videoContentMode = .scaleAspectFill
        track.add(v)
        context.coordinator.track = track
        return v
    }
    func updateUIView(_ v: RTCMTLVideoView, context: Context) {
        v.transform = mirrored ? CGAffineTransform(scaleX: -1, y: 1) : .identity
    }
    static func dismantleUIView(_ v: RTCMTLVideoView, coordinator: Holder) { coordinator.track?.remove(v) }
    final class Holder { var track: RTCVideoTrack? }
}

struct LiveCallView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scene
    @AppStorage("live.consent.v1") private var agreed = false
    @State private var call = LiveCall()
    @State private var team = Team.shared
    @State private var grownUp = false
    @State private var briefs = CallBriefs.shared
    @State private var open: CallBrief?

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            switch call.phase {
            case .ready, .failed: before
            case .calling, .live, .ending: during
            case .done: after
            }
        }
        .onAppear {
            #if DEBUG
            if DebugRoute.parts.first == "livecall", DebugRoute.parts.contains("demo") { call.demo() }
            if DebugRoute.parts.first == "livecall", DebugRoute.parts.contains("brief") { open = CallBriefs.demo }
            #endif
        }
        .task { await briefs.write(store) }   // one that couldn't be written last time
        .onChange(of: call.phase) { _, p in
            guard p == .done, let e = call.ended else { return }
            Task {
                await briefs.ask(call: e.call, transcript: e.transcript, seconds: e.seconds, store: store)
            }
        }
        .sheet(item: $open) { CallBriefView(brief: $0) }
        // leaving the app ends the call: it costs money every second
        .onChange(of: scene) { _, s in if s == .background { Task { await call.end("left the app") } } }
        .interactiveDismissDisabled()
    }

    // MARK: before

    private var before: some View {
        ScrollView {
            VStack(spacing: 18) {
                HStack {
                    Spacer()
                    Button { dismiss() } label: { Image(systemName: "xmark").font(.system(size: 16, weight: .bold)) }
                        .buttonStyle(.gameRound(.charcoal, size: 44)).accessibilityLabel("Close")
                }
                MascotVideo(talking: false).frame(width: 150, height: 150)
                Text(verbatim: "Call Socco").font(.system(size: 30, weight: .heavy)).foregroundStyle(C.creme)
                Text(verbatim: "Stand your phone up so Socco can see your whole body and the ball. Socco watches you train and talks you through it.")
                    .font(F.round(16, .medium)).foregroundStyle(C.creme2).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                if case .failed(let why) = call.phase {
                    Text(why).font(F.round(15, .semibold)).foregroundStyle(C.gold).multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }
                if !team.signedIn && !DebugRoute.parts.contains("ask") {
                    AppleSignIn()
                } else if !agreed {
                    consent
                } else {
                    Button { Task { await call.start(store) } } label: { Label { Text(verbatim: "Start the call") } icon: { Image(systemName: "video.fill") } }
                        .buttonStyle(.game(.brand))
                    Text(verbatim: "Test version. 45 minutes a day, in one call or several.")
                        .font(F.round(13, .medium)).foregroundStyle(C.muted)
                }
                if !briefs.all.isEmpty { past }
            }
            .padding(20)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
        }
        .background(AppBackground())
    }

    private var past: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(verbatim: "Your calls").font(.system(size: 17, weight: .bold)).foregroundStyle(C.creme)
            ForEach(briefs.all) { b in
                Button { open = b } label: {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(verbatim: b.title).font(F.round(16, .bold)).foregroundStyle(C.creme).multilineTextAlignment(.leading)
                            Text(verbatim: b.date.formatted(.dateTime.day().month(.abbreviated)) + " · \(max(1, b.seconds / 60)) min")
                                .font(F.round(13, .semibold)).foregroundStyle(C.muted)
                        }
                        Spacer(minLength: 0)
                        Image(systemName: "chevron.right").font(.system(size: 14, weight: .bold)).foregroundStyle(C.muted)
                    }
                    .padding(14)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(C.char800))
                }
                .buttonStyle(.plain)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, 10)
    }

    private var consent: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(verbatim: "Before you call").font(.system(size: 17, weight: .bold)).foregroundStyle(C.creme)
            Text(verbatim: "Socco is an AI, not a person, and it can get things wrong. During a call, your camera video, your voice and a short summary of your training go to OpenAI, the company that runs the live AI. After the call, the words you both said go to Anthropic, the company that makes the Claude AI, to write your summary. The summary is saved on your phone. Soccer Lab doesn't keep the video or the sound. Make sure nobody else is in view unless they're OK with it.")
                .font(F.round(14, .medium)).foregroundStyle(C.creme2).fixedSize(horizontal: false, vertical: true)
            Toggle(isOn: $grownUp) {
                Text(verbatim: "I'm 18 or older, or I'm 13 or older and my parent or guardian said yes to this.")
                    .font(F.round(14, .semibold)).foregroundStyle(C.creme).fixedSize(horizontal: false, vertical: true)
            }
            .tint(C.brand)
            Button { agreed = true; Haptics.play(.latch) } label: { Text(verbatim: "I agree") }
                .buttonStyle(.game(.brand, height: 50, font: 17)).disabled(!grownUp)
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(C.char800)
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(C.line, lineWidth: 1)))
    }

    // MARK: during

    private func time(_ s: Int) -> String { String(format: "%d:%02d", s / 60, s % 60) }

    private var during: some View {
        ZStack {
            if let t = call.video {
                CameraPicture(track: t, mirrored: call.front).ignoresSafeArea()
            } else {
                LinearGradient(colors: [C.char700, C.char900], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            }
            VStack(spacing: 0) {
                HStack {
                    HStack(spacing: 7) {
                        Circle().fill(call.phase == .live ? Color.red : C.muted).frame(width: 9, height: 9)
                        Text(verbatim: call.phase == .live ? time(call.seconds) : call.phase == .ending ? "Ending…" : "Calling Socco…")
                            .font(F.round(15, .bold)).monospacedDigit().foregroundStyle(.white)
                    }
                    .padding(.horizontal, 14).frame(height: 36).background(Capsule().fill(.black.opacity(0.55)))
                    Spacer()
                    if call.phase == .live {
                        Text(verbatim: String(format: "$%.2f", call.cost) + " · " + time(max(0, call.limit - call.seconds)) + " left")
                            .font(F.round(13, .bold)).monospacedDigit().foregroundStyle(.white)
                            .padding(.horizontal, 12).frame(height: 36).background(Capsule().fill(.black.opacity(0.55)))
                    }
                }
                Spacer()
                HStack(alignment: .bottom, spacing: 4) {
                    MascotVideo(talking: call.talking).frame(width: 96, height: 96)
                    if !call.caption.isEmpty {
                        Text(verbatim: call.caption).font(.system(size: 17, weight: .semibold)).foregroundStyle(.white)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(14)
                            .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(.black.opacity(0.62)))
                    }
                    Spacer(minLength: 0)
                }
                .padding(.bottom, 16)
                HStack(spacing: 26) {
                    round(call.muted ? "mic.slash.fill" : "mic.fill", call.muted ? Color.white : .black.opacity(0.55), call.muted ? .black : .white, call.muted ? "Unmute" : "Mute") { call.mute() }
                    round("phone.down.fill", .red, .white, "End call", size: 74) { Task { await call.end() } }
                    round("arrow.triangle.2.circlepath.camera.fill", .black.opacity(0.55), .white, "Flip camera") { Task { await call.flip() } }
                }
                .disabled(call.phase == .ending)
            }
            .padding(18)
            .frame(maxWidth: 600)
        }
    }

    private func round(_ icon: String, _ fill: Color, _ ink: Color, _ label: String, size: CGFloat = 58, _ go: @escaping () -> Void) -> some View {
        Button(action: go) {
            Image(systemName: icon).font(.system(size: size * 0.38, weight: .bold)).foregroundStyle(ink)
                .frame(width: size, height: size).background(Circle().fill(fill))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(verbatim: label))
    }

    // MARK: after

    private var after: some View {
        VStack(spacing: 16) {
            Spacer()
            MascotVideo(talking: false).frame(width: 150, height: 150)
            Text(verbatim: "Good work!").font(.system(size: 28, weight: .heavy)).foregroundStyle(C.creme)
            Text(verbatim: "Call time \(time(call.seconds)) · billed \(time(call.billed)) · cost about " + String(format: "$%.2f", call.cost))
                .font(F.round(15, .semibold)).foregroundStyle(C.creme2).multilineTextAlignment(.center)
            if briefs.writing {
                HStack(spacing: 10) {
                    ProgressView().tint(C.brandHi)
                    Text(verbatim: "Socco is writing your summary…").font(F.round(15, .semibold)).foregroundStyle(C.creme)
                }
            } else if let why = briefs.problem, call.ended != nil {
                Text(verbatim: why).font(F.round(15, .semibold)).foregroundStyle(C.gold).multilineTextAlignment(.center)
                if briefs.waiting {
                    Button { Task { await briefs.write(store) } } label: { Text(verbatim: "Try again") }.buttonStyle(.game(.brand, height: 48, font: 17))
                }
            } else if call.ended != nil, let b = briefs.all.first {
                Button { open = b } label: { Text(verbatim: "See your summary") }.buttonStyle(.game(.brand))
            }
            Spacer()
            Button { Task { await call.start(store) } } label: { Text(verbatim: "Call again") }.buttonStyle(.game(.charcoal)).disabled(briefs.writing)
            Button { dismiss() } label: { Text(verbatim: "Done") }.buttonStyle(.game(.charcoal))
        }
        .padding(20)
        .frame(maxWidth: 560)
        .background(AppBackground())
    }
}

// MARK: - the summary screen

struct CallBriefView: View {
    let brief: CallBrief
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(verbatim: brief.date.formatted(.dateTime.weekday(.wide).day().month(.wide)) + " · \(max(1, brief.seconds / 60)) min")
                            .font(F.round(13, .bold)).foregroundStyle(C.brandHi)
                        Text(verbatim: brief.title).font(.system(size: 28, weight: .heavy)).foregroundStyle(C.creme)
                        Text(verbatim: brief.summary).font(F.round(16, .medium)).foregroundStyle(C.creme2)
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    if !brief.next.isEmpty {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(verbatim: "Before your next call").font(F.round(13, .bold)).foregroundStyle(.white.opacity(0.85))
                            Text(verbatim: brief.next).font(F.round(17, .bold)).foregroundStyle(.white)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.brand))
                    }
                    if !brief.weaknesses.isEmpty {
                        part("What to work on", brief.weaknesses)
                        if brief.weaknesses.contains(where: { !$0.drills.isEmpty }) {
                            Text(verbatim: "These drills are on your Fix List in Training. Do each one \(Lab.fixGoal) times and it clears.")
                                .font(F.round(13, .semibold)).foregroundStyle(C.muted).fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    if !brief.strengths.isEmpty { part("What you do well", brief.strengths) }
                    if !brief.discussed.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            heading("What we talked about")
                            ForEach(Array(brief.discussed.enumerated()), id: \.offset) { _, line in
                                HStack(alignment: .firstTextBaseline, spacing: 10) {
                                    Circle().fill(C.brandHi).frame(width: 6, height: 6)
                                    Text(verbatim: line).font(F.round(15, .medium)).foregroundStyle(C.creme2)
                                        .fixedSize(horizontal: false, vertical: true)
                                }
                            }
                        }
                    }
                    Text(verbatim: "Written by AI from your call, so it can get things wrong.")
                        .font(F.round(12, .medium)).foregroundStyle(C.muted)
                }
                .padding(20)
                .frame(maxWidth: 600, alignment: .leading)
                .frame(maxWidth: .infinity)
            }
            .background(AppBackground())
            .navigationDestination(for: Drill.self) { DrillDetail(drill: $0) }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) { Button { dismiss() } label: { Text(verbatim: "Done").fontWeight(.bold) } }
            }
        }
    }

    private func heading(_ t: String) -> some View {
        Text(verbatim: t).font(.system(size: 20, weight: .bold)).foregroundStyle(C.creme)
    }

    private func part(_ t: String, _ list: [CallPoint]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            heading(t)
            ForEach(Array(list.enumerated()), id: \.offset) { _, p in
                VStack(alignment: .leading, spacing: 8) {
                    Text(verbatim: p.title).font(F.round(17, .bold)).foregroundStyle(C.creme)
                    Text(verbatim: p.detail).font(F.round(15, .medium)).foregroundStyle(C.creme2)
                    ForEach(p.drills, id: \.self) { id in LabDrillRow(drill: Library.shared.drill(id)) }
                }
                .fixedSize(horizontal: false, vertical: true)
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800))
            }
        }
    }
}
