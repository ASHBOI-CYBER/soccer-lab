// PROFILE spider graph (2026-10-27). The user: "replace [the card] instead with just a spider graph with the player's
// name or pfp pic (whichever they put down) in the middle. Then, a little less stats but based on training and
// onboarding. Make the UI super good."
//   START = the six stats from onboarding (CardMath) ? a dashed creme outline.
//   NOW   = START + what training added: every ticked set of a drill feeds the stats that drill trains
//           (`Drill.stats`), with diminishing returns ? the green web that grows.
// In the middle: the profile photo, or the first name on grass. Tap a stat to see where it came from.
import SwiftUI

// MARK: - the maths

struct SpiderStats: Equatable {
    var start: [String: Int]
    var now: [String: Int]
    var sets: [String: Int]          // sets trained that fed each stat
    /// The axes, in order round the web. The six card stats by default; the skill map passes its own seven (2026-12-03).
    var keys: [String] = STATS
    /// Full names for `keys` that STAT_NAME doesn't know.
    var names: [String: String] = [:]
    var gain: [String: Int] { Dictionary(uniqueKeysWithValues: keys.map { ($0, (now[$0] ?? 0) - (start[$0] ?? 0)) }) }
    var totalGain: Int { gain.values.reduce(0, +) }
    var best: String { keys.max { (now[$0] ?? 0) < (now[$1] ?? 0) } ?? (keys.first ?? "") }
    func name(_ k: String) -> String { names[k] ?? STAT_NAME[k] ?? k }

    /// Points a stat gains from N sets: +4 at 10 sets, +8 at 30, +12 at 70 ? capped at +18.
    static func boost(_ sets: Int) -> Int { min(18, Int((4 * log2(1 + Double(sets) / 10)).rounded())) }
}

extension AppStore {
    var spider: SpiderStats {
        let start = CardMath.card(answers).stats
        var sets: [String: Int] = [:]
        for day in log.values {
            for (id, n) in day where n > 0 && Library.shared.has(id) {
                for s in Library.shared.drill(id).stats where STATS.contains(s) { sets[s, default: 0] += n }
            }
        }
        var now = start
        for k in STATS { now[k] = min(99, (start[k] ?? 0) + SpiderStats.boost(sets[k] ?? 0)) }
        return SpiderStats(start: start, now: now, sets: sets)
    }

    #if DEBUG
    /// DEBUG `profile:spider`: a few weeks of ticked sets so the web has grown.
    func seedSpiderDemo() {
        let picks = ["toe-taps", "cone-slalom", "wall-passes", "speed-dribble", "juggling", "figure-8", "weak-foot-laces", "front-plank", "repeat-sprints"]
        var l: [String: [String: Int]] = [:]
        for back in 0..<24 where back % 2 == 0 || back % 5 == 0 {
            let k = dateKey(addDays(Date(), -back))
            for (i, id) in picks.enumerated() where (back + i) % 3 != 0 { l[k, default: [:]][id] = 2 + (back + i) % 3 }
        }
        log = l
    }
    #endif
}

// MARK: - the card

struct SpiderCard: View {
    @Environment(AppStore.self) private var store
    @State private var focus: String?

    var body: some View {
        let sp = store.spider
        VStack(spacing: 0) {
            header(sp)
            SpiderGraph(stats: sp, center: center, focus: $focus)
                .frame(maxWidth: .infinity)
                .aspectRatio(1, contentMode: .fit)
                .padding(.top, 4)
            footer(sp)
                .frame(height: 44)
                .animation(.snappy, value: focus)
        }
        .padding(.horizontal, 14).padding(.top, 16).padding(.bottom, 12)
        .gameCard(padding: 0, radius: 28)
    }

    private var center: SpiderCenter {
        if let img = store.avatar { return .photo(img) }
        return .name(store.answers.firstName)
    }

    private func header(_ sp: SpiderStats) -> some View {
        let ovr = CardMath.overall(sp.now, store.answers.position)
        return HStack(alignment: .center, spacing: 10) {
            HStack(alignment: .lastTextBaseline, spacing: 6) {
                Disp("\(ovr)", size: 34, color: C.brand)
                    .contentTransition(.numericText())
                Text("OVR · \(store.answers.position)").font(F.round(14, .bold)).foregroundStyle(C.muted)
            }
            Spacer(minLength: 8)
            gainPill(ovr - CardMath.overall(sp.start, store.answers.position))
        }
        .padding(.horizontal, 6)
        .accessibilityElement(children: .combine)
    }

