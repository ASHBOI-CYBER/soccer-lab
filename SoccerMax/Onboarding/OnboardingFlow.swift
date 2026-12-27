// The onboarding flow, native: one screen per step, answers save as you go (AppStore.answers).
// v5 (2026-12-12, user: "copy their format, our own style"): three intro slides with the app working on real footage
// (OBIntro.swift), Socco introduces himself and asks every question (OBKit.swift `SoccoAsks`), new questions that change
// the plan (play style, spot in the team, improve first, training weekdays, where you train, injuries; LabPlan), a
// "why a plan" page, building + plan ready, then the consent page, the Apple account and the paywall at the very end.
// A language chip sits top right on every page. "Where did you find us" and the food goal are gone (the Nutrition tab
// asks the food goal on its first visit).
// v3 (2026-11-08, user: "make it short but also optimize the app for the user's retention"): only name, position,
// gender, strong foot ? WHAT DO YOU WANT MOST (several picks, social first) ? where did you find us ? notifications ?
// Apple account ? an optional profile-photo popup ? the app, on the tab that matches what they want most.
// v3.1 (2026-11-08): optional last name, no progress bar, quick fade on back, "want most" = become a better player etc.,
// NO PAYWALL ? the app is free for now (`Purchases.freeForNow`).
// The old long flow (skills, self-rating, training setup, days, goal, drills, pledge penalty, building, reveal, first
// week, rate us) is gone ? notes/19 top. The MASCOT still asks every question in a speech bubble (notes/30).
import PhotosUI
import PostHog
import StoreKit
import SwiftUI
import UserNotifications

enum OBStep: String, CaseIterable {
    case intro, meet, goal, position, foot, style, role, level, improve, name, proof, days, space, gender, body, injury,
         notify, build, ready, agree, account

    /// Name shown in Settings ? Test onboarding.
    var label: String {
        switch self {
        case .intro: return "Intro slides"
        case .meet: return "Meet Socco"
        case .goal: return "Main goal"
        case .foot: return "Strong foot"
        case .style: return "Play style"
        case .role: return "Spot in the team"
        case .level: return "Experience"
        case .improve: return "Improve first"
        case .proof: return "Why a plan"
        case .days: return "Training days"
        case .space: return "Where you train"
        case .body: return "Age, height, weight"
        case .injury: return "Injuries"
        case .notify: return "Reminders"
        case .build: return "Building your plan"
        case .ready: return "Your plan is ready"
        case .agree: return "Before you start"
        default: return rawValue.prefix(1).uppercased() + rawValue.dropFirst()
        }
    }
}

struct OnboardingFlow: View {
    @Environment(AppStore.self) private var store
    @State private var step: OBStep
    @State private var forward = true
    /// A new language redraws the page in it (LangChip, top right).
    @State private var lang = LangState.shared
    /// TEST MODE (Settings ? Test onboarding): set = the flow runs over the app, a BACK TO APP pill sits on top,
    /// and finishing just closes it (never touches `onboarded`).
    private let exitTest: (() -> Void)?

    init(start: OBStep? = nil, exitTest: (() -> Void)? = nil) {
        self.exitTest = exitTest
        // Paid but quit before making the account ? straight back to the account step, not the whole flow again.
        _step = State(initialValue: start
            ?? OBStep(rawValue: DebugRoute.parts.first == "ob" ? DebugRoute.parts[safe: 1] ?? "" : "")
            ?? (!Purchases.freeForNow && Purchases.shared.hasAccess ? .account : .intro))
    }

