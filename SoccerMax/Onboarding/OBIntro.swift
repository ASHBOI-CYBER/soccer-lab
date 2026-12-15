// Onboarding v5, first page (2026-12-12): three slides, each a phone playing football footage with the app working on
// top of it (drawn here, live: a session ticking along, a clip being reviewed, Socco answering). Swipe or CONTINUE.
// The clips are licensed stock footage, cropped and graded to the app's blue (Resources/Intro, content/intro_clips.py);
// with no clip in the bundle the phone shows a drawn pitch instead. Language chip top right; "I already have an
// account" brings a saved player back.
import SwiftUI

struct IntroSlides: View {
    let ctx: OBContext
    @State private var page = 0
    @State private var signingIn = false

    private struct Slide {
        let clip: String
        let icon: String
        let title: String
        let line: String
    }
    private let slides: [Slide] = [
        Slide(clip: "intro-train", icon: "figure.soccer", title: "A plan for your position",
              line: "A new session every training day, built around how you play."),
        Slide(clip: "intro-film", icon: "video.fill", title: "AI film review",
              line: "Upload a clip and get the drills that fix what went wrong."),
        Slide(clip: "intro-coach", icon: "sparkles", title: "Socco, your AI coach",
              line: "Ask anything about your game and get answers built around your plan."),
    ]

