// 1v1 BATTLES (2026-12-31). Challenge a player from the leaderboard; once they accept, whoever gains the most XP in the
// next 7 days wins. The rules live on the server (supabase/2026-12-31-battles.sql), which also keeps the score. They are
// a DRAFT until the founders confirm them.
//   - the phone never learns who the other player is: only the short name and position the leaderboard already shows.
//   - the score comes from the XP the server has, so `battleSync()` (on the tabs) sends new XP soon after it is earned.
// Test builds: `-route tab:home:battle` opens the page with example battles, nothing sent.
import SwiftUI
import PostHog

@MainActor @Observable
final class Battles {
    static let shared = Battles()

    struct Battle: Decodable, Identifiable, Hashable {
        enum State: String, Decodable { case pending, active, finished }
        let id: String
        let state: State
        /// I sent this challenge.
        let sent: Bool
        let name: String
        let pos: String?
        /// XP gained since the start.
        let mine: Int
        let theirs: Int
        /// Seconds since 1970.
        let answer_by: Double
        let ends_at: Double?

        var firstName: String { String(name.split(separator: " ").first ?? Substring(name)) }
        var deadline: Date { Date(timeIntervalSince1970: state == .pending ? answer_by : ends_at ?? answer_by) }
    }

    private struct Reply: Decodable {
        let on: Bool
        let wins: Int
        let losses: Int
        let draws: Int
        let battles: [Battle]
    }

    private(set) var list: [Battle] = []
    private(set) var wins = 0
    private(set) var losses = 0
    private(set) var draws = 0
    /// Other players may challenge me.
    private(set) var open = true
    private(set) var loaded = false
    /// The last load didn't get through.
    private(set) var failed = false
    private(set) var working = false
    /// Why the last tap didn't work.
    var error: String?

    let demo = DebugRoute.parts.contains("battle")
    var ready: Bool { Team.shared.signedIn || demo }

    var active: Battle? { list.first { $0.state == .active } }
    var incoming: [Battle] { list.filter { $0.state == .pending && !$0.sent } }
    var outgoing: [Battle] { list.filter { $0.state == .pending && $0.sent } }
    var finished: [Battle] { list.filter { $0.state == .finished } }

    private init() { if demo { showDemo() } }

    // MARK: loading

    func load() async {
        guard !demo else { return }
        guard Team.shared.signedIn else { clear(); return }
        do {
            let r: Reply = try await Team.shared.api.rpc("my_battles", [:])
            list = r.battles
            wins = r.wins
            losses = r.losses
            draws = r.draws
            open = r.on
            loaded = true
            failed = false
        } catch {
            if !Task.isCancelled { failed = true }
        }
    }

    /// Load, and while a battle runs send my XP first so the score is right.
    func refresh(_ store: AppStore) async {
        if !loaded { await load() }
        if active != nil { await Ranks.shared.sync(store, force: true) }
        await load()
    }

    private func clear() {
        list = []
        wins = 0; losses = 0; draws = 0
        open = true
        loaded = false
        failed = false
        error = nil
    }

    // MARK: actions

    /// Challenge someone on the leaderboard. True = sent; if not, `error` says why.
    func challenge(_ tag: String, store: AppStore) async -> Bool {
        await act(store, syncFirst: true, event: "battle_challenged") {
            let _: EmptyReply = try await Team.shared.api.rpc("battle_challenge", ["p_tag": tag, "p_xp": store.xp])
        }
    }
    func answer(_ b: Battle, accept: Bool, store: AppStore) async {
        _ = await act(store, syncFirst: accept, event: accept ? "battle_accepted" : "battle_declined") {
            let _: EmptyReply = try await Team.shared.api.rpc("battle_answer", ["p_id": b.id, "p_accept": accept, "p_xp": store.xp])
        }
    }
    func withdraw(_ b: Battle, store: AppStore) async {
        _ = await act(store, event: "battle_withdrawn") {
            let _: EmptyReply = try await Team.shared.api.rpc("battle_withdraw", ["p_id": b.id])
        }
    }
    /// Block the other player; with a reason, report them too.
    func block(_ b: Battle, reason: String? = nil, store: AppStore) async -> Bool {
        var args: [String: Any] = ["p_id": b.id]
        if let reason { args["p_reason"] = reason }
        return await act(store, event: reason == nil ? "player_blocked" : "content_reported") {
            let _: EmptyReply = try await Team.shared.api.rpc("battle_block", args)
        }
    }
    func setOpen(_ yes: Bool, store: AppStore) async {
        _ = await act(store, event: "battle_setting") {
            let _: EmptyReply = try await Team.shared.api.rpc("battle_setting", ["p_on": yes])
        }
    }