    var body: some View {
        ZStack {
            AppBackground()
            screen
                .id(lang.code)   // a new language: the page again in it, without the page-turn slide
                .id(step)
                .duoColumn(fill: false)   // iPhone Duo inner display: pages in a centered column, the background stays full width
                // forward = slide in from the right; BACK = a quick crossfade into the previous page (user, 2026-11-08)
                .transition(forward
                    ? .asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                  removal: .move(edge: .leading).combined(with: .opacity))
                    : .opacity)
        }
        .animation(forward ? .spring(response: 0.42, dampingFraction: 0.88) : .easeInOut(duration: 0.3), value: step)
        .overlay(alignment: .bottomLeading) {
            if let exitTest {
                Button { Haptics.play(.unlatch); exitTest() } label: {
                    Label("BACK TO APP", systemImage: "xmark")
                        .font(F.round(14, .bold))
                        .foregroundStyle(C.char950)
                        .padding(.horizontal, 14).padding(.vertical, 9)
                        .background(Capsule().fill(C.gold))
                }
                .buttonStyle(.plain)
                .padding(.leading, 16)
                .padding(.bottom, 110)   // clear of the CONTINUE dock
            }
        }
    }

    private func go(_ s: OBStep) {
        if exitTest == nil { OBTrack.left(step, store.answers) }
        forward = true; step = s
    }
    private func next() {
        let all = OBStep.allCases
        go(all[min(all.count - 1, all.firstIndex(of: step)! + 1)])
    }
    private func back() {
        let all = OBStep.allCases
        forward = false
        step = all[max(0, all.firstIndex(of: step)! - 1)]
    }
    private func finish() {
        if let exitTest { exitTest() } else {
            PostHogSDK.shared.capture("onboarding_completed", properties: OBTrack.all(store.answers),
                                      userProperties: OBTrack.all(store.answers))
            // retention: open on what they said they want most. Anything social (or nothing picked) ? the Team tab,
            // where MAKE A TEAM / JOIN WITH A CODE waits; only the training picks ? the Sessions tab (tap an area, clock starts).
            if !Wants.social(store.answers.wants ?? []), !(store.answers.wants ?? []).isEmpty, Team.shared.pendingCode == nil {
                Nav.shared.tab = .home
            }
            Lab.shared.setBody(from: store.answers)
            store.onboarded = true
        }
    }

    @ViewBuilder private var screen: some View {
        let ctx = OBContext(step: step, next: next, back: back, go: go, finish: finish, testing: exitTest != nil)
        let n = store.answers.firstName
        switch step {
        case .intro: IntroSlides(ctx: ctx)
        case .meet: MeetSocco(ctx: ctx)
        case .goal: ChoiceStep(ctx: ctx, title: "What are you working towards?",
                               sub: "Your goal shapes the player we build.", options: OBOptions.goal, key: \.goal)
        case .position: PositionStep(ctx: ctx)
        case .foot: ChoiceStep(ctx: ctx, title: "Which is your strong foot?", options: OBOptions.foot, key: \.foot)
        case .style: ChoiceStep(ctx: ctx, title: "What's your play style?",
                                sub: "Your drills are built around the way you actually play.", options: OBOptions.style, key: \.playStyle)
        case .role: ChoiceStep(ctx: ctx, title: "What's your spot in the team?",
                               sub: "Your plan is built to change this, or protect it.", options: OBOptions.role, key: \.teamRole,
                               note: { OBOptions.roleNote($0) })
        case .level: ChoiceStep(ctx: ctx, title: "What level do you play at?",
                                sub: "So your drills start at the right level.", options: OBOptions.level, key: \.level)
        case .improve: ImproveStep(ctx: ctx)
        case .name: NameStep(ctx: ctx)
        case .proof: PlanProofStep(ctx: ctx)
        case .days: DaysStep(ctx: ctx)
        case .space: ChoiceStep(ctx: ctx, title: String(localized: "Where will you train, \(n)?"),
                                sub: "Every drill is matched to the space you have.", options: OBOptions.space, key: \.space,
                                note: { _ in String(localized: "Your drills are picked to fit this space.") })
        case .gender: ChoiceStep(ctx: ctx, title: "What's your gender?",
                                 sub: "It sets your fuel targets and training load.", options: OBOptions.gender, key: \.gender)
        case .body: BodyStep(ctx: ctx)
        case .injury: InjuryStep(ctx: ctx)
        case .notify: NotifyStep(ctx: ctx)
        case .build: BuildPlanStep(ctx: ctx)
        case .ready: PlanReadyStep(ctx: ctx)
        case .agree: AgreeStep(ctx: ctx)
        case .account: AccountStep(ctx: ctx)
        }
    }
}