    var body: some View {
        VStack(spacing: 0) {
            // 2026-12-15 (client): Socco stands on top like a logo, then "Become a better player in 30 days" with the
            // second half in blue. The ** marks the blue part, so each language can put it where it fits.
            MascotVideo(talking: false)
                .frame(width: 84, height: 84)
                .frame(maxWidth: .infinity)
                .overlay(alignment: .topTrailing) { LangChip().padding(.trailing, 20) }
                .padding(.top, 4)

            Text(headline)
                .font(.system(size: 30, weight: .heavy))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 24)
                .padding(.top, 6)
                .accessibilityAddTraits(.isHeader)

            TabView(selection: $page) {
                ForEach(slides.indices, id: \.self) { i in
                    slideView(i).tag(i)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            .onChange(of: page) { _, _ in Haptics.play(.stud) }

            HStack(spacing: 7) {
                ForEach(slides.indices, id: \.self) { i in
                    Capsule().fill(i == page ? C.brand : C.char600)
                        .frame(width: i == page ? 22 : 7, height: 7)
                }
            }
            .animation(.spring(response: 0.35, dampingFraction: 0.75), value: page)
            .padding(.bottom, 4)
            .accessibilityHidden(true)
        }
        .dock(fade: .clear) {
            VStack(spacing: 6) {
                Button(page < slides.count - 1 ? "Continue" : "Build my plan") {
                    if page < slides.count - 1 { withAnimation(.snappy) { page += 1 } } else { ctx.next() }
                }
                .buttonStyle(.gameLarge(.brand, feel: .kick))
                Button("I already have an account") { signingIn = true }
                    .font(F.round(15, .semibold)).foregroundStyle(C.muted)
                    .frame(minHeight: 40)
            }
        }
        .sheet(isPresented: $signingIn) {
            SignBackInSheet(back: { signingIn = false; ctx.finish() }, none: { signingIn = false; ctx.next() })
        }
    }

    /// "Become a better **player in 30 days**": cream, with the starred part in the brand blue.
    private var headline: AttributedString {
        // tr() follows the language picked with the chip on this very page
        let raw = tr("Become a better **player in 30 days**")
        var t = (try? AttributedString(markdown: raw)) ?? AttributedString(raw.replacingOccurrences(of: "**", with: ""))
        t.foregroundColor = C.creme
        for run in t.runs where run.inlinePresentationIntent?.contains(.stronglyEmphasized) == true {
            t[run.range].foregroundColor = C.brandHi
            t[run.range].inlinePresentationIntent = nil
        }
        return t
    }

    private func slideView(_ i: Int) -> some View {
        let s = slides[i]
        return VStack(spacing: 14) {
            GeometryReader { g in
                let h = g.size.height
                let w = min(g.size.width * 0.62, h * 0.49)
                PhoneFrame {
                    ZStack {
                        if abs(i - page) <= 1 { IntroClip(name: s.clip) } else { Color.black }
                        switch i {
                        case 0: SessionHUD()
                        case 1: FilmHUD()
                        default: CoachHUD()
                        }
                    }
                }
                .frame(width: w, height: w / 0.49)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .padding(.top, 10)
            VStack(spacing: 6) {
                Label(s.title, systemImage: s.icon)
                    .font(F.round(18, .bold)).foregroundStyle(C.creme)
                Text(s.line)
                    .font(F.round(14, .medium)).foregroundStyle(C.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 36)
            }
            .accessibilityElement(children: .combine)
            .padding(.bottom, 8)
        }
    }
}

// MARK: - the phone

/// A phone drawn around its screen: a dark rim, a lit edge and the island at the top.
struct PhoneFrame<Screen: View>: View {
    @ViewBuilder var screen: Screen

    var body: some View {
        GeometryReader { g in
            let w = g.size.width
            let r = w * 0.17
            ZStack(alignment: .top) {
                screen
                    .frame(width: g.size.width, height: g.size.height)
                    .clipShape(RoundedRectangle(cornerRadius: r, style: .continuous))
                Capsule().fill(.black).frame(width: w * 0.3, height: w * 0.085).padding(.top, w * 0.04)
            }
            .overlay(RoundedRectangle(cornerRadius: r, style: .continuous).stroke(Color(hex: 0x1A1D26), lineWidth: w * 0.035))
            .overlay(RoundedRectangle(cornerRadius: r + 2, style: .continuous)
                .stroke(LinearGradient(colors: [C.brandHi.opacity(0.6), C.brand.opacity(0.1), C.brand.opacity(0.4)],
                                       startPoint: .topLeading, endPoint: .bottomTrailing), lineWidth: 1.5)
                .padding(-2))
            .background(RoundedRectangle(cornerRadius: r, style: .continuous).fill(C.brand.opacity(0.35)).blur(radius: 40))
        }
        .accessibilityHidden(true)
    }
}

/// The slide's clip, cropped to the phone, with a dark wash so the drawn app reads on top. No clip: a drawn pitch.
struct IntroClip: View {
    let name: String

    var body: some View {
        ZStack {
            if let url = Bundle.main.url(forResource: name, withExtension: "mp4", subdirectory: "Intro") {
                LoopingVideo(url: url)
            } else {
                DrawnPitch()
            }
            LinearGradient(colors: [.black.opacity(0.45), .clear, .clear, .black.opacity(0.75)], startPoint: .top, endPoint: .bottom)
        }
    }
}

/// Stand-in when there's no clip: mown stripes, the halfway line and a ball rolling across.
private struct DrawnPitch: View {
    var body: some View {
        TimelineView(.animation) { tl in
            let t = tl.date.timeIntervalSinceReferenceDate
            Canvas { ctx, size in
                for i in 0..<10 {
                    let r = CGRect(x: 0, y: CGFloat(i) * size.height / 10, width: size.width, height: size.height / 10)
                    ctx.fill(Path(r), with: .color(i % 2 == 0 ? Color(hex: 0x0B3D2A) : Color(hex: 0x0E4A33)))
                }
                var line = Path()
                line.move(to: CGPoint(x: 0, y: size.height / 2)); line.addLine(to: CGPoint(x: size.width, y: size.height / 2))
                line.addEllipse(in: CGRect(x: size.width / 2 - 40, y: size.height / 2 - 40, width: 80, height: 80))
                ctx.stroke(line, with: .color(.white.opacity(0.35)), lineWidth: 2)
                let x = (sin(t * 0.8) * 0.35 + 0.5) * Double(size.width)
                ctx.fill(Path(ellipseIn: CGRect(x: CGFloat(x) - 9, y: size.height * 0.62, width: 18, height: 18)), with: .color(.white))
            }
        }
    }
}

// MARK: - the app on top of the clips

/// Slide 1: today's session running, a rep counter ticking up.
private struct SessionHUD: View {
    @State private var start = Date()
    /// Real drills from the library (a Dribbling & Shooting day). Drill names stay in English, as in the app.
    private let drills: [(String, String)] = [
        ("Cone Slalom", "6 min"), ("Inside Outside", "5 min"), ("Speed Dribble", "6 min"),
        ("Knock and Finish", "8 min"), ("Weak Foot Finishing", "7 min"),
    ]

    /// 2026-12-13 (client): no rep counter (that feature isn't in the app yet). Instead, what a training day looks like:
    /// the week with its training days, then today's session ticking off drill by drill.
    var body: some View {
        TimelineView(.periodic(from: .now, by: 1.1)) { tl in
            let step = Int(tl.date.timeIntervalSince(start) / 1.1) % (drills.count + 3)
            let done = min(step, drills.count)
            VStack(spacing: 0) {
                week.padding(.horizontal, 10).padding(.top, 34)
                Spacer()
                VStack(alignment: .leading, spacing: 7) {
                    HStack(alignment: .firstTextBaseline) {
                        VStack(alignment: .leading, spacing: 1) {
                            Text("Today").font(F.round(9, .bold)).foregroundStyle(C.brandHi)
                            Text("Dribbling & Shooting").font(F.round(12, .heavy)).foregroundStyle(.white)
                        }
                        Spacer()
                        Text("32 min").font(F.round(10, .bold)).foregroundStyle(.white.opacity(0.75))
                    }
                    ForEach(drills.indices, id: \.self) { i in
                        HStack(spacing: 7) {
                            Image(systemName: i < done ? "checkmark.circle.fill" : "circle")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(i < done ? C.brand : .white.opacity(0.45))
                                .contentTransition(.symbolEffect(.replace))
                            Text(verbatim: drills[i].0).font(F.round(10, .semibold))
                                .foregroundStyle(.white.opacity(i < done ? 0.6 : 1))
                                .strikethrough(i < done, color: .white.opacity(0.5))
                            Spacer(minLength: 4)
                            Text(verbatim: drills[i].1).font(F.round(9, .semibold)).foregroundStyle(.white.opacity(0.6))
                        }
                    }
                    if done == drills.count {
                        Label("Session done", systemImage: "flame.fill")
                            .font(F.round(10, .heavy)).foregroundStyle(C.gold)
                            .transition(.scale.combined(with: .opacity))
                    }
                }
                .padding(10)
                .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .padding(.horizontal, 10).padding(.bottom, 14)
            }
            .animation(.snappy, value: done)
        }
    }

    /// Mon-Sun, training days lit (4 a week), today ringed.
    private var week: some View {
        let on: Set<Int> = [0, 1, 3, 5]
        return HStack(spacing: 4) {
            ForEach(0..<7, id: \.self) { i in
                VStack(spacing: 3) {
                    Text(verbatim: String(weekdayName(DAYS[i], short: true).prefix(1)))
                        .font(F.round(8, .bold)).foregroundStyle(.white.opacity(0.7))
                    Circle().fill(on.contains(i) ? C.brand : Color.white.opacity(0.18))
                        .frame(width: 14, height: 14)
                        .overlay(Circle().stroke(Color.white, lineWidth: i == 1 ? 2 : 0))
                        .overlay {
                            if on.contains(i) {
                                Image(systemName: "figure.soccer").font(.system(size: 7, weight: .bold)).foregroundStyle(.white)
                            }
                        }
                }
                .frame(maxWidth: .infinity)
            }
        }
        .padding(.vertical, 7).padding(.horizontal, 6)
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

/// Slide 2: a clip being reviewed: a scan line, corner marks, a percentage, then what to fix.
private struct FilmHUD: View {
    @State private var start = Date()

    var body: some View {
        TimelineView(.animation) { tl in
            let t = tl.date.timeIntervalSince(start).truncatingRemainder(dividingBy: 7)
            let pct = min(100, Int(t / 4.2 * 100))
            GeometryReader { g in
                let w = g.size.width, h = g.size.height
                ZStack {
                    if pct < 100 {
                        Rectangle()
                            .fill(LinearGradient(colors: [.clear, C.brandHi.opacity(0.55), .clear], startPoint: .top, endPoint: .bottom))
                            .frame(height: 40)
                            .position(x: w / 2, y: h * CGFloat(0.18 + 0.6 * (0.5 + 0.5 * sin(t * 2.2))))
                    }
                    Corners().stroke(C.brandHi, style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                        .frame(width: w * 0.62, height: h * 0.34)
                        .position(x: w / 2, y: h * 0.45)
                    VStack(spacing: 6) {
                        Spacer()
                        if pct < 100 {
                            Text("Analyzing your clip").font(F.round(11, .bold)).foregroundStyle(.white)
                            Text("\(pct)%").font(.system(size: 30, weight: .heavy, design: .rounded)).foregroundStyle(.white)
                                .monospacedDigit()
                        } else {
                            VStack(alignment: .leading, spacing: 4) {
                                Label("Heavy first touch", systemImage: "exclamationmark.triangle.fill")
                                    .font(F.round(11, .heavy)).foregroundStyle(C.gold)
                                Text("2 drills added to your plan").font(F.round(10, .semibold)).foregroundStyle(.white)
                            }
                            .padding(10)
                            .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .transition(.scale.combined(with: .opacity))
                        }
                    }
                    .padding(.bottom, 20)
                    .animation(.spring(response: 0.4, dampingFraction: 0.7), value: pct >= 100)
                }
            }
        }
    }
}

/// The four corner marks of the review frame.
private struct Corners: Shape {
    func path(in r: CGRect) -> Path {
        let l = min(r.width, r.height) * 0.18
        var p = Path()
        for (x, y, dx, dy) in [(r.minX, r.minY, 1.0, 1.0), (r.maxX, r.minY, -1.0, 1.0), (r.minX, r.maxY, 1.0, -1.0), (r.maxX, r.maxY, -1.0, -1.0)] {
            p.move(to: CGPoint(x: x, y: y + CGFloat(dy) * l))
            p.addLine(to: CGPoint(x: x, y: y))
            p.addLine(to: CGPoint(x: x + CGFloat(dx) * l, y: y))
        }
        return p
    }
}

/// Slide 3: a question to Socco and his answer typing out.
private struct CoachHUD: View {
    @State private var start = Date()
    private let answer = String(localized: "Drop your shoulder, then explode the other way. Try Stop and Go in today's session.")

    var body: some View {
        TimelineView(.periodic(from: .now, by: 0.05)) { tl in
            let t = tl.date.timeIntervalSince(start).truncatingRemainder(dividingBy: 9)
            let typed = max(0, min(answer.count, Int((t - 1.6) * 28)))
            VStack(spacing: 8) {
                Spacer()
                HStack {
                    Spacer(minLength: 30)
                    Text("How do I beat a defender 1v1?")
                        .font(F.round(11, .semibold)).foregroundStyle(.white)
                        .padding(.horizontal, 10).padding(.vertical, 8)
                        .background(C.brand, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                if t > 1.0 {
                    HStack(alignment: .bottom, spacing: 6) {
                        MascotVideo(talking: typed < answer.count).frame(width: 30, height: 30)
                        Text(typed == 0 ? "…" : String(answer.prefix(typed)))
                            .font(F.round(11, .semibold)).foregroundStyle(C.charInk)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 10).padding(.vertical, 8)
                            .background(C.creme, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                        Spacer(minLength: 16)
                    }
                    .transition(.opacity.combined(with: .move(edge: .bottom)))
                }
            }
            .padding(.horizontal, 10).padding(.bottom, 18)
            .animation(.easeOut(duration: 0.25), value: t > 1.0)
        }
    }
}
