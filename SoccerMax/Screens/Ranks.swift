// RANKS + GLOBAL LEADERBOARD (2026-11-15). Your rank is the level badge you already earn (Bronze I ... Diamond V,
// Data/Stats.swift), now fed by everything you do in the app (Lab.bonusXP). Signed-in players also appear on one
// global leaderboard: the phone sends its XP total to public.xp_sync (supabase/2026-11-15-ai-and-ranks.sql), which
// caps how fast it can rise, and reads the table back with public.leaderboard. Shown name = first name + initial;
// a player can hide from the table and still see their own place.
import SwiftUI

@MainActor @Observable
final class Ranks {
    static let shared = Ranks()

    struct Row: Decodable, Identifiable, Hashable {
        let place: Int
        let name: String
        let pos: String?
        let xp: Int
        let me: Bool
        /// For challenging them to a battle (Battles.swift). Nil: me, or they can't be challenged.
        let tag: String?
        var id: String { "\(place)-\(name)-\(xp)-\(me)" }
    }

    /// My place among everyone, and how many players there are (once synced).
    private(set) var rank: Int?
    private(set) var total: Int?
    private(set) var hidden = false
    private(set) var board: [Row] = []
    private(set) var loading = false
    private var lastSync = Date.distantPast

    /// "Top 5%" from rank and total.
    var topPercent: Int? {
        guard let rank, let total, total > 0 else { return nil }
        return max(1, Int((Double(rank) / Double(total) * 100).rounded(.up)))
    }

    /// Send my XP and get my place. At most once a minute unless `force`.
    func sync(_ store: AppStore, force: Bool = false, hide: Bool? = nil) async {
        guard Team.shared.signedIn, force || hide != nil || Date().timeIntervalSince(lastSync) > 60 else { return }
        lastSync = Date()
        let a = store.answers
        var args: [String: Any] = ["p_xp": store.xp, "p_name": "\(a.first) \(a.last)", "p_position": a.position]
        if let hide { args["p_hidden"] = hide }
        struct Reply: Decodable { let rank: Int; let total: Int; let xp: Int; let hidden: Bool }
        if let r: Reply = try? await Team.shared.api.rpc("xp_sync", args) {
            rank = r.rank
            total = r.total
            hidden = r.hidden
        }
    }

    /// TODAY / WEEK / TOTAL (2026-12-03): XP gained today, since Monday (UTC), or ever.
    enum Scope: String, CaseIterable, Identifiable {
        case today, week, total
        var id: String { rawValue }
        var tab: String { rawValue.uppercased() }
        var subtitle: String { ["today": "XP today", "week": "XP this week", "total": "Total XP"][rawValue]! }
    }
    /// Each period's table once loaded: the top 50 plus my own row wherever I am.
    private(set) var boards: [Scope: [Row]] = [:]

    func loadBoard(_ store: AppStore) async { await load(store, scope: .total, force: true) }

    func load(_ store: AppStore, scope: Scope, force: Bool = false) async {
        guard Team.shared.signedIn else { return }
        loading = true
        defer { loading = false }
        await sync(store, force: force)
        // public.leaderboard_battle (supabase/2026-12-31-battles.sql) says who can be challenged; the older tables if it
        // isn't there yet (supabase/2026-12-03-leaderboard-periods.sql)
        if let rows: [Row] = try? await Team.shared.api.rpc("leaderboard_battle", ["p_scope": scope.rawValue, "p_limit": 50]) {
            boards[scope] = rows
            if scope == .total { board = rows }
        } else if let rows: [Row] = try? await Team.shared.api.rpc("leaderboard_period", ["p_scope": scope.rawValue, "p_limit": 50]) {
            boards[scope] = rows
            if scope == .total { board = rows }
        } else if scope == .total, let rows: [Row] = try? await Team.shared.api.rpc("leaderboard", ["p_limit": 50]) {
            boards[.total] = rows
            board = rows
        }
    }

    func setHidden(_ yes: Bool, store: AppStore) async {
        await sync(store, hide: yes)
        boards = [:]
        await loadBoard(store)
    }
}

// MARK: - Home: your rank

