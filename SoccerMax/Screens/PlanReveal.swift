// The last steps of onboarding (2026-11-21).
//   AGREE   the player confirms the basics (age, training safety, AI, terms). Moved from the start to just before the
//           account and the paywall in onboarding v5 (2026-12-12, user: "the consent form goes last, before the paywall").
//   BUILD   after the account: a short "we're building your plan" sequence, a ring counting to 100% while each step
//           ticks off. It is a presentation of work the app really does (the plan comes from their answers).
//   READY   "your plan is ready": their position, level, goal, training days and the three skills the plan trains
//           first, then the paywall. Fasih: "making your plan and then paywall".
// Nothing here claims reviews, user counts or results the app doesn't have.
import SwiftUI

// MARK: - agree

struct AgreeStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store
    @State private var age = false
    @State private var safety = false
    @State private var terms = false

    var body: some View {
        OBShell(ctx: ctx, title: "One last thing", sub: Text("Please read and tick each one before you start."),
                cta: "I agree", canNext: age && safety && terms,
                onNext: {
                    store.answers.agreedAt = Date()
                    ctx.next()
                }, socco: false) {
            VStack(alignment: .leading, spacing: 12) {
                tick($age, "I'm 13 or older, or I use Soccer Lab with a parent or guardian's permission.")
                tick($safety, "I train at my own risk. I'll warm up, train in a safe space, and stop if anything hurts.")
                tick($terms, "I understand AI answers can be wrong and aren't medical or dietary advice, and I agree to the Terms of Use and Privacy Policy.")
                HStack(spacing: 18) {
                    Link("Terms of Use", destination: Legal.terms)
                    Link("Privacy Policy", destination: Legal.privacy)
                }
                .font(F.round(15, .bold)).foregroundStyle(C.brandHi)
                .padding(.top, 4)
            }
        }
    }

    private func tick(_ on: Binding<Bool>, _ text: String) -> some View {
        Button { on.wrappedValue.toggle(); Haptics.play(on.wrappedValue ? .pop : .unlatch) } label: {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: on.wrappedValue ? "checkmark.square.fill" : "square")
                    .font(.system(size: 24, weight: .semibold))
                    .foregroundStyle(on.wrappedValue ? C.brand : C.muted)
                Text(text).font(F.round(16, .medium)).foregroundStyle(C.creme)
                    .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
            }
            .padding(14)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(C.char800)
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .stroke(on.wrappedValue ? C.brand.opacity(0.6) : C.line, lineWidth: 1)))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on.wrappedValue ? .isSelected : [])
    }
}

// MARK: - build