    private func gainPill(_ g: Int) -> some View {
        HStack(spacing: 5) {
            Image(systemName: g > 0 ? "arrow.up.right" : "figure.soccer").font(.system(size: 12, weight: .heavy))
            Text(g > 0 ? "+\(g) OVR FROM TRAINING" : "TRAIN TO GROW IT").font(F.display(13)).kerning(0.4)
        }
        .foregroundStyle(g > 0 ? C.brandInk : C.creme2)
        .padding(.horizontal, 11).frame(height: 30)
        .background(Capsule().fill(g > 0 ? C.brand : C.char700))
        .overlay(Capsule().stroke(g > 0 ? C.brandInk : C.charInk, lineWidth: 2))
    }

    @ViewBuilder private func footer(_ sp: SpiderStats) -> some View {
        if let k = focus {
            let g = sp.gain[k] ?? 0, n = sp.sets[k] ?? 0
            HStack(spacing: 8) {
                Text(STAT_NAME[k] ?? k).font(F.round(16, .bold)).foregroundStyle(C.creme)
                Text("\(sp.start[k] ?? 0) from onboarding").font(F.round(14, .semibold)).foregroundStyle(C.muted)
                if g > 0 {
                    Text("+\(g) · \(n) sets").font(F.round(14, .bold)).foregroundStyle(C.brand)
                }
            }
            .lineLimit(1).minimumScaleFactor(0.8)
            .transition(.opacity.combined(with: .move(edge: .bottom)))
            .id(k)
        } else {
            HStack(spacing: 18) {
                legend(dashed: true, "START")
                legend(dashed: false, "NOW")
            }
            .transition(.opacity)
        }
    }

    private func legend(dashed: Bool, _ t: String) -> some View {
        HStack(spacing: 7) {
            Capsule()
                .stroke(dashed ? C.creme.opacity(0.6) : C.brand, style: StrokeStyle(lineWidth: dashed ? 2 : 3.5, lineCap: .round, dash: dashed ? [4, 4] : []))
                .frame(width: 22, height: 0.5)
            Text(t).font(F.round(13, .bold)).foregroundStyle(dashed ? C.muted : C.creme2)
        }
    }
}

// MARK: - the graph

enum SpiderCenter { case photo(UIImage), name(String) }

struct SpiderGraph: View {
    let stats: SpiderStats
    let center: SpiderCenter
    var focus: Binding<String?> = .constant(nil)
    /// Share images skip the grow-in.
    var still = false
    /// The dark hexagon plate + its ink border. Off in onboarding, where it sat on the gold rays as a hard ring (2026-10-29).
    var plate = true
    @State private var grow = 0.0

    /// The rating at the centre and at the edge (the card stats live in 35...99; the skill map passes 10...90).
    var lo = 35.0
    var hi = 99.0