    private func act(_ store: AppStore, syncFirst: Bool = false, event: String, _ go: () async throws -> Void) async -> Bool {
        guard !demo, !working else { return false }
        working = true
        defer { working = false }
        error = nil
        if syncFirst { await Ranks.shared.sync(store, force: true) }   // the server starts the battle from the XP it has
        do {
            try await go()
            PostHogSDK.shared.capture(event)
            Haptics.play(.latch)
            await load()
            return true
        } catch {
            self.error = (error as? SupabaseError)?.message ?? "Check your signal and try again."
            await load()
            return false
        }
    }

    private func showDemo() {
        let now = Date().timeIntervalSince1970
        let day: Double = 86400
        list = [
            Battle(id: "a", state: .active, sent: true, name: "Leo M.", pos: "ST", mine: 640, theirs: 510, answer_by: now, ends_at: now + 3.4 * day),
            Battle(id: "b", state: .pending, sent: false, name: "Sofia R.", pos: "CM", mine: 0, theirs: 0, answer_by: now + 1.6 * day, ends_at: nil),
            Battle(id: "c", state: .finished, sent: false, name: "Jonas K.", pos: "CB", mine: 1210, theirs: 980, answer_by: now, ends_at: now - 5 * day),
            Battle(id: "d", state: .finished, sent: true, name: "Mateo P.", pos: "LW", mine: 430, theirs: 760, answer_by: now, ends_at: now - 14 * day),
        ]
        wins = 1
        losses = 1
        loaded = true
    }
}

// MARK: - keeping the score fresh

/// On the tabs: loads my battles when the app opens or comes back, and after XP is earned.
private struct BattleSync: ViewModifier {
    @Environment(AppStore.self) private var store
    @Environment(\.scenePhase) private var phase
    @State private var team = Team.shared

    func body(content: Content) -> some View {
        content.task(id: "\(store.xp) \(phase == .active) \(team.signedIn)") {
            guard phase == .active else { return }
            // several gains in a row (a finished session) make one call
            try? await Task.sleep(for: .seconds(1.5))
            if Task.isCancelled { return }
            await Battles.shared.refresh(store)
        }
    }
}

extension View {
    func battleSync() -> some View { modifier(BattleSync()) }
}

/// "3 days left", "5 hours left", "12 min left".
private func timeLeft(_ end: Date, now: Date) -> String {
    let m = max(0, Int((end.timeIntervalSince(now) / 60).rounded(.up)))
    if m == 0 { return String(localized: "Time's up") }
    if m < 60 { return String(localized: "\(m) min left") }
    let h = m / 60
    if h == 1 { return String(localized: "1 hour left") }
    if h < 48 { return String(localized: "\(h) hours left") }
    return String(localized: "\(h / 24) days left")
}

// MARK: - Home: the battle card

struct BattleCard: View {
    @Environment(AppStore.self) private var store
    @State private var battles = Battles.shared
    // test builds: `-route tab:home:battle` opens the page
    @State private var open = DebugRoute.parts.contains("battle")