struct OBContext {
    let step: OBStep
    let next: () -> Void
    let back: () -> Void
    let go: (OBStep) -> Void
    let finish: () -> Void
    /// Settings ? Test onboarding: pages that skip themselves for a real player (the account page when you're already
    /// signed in) stay open so they can be looked at.
    var testing = false
}

// MARK: - shell

struct OBShell<Content: View>: View {
    let ctx: OBContext
    let title: String
    /// The first page has nowhere to go back to.
    var showsBack = true
    var sub: Text? = nil
    var cta: String? = "Continue"
    var canNext = true
    var onNext: (() -> Void)? = nil
    var scrolls = true
    /// Socco asks the title in a speech bubble (questions); false = a plain headline (results, consent).
    var socco = true
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 12) {   // back, and how far through the questions you are (2026-11-13)
                if showsBack { SlowBack(action: ctx.back) }
                ProgressBar(value: progress)
                    .accessibilityLabel("Step \((OBStep.allCases.firstIndex(of: ctx.step) ?? 0)) of \(OBStep.allCases.count - 1)")
                LangChip()
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            Group {
                if scrolls {
                    ScrollView { inner }.scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively)
                } else {
                    inner
                }
            }
        }
        .dock {
            if let cta {
                Button(cta) { (onNext ?? ctx.next)() }
                    .buttonStyle(.gameLarge)
                    .disabled(!canNext)
            }
        }
    }

    private var progress: Double {
        let all = OBStep.allCases
        return Double(all.firstIndex(of: ctx.step) ?? 0) / Double(max(1, all.count - 1))
    }

    private var inner: some View {
        VStack(alignment: .leading, spacing: 0) {
            if socco {
                SoccoAsks(title: title, sub: sub).padding(.top, 14)
            } else {
                Text(title)
                    .font(.system(size: 26, weight: .bold)).foregroundStyle(C.creme)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 18)
                    .accessibilityAddTraits(.isHeader)
                if let sub {
                    sub.font(F.round(16, .medium)).foregroundStyle(C.muted).padding(.top, 8)
                }
            }
            content.padding(.top, 20)
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 20)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// One-answer question.
struct PickStep: View {
    let ctx: OBContext
    let title: String
    var sub: String? = nil
    let options: [String]
    let key: WritableKeyPath<Answers, String?>
    var icon: ((String) -> AnyView?)? = nil
    @Environment(AppStore.self) private var store

    var body: some View {
        OBShell(ctx: ctx, title: title, sub: sub.map { Text($0) }, canNext: store.answers[keyPath: key] != nil) {
            Options(options: options, value: store.answers[keyPath: key], icon: icon) { store.answers[keyPath: key] = $0 }
        }
    }
}

/// Welcome ? I HAVE AN ACCOUNT: Sign in with Apple, and the saved player comes back from the cloud backup
/// (Data/Backup.swift) ? sessions, set log, streak days, stats, photo. No saved player ? build one.
struct SignBackInSheet: View {
    let back: () -> Void
    let none: () -> Void
    @Environment(AppStore.self) private var store
    @State private var team = Team.shared
    @State private var backup = Backup.shared