    var body: some View {
        GeometryReader { g in
            let side = min(g.size.width, g.size.height)
            let R = side * 0.33
            let c = CGPoint(x: g.size.width / 2, y: g.size.height / 2)
            let r0 = R * 0.34                      // the centre badge's radius
            let t = still ? 1 : grow
            ZStack {
                Canvas { ctx, _ in draw(ctx, c: c, R: R, r0: r0, t: t) }
                badge(r0 * 2)
                    .position(c)
                    .scaleEffect(still ? 1 : 0.6 + 0.4 * min(1, grow * 1.4), anchor: .center)
                ForEach(Array(stats.keys.enumerated()), id: \.element) { i, k in
                    label(k).position(point(i, R + side * 0.105, c))
                }
            }
        }
        .onAppear {
            guard !still else { return }
            grow = 0
            withAnimation(.spring(response: 0.6, dampingFraction: 0.72)) { grow = 1 }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(stats.keys.map { "\(stats.name($0)) \(stats.now[$0] ?? 0)" }.joined(separator: ", "))
    }

    private func angle(_ i: Int) -> Double { -.pi / 2 + Double(i) * 2 * .pi / Double(max(1, stats.keys.count)) }
    private func point(_ i: Int, _ r: CGFloat, _ c: CGPoint) -> CGPoint {
        CGPoint(x: c.x + r * CGFloat(Foundation.cos(angle(i))), y: c.y + r * CGFloat(Foundation.sin(angle(i))))
    }
    private func radius(_ v: Int, R: CGFloat, r0: CGFloat) -> CGFloat {
        let f = (Double(v) - lo) / max(1, hi - lo)
        return r0 + 8 + (R - r0 - 8) * CGFloat(max(0, min(1, f)))
    }
    private func poly(_ rs: [CGFloat], _ c: CGPoint) -> Path {
        var p = Path()
        for (i, r) in rs.enumerated() {
            let pt = point(i, r, c)
            if i == 0 { p.move(to: pt) } else { p.addLine(to: pt) }
        }
        p.closeSubpath()
        return p
    }

    private func draw(_ ctx: GraphicsContext, c: CGPoint, R: CGFloat, r0: CGFloat, t: Double) {
        let keys = stats.keys
        let n = keys.count
        // the pitch-dark web: outer plate, three stitched rings, spokes
        let outer = poly(Array(repeating: R, count: n), c)
        let k = CGFloat(t)
        let startR = keys.map { r0 + (radius(stats.start[$0] ?? 0, R: R, r0: r0) - r0) * k }
        let nowR = keys.map { r0 + (radius(stats.now[$0] ?? 0, R: R, r0: r0) - r0) * k }
        let grew = stats.totalGain > 0

        if plate {
            ctx.fill(outer, with: .linearGradient(Gradient(colors: [C.char700.opacity(0.55), C.char900.opacity(0.4)]),
                                                   startPoint: CGPoint(x: c.x, y: c.y - R), endPoint: CGPoint(x: c.x, y: c.y + R)))
            ctx.stroke(outer, with: .color(C.charInk), lineWidth: 2.5)
        }
        // rings + spokes only OUTSIDE the green web, so no dashed rings show through it (2026-10-29)
        var frame = Path(ellipseIn: CGRect(x: c.x - R * 1.6, y: c.y - R * 1.6, width: R * 3.2, height: R * 3.2))
        frame.addPath(poly(nowR, c))
        var web = ctx
        web.clip(to: frame, style: FillStyle(eoFill: true))
        for f in [0.25, 0.5, 0.75] as [CGFloat] {
            let r = r0 + 8 + (R - r0 - 8) * f
            web.stroke(poly(Array(repeating: r, count: n), c), with: .color(C.creme.opacity(0.1)),
                       style: StrokeStyle(lineWidth: 1.3, dash: [3, 4]))
        }
        if !plate {   // without the plate, a faint outer ring keeps the scale readable
            web.stroke(outer, with: .color(C.creme.opacity(0.1)), style: StrokeStyle(lineWidth: 1.3, dash: [3, 4]))
        }
        for i in 0..<n {
            var s = Path()
            s.move(to: point(i, r0, c))
            s.addLine(to: point(i, R, c))
            let on = focus.wrappedValue == keys[i]
            (on ? ctx : web).stroke(s, with: .color(on ? C.brand.opacity(0.9) : C.creme.opacity(0.08)), lineWidth: on ? 2.5 : 1.3)
        }

        // START: the onboarding shape, dashed (only worth showing once training moved it)
        if grew {
            ctx.stroke(poly(startR, c), with: .color(C.creme.opacity(0.55)),
                       style: StrokeStyle(lineWidth: 2, lineJoin: .round, dash: [5, 5]))
        }
        // NOW: the green web, with a sunk shadow so it sits on the plate
        let now = poly(nowR, c)
        ctx.drawLayer { l in
            l.translateBy(x: 0, y: 4)
            l.fill(now, with: .color(C.charInk.opacity(0.45)))
        }
        ctx.fill(now, with: .radialGradient(Gradient(colors: [C.brand.opacity(0.15), C.brand.opacity(0.5)]),
                                            center: c, startRadius: r0, endRadius: R))
        ctx.stroke(now, with: .color(C.brandInk), style: StrokeStyle(lineWidth: 6.5, lineJoin: .round))
        ctx.stroke(now, with: .color(C.brand), style: StrokeStyle(lineWidth: 3.5, lineJoin: .round))
        // the green growth on each spoke (START ? NOW)
        if grew {
            for i in 0..<n where nowR[i] > startR[i] + 1 {
                var s = Path()
                s.move(to: point(i, startR[i], c))
                s.addLine(to: point(i, nowR[i], c))
                ctx.stroke(s, with: .color(C.brandHi), style: StrokeStyle(lineWidth: 3, lineCap: .round))
            }
        }
        // studs on the corners
        for i in 0..<n {
            let p = point(i, nowR[i], c)
            let on = focus.wrappedValue == keys[i]
            let d: CGFloat = on ? 15 : 11
            let rect = CGRect(x: p.x - d / 2, y: p.y - d / 2, width: d, height: d)
            ctx.fill(Path(ellipseIn: rect.offsetBy(dx: 0, dy: 2)), with: .color(C.charInk))
            ctx.fill(Path(ellipseIn: rect), with: .color(on ? C.brandHi : C.creme))
            ctx.stroke(Path(ellipseIn: rect), with: .color(C.brandInk), lineWidth: 2.2)
        }
    }

    @ViewBuilder private func badge(_ d: CGFloat) -> some View {
        ZStack {
            switch center {
            case .photo(let img):
                Image(uiImage: img).resizable().scaledToFill()
            case .name(let n):
                LinearGradient(colors: [C.brandHi, C.brand, C.brandMid], startPoint: .top, endPoint: .bottom)
                Circle().inset(by: d * 0.07).stroke(C.creme.opacity(0.45), style: StrokeStyle(lineWidth: 1.4, dash: [3, 3]))
                Text(n.uppercased())
                    .font(F.display(d * 0.24)).foregroundStyle(.white)
                    .shadow(color: C.brandInk, radius: 0, y: 2)
                    .lineLimit(1).minimumScaleFactor(0.4)
                    .padding(.horizontal, d * 0.13)
            }
        }
        .frame(width: d, height: d)
        .clipShape(Circle())
        .overlay(Circle().stroke(C.charInk, lineWidth: 3))
        .overlay(Circle().inset(by: -5).stroke(C.brand.opacity(0.5), lineWidth: 2))
        .background(Circle().fill(C.charInk).offset(y: 4))
    }

    private func label(_ k: String) -> some View {
        let on = focus.wrappedValue == k
        let g = stats.gain[k] ?? 0
        return Button {
            Haptics.play(.stud)
            withAnimation(.snappy) { focus.wrappedValue = on ? nil : k }
        } label: {
            VStack(spacing: 0) {
                HStack(alignment: .firstTextBaseline, spacing: 3) {
                    Disp("\(stats.now[k] ?? 0)", size: 25, color: on ? C.brand : C.creme)
                    if g > 0 {
                        Text("+\(g)").font(F.round(13, .bold)).foregroundStyle(C.brand)
                    }
                }
                Text(SpiderGraph.short[k] ?? stats.name(k).uppercased()).font(F.round(12, .bold)).kerning(0.6)
                    .foregroundStyle(on ? C.creme : C.muted)
            }
            .fixedSize()
            .padding(.horizontal, 8).padding(.vertical, 4)
            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(on ? C.char700 : .clear))
            .scaleEffect(on ? 1.08 : 1)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(stats.name(k)) \(stats.now[k] ?? 0)")
    }

    static let short = ["SHO": "SHOOTING", "PAS": "PASSING", "DRI": "DRIBBLING", "DEF": "DEFENDING", "PHY": "PHYSICAL", "BC": "TOUCH"]
}

// MARK: - SKILL MAP v2 (2026-12-03): seven attributes that grow only from real training
//
// The team: "users are receiving a skill map without having completed enough training. Users should start with a basic
// skill map. The more they train and complete sessions, the more their skill map should develop."
//   START  = low for everyone (18...36): a small nudge from the onboarding level, position and self-rating.
//   WORK   = "units" from what is on the phone, dated, so the map can be worked out as of any day:
//            ticked drill sets (by the drill's category; harder drills and drills done with the timer count a bit more),
//            finished sessions (minutes, by the areas trained), GPS runs (km, plus a little for a fast top speed),
//            film reviews, and Fix List drills that were trained after the review that added them.
//            One day can only add so much to one attribute (soft cap), so ticking 50 sets at once doesn't max it out.
//   CONSISTENCY = a multiplier, 0.7...1.21, from how many weeks had training (and how steady), plus the streak.
//   RATING = start + (90 - start) * (1 - e^(-work * consistency / 260)): fast at first, slower and slower, never past 90.
// The old six card stats (STATS, CardMath, AppStore.spider) are untouched: the FC card and onboarding still use them.

/// One of the seven attributes on the skill map.
struct SkillAttr: Identifiable, Hashable {
    let key: String
    let name: String
    let short: String
    let icon: String
    /// The drill colour it borrows (labSkillColor).
    let tint: String
    /// How to grow it, in one line.
    let hint: String
    var id: String { key }
}

/// Where the points on an attribute came from.
struct SkillSource: Identifiable, Hashable {
    let id: String
    let name: String
    let icon: String
    static let all: [SkillSource] = [
        SkillSource(id: "sets", name: "Drill sets", icon: "checkmark.circle.fill"),
        SkillSource(id: "sessions", name: "Finished sessions", icon: "stopwatch.fill"),
        SkillSource(id: "runs", name: "GPS runs", icon: "figure.run"),
        SkillSource(id: "film", name: "Film reviews", icon: "video.fill"),
        SkillSource(id: "fixes", name: "Fix List drills trained", icon: "wrench.and.screwdriver.fill"),
    ]
}

/// The skill map as it stood on one day.
struct SkillSnapshot {
    /// Where the player started (from onboarding).
    var base: [String: Int]
    /// The rating now, before rounding.
    var value: [String: Double]
    /// Points each source added: attribute -> source id -> points.
    var fed: [String: [String: Double]]
    /// Sets that fed each attribute, and which drills they were (drill id -> sets).
    var sets: [String: Int]
    var drills: [String: [String: Int]]
    /// Session minutes that went into each attribute.
    var minutes: [String: Double]
    var km: Double
    var sessions: Int
    var reviews: Int
    var activeDays: Int
    var activeWeeks: Int
    /// Weeks from the first training week to this day.
    var spanWeeks: Int
    var streak: Int
    /// 0.7 ... 1.21
    var consistency: Double
    var position: String

