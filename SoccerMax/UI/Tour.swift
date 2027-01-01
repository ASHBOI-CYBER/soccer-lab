// SOCCO'S TOUR (2026-12-27): right after the paywall, Socco walks a new player through the app, one feature at a time.
// It runs on the real screens: each step opens the tab that owns the feature, scrolls to it, dims the rest and lights
// it up while Socco explains it in a bubble. Next, Back and Skip. It shows once; Settings > App tour plays it again.
//   - who gets it: anyone who saw a paywall in this version and then got in (`paywallSeen`). People who were already
//     subscribed never see a paywall, so an update doesn't stop them with a tour.
//   - a screen marks a feature with `.tourSpot(.film)` and its ScrollView with `.tourScroll(.film)`.
// Test builds: `-route tour` starts it, `-route tour:5` opens on step 5 (0 = the welcome), `-route tourdue`
// goes the way a new subscriber does.
import SwiftUI

/// The features that can be lit up.
enum TourSpot: String { case coach, today, board, battle, week, parts, run, film, food, foodPlan, skills }

struct TourStep {
    let tab: AppTab
    let spot: TourSpot?
    let title: String
    let text: String
    /// The part of the Training tab this step needs open.
    var part: TrainingPart? = nil
}

@Observable
final class Tour {
    static let shared = Tour()

    static let steps: [TourStep] = [
        TourStep(tab: .home, spot: nil, title: "Welcome", text: ""),   // the text has the player's name in it (`line`)
        TourStep(tab: .home, spot: .coach, title: "Ask Socco", text: "Got a question? Ask me any time. I know your position, your sessions and your food."),
        TourStep(tab: .home, spot: .today, title: "Today's session", text: "Your plan for today is always here, built around your position and your week. Start here every day."),
        TourStep(tab: .home, spot: .board, title: "Leaderboard", text: "Training earns you XP. See how you rank against players around the world."),
        TourStep(tab: .home, spot: .battle, title: "1v1 battles", text: "Tap a player on the leaderboard to challenge them. The most XP in 7 days wins."),
        TourStep(tab: .training, spot: .week, title: "Your week", text: "Here's your whole week. Tap a day to see its drills, and set your match day so I can plan around it.", part: .plan),
        TourStep(tab: .training, spot: .parts, title: "Drills", text: "Want extra practice? Drills has the full library, ready-made sessions and voice drills.", part: .drills),
        TourStep(tab: .training, spot: .run, title: "Live run", text: "Going for a run? I'll track your distance, pace and route.", part: .fitness),
        TourStep(tab: .film, spot: .film, title: "AI film review", text: "Upload a clip of yourself playing. You get a score, what to fix and the drills to do."),
        TourStep(tab: .nutrition, spot: .food, title: "Food scan", text: "Take a photo of your meal and the AI estimates the calories and protein for you."),
        TourStep(tab: .nutrition, spot: .foodPlan, title: "Nutrition plan", text: "Get a nutrition plan built around your training."),
        TourStep(tab: .profile, spot: .skills, title: "Your skills", text: "This map shows your skills. Keep training and watch it grow."),
        TourStep(tab: .home, spot: nil, title: "You're ready", text: "That's everything! Your plan is ready, so let's get to work."),
    ]

    private(set) var on = false
    private(set) var index = 0
    /// Where each marked feature is on the screen right now.
    var frames: [TourSpot: CGRect] = [:]

    var step: TourStep { Self.steps[index] }
    var last: Bool { index == Self.steps.count - 1 }

    // MARK: once, after the paywall

    private static let dueKey = "sm.tour.due"
    private static let doneKey = "sm.tour.done"
    /// Waiting to show. Stays true until the tour is finished or skipped, so closing the app half-way doesn't lose it.
    static var due: Bool { UserDefaults.standard.bool(forKey: dueKey) && !UserDefaults.standard.bool(forKey: doneKey) }
    static func paywallSeen() { UserDefaults.standard.set(true, forKey: dueKey) }