    var body: some View {
        VStack(spacing: 18) {
            Disp("WELCOME BACK", size: 34).padding(.top, 26)
            if backup.found == false {
                Text("No saved player on that account yet. Set one up now.")
                    .font(F.round(16, .semibold)).foregroundStyle(C.muted).multilineTextAlignment(.center)
                Button("BUILD MY PLAYER") { none() }.buttonStyle(.gameLarge)
            } else if team.signedIn && backup.found == nil {
                ProgressView().tint(C.brand).padding(.vertical, 18)
                Text("Bringing your player back…").font(F.round(15, .semibold)).foregroundStyle(C.muted)
            } else {
                Text("Sign in with the same Apple ID. Your sessions, streak and stats come right back.")
                    .font(F.round(16, .semibold)).foregroundStyle(C.muted).multilineTextAlignment(.center)
                AppleSignIn()
                if let e = team.error { Text(e).font(F.round(14, .semibold)).foregroundStyle(C.gold) }
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 22)
        .presentationDetents([.height(330)])
        .presentationBackground(C.char900)
        .onChange(of: backup.found) { _, f in if f == true { back() } }
        .task {
            // already signed in on this phone (the Keychain survived the delete) ? look now
            if team.signedIn, backup.found == nil, await backup.pull(store) { back() }
        }
    }
}

struct NameStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store
    @FocusState private var focus: Int?

    var body: some View {
        @Bindable var store = store
        OBShell(ctx: ctx, title: "What's your name?", sub: Text("So I know what to call you."),
                canNext: !store.answers.first.trimmingCharacters(in: .whitespaces).isEmpty) {
            VStack(spacing: 14) {
                // Last name back (user, 2026-11-08) but OPTIONAL: only the first name unlocks CONTINUE ? on launch night
                // (2026-11-05) people stalled when a last name was required (notes/38).
                NameField(placeholder: "First name", text: $store.answers.first, max: 14).focused($focus, equals: 0)
                    .textContentType(.givenName).submitLabel(.next)
                    .onSubmit { focus = 1 }
                NameField(placeholder: "Last name (optional)", text: $store.answers.last, max: 18).focused($focus, equals: 1)
                    .textContentType(.familyName).submitLabel(.done)
            }
        }
    }
}

private struct NameField: View {
    let placeholder: String
    @Binding var text: String
    let max: Int
    var body: some View {
        TextField("", text: $text, prompt: Text(placeholder).foregroundStyle(C.char600))
            .font(F.display(24))
            .foregroundStyle(C.creme)
            .autocorrectionDisabled()
            .textInputAutocapitalization(.words)
            .padding(.horizontal, 20)
            .frame(height: 60)
            .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(C.char950)
                .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).stroke(C.line, lineWidth: 1)))
            .onChange(of: text) { _, v in
                if v.count > max { text = String(v.prefix(max)) }
                Haptics.play(.stud)
            }
    }
}

private let SPOTS: [(String, CGFloat, CGFloat)] = [
    ("ST", 50, 13), ("LW", 17, 21), ("RW", 83, 21), ("CAM", 50, 31), ("LM", 13, 43), ("CM", 50, 46), ("RM", 87, 43),
    ("CDM", 50, 60), ("LWB", 12, 62), ("RWB", 88, 62), ("LB", 17, 76), ("CB", 50, 79), ("RB", 83, 76), ("GK", 50, 93),
]

struct PositionStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store

    var body: some View {
        OBShell(ctx: ctx, title: "Where do you play?", sub: Text("Tap your spot. Every drill is built for it.")) {
            VStack(spacing: 16) {
                HStack(spacing: 12) {
                    Text(store.answers.position).font(.system(size: 22, weight: .bold)).foregroundStyle(C.brandHi)
                    Text(store.answers.positionName).font(F.round(16, .medium)).foregroundStyle(C.creme2)
                    Spacer()
                }
                GeometryReader { g in
                    let w = g.size.width, h = g.size.height
                    ZStack {
                        RoundedRectangle(cornerRadius: 20, style: .continuous)
                            .fill(LinearGradient(colors: [Color(hex: 0x0E1420), Color(hex: 0x070A10)], startPoint: .top, endPoint: .bottom))
                            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(C.line, lineWidth: 1))
                        PitchLines().stroke(C.brand.opacity(0.35), lineWidth: 1)
                        ForEach(SPOTS, id: \.0) { id, x, y in
                            let on = store.answers.position == id
                            Button { store.answers.position = id } label: {
                                Text(id).font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(on ? Color.white : C.creme2)
                                    .frame(width: 46, height: 46)
                                    .background(Circle().fill(on ? C.brand : C.char700))
                                    .overlay(Circle().stroke(on ? C.brandHi : C.line, lineWidth: 1))
                                    .shadow(color: on ? C.brand.opacity(0.7) : .clear, radius: 10)
                            }
                            .buttonStyle(.press(.pop))
                            .position(x: w * x / 100, y: h * y / 100)
                        }
                    }
                }
                .aspectRatio(100 / 140, contentMode: .fit)
                .animation(.spring(response: 0.3, dampingFraction: 0.6), value: store.answers.position)
            }
        }
    }
}