    var trained: Bool { activeDays > 0 }
    func rating(_ k: String) -> Int { Int((value[k] ?? Double(base[k] ?? 0)).rounded()) }
    var ratings: [String: Int] { Dictionary(uniqueKeysWithValues: SkillMap.keys.map { ($0, rating($0)) }) }
    func gain(_ k: String) -> Int { rating(k) - (base[k] ?? 0) }
    var totalGain: Int { SkillMap.keys.reduce(0) { $0 + gain($1) } }
    var overall: Int { SkillMap.overall(ratings, position) }
    var startOverall: Int { SkillMap.overall(base, position) }
}

enum SkillMap {
    static let all: [SkillAttr] = [
        SkillAttr(key: "shooting", name: "Shooting", short: "SHOOT", icon: "target", tint: "Shooting",
                  hint: "Shooting drills: finishing, power and weak foot shots."),
        SkillAttr(key: "passing", name: "Passing", short: "PASS", icon: "arrow.left.arrow.right", tint: "Passing",
                  hint: "Passing and awareness drills, and film reviews."),
        SkillAttr(key: "dribbling", name: "Dribbling", short: "DRIBBLE", icon: "figure.soccer", tint: "Dribbling",
                  hint: "Dribbling and ball mastery drills: cones, moves, close control."),
        SkillAttr(key: "pace", name: "Pace", short: "PACE", icon: "bolt.fill", tint: "Runs",
                  hint: "Sprints, runs and fitness drills. GPS runs count too."),
        SkillAttr(key: "touch", name: "First touch", short: "TOUCH", icon: "soccerball", tint: "Touch",
                  hint: "First touch drills, ball mastery, juggling and awareness."),
        SkillAttr(key: "defending", name: "Defending", short: "DEFEND", icon: "shield.fill", tint: "Defending",
                  hint: "Defending and goalkeeping drills."),
        SkillAttr(key: "physical", name: "Physical", short: "PHYSICAL", icon: "dumbbell.fill", tint: "Stretching",
                  hint: "Core, fitness, runs and stretching."),
    ]
    static let keys: [String] = all.map(\.key)
    static func attr(_ k: String) -> SkillAttr { all.first { $0.key == k } ?? all[0] }
    static var names: [String: String] { Dictionary(uniqueKeysWithValues: all.map { ($0.key, $0.name) }) }