struct HomeRankCard: View {
    @Environment(AppStore.self) private var store
    // test builds: `-route tab:home:levels` opens the tier list
    @State private var open = DebugRoute.parts.contains("levels")
    var body: some View {
        let l = store.level
        let next = LevelBadge.of(l.lv + 1)
        Button { open = true } label: { HStack(spacing: 14) {
            BadgePatch(badge: l.badge, earned: true, size: 58, fresh: false)
            VStack(alignment: .leading, spacing: 6) {
                HStack(alignment: .firstTextBaseline) {
                    Text("RANK").font(F.round(11, .heavy)).kerning(1.2).foregroundStyle(C.muted)
                    Spacer()
                    Text("Level \(l.lv)").font(F.round(12, .bold)).foregroundStyle(C.muted)
                }
                Text(l.badge.name).font(F.round(19, .heavy))
                    .foregroundStyle(l.badge.rarity == .common ? C.creme : l.badge.rarity.tint)
                XPBar(progress: l.progress, height: 7)
                Text(next.lv == l.badge.lv ? "\(l.need - l.into) XP to level \(l.lv + 1)" : "\(l.need - l.into) XP to \(next.name)")
                    .font(F.round(12, .semibold)).foregroundStyle(C.muted).monospacedDigit()
            }
            Image(systemName: "chevron.right").font(.system(size: 13, weight: .heavy)).foregroundStyle(C.muted)
        }
        .padding(14)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityHint("Shows every rank")
        .sheet(isPresented: $open) { LevelsSheet() }
    }
}

// MARK: - Home: the global leaderboard card

struct GlobalBoardCard: View {
    @Environment(AppStore.self) private var store
    @State private var ranks = Ranks.shared
    @State private var team = Team.shared
    // test builds: `-route tab:home:board` opens the full table
    @State private var open = DebugRoute.parts.contains("board")

    var body: some View {
        Button { open = true } label: {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 12) {
                    Image(systemName: "trophy.fill").font(.system(size: 20, weight: .bold)).foregroundStyle(C.gold)
                        .frame(width: 44, height: 44).background(Circle().fill(C.gold.opacity(0.16)))
                    VStack(alignment: .leading, spacing: 2) {
                        Text("GLOBAL LEADERBOARD").font(F.round(11, .heavy)).kerning(1.2).foregroundStyle(C.muted)
                        if !team.signedIn {
                            Text("Sign in to get ranked").font(F.round(17, .bold)).foregroundStyle(C.creme)
                        } else if let r = ranks.rank {
                            HStack(alignment: .firstTextBaseline, spacing: 8) {
                                Text("#\(r)").font(F.round(26, .heavy)).foregroundStyle(C.creme).monospacedDigit()
                                if let p = ranks.topPercent {
                                    Text("Top \(p)%").font(F.round(12, .heavy)).foregroundStyle(C.brandInk)
                                        .padding(.horizontal, 8).padding(.vertical, 3).background(Capsule().fill(C.brandHi))
                                }
                            }
                        } else {
                            Text("See where you stand").font(F.round(17, .bold)).foregroundStyle(C.creme)
                        }
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.right").font(.system(size: 13, weight: .heavy)).foregroundStyle(C.muted)
                }
                if !ranks.board.isEmpty {
                    HStack(spacing: 8) {
                        ForEach(ranks.board.prefix(3)) { r in
                            HStack(spacing: 6) {
                                Text("\(r.place)").font(F.round(12, .heavy)).foregroundStyle(r.place == 1 ? C.gold : C.muted)
                                VStack(alignment: .leading, spacing: 0) {
                                    Text(r.name).font(F.round(13, .bold)).foregroundStyle(C.creme).lineLimit(1)
                                    Text("\(r.xp.formatted()) XP").font(F.round(11, .semibold)).foregroundStyle(C.muted).lineLimit(1)
                                }
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(8)
                            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(C.char850))
                        }
                    }
                }
            }
            .padding(14)
            .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
        }
        .buttonStyle(.plain)
        .task(id: team.signedIn) { await ranks.loadBoard(store) }
        .sheet(isPresented: $open) { LeaderboardView() }
    }
}

// MARK: - the full table (2026-12-03 redesign: a podium for the top three, TODAY / WEEK / TOTAL, a pinned "your standing" bar)

/// 1,234 -> "1.2k", 48,100 -> "48.1k", 312 -> "312"
func compactXP(_ n: Int) -> String {
    guard n >= 1000 else { return "\(n)" }
    let k = Double(n) / 1000
    if k >= 100 { return "\(Int(k))k" }
    let s = String(format: "%.1f", k)
    return (s.hasSuffix(".0") ? String(s.dropLast(2)) : s) + "k"
}