private struct PitchLines: Shape {
    func path(in r: CGRect) -> Path {
        let sx = r.width / 100, sy = r.height / 140
        func R(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat) -> CGRect { CGRect(x: x * sx, y: y * sy, width: w * sx, height: h * sy) }
        var p = Path()
        p.addRoundedRect(in: R(4, 4, 92, 132), cornerSize: CGSize(width: 2, height: 2))
        p.move(to: CGPoint(x: 4 * sx, y: 70 * sy)); p.addLine(to: CGPoint(x: 96 * sx, y: 70 * sy))
        p.addEllipse(in: R(39, 59, 22, 22))
        p.addRect(R(24, 4, 52, 19)); p.addRect(R(37, 4, 26, 7))
        p.addRect(R(24, 117, 52, 19)); p.addRect(R(37, 129, 26, 7))
        return p
    }
}

// MARK: - what you want most (social first)

enum Wants {
    static let all: [(String, String)] = [
        ("Become a better player", "arrow.up.right"),
        ("Get fitter and faster", "bolt.fill"),
        ("Build my confidence", "flame.fill"),
        ("Make the team", "star.fill"),
        ("Track my training", "chart.bar.fill"),
    ]
    /// The picks that live on the Team tab. (v3.1, 2026-11-08: "keep a streak going" + "beat my friends on the
    /// leaderboard" cut by the user; "become a better player" + "make the team" added.)
    static let socialPicks: Set<String> = ["Join my team", "Train with my friends"]
    static func social(_ w: [String]) -> Bool { w.contains { socialPicks.contains($0) } }
}

struct PaywallStep: View {
    let ctx: OBContext
    var body: some View { PaywallView(done: ctx.next) }   // paid ? make the account (AccountStep), then the app
}

/// Shown instead of the tabs when onboarding is done but there's no access (never paid, sub or team trial ran out).
/// Buying flips Purchases.hasAccess and the app swaps to the tabs on its own.
struct PaywallGate: View {
    var body: some View {
        ZStack { AppBackground(); PaywallView(done: {}) }
    }
}

// The paywall itself lives in Paywall.swift.