    /// Ratings live in 18...90. 10 is the centre of the radar.
    static let cap = 90.0
    static let low = 10.0
    /// Work units for ~63% of the way from the start to 90. Bigger = slower.
    static let growth = 260.0
    /// Units one attribute can take in a day before the rest counts for less.
    static let dayCap = 14.0

    /// A drill category (library.json `skill`) -> the attributes it trains (shares add up to 1, Stretching less).
    static let fromCategory: [String: [String: Double]] = [
        "Shooting": ["shooting": 1],
        "Passing": ["passing": 1],
        "Dribbling": ["dribbling": 0.8, "touch": 0.2],
        "Ball mastery": ["dribbling": 0.6, "touch": 0.4],
        "First touch": ["touch": 1],
        "Defending": ["defending": 0.85, "physical": 0.15],
        "Goalkeeping": ["defending": 0.85, "physical": 0.15],
        "Runs": ["pace": 0.6, "physical": 0.4],
        "Fitness": ["physical": 0.6, "pace": 0.4],
        "Core": ["physical": 1],
        "Stretching": ["physical": 0.6],
        "Awareness": ["passing": 0.6, "touch": 0.4],
    ]
    /// A free session's area (TrainingArea.id) -> the attributes it trains.
    static let fromArea: [String: [String: Double]] = [
        "dribbling": ["dribbling": 0.8, "touch": 0.2],
        "shooting": ["shooting": 1],
        "passing": ["passing": 1],
        "crossing": ["passing": 0.7, "shooting": 0.3],
        "first-touch": ["touch": 1],
        "juggling": ["touch": 0.6, "dribbling": 0.4],
        "weak-foot": ["shooting": 0.4, "passing": 0.3, "touch": 0.3],
        "defending": ["defending": 0.85, "physical": 0.15],
        "heading": ["defending": 0.5, "physical": 0.5],
        "goalkeeping": ["defending": 0.85, "physical": 0.15],
        "speed": ["pace": 0.8, "physical": 0.2],
        "fitness": ["physical": 0.6, "pace": 0.4],
        "strength": ["physical": 1],
        "stretching": ["physical": 0.6],
    ]
    /// A scrimmage, a custom area, or a session we know nothing about: a bit of everything.
    static let even: [String: Double] = ["shooting": 1.0 / 7, "passing": 1.0 / 7, "dribbling": 1.0 / 7, "pace": 1.0 / 7,
                                          "touch": 1.0 / 7, "defending": 1.0 / 7, "physical": 1.0 / 7]