/// A round avatar with the first letter, in a colour picked from the name (the same name always gets the same colour).
struct InitialDot: View {
    let name: String
    var size: CGFloat = 44
    var ring: Color? = nil

    private static let fills: [Color] = [Color(hex: 0x1F3A5F), Color(hex: 0x4A2A55), Color(hex: 0x2F4A3A), Color(hex: 0x5A3A22),
                                         Color(hex: 0x23465A), Color(hex: 0x4D4A1F), Color(hex: 0x3A2F5F), Color(hex: 0x5A2A35)]
    private var fill: Color {
        let n = name.unicodeScalars.reduce(0) { ($0 &* 31 &+ Int($1.value)) & 0xFFFF }
        return Self.fills[n % Self.fills.count]
    }

    var body: some View {
        ZStack {
            Circle().fill(fill)
            Circle().inset(by: size * 0.08).stroke(.white.opacity(0.18), lineWidth: max(1, size * 0.02))
            Text(String(name.trimmingCharacters(in: .whitespaces).prefix(1)).uppercased())
                .font(F.round(size * 0.42, .heavy)).foregroundStyle(.white)
        }
        .frame(width: size, height: size)
        .padding(ring == nil ? 0 : size * 0.07)
        .background {
            if let ring { Circle().stroke(ring, lineWidth: max(2.5, size * 0.07)) }
        }
        .accessibilityHidden(true)
    }
}