    func startIfDue() {
        if DebugRoute.parts.first == "tour" {
            start(at: DebugRoute.parts.compactMap { Int($0) }.first ?? 0)
            if DebugRoute.parts.contains("auto") { autoplay() }
            return
        }
        if DebugRoute.parts.first == "tourdue" { UserDefaults.standard.set(false, forKey: Self.doneKey); Self.paywallSeen() }
        guard Self.due, !on else { return }
        // let the app fade in first
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) { if !self.on { self.start() } }
    }

    func start(at i: Int = 0) {
        index = min(max(0, i), Self.steps.count - 1)
        withAnimation(.easeInOut(duration: 0.3)) { on = true }
    }

    /// Test builds: `-route tour:auto:5` plays itself from step 5, for recordings.
    private func autoplay() {
        DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
            guard self.on else { return }
            if self.last { self.go(0) } else { self.next() }
            self.autoplay()
        }
    }

    func next() { if last { finish() } else { go(index + 1) } }
    func back() { if index > 0 { go(index - 1) } }
    private func go(_ i: Int) {
        Haptics.play(.pop)
        withAnimation(.snappy(duration: 0.35)) { index = i }
    }

    func finish() {
        UserDefaults.standard.set(true, forKey: Self.doneKey)
        Haptics.play(.goal)
        Nav.shared.tab = .home
        withAnimation(.easeInOut(duration: 0.3)) { on = false }
    }
}

// MARK: - marking the screens

private struct TourSpotMark: ViewModifier {
    let spot: TourSpot
    func body(content: Content) -> some View {
        content
            .id(spot)
            .background {
                GeometryReader { g in
                    // read only while the tour runs, so normal scrolling costs nothing
                    let r: CGRect = Tour.shared.on ? g.frame(in: .global) : .zero
                    Color.clear.onChange(of: r, initial: true) { _, now in if now != .zero { Tour.shared.frames[spot] = now } }
                }
            }
    }
}

private struct TourScroll: ViewModifier {
    let tab: AppTab
    func body(content: Content) -> some View {
        ScrollViewReader { p in
            content.task(id: Tour.shared.on ? Tour.shared.index : -1) {
                let t = Tour.shared
                guard t.on, t.step.tab == tab, let spot = t.step.spot else { return }
                // the tab (or the part of Training) has to be on the screen first
                try? await Task.sleep(for: .milliseconds(200))
                if Task.isCancelled { return }
                withAnimation(.snappy(duration: 0.35)) { p.scrollTo(spot, anchor: UnitPoint(x: 0.5, y: 0.14)) }
            }
        }
    }
}

extension View {
    func tourSpot(_ s: TourSpot) -> some View { modifier(TourSpotMark(spot: s)) }
    func tourScroll(_ t: AppTab) -> some View { modifier(TourScroll(tab: t)) }
}

// MARK: - the overlay

/// Everything dark except one rounded hole.
private struct TourHole: Shape {
    var hole: CGRect
    var animatableData: CGRect.AnimatableData {
        get { hole.animatableData }
        set { hole.animatableData = newValue }
    }
    func path(in r: CGRect) -> Path {
        var p = Path(r)
        if hole.width > 1 { p.addRoundedRect(in: hole, cornerSize: CGSize(width: 26, height: 26), style: .continuous) }
        return p
    }
}

struct TourOverlay: View {
    @Environment(AppStore.self) private var store
    @State private var tour = Tour.shared
    /// The bubble card's height, so the light stops short of it.
    @State private var cardHeight: CGFloat = 250