    /// Old card stat behind each attribute's self-rating.
    private static let selfKey: [String: String] = ["shooting": "SHO", "passing": "PAS", "dribbling": "DRI", "pace": "PHY",
                                                    "touch": "BC", "defending": "DEF", "physical": "PHY"]
    private static let levelNudge: [String: Double] = ["Just for fun": 0, "School team": 2, "Club": 4, "Academy": 6,
                                                       "College": 7, "Semi-pro +": 8]
    private static func lean(_ pos: String) -> [String: Double] {
        switch pos {
        case "ST": return ["shooting": 3, "touch": 1, "defending": -2]
        case "LW", "RW": return ["dribbling": 3, "pace": 2, "defending": -2]
        case "CAM": return ["passing": 2, "touch": 2, "defending": -2]
        case "LM", "RM": return ["dribbling": 1, "passing": 1, "pace": 1]
        case "CM": return ["passing": 3, "touch": 1]
        case "CDM": return ["defending": 2, "passing": 1, "shooting": -2]
        case "LB", "RB", "LWB", "RWB": return ["pace": 2, "defending": 2, "shooting": -2]
        case "CB": return ["defending": 3, "physical": 2, "shooting": -3, "dribbling": -2]
        case "GK": return ["defending": 3, "physical": 1, "shooting": -3, "dribbling": -3]
        default: return [:]
        }
    }

    /// Where every player starts: low, with a small nudge from the onboarding answers.
    static func start(_ a: Answers) -> [String: Int] {
        let lvl = levelNudge[a.level ?? ""] ?? 2
        let pos = lean(a.position)
        let best = Set(a.best.compactMap { CardMath.skillStat[$0] })
        var out: [String: Int] = [:]
        for k in keys {
            let old = selfKey[k] ?? ""
            let rated = Double(a.selfRating[old] ?? 5)
            let nudge = Swift.max(-3, Swift.min(3, (rated - 5.5) * 0.7))
            var v = 22 + lvl + (pos[k] ?? 0) + nudge
            if best.contains(old) { v += 1 }
            out[k] = Int(Swift.max(18, Swift.min(36, v)).rounded())
        }
        return out
    }

