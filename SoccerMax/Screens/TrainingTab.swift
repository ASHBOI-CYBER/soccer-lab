// TRAINING tab (SOCCER LAB, 2026-11-12; three parts since 2026-11-15).
//   PLAN     this week's calendar, the session for the picked day (built from onboarding: a warm-up, ball work every
//            player does, and drills for the player's position, LabPlan), the Fix List from Film.
//            2026-12-03: the player's own match day (Answers.matchDay, set under the calendar) reshapes the week:
//            match-day routine, a light session the day before, a home recovery day the day after (LabPlan.kind).
//            Test builds: `-route tab:training:matchday` / `:matchbefore` / `:matchafter`, `:rest` a recovery day.
//   DRILLS   tools (voice drills, library, Coach), ready-made sessions, quick drills by skill (TrainingHub.swift).
//   FITNESS  the live GPS run, workouts, fitness drills and the free session logger (TrainingHub.swift).
import SwiftUI

struct TrainingTab: View {
    @Environment(AppStore.self) private var store
    @State private var lab = Lab.shared
    /// The day whose session is showing ("Mon"..."Sun"); today when the tab opens.
    @State private var day = todayKey()
    // test builds: `-route tab:training:drillstab` / `:fitness` open that part
    @State private var part: TrainingPart = DebugRoute.parts.contains("fitness") ? .fitness : DebugRoute.parts.contains("drillstab") ? .drills : .plan
    // test builds: `-route tab:training:run` opens the live run, `:runsaved` its summary
    @State private var running = DebugRoute.parts.contains("run") || DebugRoute.parts.contains("runsaved")
    // test builds: `:drills` opens the drill library, `:drill` the first drill's page, `:session` the first ready-made session
    @State private var path: NavigationPath = {
        var p = NavigationPath()
        let r = DebugRoute.parts
        if r.contains("drills") { p.append(LabRoute.drills) }
        if r.contains("drill"), let d = Library.shared.drills.first { p.append(d) }
        // `drill.cone-slalom`: that drill's page
        if let id = r.first(where: { $0.hasPrefix("drill.") })?.dropFirst(6), Library.shared.has(String(id)) { p.append(Library.shared.drill(String(id))) }
        if r.contains("session"), let s = (Library.shared.technique + Library.shared.hybrid + Library.shared.workouts).first { p.append(s) }
        return p
    }()

    private var date: Date { dateOf(day) }
    private var isToday: Bool { day == todayKey() }
    /// The picked day's session: the light one the day before a match, the full one otherwise (LabPlan.session).
    private var plan: [Drill] { LabPlan.session(store.answers, date: date) }
    /// What a day is for this player: training, rest, or a day around their match (LabPlan.kind).
    private func kind(_ d: String) -> LabPlan.DayKind { LabPlan.kind(d, store.answers) }
    /// A recovery day: one of the player's rest days (LabPlan.restDays) or the day after their match.
    private func isRest(_ d: String) -> Bool { let k = kind(d); return k == .rest || k == .afterMatch }
    /// Ticked a drill of the day's real session (not one of the recovery stretches it shares), so show the session.
    private var trainedToday: Bool {
        let easy = Set(LabPlan.recovery(date: date).map(\.id))
        return isToday && plan.contains { lab.isDone($0.id) && !easy.contains($0.id) }
    }
    /// Pre-match checklist ticks, "2026-12-03:eat,2026-12-03:kit" (only today's count).
    @AppStorage("lab.mymatch.ready") private var readyRaw = ""
    /// Today's session, drill after drill (SessionRun). Test builds: `-route tab:training:named:sessionrun`.
    @State private var sessionRun = DebugRoute.parts.contains("sessionrun")
    /// Days the player chose "Train anyway" on (this visit only).
    @State private var trainAnyway: Set<String> = []
    /// The weekly check-in (WeeklyCheckIn.swift): asked once a week from week 2. Test builds: `-route tab:training:checkin`.
    @State private var checkIn = DebugRoute.parts.contains("checkin")
    private var fixes: [Drill] { lab.fixList.filter { Library.shared.has($0) }.map { Library.shared.drill($0) } }
    private var sessions: [ProSession] { Library.shared.technique + Library.shared.hybrid + Library.shared.workouts }