struct LeaderboardView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var ranks = Ranks.shared
    @State private var team = Team.shared
    // test builds: `-route tab:home:board:today` / `:week` open that tab
    @State private var scope: Ranks.Scope = DebugRoute.parts.contains("today") ? .today : DebugRoute.parts.contains("week") ? .week : .total

    /// The player I tapped to challenge, and what came of it (Battles.swift).
    @State private var asking: Ranks.Row?
    @State private var sent = false
    @State private var refused = false

    private static let silver = Color(hex: 0xC9CFD5)
    private static let bronze = Color(hex: 0xD98B4E)

    private var rows: [Ranks.Row] { ranks.boards[scope] ?? (scope == .total ? ranks.board : []) }
    private var mine: Ranks.Row? { rows.first { $0.me } }

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                header
                    .padding(.top, 18)
                if !team.signedIn {
                    signIn.padding(.top, 30)
                } else {
                    picker.padding(.top, 20)
                    if rows.isEmpty {
                        if ranks.loading {
                            ProgressView().tint(C.brandHi).frame(maxWidth: .infinity).padding(.top, 60)
                        } else {
                            Text(scope == .total ? "No one on the table yet." : scope == .today ? "No XP earned today yet. Train to take the top spot." : "No XP earned this week yet. Train to take the top spot.")
                                .font(F.round(15, .semibold)).foregroundStyle(C.muted).multilineTextAlignment(.center)
                                .padding(.top, 60).padding(.horizontal, 20)
                        }
                    } else {
                        podium.padding(.top, 26)
                        divider.padding(.top, 22)
                        VStack(spacing: 10) {
                            ForEach(rows.filter { r in !top3.contains { $0.id == r.id } }) { r in challengeable(r, row(r)) }
                        }
                        .padding(.top, 14)
                    }
                    showMe.padding(.top, 22)
                    Text("Earn XP by training drills with the timer, finishing sessions, reviewing film, running and logging food. Today starts again every night, and the week every Monday.")
                        .font(F.round(12, .semibold)).foregroundStyle(C.muted).multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 12)
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 30)
        }
        .scrollIndicators(.hidden)
        .safeAreaInset(edge: .bottom) {
            if team.signedIn, let m = mine, !ranks.hidden { standing(m).padding(.horizontal, 16).padding(.bottom, 6) }
        }
        .background(C.char900.ignoresSafeArea())
        .presentationDetents([.large])
        .presentationBackground(C.char900)
        .task(id: scope) { await ranks.load(store, scope: scope, force: ranks.boards[scope] == nil) }
        .confirmationDialog(asking.map { String(localized: "Challenge \($0.name)") } ?? "", isPresented: Binding(get: { asking != nil }, set: { if !$0 { asking = nil } }),
                            titleVisibility: .visible, presenting: asking) { r in
            Button("Send challenge") {
                guard let tag = r.tag else { return }
                Task { if await Battles.shared.challenge(tag, store: store) { sent = true } else { refused = true } }
            }
            Button("Cancel", role: .cancel) {}
        } message: { _ in Text("Whoever gains the most XP in 7 days wins. They have 48 hours to accept.") }
        .alert("Challenge sent", isPresented: $sent) { Button("OK") {} } message: {
            Text("The battle starts when they accept. You can follow it on Home.")
        }
        .alert("Couldn't send the challenge", isPresented: $refused) { Button("OK") {} } message: {
            Text(Battles.shared.error ?? "Something went wrong. Try again.")
        }
    }

    /// Tapping a player who can be challenged asks first.
    @ViewBuilder private func challengeable(_ r: Ranks.Row?, _ content: some View) -> some View {
        if let r, r.tag != nil {
            Button { asking = r } label: { content }
                .buttonStyle(.plain)
                .accessibilityHint("Challenge to a 1v1 battle")
        } else {
            content
        }
    }

    private var top3: [Ranks.Row] { Array(rows.prefix(3)).filter { $0.place <= 3 } }

    // MARK: header

    private var header: some View {
        HStack(spacing: 14) {
            Button { dismiss() } label: {
                Image(systemName: "chevron.left").font(.system(size: 18, weight: .heavy)).foregroundStyle(C.creme)
                    .frame(width: 50, height: 50)
                    .background(Circle().fill(C.char800).overlay(Circle().stroke(C.line, lineWidth: 1)))
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Close")
            VStack(alignment: .leading, spacing: 2) {
                Text("Leaderboard").font(F.round(30, .heavy)).foregroundStyle(C.creme).lineLimit(1).minimumScaleFactor(0.7)
                Text(scope.subtitle.uppercased()).font(F.round(12, .heavy)).kerning(1.4).foregroundStyle(C.muted)
            }
            Spacer(minLength: 0)
            if team.signedIn, let p = mine?.place ?? (scope == .total ? ranks.rank : nil) {
                VStack(spacing: 0) {
                    Text("#\(p)").font(F.round(p >= 1000 ? 13 : 16, .heavy)).foregroundStyle(C.creme).lineLimit(1).minimumScaleFactor(0.6)
                    Text("YOU").font(F.round(9, .heavy)).kerning(1).foregroundStyle(C.brandHi)
                }
                .frame(width: 58, height: 58)
                .background(Circle().fill(C.char800))
                .overlay(Circle().stroke(C.brand, lineWidth: 3))
                .shadow(color: C.brand.opacity(0.45), radius: 8)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("You are number \(p)")
            }
        }
    }

    private var picker: some View {
        HStack(spacing: 4) {
            ForEach(Ranks.Scope.allCases) { s in
                Button {
                    guard scope != s else { return }
                    withAnimation(.snappy) { scope = s }
                    Haptics.play(.stud)
                } label: {
                    Text(s.tab).font(F.round(14, .heavy)).kerning(2)
                        .foregroundStyle(scope == s ? Color.white : C.muted)
                        .frame(maxWidth: .infinity).frame(height: 46)
                        .background {
                            if scope == s { Capsule().fill(C.brand).shadow(color: C.brand.opacity(0.4), radius: 8, y: 2) }
                        }
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(scope == s ? .isSelected : [])
            }
        }
        .padding(5)
        .background(Capsule().fill(C.char800).overlay(Capsule().stroke(C.line, lineWidth: 1)))
    }

    // MARK: podium (2nd · 1st · 3rd)

    private var podium: some View {
        HStack(alignment: .bottom, spacing: 10) {
            challengeable(top3[safe: 1], spot(1))
            challengeable(top3[safe: 0], spot(0))
            challengeable(top3[safe: 2], spot(2))
        }
        .background(alignment: .top) {
            Ellipse()
                .fill(RadialGradient(colors: [C.brand.opacity(0.28), .clear], center: .center, startRadius: 4, endRadius: 170))
                .frame(height: 260).offset(y: 40)
                .allowsHitTesting(false)
        }
    }

    @ViewBuilder private func spot(_ i: Int) -> some View {
        let r = top3[safe: i]
        let ring = [C.brand, Self.silver, Self.bronze][i]
        let pic: CGFloat = i == 0 ? 76 : 58
        let block: CGFloat = [126, 90, 74][i]
        VStack(spacing: 6) {
            if i == 0 {
                Image(systemName: "crown.fill").font(.system(size: 30, weight: .bold)).foregroundStyle(C.brand)
                    .shadow(color: C.brand.opacity(0.6), radius: 8)
            } else {
                Image(systemName: "medal.fill").font(.system(size: 20, weight: .bold)).foregroundStyle(ring)
            }
            if let r {
                InitialDot(name: r.name, size: pic, ring: ring)
                    .shadow(color: i == 0 ? C.brand.opacity(0.55) : .clear, radius: 14)
                Text(r.me ? "You" : firstName(r.name)).font(F.round(i == 0 ? 18 : 16, .heavy)).foregroundStyle(C.creme2)
                    .lineLimit(1).minimumScaleFactor(0.7)
                HStack(alignment: .firstTextBaseline, spacing: 3) {
                    Text(compactXP(r.xp)).font(F.round(i == 0 ? 30 : 22, .heavy))
                        .foregroundStyle(i == 0 ? C.brandHi : i == 2 ? Self.bronze : C.creme)
                        .lineLimit(1).minimumScaleFactor(0.6)
                    Text("XP").font(F.round(11, .heavy)).foregroundStyle(i == 0 ? C.brandHi : i == 2 ? Self.bronze : C.muted)
                }
            } else {
                Circle().stroke(C.line, style: StrokeStyle(lineWidth: 2, dash: [5, 5])).frame(width: pic, height: pic)
                Text("Open spot").font(F.round(14, .bold)).foregroundStyle(C.muted)
                Text(" ").font(F.round(22, .heavy))
            }
            podiumBlock(i, height: block)
                .padding(.top, 4)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(r.map { "Place \(i + 1): \($0.me ? "you" : $0.name), \($0.xp) XP" } ?? "Place \(i + 1): open")
    }

    private func podiumBlock(_ i: Int, height: CGFloat) -> some View {
        let faces: [[Color]] = [[C.brandHi, C.brand, C.brandMid],
                                [Color(hex: 0xF1F3F5), Color(hex: 0xC9CFD5), Color(hex: 0x8E969F)],
                                [Color(hex: 0xF2B482), Color(hex: 0xD98B4E), Color(hex: 0x9A5A2A)]]
        return RoundedRectangle(cornerRadius: 22, style: .continuous)
            .fill(LinearGradient(colors: faces[i], startPoint: .top, endPoint: .bottom))
            .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous)
                .fill(LinearGradient(colors: [.white.opacity(0.35), .clear], startPoint: .top, endPoint: .center)))
            .overlay(
                Text("\(i + 1)").font(F.round(i == 0 ? 60 : 50, .heavy)).foregroundStyle(.white)
                    .shadow(color: .black.opacity(0.25), radius: 0, y: 3)
            )
            .frame(height: height)
            .shadow(color: (i == 0 ? C.brand : .black).opacity(i == 0 ? 0.45 : 0.3), radius: 14, y: 6)
    }

    private var divider: some View {
        HStack(spacing: 12) {
            Rectangle().fill(C.line).frame(height: 1)
            Text("RANKINGS").font(F.round(13, .heavy)).kerning(4).foregroundStyle(C.muted).fixedSize()
            Rectangle().fill(C.line).frame(height: 1)
        }
    }

    // MARK: rows

    private func row(_ r: Ranks.Row) -> some View {
        HStack(spacing: 14) {
            Text("\(r.place)").font(F.round(r.place >= 100 ? 14 : 18, .heavy)).foregroundStyle(C.muted).monospacedDigit()
                .lineLimit(1).minimumScaleFactor(0.6)
                .frame(width: 44, height: 44)
                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(C.char700.opacity(0.7)))
            InitialDot(name: r.name, size: 50)
            VStack(alignment: .leading, spacing: 5) {
                Text(r.me ? String(localized: "\(r.name) (you)") : r.name).font(F.round(17, .heavy)).foregroundStyle(C.creme).lineLimit(1)
                if let p = r.pos, !p.isEmpty {
                    Text(Library.shared.positions[p] ?? p).font(F.round(12, .heavy)).foregroundStyle(C.creme2)
                        .padding(.horizontal, 10).padding(.vertical, 3)
                        .background(Capsule().fill(Color.white.opacity(0.08)))
                        .lineLimit(1)
                }
            }
            Spacer(minLength: 0)
            VStack(alignment: .trailing, spacing: 0) {
                Text(compactXP(r.xp)).font(F.round(20, .heavy)).foregroundStyle(C.creme).monospacedDigit()
                Text("XP").font(F.round(10, .heavy)).kerning(1.5).foregroundStyle(C.muted)
            }
            if r.tag != nil {
                Image(systemName: "flag.2.crossed.fill").font(.system(size: 13, weight: .bold)).foregroundStyle(C.brandHi)
                    .frame(width: 32, height: 32).background(Circle().fill(C.brand.opacity(0.18)))
            }
        }
        .padding(.vertical, 12).padding(.horizontal, 12)
        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(r.me ? C.brand.opacity(0.16) : C.char800)
            .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).stroke(r.me ? C.brand.opacity(0.6) : C.line, lineWidth: 1)))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Place \(r.place): \(r.me ? "you" : r.name), \(r.xp) XP")
    }

    // MARK: your standing (pinned)

    private func standing(_ m: Ranks.Row) -> some View {
        HStack(spacing: 14) {
            Text("#\(m.place)").font(F.round(m.place >= 1000 ? 22 : 28, .heavy)).foregroundStyle(.white)
                .lineLimit(1).minimumScaleFactor(0.6).fixedSize()
            Text(String(store.answers.firstName.prefix(1)).uppercased())
                .font(F.round(22, .heavy)).foregroundStyle(.white)
                .frame(width: 50, height: 50)
                .background(Circle().fill(C.brandHi.opacity(0.35)).overlay(Circle().stroke(.white.opacity(0.5), lineWidth: 1.5)))
            VStack(alignment: .leading, spacing: 2) {
                Text("YOUR STANDING").font(F.round(12, .heavy)).kerning(1.6).foregroundStyle(.white.opacity(0.85))
                Text(standingLine(m)).font(F.round(13, .semibold)).foregroundStyle(.white).lineLimit(2).minimumScaleFactor(0.85)
            }
            Spacer(minLength: 0)
            Text(compactXP(m.xp)).font(F.round(26, .heavy)).foregroundStyle(.white).monospacedDigit().fixedSize()
        }
        .padding(.horizontal, 18).padding(.vertical, 14)
        .background(RoundedRectangle(cornerRadius: 28, style: .continuous)
            .fill(LinearGradient(colors: [C.brandHi.opacity(0.9), C.brand, C.brandMid], startPoint: .topLeading, endPoint: .bottomTrailing)))
        .shadow(color: C.brand.opacity(0.45), radius: 16, y: 6)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Your standing: number \(m.place), \(m.xp) XP. \(standingLine(m))")
    }

    /// One plain line: how far to the player above, or that you're on top.
    private func standingLine(_ m: Ranks.Row) -> String {
        if m.place == 1 { return scope == .total ? "Top of the table. Keep training to stay there." : "You're top. Keep it going." }
        if let up = rows.last(where: { !$0.me && $0.xp > m.xp }) {
            return String(localized: "\(compactXP(up.xp - m.xp + 1)) XP to pass \(firstName(up.name)).")
        }
        return "One drill can move you up."
    }

    private func firstName(_ s: String) -> String { String(s.split(separator: " ").first ?? Substring(s)) }

    // MARK: sign in + hide

    private var signIn: some View {
        VStack(spacing: 12) {
            Image(systemName: "trophy.fill").font(.system(size: 40, weight: .bold)).foregroundStyle(C.brandHi)
            Text("Sign in to join the leaderboard.").font(F.round(16, .semibold)).foregroundStyle(C.creme2)
            AppleSignIn()
            if let e = team.error { Text(e).font(F.round(13, .semibold)).foregroundStyle(C.gold) }
        }
        .frame(maxWidth: .infinity)
    }

    private var showMe: some View {
        Toggle(isOn: Binding(get: { !ranks.hidden }, set: { on in Task { await ranks.setHidden(!on, store: store) } })) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Show me on the leaderboard").font(F.round(15, .bold)).foregroundStyle(C.creme)
                Text("Others see your first name, initial, position and XP.").font(F.round(12, .semibold)).foregroundStyle(C.muted)
            }
        }
        .tint(C.brand)
        .padding(14)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800))
    }
}
