// PROFILE extras (SOCCER LAB, 2026-11-13): the skill map, career totals, and achievements. Everything is worked out
// from what is on the phone: the training log, runs, film reviews and the food log. Nothing here is compared with other
// players.
// 2026-12-03: the skill map is SKILL MAP v2 (UI/SpiderGraph.swift `SkillMap`): seven attributes that start low for
// everyone and grow only from real training (sets, sessions, runs, film), with a 4-weeks-ago outline to show progress.
import SwiftUI

// MARK: - skill map

/// Opens one attribute of the skill map (SkillDetail). The old CardRoute.stat (the six card stats) is left as it was.
enum SkillRoute: Hashable { case attribute(String) }

struct SkillMapCard: View {
    @Environment(AppStore.self) private var store
    @State private var mode = DebugRoute.parts.contains("ratings") ? "Ratings" : "Radar"   // test builds: `-route tab:profile:ratings`

    var body: some View {
        let now = store.skillMap()
        let then = store.skillMap(at: addDays(Date(), -28))
        let thenName = then.trained ? "4 weeks ago" : "Start"
        let nowR = now.ratings
        let thenR = then.ratings
        LabPanel(padding: 16) {
            VStack(alignment: .leading, spacing: 14) {
                header
                if !now.trained { starter }
                if mode == "Radar" {
                    SkillRadar(keys: SkillMap.keys, labels: Dictionary(uniqueKeysWithValues: SkillMap.all.map { ($0.key, $0.short) }),
                               now: nowR, then: now.trained ? thenR : nil, dim: !now.trained)
                        .frame(height: 290)
                        .frame(maxWidth: .infinity)
                    if now.trained { legend(thenName) }
                } else {
                    VStack(spacing: 14) {
                        ForEach(SkillMap.all) { a in
                            row(a, now: nowR[a.key] ?? 0, then: thenR[a.key] ?? 0, base: now.base[a.key] ?? 0, trained: now.trained)
                        }
                    }
                }
                footer(now, then)
            }
        }
    }