    var body: some View {
        Button { open = true } label: {
            HStack(spacing: 12) {
                Image(systemName: "flag.2.crossed.fill").font(.system(size: 18, weight: .bold)).foregroundStyle(C.brandHi)
                    .frame(width: 44, height: 44).background(Circle().fill(C.brand.opacity(0.18)))
                VStack(alignment: .leading, spacing: 2) {
                    Text("1V1 BATTLES").font(F.round(11, .heavy)).kerning(1.2).foregroundStyle(C.muted)
                    TimelineView(.periodic(from: .now, by: 60)) { t in
                        VStack(alignment: .leading, spacing: 2) {
                            Text(title).font(F.round(17, .bold)).foregroundStyle(C.creme).lineLimit(1).minimumScaleFactor(0.8)
                            Text(line(t.date)).font(F.round(13, .semibold)).foregroundStyle(C.muted)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                }
                Spacer(minLength: 0)
                if !battles.incoming.isEmpty {
                    Text(verbatim: "\(battles.incoming.count)").font(F.round(13, .heavy)).foregroundStyle(.white)
                        .frame(minWidth: 24, minHeight: 24).background(Capsule().fill(C.brand))
                        .accessibilityHidden(true)
                }
                Image(systemName: "chevron.right").font(.system(size: 13, weight: .heavy)).foregroundStyle(C.muted)
            }
            .padding(14)
            .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .sheet(isPresented: $open) { BattlesView() }
    }

    private var title: String {
        if let b = battles.active { return String(localized: "You vs \(b.firstName)") }
        if let b = battles.incoming.first { return String(localized: "\(b.firstName) challenged you") }
        return "Battle another player"
    }

    private func line(_ now: Date) -> String {
        if let b = battles.active { return "\(b.mine.formatted()) – \(b.theirs.formatted()) XP · \(timeLeft(b.deadline, now: now))" }
        if let b = battles.incoming.first { return timeLeft(b.deadline, now: now) }
        return "Most XP in 7 days wins."
    }
}

// MARK: - the page

struct BattlesView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var battles = Battles.shared
    @State private var team = Team.shared
    @State private var board = false
    @State private var reporting: Battles.Battle?
    @State private var blocking: Battles.Battle?
    @State private var reported = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                header
                if !battles.ready {
                    signIn
                } else if !battles.loaded {
                    loading
                } else {
                    if let e = battles.error {
                        Text(e).font(F.round(14, .semibold)).foregroundStyle(C.gold).fixedSize(horizontal: false, vertical: true)
                    }
                    if let b = battles.active { running(b) }
                    if !battles.incoming.isEmpty { section("CHALLENGES FOR YOU") { ForEach(battles.incoming) { incoming($0) } } }
                    if !battles.outgoing.isEmpty { section("WAITING FOR AN ANSWER") { ForEach(battles.outgoing) { outgoing($0) } } }
                    if battles.active == nil, battles.outgoing.isEmpty { find }
                    if !battles.finished.isEmpty { results }
                    allow
                }
                rules
            }
            .padding(.horizontal, 16)
            .padding(.top, 18)
            .padding(.bottom, 30)
        }
        .scrollIndicators(.hidden)
        .refreshable { await battles.refresh(store) }
        .background(C.char900.ignoresSafeArea())
        .presentationDetents([.large])
        .presentationBackground(C.char900)
        .task(id: team.signedIn) { battles.error = nil; await battles.refresh(store) }
        .sheet(isPresented: $board) { LeaderboardView() }
        .confirmationDialog("Report this player", isPresented: Binding(get: { reporting != nil }, set: { if !$0 { reporting = nil } }),
                            titleVisibility: .visible, presenting: reporting) { b in
            ForEach(Team.reportReasons, id: \.self) { r in
                Button(tr(r)) { Task { reported = await battles.block(b, reason: r, store: store) } }
            }
            Button("Cancel", role: .cancel) {}
        } message: { _ in Text("This also blocks them. A running battle between you ends with no winner.") }
        .confirmationDialog("Block this player?", isPresented: Binding(get: { blocking != nil }, set: { if !$0 { blocking = nil } }),
                            titleVisibility: .visible, presenting: blocking) { b in
            Button("Block", role: .destructive) { Task { _ = await battles.block(b, store: store) } }
            Button("Cancel", role: .cancel) {}
        } message: { _ in Text("You can't challenge each other any more. A running battle between you ends with no winner. They won't be told.") }
        .alert("Thanks for telling us", isPresented: $reported) { Button("OK") {} } message: {
            Text("We look at every report within 24 hours and remove anything that breaks the rules.")
        }
    }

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
                Text("1v1 battles").font(F.round(30, .heavy)).foregroundStyle(C.creme).lineLimit(1).minimumScaleFactor(0.7)
                if battles.ready, battles.loaded {
                    Text("\(battles.wins) won · \(battles.losses) lost · \(battles.draws) drawn")
                        .font(F.round(13, .bold)).foregroundStyle(C.muted).monospacedDigit()
                }
            }
            Spacer(minLength: 0)
        }
    }

    private var signIn: some View {
        VStack(spacing: 12) {
            Text("Sign in to battle other players.").font(F.round(16, .semibold)).foregroundStyle(C.creme2)
            AppleSignIn()
            if let e = team.error { Text(e).font(F.round(13, .semibold)).foregroundStyle(C.gold) }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 20)
    }

    @ViewBuilder private var loading: some View {
        if battles.failed {
            VStack(spacing: 12) {
                Text("Couldn't load your battles.").font(F.round(15, .semibold)).foregroundStyle(C.muted)
                Button { Task { await battles.refresh(store) } } label: { Text("Try again") }
                    .buttonStyle(.game(.charcoal, height: 48, font: 18))
            }
            .padding(.vertical, 30)
        } else {
            ProgressView().tint(C.brandHi).frame(maxWidth: .infinity).padding(.vertical, 60)
        }
    }

    // MARK: the running battle

    private func running(_ b: Battles.Battle) -> some View {
        VStack(spacing: 16) {
            HStack {
                TimelineView(.periodic(from: .now, by: 60)) { t in
                    Text(timeLeft(b.deadline, now: t.date)).font(F.round(14, .bold)).foregroundStyle(C.brandHi)
                }
                Spacer()
                more(b)
            }
            HStack(alignment: .top, spacing: 8) {
                side(store.answers.firstName, tr("You"), b.mine, leads: b.mine > b.theirs)
                Text("VS").font(F.round(15, .heavy)).foregroundStyle(C.muted).padding(.top, 26)
                side(b.name, b.firstName, b.theirs, leads: b.theirs > b.mine)
            }
            bar(b)
            Text(standing(b)).font(F.round(14, .semibold)).foregroundStyle(C.creme2).multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous)
            .fill(LinearGradient(colors: [C.brand.opacity(0.24), C.char800], startPoint: .top, endPoint: .bottom))
            .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).stroke(C.brand.opacity(0.5), lineWidth: 1)))
    }

    private func side(_ name: String, _ label: String, _ xp: Int, leads: Bool) -> some View {
        VStack(spacing: 6) {
            InitialDot(name: name, size: 62, ring: leads ? C.brand : nil)
                .frame(height: 74)
            Text(verbatim: label).font(F.round(16, .heavy)).foregroundStyle(C.creme).lineLimit(1).minimumScaleFactor(0.7)
            Text(verbatim: "\(xp.formatted()) XP").font(F.round(22, .heavy)).foregroundStyle(leads ? C.brandHi : C.creme)
                .monospacedDigit().lineLimit(1).minimumScaleFactor(0.6)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    /// Who has how much of the XP gained by both.
    private func bar(_ b: Battles.Battle) -> some View {
        let all: Int = b.mine + b.theirs
        let share: CGFloat = all == 0 ? 0.5 : CGFloat(b.mine) / CGFloat(all)
        return GeometryReader { g in
            let w: CGFloat = max(0, g.size.width - 4)
            HStack(spacing: 4) {
                Capsule().fill(C.brand).frame(width: w * share)
                Capsule().fill(C.char600)
            }
        }
        .frame(height: 10)
        .accessibilityHidden(true)
    }

    private func standing(_ b: Battles.Battle) -> String {
        let d: Int = b.mine - b.theirs
        if b.mine == 0, b.theirs == 0 { return "No XP yet. Train now to take the lead." }
        if d > 0 { return String(localized: "You're \(d) XP ahead. Keep training.") }
        if d < 0 { return String(localized: "You're \(-d) XP behind. Train to catch up.") }
        return "You're level. The next drill takes the lead."
    }

    // MARK: challenges

    private func incoming(_ b: Battles.Battle) -> some View {
        VStack(spacing: 14) {
            who(b) { more(b) }
            HStack(spacing: 10) {
                Button { Task { await battles.answer(b, accept: false, store: store) } } label: { Text("Decline") }
                    .buttonStyle(.game(.charcoal, height: 48, font: 18))
                Button { Task { await battles.answer(b, accept: true, store: store) } } label: { Text("Accept") }
                    .buttonStyle(.game(.brand, height: 48, font: 18))
                    .disabled(battles.active != nil)
            }
            .disabled(battles.working)
        }
        .modifier(BattleBox())
    }

    private func outgoing(_ b: Battles.Battle) -> some View {
        who(b) {
            Button { Task { await battles.withdraw(b, store: store) } } label: {
                Text("Withdraw").font(F.round(14, .bold)).foregroundStyle(C.creme)
                    .padding(.horizontal, 14).frame(height: 44)
                    .background(Capsule().fill(C.char700))
            }
            .buttonStyle(.plain)
            .disabled(battles.working)
        }
        .modifier(BattleBox())
    }

    private func who(_ b: Battles.Battle, @ViewBuilder trailing: () -> some View) -> some View {
        HStack(spacing: 12) {
            InitialDot(name: b.name, size: 46)
            VStack(alignment: .leading, spacing: 3) {
                Text(verbatim: b.name).font(F.round(17, .heavy)).foregroundStyle(C.creme).lineLimit(1)
                HStack(spacing: 6) {
                    if let p = b.pos, !p.isEmpty { Text(Library.shared.positions[p] ?? p) }
                    TimelineView(.periodic(from: .now, by: 60)) { t in Text(timeLeft(b.deadline, now: t.date)) }
                }
                .font(F.round(13, .semibold)).foregroundStyle(C.muted).lineLimit(1)
            }
            Spacer(minLength: 0)
            trailing()
        }
    }

    private func more(_ b: Battles.Battle) -> some View {
        Menu {
            Button { reporting = b } label: { Label("Report", systemImage: "flag") }
            Button(role: .destructive) { blocking = b } label: { Label("Block", systemImage: "hand.raised") }
        } label: {
            Image(systemName: "ellipsis").font(.system(size: 16, weight: .bold)).foregroundStyle(C.muted)
                .frame(width: 44, height: 44).contentShape(Rectangle())
        }
        .accessibilityLabel("More")
    }

    private var find: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Pick someone to beat").font(F.round(20, .heavy)).foregroundStyle(C.creme)
            Text("Open the leaderboard and tap a player to challenge them.")
                .font(F.round(14, .semibold)).foregroundStyle(C.muted).fixedSize(horizontal: false, vertical: true)
            Button { board = true } label: { Text("Open the leaderboard") }
                .buttonStyle(.game(.brand, height: 52, font: 18))
        }
        .modifier(BattleBox())
    }

    // MARK: results

    private var results: some View {
        section("RESULTS") {
            ForEach(battles.finished) { b in
                HStack(spacing: 12) {
                    Text(b.mine > b.theirs ? "Won" : b.mine < b.theirs ? "Lost" : "Draw")
                        .font(F.round(13, .heavy)).foregroundStyle(b.mine > b.theirs ? C.brandHi : C.creme2)
                        .lineLimit(1).minimumScaleFactor(0.6)
                        .frame(width: 64, height: 32)
                        .background(Capsule().fill(b.mine > b.theirs ? C.brand.opacity(0.2) : C.char700))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: b.name).font(F.round(16, .bold)).foregroundStyle(C.creme).lineLimit(1)
                        Text(verbatim: "\(b.mine.formatted()) – \(b.theirs.formatted()) XP").font(F.round(13, .semibold)).foregroundStyle(C.muted).monospacedDigit()
                    }
                    Spacer(minLength: 0)
                    more(b)
                }
                .modifier(BattleBox())
            }
        }
    }

    private func section(_ title: LocalizedStringKey, @ViewBuilder _ content: () -> some View) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).font(F.round(12, .heavy)).kerning(1.4).foregroundStyle(C.muted)
            content()
        }
    }

    // MARK: setting + rules

    private var allow: some View {
        Toggle(isOn: Binding(get: { battles.open }, set: { on in Task { await battles.setOpen(on, store: store) } })) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Let players challenge me").font(F.round(15, .bold)).foregroundStyle(C.creme)
                Text("There is no chat. They see your first name, initial, position and battle score.")
                    .font(F.round(12, .semibold)).foregroundStyle(C.muted)
            }
        }
        .tint(C.brand)
        .disabled(battles.working)
        .modifier(BattleBox())
    }

    private var rules: some View {
        Text("A battle lasts 7 days from when it's accepted. Most XP gained wins, and equal XP is a draw. One battle at a time. A challenge ends after 48 hours without an answer. Open the app before the battle ends so your last XP counts.")
            .font(F.round(12, .semibold)).foregroundStyle(C.muted).multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity)
    }
}

private struct BattleBox: ViewModifier {
    func body(content: Content) -> some View {
        content
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
    }
}