    var body: some View {
        if tour.on {
            GeometryReader { g in
                let full: CGFloat = g.size.height + g.safeAreaInsets.top + g.safeAreaInsets.bottom
                let whole = lit
                // the bubble sits on the side the feature isn't
                let onTop: Bool = whole != nil && whole!.midY > full * 0.5
                // under the feature: the light ends above the bubble (58 = the tab bar)
                let floor: CGFloat = onTop ? full : full - g.safeAreaInsets.bottom - 58 - cardHeight - 12
                let r: CGRect? = whole.map { CGRect(x: $0.minX, y: $0.minY, width: $0.width, height: max(60, min($0.height, floor - $0.minY))) }
                ZStack {
                    shade(r)
                    VStack(spacing: 0) {
                        if !onTop { Spacer(minLength: 0) }
                        card
                            .background { GeometryReader { c in Color.clear.onChange(of: c.size.height, initial: true) { _, h in cardHeight = h } } }
                        if onTop || r == nil { Spacer(minLength: 0) }
                    }
                    .frame(maxWidth: 560)
                    .padding(.horizontal, 14)
                    .padding(.top, 10)
                    .padding(.bottom, 58)   // the tab bar stays in view
                    .frame(maxWidth: .infinity)
                }
            }
            .transition(.opacity)
            .accessibilityAddTraits(.isModal)
        }
    }

    /// The lit feature in window coordinates, a little bigger than the card itself.
    private var lit: CGRect? {
        guard let s = tour.step.spot, let f = tour.frames[s], f.width > 1 else { return nil }
        return f.insetBy(dx: -8, dy: -8)
    }

    private func shade(_ r: CGRect?) -> some View {
        GeometryReader { g in
            let o = g.frame(in: .global).origin
            let hole: CGRect = r.map { $0.offsetBy(dx: -o.x, dy: -o.y) } ?? CGRect(x: g.size.width / 2, y: g.size.height / 2, width: 0, height: 0)
            ZStack {
                TourHole(hole: hole).fill(Color.black.opacity(0.8), style: FillStyle(eoFill: true))
                if r != nil {
                    RoundedRectangle(cornerRadius: 26, style: .continuous)
                        .stroke(C.brandHi, lineWidth: 2)
                        .shadow(color: C.brand, radius: 12)
                        .frame(width: hole.width, height: hole.height)
                        .position(x: hole.midX, y: hole.midY)
                }
            }
        }
        .ignoresSafeArea()
        .contentShape(Rectangle())
        .onTapGesture {}   // nothing under the tour can be tapped
        .accessibilityHidden(true)
    }

    private var line: String {
        tour.index == 0
            ? String(localized: "You're in, \(store.answers.firstName)! I'm Socco. Let me show you around. It takes about a minute.")
            : tr(tour.step.text)
    }

    private var card: some View {
        let features = Tour.steps.count - 2
        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(tour.step.title).font(F.round(15, .bold)).foregroundStyle(C.brandHi)
                Spacer(minLength: 8)
                if tour.step.spot != nil {
                    Text(verbatim: "\(tour.index) / \(features)").font(F.round(13, .bold)).foregroundStyle(C.muted).monospacedDigit()
                }
            }
            MascotSays(text: line, size: 84, font: .system(size: 16, weight: .semibold))
            HStack(spacing: 10) {
                if tour.index == 0 {
                    quiet("Skip") { tour.finish() }
                } else {
                    quiet("Back") { tour.back() }
                }
                Button { tour.next() } label: { Text(tour.index == 0 ? "Show me around" : tour.last ? "Let's go" : "Next") }
                    .buttonStyle(.game(.brand, height: 48, font: 18))
            }
            if tour.step.spot != nil, tour.index < features {   // the last feature: nothing left to skip
                Button { tour.finish() } label: {
                    Text("Skip tour").font(F.round(13, .semibold)).foregroundStyle(C.muted)
                        .frame(maxWidth: .infinity, minHeight: 30).contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(C.char800)
            .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).stroke(C.brand.opacity(0.45), lineWidth: 1))
            .shadow(color: .black.opacity(0.6), radius: 20, y: 8))
    }

    private func quiet(_ t: String, _ go: @escaping () -> Void) -> some View {
        Button(action: go) {
            Text(t).font(F.round(16, .semibold)).foregroundStyle(C.creme)
                .frame(width: 92, height: 48)
                .background(Capsule().fill(C.char700).overlay(Capsule().stroke(C.line, lineWidth: 1)))
        }
        .buttonStyle(.plain)
    }
}