    private var header: some View {
        HStack(spacing: 10) {
            Image(systemName: "hexagon.fill").font(.system(size: 13, weight: .bold)).foregroundStyle(C.brand)
            Text("SKILL MAP").font(F.round(12, .bold)).kerning(1.6).foregroundStyle(C.brandHi)
            Spacer()
            HStack(spacing: 2) {
                ForEach(["Radar", "Ratings"], id: \.self) { m in
                    Button { mode = m; Haptics.play(.stud) } label: {
                        Text(m.uppercased()).font(F.round(11, .bold)).kerning(1)
                            .foregroundStyle(mode == m ? Color.white : C.muted)
                            .padding(.horizontal, 12).frame(height: 30)
                            .background(Capsule().fill(mode == m ? C.brand : Color.clear))
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(mode == m ? .isSelected : [])
                }
            }
            .padding(3)
            .background(Capsule().fill(C.char700))
        }
    }

    /// Before any training: a friendly line instead of big numbers.
    private var starter: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "figure.soccer").font(.system(size: 17, weight: .bold)).foregroundStyle(C.brandHi)
                .frame(width: 40, height: 40)
                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(C.brand.opacity(0.16)))
            VStack(alignment: .leading, spacing: 4) {
                Text("Train to build your map").font(F.round(16, .bold)).foregroundStyle(C.creme)
                Text("Everyone starts here. Tick drill sets, finish sessions and record runs. Each skill grows from the training you really do.")
                    .font(F.round(13, .medium)).foregroundStyle(C.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous).fill(C.brand.opacity(0.08))
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(C.brand.opacity(0.35), lineWidth: 1))
        )
        .accessibilityElement(children: .combine)
    }

    private func legend(_ thenName: String) -> some View {
        HStack(spacing: 18) {
            HStack(spacing: 7) {
                Capsule().stroke(C.creme2.opacity(0.7), style: StrokeStyle(lineWidth: 1.5, dash: [4, 4])).frame(width: 22, height: 1)
                Text(thenName.uppercased()).font(F.round(11, .bold)).kerning(1).foregroundStyle(C.muted)
            }
            HStack(spacing: 7) {
                Capsule().fill(C.brand).frame(width: 22, height: 3)
                Text("NOW").font(F.round(11, .bold)).kerning(1).foregroundStyle(C.creme2)
            }
            Spacer(minLength: 0)
            Text("Tap a skill").font(F.round(11, .semibold)).foregroundStyle(C.muted)
        }
        .accessibilityHidden(true)
    }

    private func row(_ a: SkillAttr, now v: Int, then t: Int, base: Int, trained: Bool) -> some View {
        let tint = labSkillColor(a.tint)
        let gain = trained ? v - t : 0
        return NavigationLink(value: SkillRoute.attribute(a.key)) {
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 8) {
                    Image(systemName: a.icon).font(.system(size: 12, weight: .bold)).foregroundStyle(tint).frame(width: 18)
                    Text(a.name).font(F.round(15, .semibold)).foregroundStyle(C.creme)
                    Image(systemName: "chevron.right").font(.system(size: 10, weight: .heavy)).foregroundStyle(C.muted)
                    Spacer()
                    if gain > 0 { Text("+\(gain)").font(F.round(12, .bold)).foregroundStyle(labSkillColor("Stretching")) }
                    Text("\(v)").font(.system(size: 17, weight: .bold)).foregroundStyle(trained ? C.creme : C.creme2).monospacedDigit()
                }
                SkillBar(then: trained ? t : v, now: v, color: tint)
                if v <= base {
                    Text(a.hint).font(F.round(12, .medium)).foregroundStyle(C.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(tr(a.name)): \(v)\(gain > 0 ? String(localized: ", up \(gain) in 4 weeks") : "")")
        .accessibilityHint("Shows what built it")
    }

    @ViewBuilder private func footer(_ now: SkillSnapshot, _ then: SkillSnapshot) -> some View {
        let g = now.overall - then.overall
        HStack(alignment: .firstTextBaseline) {
            Text("Overall").font(F.round(13, .semibold)).foregroundStyle(C.muted)
            Text("\(now.overall)").font(.system(size: 17, weight: .bold)).foregroundStyle(now.trained ? C.creme : C.creme2)
            Spacer()
            if !now.trained {
                Text("Your starting level").font(F.round(12, .medium)).foregroundStyle(C.muted)
            } else if g > 0 {
                Text(then.trained ? "+\(g) in 4 weeks" : "+\(g) since you started")
                    .font(F.round(12, .bold)).foregroundStyle(labSkillColor("Stretching"))
            } else {
                Text("Train this week to grow it").font(F.round(12, .medium)).foregroundStyle(C.muted)
            }
        }
        if now.trained {
            Text(SkillMapCard.steady(now))
                .font(F.round(12, .medium)).foregroundStyle(C.muted)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    /// "12 days trained in 4 of the last 5 weeks. Steady weeks make every set count more."
    static func steady(_ s: SkillSnapshot) -> String {
        let days = String(localized: "\(s.activeDays) days trained")
        let weeks = String(localized: "in \(s.activeWeeks) of \(s.spanWeeks) weeks")
        let pct = Int(((s.consistency - 1) * 100).rounded())
        let tail = pct > 0 ? String(localized: "Your steady training makes every set count \(pct)% more.")
            : "Train every week and each set counts for more."
        return "\(days) \(weeks). \(tail)"
    }
}

/// A rating bar on the skill map's 10...90 scale, with a small mark where it stood before.
struct SkillBar: View {
    let then: Int
    let now: Int
    var color: Color = C.brand

    var body: some View {
        GeometryReader { g in
            let w = g.size.width
            let f1 = Self.frac(now), f0 = Self.frac(then)
            ZStack(alignment: .leading) {
                Capsule().fill(C.char700)
                Capsule().fill(color).frame(width: max(8, w * f1))
                    .shadow(color: color.opacity(0.7), radius: 5)
                if then < now {
                    Capsule().fill(C.char900.opacity(0.85)).frame(width: 2, height: 10)
                        .offset(x: max(0, w * f0 - 1))
                }
            }
        }
        .frame(height: 10)
        .accessibilityHidden(true)
    }

    static func frac(_ v: Int) -> CGFloat { CGFloat(min(1, max(0, (Double(v) - SkillMap.low) / (SkillMap.cap - SkillMap.low)))) }
}

/// N ratings on a web: a dashed outline for before (4 weeks ago, or the start), a filled shape for now.
/// Each name opens that attribute (SkillRoute) when `link` is on.
struct SkillRadar: View {
    let keys: [String]
    let labels: [String: String]
    let now: [String: Int]
    var then: [String: Int]? = nil
    /// The rating at the centre and at the edge.
    var lo = 10.0
    var hi = 90.0
    /// Before any training: a fainter shape.
    var dim = false
    var link = true

    var body: some View {
        GeometryReader { g in
            let c = CGPoint(x: g.size.width / 2, y: g.size.height / 2)
            let r = min(g.size.width, g.size.height) / 2 - 40
            let n = keys.count
            ZStack {
                ForEach([0.25, 0.5, 0.75, 1.0], id: \.self) { f in
                    polygon(c, r * f, [Double](repeating: 1, count: n)).stroke(C.line, lineWidth: 1)
                }
                Path { p in
                    for i in keys.indices { p.move(to: c); p.addLine(to: point(c, r, i, 1)) }
                }
                .stroke(C.line, lineWidth: 1)
                if let then {
                    polygon(c, r, keys.map { level(then[$0] ?? 0) })
                        .stroke(C.creme2.opacity(0.6), style: StrokeStyle(lineWidth: 1.5, dash: [4, 4]))
                }
                polygon(c, r, keys.map { level(now[$0] ?? 0) })
                    .fill(C.brand.opacity(dim ? 0.12 : 0.22))
                polygon(c, r, keys.map { level(now[$0] ?? 0) })
                    .stroke(dim ? C.brand.opacity(0.6) : C.brand, lineWidth: 2)
                    .shadow(color: C.brand.opacity(dim ? 0.3 : 0.8), radius: 6)
                ForEach(Array(keys.enumerated()), id: \.offset) { i, k in
                    Circle().fill(C.brandHi).frame(width: 6, height: 6)
                        .position(point(c, r, i, level(now[k] ?? 0)))
                    label(k)
                        .position(point(c, r + 22, i, 1))
                }
            }
        }
    }

    @ViewBuilder private func label(_ k: String) -> some View {
        let v = now[k] ?? 0
        let up = then.map { v - ($0[k] ?? v) } ?? 0
        let face = VStack(spacing: 1) {
            Text(labels[k] ?? k).font(F.round(10, .bold)).kerning(1).foregroundStyle(C.muted)
            HStack(alignment: .firstTextBaseline, spacing: 2) {
                Text("\(v)").font(.system(size: 15, weight: .bold)).foregroundStyle(dim ? C.creme2 : C.creme)
                if up > 0 {
                    Text("+\(up)").font(F.round(10, .bold)).foregroundStyle(labSkillColor("Stretching"))
                }
            }
        }
        .fixedSize()
        .padding(.horizontal, 6).padding(.vertical, 3)
        .contentShape(Rectangle())
        if link {
            NavigationLink(value: SkillRoute.attribute(k)) { face }
                .buttonStyle(.plain)
                .accessibilityLabel("\(tr(SkillMap.attr(k).name)) \(v)\(up > 0 ? String(localized: ", up \(up)") : "")")
        } else {
            face
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("\(SkillMap.attr(k).name) \(v)")
        }
    }

    /// `lo` is the centre and `hi` the edge, with a little kept so a low rating still shows.
    private func level(_ v: Int) -> Double { 0.08 + 0.92 * min(1, max(0, (Double(v) - lo) / max(1, hi - lo))) }

    private func point(_ c: CGPoint, _ r: CGFloat, _ i: Int, _ f: Double) -> CGPoint {
        let a = -Double.pi / 2 + 2 * Double.pi * Double(i) / Double(max(1, keys.count))
        return CGPoint(x: c.x + CGFloat(cos(a)) * r * CGFloat(f), y: c.y + CGFloat(sin(a)) * r * CGFloat(f))
    }

    private func polygon(_ c: CGPoint, _ r: CGFloat, _ f: [Double]) -> Path {
        var p = Path()
        for i in f.indices {
            let pt = point(c, r, i, f[i])
            if i == 0 { p.move(to: pt) } else { p.addLine(to: pt) }
        }
        p.closeSubpath()
        return p
    }
}

/// One attribute: the rating, the last 8 weeks, what built it, and how to grow it.
struct SkillDetail: View {
    let key: String
    @Environment(AppStore.self) private var store

    var body: some View {
        let a = SkillMap.attr(key)
        let tint = labSkillColor(a.tint)
        let now = store.skillMap()
        let then = store.skillMap(at: addDays(Date(), -28))
        let v = now.rating(a.key)
        let history: [Int] = (0..<8).map { i in store.skillMap(at: addDays(Date(), -7 * (7 - i))).rating(a.key) }
        ScrollView {
            VStack(spacing: 16) {
                hero(a, tint: tint, v: v, base: now.base[a.key] ?? v, recent: v - then.rating(a.key), since: then.trained, trained: now.trained)
                if now.trained { historyPanel(history, tint: tint) }
                fedPanel(a, now, tint: tint)
                growPanel(a, now, v: v, tint: tint)
            }
            .padding(.horizontal, 16).padding(.top, 8).padding(.bottom, 30)
        }
        .page()
        .screenTitle(tr(a.name).uppercased())
    }

    private func hero(_ a: SkillAttr, tint: Color, v: Int, base: Int, recent: Int, since: Bool, trained: Bool) -> some View {
        VStack(spacing: 8) {
            Image(systemName: a.icon).font(.system(size: 22, weight: .bold)).foregroundStyle(tint)
                .frame(width: 54, height: 54)
                .background(Circle().fill(tint.opacity(0.16)))
            Disp("\(v)", size: 72, color: trained ? C.brand : C.creme2)
            if trained {
                HStack(spacing: 8) {
                    if since { pill(recent > 0 ? String(localized: "+\(recent) in 4 weeks") : String(localized: "Same as 4 weeks ago"), on: recent > 0) }
                    pill(String(localized: "+\(v - base) since you started"), on: v > base)
                }
            } else {
                Text("Your starting level. Train to build it.").font(F.round(15, .semibold)).foregroundStyle(C.muted)
                    .multilineTextAlignment(.center)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 6)
        .accessibilityElement(children: .combine)
    }

    private func pill(_ t: String, on: Bool) -> some View {
        Text(t).font(F.round(13, .bold))
            .foregroundStyle(on ? C.brandInk : C.creme2)
            .padding(.horizontal, 12).frame(height: 30)
            .background(Capsule().fill(on ? C.brand : C.char700))
    }

    private func historyBar(_ x: Int, ago: Int, lo: Double, hi: Double, tint: Color) -> some View {
        let now = ago == 0
        let height: CGFloat = CGFloat(14.0 + 70.0 * (Double(x) - lo) / (hi - lo))
        return VStack(spacing: 4) {
            Text("\(x)").font(F.round(11, .bold)).foregroundStyle(now ? C.creme : C.muted)
            RoundedRectangle(cornerRadius: 6, style: .continuous)
                .fill(now ? tint : tint.opacity(0.35))
                .frame(height: height)
            Text(now ? "Now" : "\(ago)w").font(F.round(10, .semibold)).foregroundStyle(C.muted)
        }
        .frame(maxWidth: .infinity)
    }

    private func historyPanel(_ h: [Int], tint: Color) -> some View {
        let lo = Double((h.min() ?? 0) - 3)
        let hi = max(Double(h.max() ?? 0), lo + 8)
        return LabPanel(padding: 16) {
            VStack(alignment: .leading, spacing: 12) {
                LabKicker("LAST 8 WEEKS")
                HStack(alignment: .bottom, spacing: 8) {
                    ForEach(Array(h.enumerated()), id: \.offset) { i, x in
                        historyBar(x, ago: h.count - 1 - i, lo: lo, hi: hi, tint: tint)
                    }
                }
                .frame(height: 130, alignment: .bottom)
                Text("Weeks ago. Each bar is your rating at the end of that week.")
                    .font(F.round(12, .medium)).foregroundStyle(C.muted)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Last 8 weeks: " + h.map(String.init).joined(separator: ", "))
    }

    private func fedPanel(_ a: SkillAttr, _ s: SkillSnapshot, tint: Color) -> some View {
        let fed = s.fed[a.key] ?? [:]
        let sources = SkillSource.all.filter { (fed[$0.id] ?? 0) >= 0.5 }
        let top = (s.drills[a.key] ?? [:]).sorted { $0.value > $1.value }.prefix(3)
        return LabPanel(padding: 16) {
            VStack(alignment: .leading, spacing: 12) {
                LabKicker("WHAT BUILT IT")
                if sources.isEmpty {
                    Text(s.trained ? "Nothing for \(lower(tr(a.name))) yet. Your training so far went into other skills."
                                   : "Nothing yet. This is where everyone starts.")
                        .font(F.round(14, .medium)).foregroundStyle(C.creme2)
                        .fixedSize(horizontal: false, vertical: true)
                } else {
                    ForEach(sources) { src in
                        line(src.icon, src.name, detail(src.id, a.key, s), "+\(Int((fed[src.id] ?? 0).rounded()))", tint)
                    }
                    line("calendar", "Steady training", SkillMapCard.steady(s), nil, C.gold)
                }
                if !top.isEmpty {
                    Rectangle().fill(C.line).frame(height: 1)
                    Text("Top drills").font(F.round(13, .semibold)).foregroundStyle(C.muted)
                    ForEach(Array(top), id: \.key) { item in
                        NavigationLink(value: Library.shared.drill(item.key)) {
                            line("soccerball", Library.shared.drill(item.key).name, String(localized: "\(item.value) sets"), nil, tint, chevron: true)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    private func detail(_ src: String, _ k: String, _ s: SkillSnapshot) -> String {
        switch src {
        case "sets": let n = s.sets[k] ?? 0; return String(localized: "\(n) sets ticked")
        case "sessions": return String(localized: "About \(Int((s.minutes[k] ?? 0).rounded())) min from your sessions")
        case "runs": return String(localized: "\(String(format: "%.1f", s.km)) km run")
        case "film": return String(localized: "\(s.reviews) reviews")
        case "fixes": return "Drills from your film reviews"
        default: return ""
        }
    }

    private func growPanel(_ a: SkillAttr, _ s: SkillSnapshot, v: Int, tint: Color) -> some View {
        let picks = suggestions(a.key, v: v, done: s.drills[a.key] ?? [:])
        return LabPanel(padding: 16) {
            VStack(alignment: .leading, spacing: 12) {
                LabKicker("HOW TO GROW IT")
                Text(a.hint).font(F.round(15, .semibold)).foregroundStyle(C.creme)
                    .fixedSize(horizontal: false, vertical: true)
                Text("Train a little most weeks. Steady weeks count more than one big day, and each point gets harder to earn as you get better.")
                    .font(F.round(13, .medium)).foregroundStyle(C.muted)
                    .fixedSize(horizontal: false, vertical: true)
                if !picks.isEmpty {
                    Text("Try these").font(F.round(13, .semibold)).foregroundStyle(C.muted).padding(.top, 2)
                    ForEach(picks) { d in
                        NavigationLink(value: d) {
                            line("plus.circle.fill", d.name, "\(tr(d.skill)) · \(d.levelName) · " + String(localized: "\(d.min) min"), nil, tint, chevron: true)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    /// Drills that train this attribute, that the player can do with their gear and people, near their level.
    private func suggestions(_ k: String, v: Int, done: [String: Int]) -> [Drill] {
        let a = store.answers
        let fits = Library.shared.drills.filter { (SkillMap.fromCategory[$0.skill]?[k] ?? 0) >= 0.5 && Recommend.canDo($0, a) }
        let fresh = fits.filter { done[$0.id] == nil }
        let target = min(5, max(1, 1 + (Double(v) - 20) / 15))
        let pool = fresh.isEmpty ? fits : fresh
        return Array(pool.sorted { abs(Double($0.level) - target) < abs(Double($1.level) - target) }.prefix(3))
    }

    private func line(_ icon: String, _ title: String, _ sub: String, _ value: String?, _ tint: Color, chevron: Bool = false) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon).font(.system(size: 14, weight: .bold)).foregroundStyle(tint)
                .frame(width: 36, height: 36)
                .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(tint.opacity(0.16)))
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(F.round(15, .semibold)).foregroundStyle(C.creme).lineLimit(1)
                if !sub.isEmpty {
                    Text(sub).font(F.round(12, .medium)).foregroundStyle(C.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 8)
            if let value { Text(value).font(F.round(15, .bold)).foregroundStyle(labSkillColor("Stretching")) }
            if chevron { Image(systemName: "chevron.right").font(.system(size: 11, weight: .heavy)).foregroundStyle(C.muted) }
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

// MARK: - career

/// Everything the player has done since they started, counted from the phone's own records.
struct CareerNumbers {
    let minutes: Int
    let days: Int
    let sessions: Int
    let sets: Int
    let bestStreak: Int
    let km: Double
    let runs: Int
    let reviews: Int
    let foodDays: Int
    let fixesCleared: Int

    @MainActor init(_ store: AppStore) {
        let lab = Lab.shared
        minutes = Int(store.trained.values.reduce(0, +).rounded())
        days = store.trained.values.filter { $0 >= 1 }.count
        sessions = store.completions.count
        sets = store.log.values.reduce(0) { $0 + $1.values.reduce(0, +) }
        bestStreak = max(store.air.best, store.air.days)
        km = lab.runs.reduce(0) { $0 + $1.km }
        runs = lab.runs.count
        reviews = lab.reviews.count
        foodDays = lab.fuel.values.filter { !$0.entries.isEmpty }.count
        // a review's drills that are no longer on the Fix List have been worked through
        let onList = Set(lab.fixList)
        fixesCleared = Set(lab.reviews.flatMap(\.drills)).subtracting(onList).count
    }
}

struct CareerCard: View {
    @Environment(AppStore.self) private var store

    var body: some View {
        let n = CareerNumbers(store)
        LabPanel(padding: 16) {
            VStack(alignment: .leading, spacing: 14) {
                HStack(spacing: 10) {
                    Image(systemName: "chart.line.uptrend.xyaxis").font(.system(size: 13, weight: .bold)).foregroundStyle(C.brand)
                    Text("CAREER").font(F.round(12, .bold)).kerning(1.6).foregroundStyle(C.brandHi)
                    Spacer()
                    Text("ALL TIME").font(F.round(11, .bold)).kerning(1.2).foregroundStyle(C.muted)
                }
                HStack(spacing: 0) {
                    stat("\(n.minutes)", "Minutes", "clock.fill", C.brandHi)
                    stat("\(n.days)", "Days trained", "calendar", labSkillColor("Stretching"))
                    stat("\(n.sets)", "Sets done", "checkmark.circle.fill", C.gold)
                }
                Rectangle().fill(C.line).frame(height: 1)
                HStack(spacing: 0) {
                    stat(String(format: "%.1f", n.km), "Km run", "figure.run", labSkillColor("Runs"))
                    stat("\(n.reviews)", "Film reviews", "video.fill", labSkillColor("Defending"))
                    stat("\(n.bestStreak)", "Best streak", "flame.fill", labSkillColor("Shooting"))
                }
            }
        }
    }

    private func stat(_ value: String, _ label: String, _ icon: String, _ tint: Color) -> some View {
        VStack(spacing: 5) {
            Image(systemName: icon).font(.system(size: 14, weight: .bold)).foregroundStyle(tint)
            Text(value).font(.system(size: 20, weight: .bold)).foregroundStyle(C.creme).lineLimit(1).minimumScaleFactor(0.6)
            Text(label).font(F.round(11, .semibold)).foregroundStyle(C.muted).lineLimit(1).minimumScaleFactor(0.8)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(label): \(value)")
    }
}

// MARK: - achievements

struct Achievement: Identifiable {
    let id: String
    let name: String
    let how: String
    let icon: String
    let tint: Color
    /// 0 to 1: how close the player is.
    let progress: Double
    var earned: Bool { progress >= 1 }

    @MainActor static func all(_ store: AppStore) -> [Achievement] {
        let n = CareerNumbers(store)
        func p(_ have: Double, _ need: Double) -> Double { min(1, max(0, have / need)) }
        return [
            Achievement(id: "first", name: "First touch", how: "Train for the first time", icon: "soccerball", tint: C.brandHi, progress: p(Double(n.days), 1)),
            Achievement(id: "week", name: "Full week", how: "Train on 7 different days", icon: "calendar", tint: labSkillColor("Stretching"), progress: p(Double(n.days), 7)),
            Achievement(id: "streak7", name: "On fire", how: "Reach a 7 day streak", icon: "flame.fill", tint: labSkillColor("Shooting"), progress: p(Double(n.bestStreak), 7)),
            Achievement(id: "hour", name: "Hour up", how: "Train for 60 minutes in total", icon: "clock.fill", tint: C.gold, progress: p(Double(n.minutes), 60)),
            Achievement(id: "ten", name: "Ten hours", how: "Train for 600 minutes in total", icon: "hourglass", tint: C.gold, progress: p(Double(n.minutes), 600)),
            Achievement(id: "sets", name: "Century", how: "Finish 100 sets", icon: "checkmark.seal.fill", tint: C.brandHi, progress: p(Double(n.sets), 100)),
            Achievement(id: "run", name: "First run", how: "Record a run with GPS", icon: "figure.run", tint: labSkillColor("Runs"), progress: p(Double(n.runs), 1)),
            Achievement(id: "10k", name: "Ten kilometres", how: "Run 10 km in total", icon: "map.fill", tint: labSkillColor("Runs"), progress: p(n.km, 10)),
            Achievement(id: "film", name: "Student of the game", how: "Review your first clip", icon: "video.fill", tint: labSkillColor("Defending"), progress: p(Double(n.reviews), 1)),
            Achievement(id: "fix", name: "Fixed it", how: "Clear 3 drills from your Fix List", icon: "wrench.and.screwdriver.fill", tint: labSkillColor("Defending"), progress: p(Double(n.fixesCleared), 3)),
            Achievement(id: "fuel", name: "Well fuelled", how: "Log food on 5 days", icon: "fork.knife", tint: labSkillColor("Passing"), progress: p(Double(n.foodDays), 5)),
            Achievement(id: "rating", name: "Levelled up", how: "Grow your skill map by 10 points", icon: "arrow.up.right", tint: C.brand, progress: p(Double(store.skillMap().totalGain), 10)),
        ]
    }
}

struct AchievementsCard: View {
    @Environment(AppStore.self) private var store
    @State private var showAll = false

    var body: some View {
        let all = Achievement.all(store)
        let earned = all.filter(\.earned).count
        // earned first, then the closest ones
        let sorted = all.sorted { ($0.earned ? 2 : $0.progress) > ($1.earned ? 2 : $1.progress) }
        let shown = showAll ? sorted : Array(sorted.prefix(4))
        LabPanel(padding: 16) {
            VStack(alignment: .leading, spacing: 14) {
                HStack(spacing: 10) {
                    Image(systemName: "trophy.fill").font(.system(size: 13, weight: .bold)).foregroundStyle(C.gold)
                    Text("ACHIEVEMENTS").font(F.round(12, .bold)).kerning(1.6).foregroundStyle(C.brandHi)
                    Spacer()
                    Text("\(earned) OF \(all.count)").font(F.round(11, .bold)).kerning(1.2).foregroundStyle(C.muted)
                }
                VStack(spacing: 10) {
                    ForEach(shown) { a in row(a) }
                }
                Button { withAnimation(.snappy) { showAll.toggle() } } label: {
                    HStack(spacing: 6) {
                        Text(showAll ? "Show fewer" : "Show all \(all.count)")
                        Image(systemName: showAll ? "chevron.up" : "chevron.down").font(.system(size: 11, weight: .bold))
                    }
                    .font(F.round(14, .semibold)).foregroundStyle(C.brandHi)
                    .frame(maxWidth: .infinity).frame(minHeight: 44)
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func row(_ a: Achievement) -> some View {
        HStack(spacing: 12) {
            Image(systemName: a.icon).font(.system(size: 16, weight: .bold))
                .foregroundStyle(a.earned ? a.tint : C.muted)
                .frame(width: 42, height: 42)
                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill((a.earned ? a.tint : C.muted).opacity(0.16)))
                .shadow(color: a.earned ? a.tint.opacity(0.5) : .clear, radius: 8)
            VStack(alignment: .leading, spacing: 4) {
                Text(a.name).font(F.round(15, .semibold)).foregroundStyle(a.earned ? C.creme : C.creme2)
                Text(a.how).font(F.round(12, .medium)).foregroundStyle(C.muted)
                if !a.earned { LabBar(value: a.progress, goal: 1, color: a.tint).padding(.top, 2) }
            }
            Spacer(minLength: 0)
            if a.earned {
                Image(systemName: "checkmark.circle.fill").font(.system(size: 20, weight: .bold)).foregroundStyle(a.tint)
            } else {
                Text("\(Int((a.progress * 100).rounded()))%").font(F.round(12, .bold)).foregroundStyle(C.muted)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spoken(a))
    }

    /// "Century. Finish 100 sets. 40 percent", in the app's language. Split out so the compiler can type-check it.
    private func spoken(_ a: Achievement) -> String {
        let pct: Int = Int((a.progress * 100).rounded())
        let state: String = a.earned ? String(localized: "Earned") : String(localized: "\(pct) percent")
        return tr(a.name) + ". " + tr(a.how) + ". " + state
    }
}