    /// How much each attribute matters for the overall, by position.
    static func weights(_ pos: String) -> [String: Double] {
        func w(_ sh: Double, _ pa: Double, _ dr: Double, _ pc: Double, _ to: Double, _ de: Double, _ ph: Double) -> [String: Double] {
            ["shooting": sh, "passing": pa, "dribbling": dr, "pace": pc, "touch": to, "defending": de, "physical": ph]
        }
        switch pos {
        case "ST": return w(3, 1, 2, 2, 2, 0.3, 1.5)
        case "LW", "RW": return w(2, 1.5, 3, 2.5, 2, 0.3, 1)
        case "CAM": return w(1.8, 2.5, 2.5, 1, 2.5, 0.4, 0.8)
        case "LM", "RM": return w(1.2, 2.2, 2.2, 2, 2, 0.8, 1.3)
        case "CM": return w(1, 3, 1.8, 1, 2.5, 1.2, 1.3)
        case "CDM": return w(0.5, 2.5, 1, 1, 2, 2.5, 1.8)
        case "LB", "RB", "LWB", "RWB": return w(0.4, 1.8, 1.4, 2.2, 1.4, 2.6, 1.8)
        case "CB": return w(0.2, 1.5, 0.6, 1.4, 1.2, 3.2, 2.5)
        case "GK": return w(0.1, 1.5, 0.3, 0.8, 2, 3, 2)
        default: return w(1, 1, 1, 1, 1, 1, 1)
        }
    }

    static func overall(_ r: [String: Int], _ pos: String) -> Int {
        let wt = weights(pos)
        let tot = keys.reduce(0.0) { $0 + (wt[$1] ?? 1) }
        let sum = keys.reduce(0.0) { $0 + Double(r[$1] ?? 0) * (wt[$1] ?? 1) }
        return Int((sum / Swift.max(0.01, tot)).rounded())
    }