/// The last step: CREATE YOUR ACCOUNT ? Sign in with Apple, the same account the Team tab uses.
/// v5 (2026-11-08, user: "much much more simple like 'create your account' with a soccer ball that animates as you
/// create your account"): one ball, one title, one button. The ball floats while waiting, juggles fast while Apple
/// signs you in, then flies off as "YOU'RE IN!" and the app opens. The photo popup lives in the app (`PhotoNudge`).
struct AccountStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store
    @State private var team = Team.shared
    @State private var phase: AccountBall.Phase = .idle
    @State private var done = false

    /// Into the app ? once (the button's callback and the signed-in change can both fire).
    private func signedIn() {
        guard !done else { return }
        done = true
        Haptics.play(.goal)
        withAnimation(.snappy) { phase = .scored }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { ctx.finish() }   // the last step: then the paywall (PaywallGate)
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack { SlowBack(action: ctx.back); Spacer() }
                .padding(.horizontal, 16).padding(.top, 4)
            Spacer()
            AccountBall(phase: phase).frame(height: 300)
            Disp(phase == .scored ? "YOU'RE IN!" : "CREATE YOUR ACCOUNT", size: 36)
                .multilineTextAlignment(.center)
                .contentTransition(.opacity)
                .padding(.top, 8)
            Text(phase == .working ? "Creating your account…" : "Save your plan, your training and your progress.")
                .font(F.round(16, .semibold)).foregroundStyle(C.muted)
                .contentTransition(.opacity)
                .padding(.top, 8)
            Spacer()
            Spacer()
        }
        .padding(.horizontal, 20)
        .dock {
            VStack(spacing: 10) {
                AppleSignIn(onDone: signedIn,
                            onStart: { withAnimation(.snappy) { phase = .working } },
                            onCancel: { withAnimation(.snappy) { phase = .idle } })
                    .opacity(phase == .scored ? 0 : 1)
                if let e = team.error {
                    Text(e).font(F.round(14, .semibold)).foregroundStyle(C.gold).multilineTextAlignment(.center)
                } else {
                    Label("One tap · No password", systemImage: "lock.fill")
                        .font(F.round(13, .semibold)).foregroundStyle(C.muted)
                }
                #if DEBUG
                // Test builds only (never in the App Store build): a simulator has no Apple ID to sign in with,
                // so this goes into the app without an account. Team features stay signed out.
                Button("Skip sign-in (test build)") { signedIn() }
                    .font(F.round(13, .semibold)).foregroundStyle(C.muted)
                #endif
            }
        }
        .onAppear {
            // already signed in ? straight into the app. NOT while testing: you're always signed in then
            // (user, 2026-10-30: "it crashes every time I open [the account page]").
            if team.signedIn && !ctx.testing { signedIn() }
        }
        .onChange(of: team.signedIn) { _, now in if now && !ctx.testing { signedIn() } }
    }
}

/// The account page's ball: floats and turns slowly (idle), juggles high and spins fast (working), then shoots up and
/// away (scored). A soft shadow on the grass shrinks as it rises; a green glow sits behind it. Spin speed changes
/// without jumping (the angle carries over between phases).
struct AccountBall: View {
    enum Phase { case idle, working, scored }
    let phase: Phase
    @State private var since = Date()
    @State private var angle0 = 0.0

    private func spin(_ p: Phase) -> Double { p == .idle ? 50 : p == .working ? 520 : 900 }

    var body: some View {
        TimelineView(.animation) { tl in
            let t = tl.date.timeIntervalSince(since)
            let angle = angle0 + t * spin(phase)
            let lift: Double = {
                switch phase {
                case .idle: return 10 + abs(sin(t * 2.0)) * 26
                case .working: return 10 + abs(sin(t * 6.0)) * 70
                case .scored: return 10 + pow(min(1, t / 0.8), 2) * 520
                }
            }()
            let scale = phase == .scored ? max(0.3, 1 - t / 0.8 * 0.6) : 1
            let s = 150.0
            ZStack(alignment: .bottom) {
                RadialGradient(colors: [C.brand.opacity(phase == .working ? 0.4 : 0.25), .clear], center: .center, startRadius: 10, endRadius: 170)
                    .frame(width: 340, height: 340)
                    .offset(y: -90)
                Ellipse().fill(.black.opacity(0.35 * max(0.15, 1 - lift / 200)))
                    .frame(width: s * max(0.3, 1 - lift / 260), height: 16)
                    .blur(radius: 4)
                IconBall(size: s)
                    .rotationEffect(.degrees(angle))
                    .scaleEffect(scale)
                    .offset(y: -lift - 6)
                    .opacity(phase == .scored ? max(0, 1 - t / 0.8) : 1)
            }
            .frame(maxWidth: .infinity)
        }
        .onChange(of: phase) { old, _ in
            angle0 += Date().timeIntervalSince(since) * spin(old)
            since = Date()
        }
        .accessibilityHidden(true)
    }
}

/// A soft green-lit circle with an SF symbol (the Sessions tab / Settings icon language).
struct GlowIcon: View {
    let symbol: String
    var size: CGFloat = 46
    var body: some View {
        Image(systemName: symbol)
            .font(.system(size: size * 0.4, weight: .bold))
            .foregroundStyle(C.brandHi)
            .frame(width: size, height: size)
            .background(Circle().fill(RadialGradient(colors: [C.brand.opacity(0.38), C.brand.opacity(0.10)],
                                                     center: .center, startRadius: 0, endRadius: size / 2)))
    }
}