struct BuildPlanStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store
    @State private var progress = 0.0
    @State private var done = false

    private var steps: [String] {
        let a = store.answers
        return ["Reading your answers", String(localized: "Looking at your position: \(lower(a.positionName))"),
                a.playStyle.map { String(localized: "Matching your style: \(lower(tr($0)))") } ?? "Picking your focus skills",
                "Fitting drills to your space", "Planning your training days", "Setting the difficulty", "Locking in your plan"]
    }

    var body: some View {
        let n = store.answers.firstName
        let reached = Int(progress * Double(steps.count))
        VStack(spacing: 22) {
            Spacer(minLength: 20)
            ZStack {
                Circle().stroke(C.char800, lineWidth: 10)
                Circle().trim(from: 0, to: progress)
                    .stroke(LinearGradient(colors: [C.brandHi, C.brand], startPoint: .top, endPoint: .bottom),
                            style: StrokeStyle(lineWidth: 10, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                if done {
                    VStack(spacing: 2) {
                        Image(systemName: "checkmark").font(.system(size: 44, weight: .heavy)).foregroundStyle(C.brandHi)
                        Text("READY").font(F.round(12, .heavy)).kerning(1.4).foregroundStyle(C.brandHi)
                    }
                } else {
                    Text("\(Int(progress * 100))%").font(.system(size: 44, weight: .heavy, design: .rounded))
                        .foregroundStyle(C.creme).monospacedDigit().contentTransition(.numericText())
                }
            }
            .frame(width: 170, height: 170)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(done ? "Your plan is ready" : "Building your plan, \(Int(progress * 100)) percent")
            VStack(spacing: 6) {
                (Text("\(n), ").foregroundStyle(C.brandHi) + Text("we're building your plan").foregroundStyle(C.creme))
                    .font(.system(size: 24, weight: .bold)).multilineTextAlignment(.center)
                Text(done ? "All set." : steps[min(reached, steps.count - 1)] + "…")
                    .font(F.round(15, .semibold)).foregroundStyle(C.brandHi)
            }
            VStack(alignment: .leading, spacing: 12) {
                ForEach(steps.indices, id: \.self) { i in
                    let state = i < reached || done ? 2 : i == reached ? 1 : 0
                    HStack(spacing: 12) {
                        ZStack {
                            Circle().fill(state == 2 ? C.brand : C.char800).frame(width: 22, height: 22)
                            if state == 2 { Image(systemName: "checkmark").font(.system(size: 11, weight: .heavy)).foregroundStyle(.white) }
                            if state == 1 { ProgressView().controlSize(.mini).tint(C.brandHi) }
                        }
                        Text(steps[i]).font(F.round(15, .semibold))
                            .foregroundStyle(state == 0 ? C.char600 : C.creme)
                        Spacer(minLength: 0)
                    }
                }
            }
            .padding(.horizontal, 30)
            Spacer(minLength: 20)
        }
        .padding(.horizontal, 20)
        .task {
            // about seven seconds, a little uneven so it reads as work being done
            let stops: [Double] = [0.08, 0.17, 0.29, 0.41, 0.52, 0.63, 0.71, 0.80, 0.88, 0.94, 1.0]
            for p in stops {
                try? await Task.sleep(for: .milliseconds(Int.random(in: 480...820)))
                if Task.isCancelled { return }
                withAnimation(.easeInOut(duration: 0.45)) { progress = p }
                Haptics.play(.stud)
            }
            withAnimation(.snappy) { done = true }
            Haptics.play(.goal)
            try? await Task.sleep(for: .milliseconds(900))
            if !Task.isCancelled { ctx.next() }
        }
    }
}

// MARK: - ready

/// "Your plan is ready" (v5, 2026-12-12): the date the first block ends, a predicted-progress picture that draws itself,
/// the plan in one card (built from their answers), and the three skills it trains first. Then the consent page.
struct PlanReadyStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store
    @State private var drawn = false

    var body: some View {
        let a = store.answers
        let target = Calendar.current.date(byAdding: .day, value: 28, to: Date()) ?? Date()
        OBShell(ctx: ctx, title: String(localized: "\(a.firstName), your plan is ready"), cta: "Start my plan", socco: false) {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Your first block runs until").font(F.round(14, .semibold)).foregroundStyle(C.muted)
                    Text(target.formatted(.dateTime.day().month(.wide).year().locale(Lang.locale)))
                        .font(.system(size: 28, weight: .heavy)).foregroundStyle(C.brandHi)
                }
                PredictedGrowth(drawn: drawn, days: a.trainingDaysPerWeek)
                planCard(a)
                trainsFirst(a)
            }
        }
        .onAppear { withAnimation(.easeOut(duration: 1.4).delay(0.3)) { drawn = true } }
    }

    private func planCard(_ a: Answers) -> some View {
        let days = (a.trainWeekdays ?? []).map { String(weekdayName($0).prefix(3)) }.joined(separator: " · ")
        return VStack(spacing: 0) {
            row("Position", a.positionName)
            if let s = a.playStyle { row("Play style", tr(s)) }
            if let g = a.goal { row("Main goal", tr(g)) }
            row("Training", days.isEmpty ? String(localized: "\(a.trainingDaysPerWeek) days a week") : days)
            if let s = a.space { row("Where", tr(s)) }
            if let i = a.injuries, !i.isEmpty { row("Training around", i.map { tr($0) }.joined(separator: ", ")) }
        }
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
    }

    private func trainsFirst(_ a: Answers) -> some View {
        let focus = PlanReadyStep.focus(a)
        return VStack(alignment: .leading, spacing: 12) {
            Text("What your plan trains first").font(F.round(15, .bold)).foregroundStyle(C.creme)
            ForEach(Array(focus.enumerated()), id: \.offset) { i, s in
                HStack(spacing: 12) {
                    Text("\(i + 1)").font(F.round(13, .heavy)).foregroundStyle(.white)
                        .frame(width: 24, height: 24).background(Circle().fill(i == 0 ? C.brand : C.char600))
                    Text(tr(s)).font(F.round(16, .bold)).foregroundStyle(C.creme)
                    Spacer()
                    Capsule().fill(C.char700).frame(width: 90, height: 8)
                        .overlay(alignment: .leading) {
                            Capsule().fill(C.brand).frame(width: drawn ? 90 * [0.9, 0.7, 0.5][i] : 0, height: 8)
                        }
                }
            }
            Text(a.improve?.isEmpty == false
                 ? String(localized: "From what you asked for and what your position needs. Every session mixes them with ball work everyone needs.")
                 : String(localized: "Picked for your position (\(lower(a.positionName))). Your daily sessions mix these with ball work everyone needs."))
                .font(F.round(13, .medium)).foregroundStyle(C.muted).fixedSize(horizontal: false, vertical: true)
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char850)
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
    }

    private func row(_ k: String, _ v: String) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(k).font(F.round(15, .semibold)).foregroundStyle(C.muted)
            Spacer(minLength: 12)
            Text(verbatim: v).font(F.round(15, .bold)).foregroundStyle(C.creme).multilineTextAlignment(.trailing)
        }
        .padding(.horizontal, 16).padding(.vertical, 12)
    }

    private static let nice = ["First touch": "First Touch", "Ball mastery": "Ball Mastery", "Core": "Core Strength", "Runs": "Speed",
                               "Fitness": "Power"]

    /// The three skills the plan leads with: their own picks woven into the position's rotation (LabPlan.blocks).
    static func focus(_ a: Answers) -> [String] {
        var out: [String] = []
        for s in LabPlan.blocks(a) where !out.contains(nice[s] ?? s) { out.append(nice[s] ?? s) }
        return Array((out + ["Ball Mastery", "First Touch", "Speed"]).prefix(3))
    }

    /// The position-only version (older callers).
    static func focus(_ position: String) -> [String] {
        var a = Answers()
        a.position = position
        return focus(a)
    }
}