    /// The skill map as it stood at the end of `cutoff`'s day. Only training dated on or before that day counts.
    @MainActor static func compute(_ store: AppStore, at cutoff: Date = Date()) -> SkillSnapshot {
        let lab = Lab.shared
        let lib = Library.shared
        let limit = dateKey(cutoff)
        let base = start(store.answers)

        // day -> attribute -> source -> units
        var day: [String: [String: [String: Double]]] = [:]
        var sets: [String: Int] = [:]
        var drills: [String: [String: Int]] = [:]
        var minutes: [String: Double] = [:]
        var km = 0.0, sessions = 0, reviews = 0

        func add(_ d: String, _ w: [String: Double], _ units: Double, _ src: String) {
            guard units > 0 else { return }
            for (k, f) in w where f > 0 { day[d, default: [:]][k, default: [:]][src, default: 0] += units * f }
        }

        // drills done with the timer (Lab's ticks keep a month; finished sessions keep their timed drills)
        var timed: [String: Set<String>] = [:]
        for (d, ids) in lab.done where d <= limit { timed[d, default: []].formUnion(ids) }
        for c in store.completions {
            let d = dateKey(c.date)
            guard d <= limit else { continue }
            for ld in c.drills ?? [] where ld.seconds >= 30 { timed[d, default: []].insert(ld.drill) }
        }

        // 1. ticked drill sets
        for (d, row) in store.log where d <= limit {
            for (id, n) in row where n > 0 && lib.has(id) {
                let drill = lib.drill(id)
                guard let w = fromCategory[drill.skill] else { continue }
                let hard = 0.85 + 0.075 * Double(Swift.min(Swift.max(drill.level, 1), 5))
                let withTimer = timed[d]?.contains(id) == true || timed[d]?.contains(drill.id) == true
                add(d, w, Double(n) * hard * (withTimer ? 1.15 : 1), "sets")
                for (k, f) in w where f >= 0.3 {
                    sets[k, default: 0] += n
                    drills[k, default: [:]][drill.id, default: 0] += n
                }
            }
        }

        // 2. finished sessions: minutes, split by what was trained
        for c in store.completions {
            let d = dateKey(c.date)
            guard d <= limit, c.minutes > 0 else { continue }
            sessions += 1
            let logged = (c.drills ?? []).filter { lib.has($0.drill) }
            // a session whose drills were ticked already counted as sets: only a finishing bonus on top
            let units = Double(Swift.min(c.minutes, 120)) / (logged.isEmpty ? 5 : 12)
            var pieces: [([String: Double], Double)] = []
            let parts = (c.parts ?? []).filter { $0.seconds > 0 }
            if !parts.isEmpty {
                let tot = Double(parts.reduce(0) { $0 + $1.seconds })
                for p in parts { pieces.append((fromArea[p.area] ?? even, Double(p.seconds) / tot)) }
            } else if let area = c.area, let w = fromArea[area] {
                pieces.append((w, 1))
            } else if !logged.isEmpty {
                let tot = Double(logged.reduce(0) { $0 + Swift.max(1, $1.seconds) })
                for ld in logged {
                    pieces.append((fromCategory[lib.drill(ld.drill).skill] ?? even, Double(Swift.max(1, ld.seconds)) / tot))
                }
            } else {
                pieces.append((even, 1))
            }
            for (w, share) in pieces {
                add(d, w, units * share, "sessions")
                for (k, f) in w { minutes[k, default: 0] += Double(c.minutes) * share * f }
            }
        }

        // 3. GPS runs: distance builds Physical and Pace; a quick pace or top speed adds a little Pace
        for r in lab.runs {
            let d = dateKey(r.date)
            guard d <= limit, r.meters >= 200 else { continue }
            let k = Swift.min(r.km, 25)
            km += k
            var pace = k * 0.9
            if let p = r.pace, p > 0, p < 5 { pace *= 1.2 }
            if r.topSpeed >= 7 { pace += 2 } else if r.topSpeed >= 6 { pace += 1 }
            add(d, ["pace": 1], pace, "runs")
            add(d, ["physical": 1], k * 1.2, "runs")
        }

        // 4. film reviews (reading the game), and Fix List drills really trained after the review that added them
        var cleared = Set<String>()
        for rv in lab.reviews {
            let d = dateKey(rv.date)
            guard d <= limit else { continue }
            reviews += 1
            add(d, ["passing": 0.4, "touch": 0.3, "defending": 0.3], 1.5, "film")
            for id in rv.drills where !cleared.contains(id) && lib.has(id) {
                let doneAfter = store.log.contains { k, row in k >= d && k <= limit && (row[id] ?? 0) > 0 }
                guard doneAfter else { continue }
                cleared.insert(id)
                add(d, fromCategory[lib.drill(id).skill] ?? even, 3, "fixes")
            }
        }

        // a day can only add so much to one attribute
        var units: [String: Double] = [:]
        var bySource: [String: [String: Double]] = [:]
        for (_, attrs) in day {
            for (k, srcs) in attrs {
                let raw = srcs.values.reduce(0, +)
                guard raw > 0 else { continue }
                let soft = raw <= dayCap ? raw : dayCap + (raw - dayCap) * 0.3
                units[k, default: 0] += soft
                for (s, u) in srcs { bySource[k, default: [:]][s, default: 0] += u * soft / raw }
            }
        }

        // consistency: weeks with training, how steady, and the streak
        var active = Set(day.keys)
        for (d, m) in store.trained where d <= limit && m >= 5 { active.insert(d) }
        let cal = Calendar.current
        func weekStart(_ date: Date) -> Date { cal.dateInterval(of: .weekOfYear, for: date)?.start ?? cal.startOfDay(for: date) }
        let weeks = Set(active.compactMap(keyDate).map { dateKey(weekStart($0)) })
        var span = 0
        if let first = active.min().flatMap(keyDate) {
            span = Swift.max(1, daysBetween(weekStart(first), weekStart(cutoff)) / 7 + 1)
        }
        let streak = AirStreak.compute(store.trained.filter { $0.key <= limit }, now: cutoff).days
        var mult = 1.0
        if !active.isEmpty {
            let steady = span > 0 ? Swift.min(1, Double(weeks.count) / Double(span)) : 0
            mult = 0.7 + 0.25 * steady + 0.2 * Swift.min(1, Double(weeks.count) / 12)
            mult += streak >= 21 ? 0.06 : streak >= 7 ? 0.03 : 0
        }

        // the curve: quick early gains, slower later, never past 90
        var value: [String: Double] = [:]
        var fed: [String: [String: Double]] = [:]
        for k in keys {
            let b = Double(base[k] ?? 25)
            let work = (units[k] ?? 0) * mult
            let v = Swift.min(cap, b + (cap - b) * (1 - Foundation.exp(-work / growth)))
            value[k] = v
            let src = bySource[k] ?? [:]
            let tot = src.values.reduce(0, +)
            fed[k] = tot > 0 ? src.mapValues { (v - b) * $0 / tot } : [:]
        }

        return SkillSnapshot(base: base, value: value, fed: fed, sets: sets, drills: drills, minutes: minutes, km: km,
                             sessions: sessions, reviews: reviews, activeDays: active.count, activeWeeks: weeks.count,
                             spanWeeks: span, streak: streak, consistency: mult, position: store.answers.position)
    }
}

extension AppStore {
    /// The Profile skill map (SKILL MAP v2) as of the end of `date`'s day.
    @MainActor func skillMap(at date: Date = Date()) -> SkillSnapshot { SkillMap.compute(self, at: date) }
}