/// The ADD A PHOTO popup (Photos picker ? `store.setAvatar`) or Skip. Shown from MainTabs (`PhotoNudge`): the first
/// time they get into the app, then every 4th open while there's still no photo.
struct PhotoAsk: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var pick: PhotosPickerItem?

    var body: some View {
        VStack(spacing: 16) {
            Avatar(size: 120).padding(.top, 28)
            Disp("ADD A PHOTO?", size: 32)
            Text("So your plan feels like yours.")
                .font(F.round(16, .semibold)).foregroundStyle(C.creme2).multilineTextAlignment(.center)
            Spacer(minLength: 0)
            if store.avatar == nil {
                PhotosPicker(selection: $pick, matching: .images) { Text("ADD A PHOTO") }
                    .buttonStyle(.gameLarge)
                Button("Skip") { track(false); dismiss() }
                    .font(F.round(17, .semibold)).foregroundStyle(C.muted).frame(height: 40)
            } else {
                Button("LET'S GO") { dismiss() }.buttonStyle(.gameLarge)
            }
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 10)
        .presentationDetents([.height(440)])
        .presentationBackground(C.char900)
        .onChange(of: pick) { _, item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self), let img = UIImage(data: data) {
                    store.setAvatar(img)
                    Haptics.play(.goal)
                    track(true)
                }
                pick = nil
            }
        }
    }

    private func track(_ added: Bool) { PostHogSDK.shared.capture("onboarding_photo", properties: ["added": added]) }
}

/// Onboarding answers ? PostHog (notes/38): one `onboarding_step` per page left (drop-off + the answer given), the
/// "Where did you find us?" pick as `found_us`, and every answer on `onboarding_completed` + the person.
/// NEVER the player's name (privacy page) ? only the multiple-choice picks.
@MainActor
enum OBTrack {
    static func answer(_ s: OBStep, _ a: Answers) -> Any? {
        switch s {
        case .goal: a.goal
        case .position: a.position
        case .foot: a.foot
        case .style: a.playStyle
        case .role: a.teamRole
        case .level: a.level
        case .improve: a.improve?.joined(separator: ", ")
        case .days: a.trainWeekdays?.joined(separator: ", ")
        case .space: a.space
        case .gender: a.gender
        case .injury: a.injuries.map { $0.isEmpty ? "None" : $0.joined(separator: ", ") }
        default: nil
        }
    }

    static func left(_ s: OBStep, _ a: Answers) {
        var p: [String: Any] = ["step": s.rawValue, "step_index": OBStep.allCases.firstIndex(of: s) ?? 0]
        if let v = answer(s, a) { p["answer"] = v }
        PostHogSDK.shared.capture("onboarding_step", properties: p)
    }

    static func all(_ a: Answers) -> [String: Any] {
        var p: [String: Any] = ["position": a.position, "onboarding_version": 5, "training_days": a.trainingDaysPerWeek]
        for (k, v) in [("goal", a.goal), ("foot", a.foot), ("gender", a.gender), ("play_style", a.playStyle), ("team_role", a.teamRole),
                       ("level", a.level), ("space", a.space)] { if let v { p[k] = v } }
        if let i = a.improve { p["improve"] = i }
        if let i = a.injuries { p["injuries"] = i }
        p["team_code"] = Team.shared.pendingCode != nil
        return p
    }
}

/// When the ADD A PHOTO popup shows (user, 2026-11-08: "time the photo popup for once they get into the app and then
/// if they don't have a photo still once every 4 app opens"). Counts opens = launches + coming back from the
/// background. First time in the app (no photo) ? ask; after that every 4th open until there's a photo.
/// Never on top of a running session. DEBUG `-route photo` = ask now.
private struct PhotoNudge: ViewModifier {
    @Environment(AppStore.self) private var store
    @Environment(\.scenePhase) private var phase
    @AppStorage("sm.photo.asked") private var askedOnce = false
    @AppStorage("sm.photo.opens") private var opensSinceAsk = 0
    @State private var launched = false
    @State private var asking = false