/// A picture of steady training with the plan against training alone, over the first block. It draws itself in, and
/// says plainly that it is an illustration.
struct PredictedGrowth: View {
    let drawn: Bool
    let days: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Your predicted progress").font(F.round(15, .bold)).foregroundStyle(C.creme)
                Spacer()
                Text("\(days) days/week").font(F.round(12, .semibold)).foregroundStyle(C.muted)
            }
            ZStack(alignment: .topLeading) {
                GrowthLine(steep: false).trim(from: 0, to: drawn ? 1 : 0)
                    .stroke(C.muted.opacity(0.7), style: StrokeStyle(lineWidth: 2, lineCap: .round, dash: [6, 6]))
                GrowthLine(steep: true).trim(from: 0, to: drawn ? 1 : 0)
                    .stroke(LinearGradient(colors: [C.brand, C.brandHi], startPoint: .leading, endPoint: .trailing),
                            style: StrokeStyle(lineWidth: 4, lineCap: .round))
                    .shadow(color: C.brand.opacity(0.6), radius: 8)
            }
            .frame(height: 96)
            HStack {
                Text("Today"); Spacer(); Text("Week 2"); Spacer(); Text("Week 4")
            }
            .font(F.round(11, .bold)).foregroundStyle(C.muted)
            HStack(spacing: 14) {
                legend(C.brand, "With your plan")
                legend(C.muted, "Training alone")
                Spacer(minLength: 0)
            }
            Text("An illustration of steady training with a plan, not a promise.")
                .font(F.round(10, .medium)).foregroundStyle(C.char600)
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
        .accessibilityElement(children: .combine)
    }

    private func legend(_ c: Color, _ t: LocalizedStringKey) -> some View {
        HStack(spacing: 6) {
            Circle().fill(c).frame(width: 8, height: 8)
            Text(t).font(F.round(12, .semibold)).foregroundStyle(C.creme2)
        }
    }
}

/// The two progress lines: a steady climb with the plan, a slow one without.
struct GrowthLine: Shape {
    let steep: Bool
    func path(in r: CGRect) -> Path {
        var p = Path()
        for i in 0...40 {
            let pt = Self.point(steep: steep, x: Double(i) / 40, in: r)
            if i == 0 { p.move(to: pt) } else { p.addLine(to: pt) }
        }
        return p
    }

    /// Where the line is at x (0...1) inside r.
    static func point(steep: Bool, x: Double, in r: CGRect) -> CGPoint {
        let y: Double = steep ? 0.9 - 0.8 * (x + 0.05 * sin(x * 9) * x) : 0.9 - 0.25 * x
        return CGPoint(x: r.minX + CGFloat(x) * r.width, y: r.minY + CGFloat(min(1, max(0, y))) * r.height)
    }
}