    var body: some View {
        NavigationStack(path: $path) {
            ScrollView {
                VStack(alignment: .leading, spacing: 26) {
                    TabHeader("Training")
                    TrainingPartPicker(part: $part).tourSpot(.parts)
                    switch part {
                    case .plan:
                        week.tourSpot(.week)
                        if kind(day) == .match {
                            matchRoutine
                        } else if isRest(day) && !trainAnyway.contains(day) && !trainedToday {
                            recovery
                        } else {
                            session
                            // the Fix List only on training days (2026-12-13, client): not on match, rest or recovery days
                            if !fixes.isEmpty { fixList }
                        }
                    case .drills:
                        TrainingDrillsPart()
                    case .fitness:
                        TrainingFitnessPart { runCard.tourSpot(.run) } free: { free }
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 40)
            }
            .scrollIndicators(.hidden)
            .tourScroll(.training)
            .tabRoot("Training")
            .navigationDestination(for: Drill.self) { DrillDetail(drill: $0) }
            .navigationDestination(for: ProSession.self) { LabSessionPage(session: $0) }
            .navigationDestination(for: LabRoute.self) { _ in LabDrillLibrary() }
            // a session tapped on Profile's graph opens here
            .navigationDestination(item: Binding(get: { Nav.shared.log }, set: { Nav.shared.log = $0 })) { LoggedDetail(c: $0) }
            .page()
        }
        .fullScreenCover(isPresented: $running) { RunView().duoColumn() }
        // Socco's tour opens the part it is talking about, and leaves the tab on the plan
        .onChange(of: Tour.shared.on ? Tour.shared.index : -1, initial: true) { old, i in
            if i >= 0, Tour.shared.step.tab == .training { path = NavigationPath(); part = Tour.shared.step.part ?? .plan }
            else if i < 0, old >= 0 { part = .plan }
        }
        .sheet(isPresented: $checkIn) {
            WeeklyCheckIn(week: max(1, LabPlan.week() - 1))
                .presentationDetents([.large])
                .presentationCornerRadius(28)
        }
        .task {
            // a new week (from week 2): Socco asks how the last one felt, once
            let w = LabPlan.week()
            if w >= 2, !Tour.shared.on, (store.answers.checkedWeek ?? 0) < w {
                try? await Task.sleep(for: .seconds(0.6))
                checkIn = true
            }
        }
        .fullScreenCover(isPresented: $sessionRun) {
            // match day runs the warm-up; other days the day's session (light before a match)
            SessionRun(drills: (kind(todayKey()) == .match ? LabPlan.matchWarmup() : LabPlan.session(store.answers))
                .filter { !lab.isDone($0.id) })
        }
    }

    // MARK: this week

    private var week: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .firstTextBaseline) {
                Disp(String(localized: "WEEK \(lab.week())"), size: 24)
                Spacer()
                Text(Date().formatted(.dateTime.weekday(.wide).day().month(.wide)))
                    .font(F.round(14, .semibold)).foregroundStyle(C.muted)
            }
            // 2026-12-07: what this week leads with (it changes every week, and with the position)
            Text("This week's focus: \(LabPlan.weekFocus(store.answers))")
                .font(F.round(14, .bold)).foregroundStyle(C.brandHi)
            HStack(spacing: 6) {
                ForEach(DAYS, id: \.self) { d in dayPill(d) }
            }
            matchPicker
            if LabPlan.week() >= 2 { DifficultyCard { checkIn = true } }
        }
    }

    /// "Match day: Saturday · Change": the player's own weekly match (not the Matchday films). The plan works around
    /// it: match-day routine, a light session the day before, recovery the day after.
    private var matchPicker: some View {
        let m = LabPlan.matchDay(store.answers)
        return Menu {
            Picker("Match day", selection: Binding(get: { m ?? "" }, set: { setMatch($0.isEmpty ? nil : $0) })) {
                Text("No match").tag("")
                ForEach(DAYS, id: \.self) { d in Text(verbatim: weekdayName(d)).tag(d) }
            }
        } label: {
            HStack(spacing: 10) {
                Image(systemName: "soccerball").font(.system(size: 16, weight: .bold)).foregroundStyle(m == nil ? C.muted : C.gold)
                    .frame(width: 34, height: 34)
                    .background(Circle().fill((m == nil ? C.muted : C.gold).opacity(0.16)))
                VStack(alignment: .leading, spacing: 1) {
                    Text(m.map { String(localized: "Match day: \(weekdayName($0))") } ?? String(localized: "Got a match this week?"))
                        .font(F.round(15, .bold)).foregroundStyle(C.creme)
                    Text(m == nil ? "Pick the day and your plan works around it." : "Light session the day before, rest the day after.")
                        .font(F.round(12, .semibold)).foregroundStyle(C.muted).lineLimit(1).minimumScaleFactor(0.8)
                }
                Spacer(minLength: 0)
                Text(m == nil ? "Set" : "Change").font(F.round(14, .bold)).foregroundStyle(C.brandHi)
                Image(systemName: "chevron.up.chevron.down").font(.system(size: 11, weight: .heavy)).foregroundStyle(C.brandHi)
            }
            .padding(.vertical, 8).padding(.leading, 8).padding(.trailing, 12)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(C.char800)
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(C.line, lineWidth: 1)))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(m.map { String(localized: "Match day, \(weekdayName($0)). Change") } ?? String(localized: "No match day set. Set match day"))
    }

    private func setMatch(_ d: String?) {
        guard store.answers.matchDay != d else { return }
        withAnimation(.snappy) { store.answers.matchDay = d }
        Haptics.play(.stud)
        // the reminders follow the plan: no training reminder on match day
        Task { await Reminders.refresh(store) }
    }

    private func dayPill(_ d: String) -> some View {
        let when = dateOf(d)
        let trained = (store.trained[dateKey(when)] ?? 0) >= 1
        let today = d == todayKey()
        let picked = d == day
        let future = when > Date()
        let match = kind(d) == .match
        let rest = !trained && isRest(d)
        let icon = match ? "soccerball" : trained ? "checkmark.circle.fill" : rest ? "moon.zzz.fill" : "circle.fill"
        let tint: Color
        if match { tint = picked ? Color.white : C.gold }
        else if trained { tint = picked ? Color.white : C.brand }
        else if rest { tint = picked ? Color.white : C.muted }
        else { tint = today ? C.brandHi : Color.clear }
        var spoken = "\(weekdayName(d)) \(Calendar.current.component(.day, from: when))"
        if today { spoken += ", today" }
        if match { spoken += ", match day" }
        if trained { spoken += ", trained" } else if isRest(d) { spoken += ", recovery day" }
        return Button {
            day = d
            Haptics.play(.stud)
        } label: {
            VStack(spacing: 5) {
                Text(String(d.prefix(1))).font(F.round(12, .bold)).foregroundStyle(picked ? Color.white : C.muted)
                Text("\(Calendar.current.component(.day, from: when))")
                    .font(F.round(17, .bold)).foregroundStyle(picked ? Color.white : future ? C.muted : C.creme)
                Image(systemName: icon)
                    .font(.system(size: match || trained || rest ? 12 : 6, weight: .bold))
                    .foregroundStyle(tint)
                    .frame(height: 14)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 9)
            .background(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(picked ? AnyShapeStyle(LinearGradient(colors: [C.brandHi, C.brand], startPoint: .top, endPoint: .bottom)) : AnyShapeStyle(C.char800))
                    .shadow(color: picked ? C.brand.opacity(0.65) : .clear, radius: 12, y: 3)
                    .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(today ? C.brandHi : C.line, lineWidth: today ? 1.5 : 1))
            )
        }
        .buttonStyle(.plain)
        .accessibilityLabel(spoken)
        .accessibilityAddTraits(picked ? .isSelected : [])
    }

    // MARK: the day's session

    private var session: some View {
        let list = plan
        let doneCount = isToday ? list.filter { lab.isDone($0.id) }.count : 0
        let minutes = list.reduce(0) { $0 + LabPlan.minutes($1, store.answers) }
        let light = kind(day) == .sharpen
        return VStack(alignment: .leading, spacing: 12) {
            LabKicker(light ? (isToday ? String(localized: "TODAY · MATCH TOMORROW") : String(localized: "\(weekdayName(day).uppercased()) · MATCH TOMORROW"))
                      : isToday ? String(localized: "TODAY'S SESSION") : String(localized: "\(weekdayName(day).uppercased())'S SESSION"))
            LabPanel {
                VStack(alignment: .leading, spacing: 14) {
                    HStack(spacing: 14) {
                        LabRing(value: Double(doneCount), goal: Double(max(1, list.count))) {
                            Text("\(doneCount)/\(list.count)").font(F.round(15, .bold)).foregroundStyle(C.creme)
                        }
                        .frame(width: 62, height: 62)
                        VStack(alignment: .leading, spacing: 4) {
                            // the day's agenda, big (2026-11-19): "Passing & First Touch", not just "Midfielder session"
                            Text(light ? "SHORT AND SHARP" : "\(tr(store.answers.positionName).uppercased()) PROGRAM")
                                .font(F.round(12, .heavy)).kerning(1.2).foregroundStyle(light ? C.gold : C.brandHi)
                            Text(LabPlan.dayTitle(store.answers, date: date))
                                .font(.system(size: 25, weight: .heavy)).foregroundStyle(C.creme)
                                .lineLimit(2).minimumScaleFactor(0.7).fixedSize(horizontal: false, vertical: true)
                            Label("\(minutes) min · \(list.count) drills", systemImage: "clock.fill")
                                .font(F.round(14, .semibold)).foregroundStyle(C.muted)
                        }
                        Spacer(minLength: 0)
                    }
                    if light {
                        Text("Match tomorrow, so keep it easy: a few clean touches, no hard running. Save your legs.")
                            .font(F.round(14, .semibold)).foregroundStyle(C.creme2)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    if isToday, doneCount < list.count {
                        Button { sessionRun = true } label: {
                            Label(doneCount == 0 ? "Start Session" : "Continue Session", systemImage: "play.fill")
                        }
                        .buttonStyle(.game(.brand, height: 56, font: 20, feel: .kick))
                    }
                    VStack(spacing: 10) {
                        ForEach(list) { d in LabDrillRow(drill: d, canTick: isToday) }
                    }
                    if !isToday {
                        Text("You can train these on the day itself.")
                            .font(F.round(13, .semibold)).foregroundStyle(C.muted)
                    } else if doneCount == list.count, !list.isEmpty {
                        Label("Session done. Nice work.", systemImage: "checkmark.seal.fill")
                            .font(F.round(15, .bold)).foregroundStyle(C.gold)
                    }
                }
            }
        }
    }

    // MARK: recovery day

    /// A recovery day, all at home (2026-12-03): a few easy things to do, and five stretches and gentle core drills
    /// that change from one recovery day to the next (LabPlan.recovery). The day after a match is always one.
    private var recovery: some View {
        let n = store.answers.trainingDaysPerWeek
        let afterMatch = kind(day) == .afterMatch
        let light = LabPlan.recovery(date: date)
        let minutes = light.reduce(0) { $0 + $1.min }
        return VStack(alignment: .leading, spacing: 12) {
            LabKicker(isToday ? String(localized: "TODAY · RECOVERY DAY") : String(localized: "\(weekdayName(day).uppercased()) · RECOVERY DAY"))
            LabPanel {
                VStack(alignment: .leading, spacing: 14) {
                    HStack(spacing: 14) {
                        Image(systemName: "moon.zzz.fill").font(.system(size: 26, weight: .bold)).foregroundStyle(C.brandHi)
                            .frame(width: 62, height: 62).background(Circle().fill(C.brand.opacity(0.16)))
                        VStack(alignment: .leading, spacing: 4) {
                            Disp("RECOVERY DAY", size: 22)
                            Text(afterMatch ? "You played yesterday. Today your legs recover. Everything here is done at home."
                                 : n >= 7 ? "Today your body gets stronger. Everything here is done at home."
                                 : "You train \(n) days a week. Today your body gets stronger. Everything here is done at home.")
                                .font(F.round(14, .semibold)).foregroundStyle(C.muted)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                    }
                    VStack(alignment: .leading, spacing: 10) {
                        ForEach(LabPlan.recoveryTips(date: date), id: \.1) { t in
                            Label(t.1, systemImage: t.0).font(F.round(15, .semibold)).foregroundStyle(C.creme2)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    if !light.isEmpty {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("EASY STRETCHES AT HOME · ABOUT \(minutes) MIN").font(F.round(12, .bold)).kerning(1).foregroundStyle(C.muted)
                            Text("No ball, no kit, no pitch. Just a bit of floor.")
                                .font(F.round(13, .semibold)).foregroundStyle(C.muted)
                        }
                        .padding(.top, 4)
                        VStack(spacing: 10) {
                            ForEach(light) { d in LabDrillRow(drill: d, canTick: isToday) }
                        }
                    }
                    Button {
                        withAnimation(.snappy) { _ = trainAnyway.insert(day) }
                    } label: { Label("Train anyway", systemImage: "figure.soccer") }
                        .buttonStyle(.game(.charcoal, height: 52, font: 18))
                }
            }
        }
    }

    // MARK: match day

    /// The player's own match (2026-12-03): warm up, get ready, then cool down and refuel.
    private var matchRoutine: some View {
        let warm = LabPlan.matchWarmup()
        let cool = LabPlan.coolDown(date: date)
        let warmDone = isToday ? warm.filter { lab.isDone($0.id) }.count : 0
        return VStack(alignment: .leading, spacing: 12) {
            LabKicker(isToday ? String(localized: "TODAY · MATCH DAY") : String(localized: "\(weekdayName(day).uppercased()) · MATCH DAY"))
            LabPanel {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 14) {
                        Image(systemName: "soccerball").font(.system(size: 28, weight: .bold)).foregroundStyle(C.gold)
                            .frame(width: 62, height: 62).background(Circle().fill(C.gold.opacity(0.16)))
                        VStack(alignment: .leading, spacing: 4) {
                            Disp("MATCH DAY", size: 22)
                            Text("No training today. Warm up well, play hard, then recover.")
                                .font(F.round(14, .semibold)).foregroundStyle(C.muted)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                    }

                    matchStep(1, "WARM-UP BEFORE KICK-OFF", "About 15 minutes. Easy, then a little faster.")
                    VStack(spacing: 10) {
                        ForEach(warm) { d in LabDrillRow(drill: d, canTick: isToday) }
                    }
                    if isToday, warmDone < warm.count {
                        Button { sessionRun = true } label: {
                            Label(warmDone == 0 ? "Start Warm-up" : "Continue Warm-up", systemImage: "play.fill")
                        }
                        .buttonStyle(.game(.brand, height: 52, font: 18, feel: .kick))
                    }

                    matchStep(2, "GET READY", isToday ? "Tick them off as you go." : "On the day, tick them off as you go.")
                    VStack(spacing: 8) {
                        ForEach(Self.readyList, id: \.id) { r in readyRow(r.id, r.icon, r.text) }
                    }

                    matchStep(3, "AFTER THE MATCH", "Cool down, then refuel.")
                    VStack(alignment: .leading, spacing: 10) {
                        ForEach([("drop.fill", "Drink water straight away, and keep sipping"),
                                 ("fork.knife", "Eat protein and carbs within 30 to 60 minutes"),
                                 ("bed.double.fill", "Sleep 8 to 10 hours tonight")], id: \.1) { t in
                            Label(t.1, systemImage: t.0).font(F.round(15, .semibold)).foregroundStyle(C.creme2)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    VStack(spacing: 10) {
                        ForEach(cool) { d in LabDrillRow(drill: d, canTick: isToday) }
                    }
                    Button { Nav.shared.tab = .nutrition } label: {
                        Label("What to eat today", systemImage: "fork.knife")
                    }
                    .buttonStyle(.game(.charcoal, height: 52, font: 18))
                }
            }
        }
    }

    private func matchStep(_ n: Int, _ title: String, _ line: String) -> some View {
        HStack(spacing: 10) {
            Text("\(n)").font(F.round(14, .heavy)).foregroundStyle(.black)
                .frame(width: 26, height: 26).background(Circle().fill(C.gold))
            VStack(alignment: .leading, spacing: 1) {
                Text(title).font(F.round(13, .heavy)).kerning(1.1).foregroundStyle(C.creme)
                Text(line).font(F.round(12, .semibold)).foregroundStyle(C.muted)
            }
        }
        .padding(.top, 4)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }

    private static let readyList: [(id: String, icon: String, text: String)] = [
        ("eat", "fork.knife", "Eat a carb meal 3 to 4 hours before"),
        ("water", "drop.fill", "Drink water through the day"),
        ("kit", "bag.fill", "Kit packed: boots, shin pads, water bottle"),
        ("early", "clock.fill", "Get there early, 45 to 60 minutes before"),
        ("picture", "sparkles", "Picture three things you will do well"),
    ]

    private func readyRow(_ id: String, _ icon: String, _ text: String) -> some View {
        let key = "\(dateKey(Date())):\(id)"
        let on = isToday && readyRaw.split(separator: ",").contains { $0 == key }
        return Button {
            guard isToday else { return }
            // keep only today's ticks
            var list = readyRaw.split(separator: ",").map(String.init).filter { $0.hasPrefix(dateKey(Date())) }
            if on { list.removeAll { $0 == key } } else { list.append(key) }
            readyRaw = list.joined(separator: ",")
            Haptics.play(.stud)
        } label: {
            HStack(spacing: 12) {
                Image(systemName: icon).font(.system(size: 15, weight: .bold)).foregroundStyle(on ? C.muted : C.gold)
                    .frame(width: 34, height: 34).background(Circle().fill((on ? C.muted : C.gold).opacity(0.16)))
                Text(text).font(F.round(15, .semibold)).foregroundStyle(on ? C.muted : C.creme)
                    .strikethrough(on, color: C.muted)
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
                if isToday {
                    Image(systemName: on ? "checkmark.circle.fill" : "circle").font(.system(size: 24, weight: .bold))
                        .foregroundStyle(on ? C.brand : C.muted)
                }
            }
            .padding(.vertical, 6).padding(.horizontal, 8)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(C.char850))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(text)
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    // MARK: fix list

    private var fixList: some View {
        VStack(alignment: .leading, spacing: 12) {
            LabKicker("FIX LIST · FROM YOUR FILM")
            LabPanel {
                VStack(alignment: .leading, spacing: 10) {
                    Text("Do each one \(Lab.fixGoal) times and it leaves the list.")
                        .font(F.round(14, .semibold)).foregroundStyle(C.muted)
                    ForEach(fixes) { d in
                        LabDrillRow(drill: d, note: String(localized: "\(lab.fixCount[d.id] ?? 0) of \(Lab.fixGoal) done"))
                    }
                }
            }
        }
    }

    // MARK: live run

    private var runCard: some View {
        let weekStart = dateOf("Mon")
        let mine = lab.runs.filter { $0.date >= weekStart }
        let km = mine.reduce(0) { $0 + $1.km }
        return VStack(alignment: .leading, spacing: 12) {
            LabKicker("RUNNING")
            LabPanel {
                VStack(alignment: .leading, spacing: 14) {
                    HStack(spacing: 14) {
                        Image(systemName: "figure.run").font(.system(size: 24, weight: .bold)).foregroundStyle(.white)
                            .frame(width: 54, height: 54)
                            .background(Circle().fill(labSkillColor("Runs")))
                        VStack(alignment: .leading, spacing: 3) {
                            Text("Live run").font(F.round(18, .bold)).foregroundStyle(C.creme)
                            Text(mine.isEmpty ? "Track distance, pace and your route with GPS."
                                 : String(localized: "\(String(format: "%.1f", km)) km this week") + " · " + String(localized: "\(mine.count) runs"))
                                .font(F.round(14, .semibold)).foregroundStyle(C.muted)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                    }
                    Button { running = true } label: { Label("START A RUN", systemImage: "location.fill") }
                        .buttonStyle(.game(.brand, height: 52, font: 20))
                    if let last = lab.runs.first {
                        HStack {
                            Text("Last run").font(F.round(13, .bold)).foregroundStyle(C.creme2)
                            Spacer()
                            Text("\(RunFormat.distance(last.meters)) km · \(RunFormat.time(last.seconds)) · \(RunFormat.pace(last.pace)) /km")
                                .font(F.round(13, .semibold)).foregroundStyle(C.muted)
                        }
                    }
                }
            }
        }
    }

    // MARK: drill library

    private var library: some View {
        VStack(alignment: .leading, spacing: 12) {
            LabKicker("ALL DRILLS")
            NavigationLink(value: LabRoute.drills) {
                HStack(spacing: 12) {
                    Image(systemName: "square.grid.2x2.fill")
                        .font(.system(size: 18, weight: .bold)).foregroundStyle(.white)
                        .frame(width: 44, height: 44)
                        .background(Circle().fill(C.brand))
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Drill library").font(F.round(17, .bold)).foregroundStyle(C.creme)
                        Text("\(Library.shared.drills.count) drills, sorted by skill")
                            .font(F.round(13, .semibold)).foregroundStyle(C.muted)
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.right").font(.system(size: 13, weight: .heavy)).foregroundStyle(C.muted)
                }
                .padding(12)
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: ready-made sessions

    private var readyMade: some View {
        VStack(alignment: .leading, spacing: 12) {
            LabKicker("READY-MADE SESSIONS")
            VStack(spacing: 10) {
                ForEach(sessions) { s in
                    NavigationLink(value: s) {
                        HStack(spacing: 12) {
                            Image(systemName: s.kind == "workout" ? "bolt.fill" : s.kind == "hybrid" ? "flame.fill" : "soccerball")
                                .font(.system(size: 18, weight: .bold)).foregroundStyle(.white)
                                .frame(width: 44, height: 44)
                                .background(Circle().fill(s.kind == "workout" ? labSkillColor("Runs") : s.kind == "hybrid" ? labSkillColor("Shooting") : C.brand))
                            VStack(alignment: .leading, spacing: 2) {
                                Text(s.title).font(F.round(17, .bold)).foregroundStyle(C.creme)
                                Text(s.kind == "workout" ? "Fitness" : s.kind == "hybrid" ? "Soccer and fitness" : "Technique")
                                    .font(F.round(13, .semibold)).foregroundStyle(C.muted)
                            }
                            Spacer(minLength: 0)
                            Image(systemName: "chevron.right").font(.system(size: 13, weight: .heavy)).foregroundStyle(C.muted)
                        }
                        .padding(12)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
                            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    // MARK: free session

    private var free: some View {
        VStack(alignment: .leading, spacing: 12) {
            LabKicker("TRAINED ON YOUR OWN?")
            Button { FreeStart.shared.request = FreeRequest(area: nil) } label: {
                Label("LOG A FREE SESSION", systemImage: "play.fill")
            }
            .buttonStyle(.game(.charcoal))
        }
    }
}

/// One drill: its skill's coloured icon, the name and dose (opens the drill page), and a tick on the right that
/// marks it done for today.
struct LabDrillRow: View {
    let drill: Drill
    var note: String? = nil
    var canTick = true
    @Environment(AppStore.self) private var store
    @State private var lab = Lab.shared

    var body: some View {
        let done = canTick && lab.isDone(drill.id)
        let tint = labSkillColor(drill.skill)
        HStack(spacing: 10) {
            NavigationLink(value: drill) {
                HStack(spacing: 12) {
                    // 2026-12-07: a still of the drill itself (each one looks different), the skill colour round it
                    DrillThumb(drill: drill)
                        .frame(width: 48, height: 48)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke((done ? C.muted : tint).opacity(0.7), lineWidth: 1.5))
                        .opacity(done ? 0.5 : 1)
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(drill.name).font(F.round(16, .bold)).foregroundStyle(done ? C.muted : C.creme)
                            .strikethrough(done, color: C.muted)
                        Text(note ?? LabPlan.reps(drill, store.answers) + " · " + String(localized: "\(LabPlan.minutes(drill, store.answers)) min"))
                            .font(F.round(13, .semibold)).foregroundStyle(C.muted).lineLimit(1)
                    }
                    Spacer(minLength: 0)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)

            // 2026-11-18: no tick button. Drills are done with the Start Drill timer on the drill page.
            if canTick {
                NavigationLink(value: drill) {
                    Image(systemName: done ? "checkmark.circle.fill" : "play.circle.fill")
                        .font(.system(size: 28, weight: .bold))
                        .foregroundStyle(done ? C.brand : C.brandHi)
                        .frame(width: 44, height: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(done ? "\(drill.name), done today. Train again" : "Start \(drill.name)")
            }
        }
        .padding(.vertical, 6).padding(.leading, 8).padding(.trailing, 4)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(C.char850))
    }
}

/// A ready-made session: pick a level, then tick its drills off.
struct LabSessionPage: View {
    let session: ProSession
    @State private var level = "Club"

    private var names: [String] { Library.shared.levels.map(\.name) }
    private var index: Int { names.firstIndex(of: level) ?? 0 }
    private var rows: [ProDrill] { session.levels[safe: index] ?? session.levels.last ?? [] }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Disp(session.title.uppercased(), size: 32)
                Text(Library.shared.levels[safe: index]?.line ?? "")
                    .font(F.round(15, .semibold)).foregroundStyle(C.muted)
                ScrollView(.horizontal) {
                    HStack(spacing: 8) {
                        ForEach(names, id: \.self) { n in
                            Button(n) { level = n }
                                .font(F.round(14, .bold))
                                .foregroundStyle(n == level ? Color.white : C.creme2)
                                .padding(.horizontal, 14).padding(.vertical, 9)
                                .background(Capsule().fill(n == level ? C.brand : C.char800))
                                .buttonStyle(.plain)
                        }
                    }
                }
                .scrollIndicators(.hidden)
                VStack(spacing: 10) {
                    ForEach(rows, id: \.id) { r in
                        let d = Library.shared.drill(r.id)
                        LabDrillRow(drill: d, note: String(localized: "\(r.sets ?? 3) sets") + " · \(d.reps) · " + String(localized: "\(d.min) min"))
                    }
                }
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 40)
        }
        .scrollIndicators(.hidden)
        .navigationTitle(session.title)
        .navigationBarTitleDisplayMode(.inline)
        .page()
    }
}