    func body(content: Content) -> some View {
        content
            .onAppear {
                guard !launched else { return }
                launched = true
                if DebugRoute.parts.first == "photo" { ask(); return }
                opened()
            }
            .onChange(of: phase) { old, p in if p == .active && old == .background { opened() } }
            // Socco's tour goes first; the photo question waits until it is over
            .onChange(of: Tour.shared.on) { _, on in if !on { opened() } }
            .sheet(isPresented: $asking) { PhotoAsk() }
    }

    private func opened() {
        guard store.avatar == nil, !Tour.shared.on, !Tour.due, DebugRoute.parts.first != "tour" else { return }
        if !askedOnce { ask(); return }
        opensSinceAsk += 1
        if opensSinceAsk >= 4 { ask() }
    }

    private func ask() {
        askedOnce = true
        opensSinceAsk = 0
        // let the tab land first, and never over a running session
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.2) {
            guard ActiveRun.shared.request == nil, FreeStart.shared.request == nil else { return }
            asking = true
        }
    }
}

extension View {
    func photoNudge() -> some View { modifier(PhotoNudge()) }
}

/// "Want reminders?" (2026-11-19): the one place onboarding asks for notifications. Yes shows iOS's own prompt and
/// schedules them (Data/Reminders.swift); "Not now" moves on, and Settings can turn them on later.
struct NotifyStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store
    @State private var busy = false
    @State private var shown = false

    var body: some View {
        OBShell(ctx: ctx, title: "Never miss a session",
                sub: Text("I'll give you a nudge when it's time to train. One a day at most, never on a rest day."),
                cta: busy ? "One sec…" : "Turn on reminders", canNext: !busy,
                onNext: {
                    busy = true
                    Task { _ = await Reminders.turnOn(store); busy = false; ctx.next() }
                }) {
            VStack(spacing: 14) {
                lockScreen
                Button("Not now") { store.answers.notify = false; ctx.next() }
                    .font(F.round(16, .bold)).foregroundStyle(C.muted)
                    .frame(maxWidth: .infinity, minHeight: 48)
            }
        }
        .onAppear { withAnimation(.spring(response: 0.55, dampingFraction: 0.7).delay(0.5)) { shown = true } }
    }

    /// A lock screen with Socco's reminder sliding in: what they'll really get.
    private var lockScreen: some View {
        let a = store.answers
        return VStack(spacing: 4) {
            Text(Date().formatted(.dateTime.weekday(.wide).day().month(.wide).locale(Lang.locale)))
                .font(F.round(13, .semibold)).foregroundStyle(C.creme2)
            Text(verbatim: "17:30").font(.system(size: 64, weight: .bold, design: .rounded)).foregroundStyle(C.creme)
            HStack(alignment: .top, spacing: 10) {
                Image("AppBall").resizable().scaledToFit().frame(width: 34, height: 34)
                    .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(C.char800))
                VStack(alignment: .leading, spacing: 2) {
                    HStack {
                        Text(verbatim: "Soccer Lab").font(F.round(13, .bold)).foregroundStyle(C.creme)
                        Spacer()
                        Text("now").font(F.round(12, .medium)).foregroundStyle(C.muted)
                    }
                    Text(String(localized: "\(a.firstName), your \(LabPlan.weekFocus(a)) session is waiting. Boots on!"))
                        .font(F.round(13, .medium)).foregroundStyle(C.creme2)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(12)
            .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .padding(.top, 10)
            .offset(y: shown ? 0 : -30)
            .opacity(shown ? 1 : 0)
        }
        .padding(16)
        .padding(.bottom, 6)
        .frame(maxWidth: .infinity)
        .background(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .fill(LinearGradient(colors: [C.brandMid.opacity(0.55), C.brandInk.opacity(0.9), C.char850], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).stroke(C.line, lineWidth: 1))
        )
        .accessibilityElement(children: .combine)
    }
}
