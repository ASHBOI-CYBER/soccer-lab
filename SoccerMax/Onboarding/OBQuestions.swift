// Onboarding v5 questions (2026-12-12): Socco introduces himself, then asks. Each answer is stored in English (the
// catalog translates it on screen) and changes the plan (LabPlan: blocks, fitnessKinds, fits, avoid, restDays).
import SwiftUI

// MARK: - the answers

enum OBOptions {
    static let goal: [OBChoice] = [
        OBChoice(title: "Play professionally", sub: "Chase the dream", icon: "trophy.fill", tint: C.gold),
        OBChoice(title: "Become a starter", sub: "Earn your spot", icon: "star.fill", tint: Color(hex: 0xF5C542)),
        OBChoice(title: "Reach the next level", sub: "Make the jump", icon: "chart.line.uptrend.xyaxis", tint: Color(hex: 0x4ADE80)),
        OBChoice(title: "Improve every day", sub: "Get better daily", icon: "flame.fill", tint: Color(hex: 0xFF8A3D)),
    ]
    static let foot: [OBChoice] = [
        OBChoice(title: "Right", sub: "Most of my touches", icon: "arrow.right"),
        OBChoice(title: "Left", sub: "Most of my touches", icon: "arrow.left"),
        OBChoice(title: "Both", sub: "No real difference", icon: "arrow.left.arrow.right"),
    ]
    static let style: [OBChoice] = [
        OBChoice(title: "The Speedster", sub: "Pace, dribbling, running in behind", icon: "bolt.fill", tint: Color(hex: 0xF5C542)),
        OBChoice(title: "The Technician", sub: "First touch, passing, precision", icon: "scope", tint: Color(hex: 0xFF6B6B)),
        OBChoice(title: "The Powerhouse", sub: "Strength, duels, a big shot", icon: "figure.strengthtraining.traditional", tint: Color(hex: 0x7DB8FF)),
        OBChoice(title: "The Playmaker", sub: "Vision and the killer pass", icon: "point.3.connected.trianglepath.dotted", tint: Color(hex: 0x4ADE80)),
        OBChoice(title: "The Maestro", sub: "Calm on the ball, reads the game", icon: "brain.head.profile", tint: Color(hex: 0xC084FC)),
    ]
    static let role: [OBChoice] = [
        OBChoice(title: "Starter", sub: "In the starting 11", icon: "person.fill.checkmark", tint: Color(hex: 0x4ADE80)),
        OBChoice(title: "Rotation / sub", sub: "Fighting for a spot", icon: "arrow.triangle.2.circlepath", tint: Color(hex: 0xF5C542)),
        OBChoice(title: "Bench", sub: "Hardly playing", icon: "chair.fill", tint: Color(hex: 0xFF8A3D)),
        OBChoice(title: "No team", sub: "Training to earn one", icon: "magnifyingglass", tint: C.brandHi),
    ]
    static func roleNote(_ role: String) -> String? {
        switch role {
        case "Starter": return String(localized: "Starters who keep training on their own keep their spot.")
        case "Rotation / sub", "Bench": return String(localized: "Extra work on your own, done consistently, is how players earn more minutes.")
        case "No team": return String(localized: "We'll get you ready for trials: sharp on the ball and fit enough to last.")
        default: return nil
        }
    }
    static let level: [OBChoice] = [
        OBChoice(title: "Just for fun", sub: "Kickabouts with friends", icon: "face.smiling"),
        OBChoice(title: "School team", sub: "Games for my school", icon: "graduationcap.fill"),
        OBChoice(title: "Club", sub: "A club team, every week", icon: "shield.fill"),
        OBChoice(title: "Academy", sub: "A pro club's academy", icon: "star.circle.fill"),
        OBChoice(title: "College", sub: "University or college team", icon: "building.columns.fill"),
        OBChoice(title: "Semi-pro +", sub: "Paid to play", icon: "trophy.fill"),
    ]
    static let improve: [OBChoice] = [
        OBChoice(title: "Finishing", icon: "scope", tint: Color(hex: 0xFF6B6B)),
        OBChoice(title: "First touch", icon: "circle.dotted", tint: Color(hex: 0x7DB8FF)),
        OBChoice(title: "Dribbling & 1v1s", icon: "figure.soccer", tint: Color(hex: 0xF5C542)),
        OBChoice(title: "Passing & vision", icon: "arrow.triangle.branch", tint: Color(hex: 0x4ADE80)),
        OBChoice(title: "Crossing", icon: "arrow.up.forward", tint: Color(hex: 0x38BDF8)),
        OBChoice(title: "Pace & agility", icon: "hare.fill", tint: Color(hex: 0xFF8A3D)),
        OBChoice(title: "Strength & duels", icon: "figure.strengthtraining.traditional", tint: Color(hex: 0xC084FC)),
        OBChoice(title: "Defending", icon: "shield.fill", tint: Color(hex: 0x94A3B8)),
        OBChoice(title: "Game IQ", icon: "brain.head.profile", tint: Color(hex: 0xF472B6)),
    ]
    static let space: [OBChoice] = [
        OBChoice(title: "Backyard / small space", sub: "A garden, a driveway or a yard", icon: "house.fill", tint: Color(hex: 0x4ADE80)),
        OBChoice(title: "Park or field", sub: "Grass and room to run", icon: "tree.fill", tint: Color(hex: 0x22C55E)),
        OBChoice(title: "Full pitch", sub: "Goals, lines and lots of room", icon: "sportscourt.fill", tint: C.brandHi),
        OBChoice(title: "Indoor / garage", sub: "A room, a hall or a garage", icon: "door.garage.closed", tint: Color(hex: 0x94A3B8)),
    ]
    static let gender: [OBChoice] = [
        OBChoice(title: "Male", icon: "figure.stand"),
        OBChoice(title: "Female", icon: "figure.stand.dress"),
        OBChoice(title: "Prefer not to say", icon: "person.fill.questionmark"),
    ]
    static let injury: [OBChoice] = [
        OBChoice(title: "None", sub: "Fit and ready", icon: "checkmark.shield.fill", tint: Color(hex: 0x4ADE80)),
        OBChoice(title: "Ankle", sub: "Sprain or pain", icon: "bandage.fill", tint: Color(hex: 0xFF8A3D)),
        OBChoice(title: "Hamstring", sub: "Back of the thigh", icon: "bandage.fill", tint: Color(hex: 0xFF8A3D)),
        OBChoice(title: "Knee", sub: "Sprain or pain", icon: "bandage.fill", tint: Color(hex: 0xFF8A3D)),
        OBChoice(title: "Groin", sub: "Strain or pain", icon: "bandage.fill", tint: Color(hex: 0xFF8A3D)),
        OBChoice(title: "Thigh", sub: "Quad strain or a dead leg", icon: "bandage.fill", tint: Color(hex: 0xFF8A3D)),
    ]
}

// MARK: - one answer

/// A question with one answer, picked from cards; `note` adds a line under the cards for the answer picked.
struct ChoiceStep: View {
    let ctx: OBContext
    let title: String
    var sub: String? = nil
    let options: [OBChoice]
    let key: WritableKeyPath<Answers, String?>
    var note: ((String) -> String?)? = nil
    @Environment(AppStore.self) private var store

    var body: some View {
        let value = store.answers[keyPath: key]
        OBShell(ctx: ctx, title: title, sub: sub.map { Text($0) }, canNext: value != nil) {
            VStack(alignment: .leading, spacing: 0) {
                Choices(options: options, isOn: { $0 == value }) { store.answers[keyPath: key] = $0 }
                if let value, let n = note?(value) {
                    OBNote(text: Text(n)).transition(.opacity)
                }
            }
            .animation(.snappy, value: value)
        }
    }
}

// MARK: - improve first (up to three)

struct ImproveStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store

    var body: some View {
        let picked = store.answers.improve ?? []
        OBShell(ctx: ctx, title: "What should we improve first?",
                sub: Text("Pick up to three. Your first weeks are built around them."), canNext: !picked.isEmpty) {
            PickGrid(options: OBOptions.improve, picked: picked) { store.answers.improve = $0 }
        }
    }
}

// MARK: - training weekdays

struct DaysStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store
    @State private var days: [String] = []

    var body: some View {
        OBShell(ctx: ctx, title: "Which days do you train?",
                sub: Text("Team practice and training on your own both count. The other days are for recovery."),
                canNext: !days.isEmpty, onNext: save) {
            VStack(alignment: .leading, spacing: 0) {
                WeekdayPicker(days: $days)
                OBNote(text: Text("Players who pick a number they can keep stick with it longer."))
            }
        }
        .onAppear {
            // start from what they said before, else the classic Monday, Wednesday, Friday
            days = store.answers.trainWeekdays ?? DAYS.filter { !LabPlan.restDays(store.answers).contains($0) }
        }
    }

    private func save() {
        store.answers.trainWeekdays = days
        store.answers.trainDays = Self.range(days.count)
        ctx.next()
    }

    /// The old range answer that matches a number of days (kept for anything that still reads it).
    static func range(_ n: Int) -> String {
        switch n { case ...2: return "1-2 days"; case 3...4: return "3-4 days"; case 5...6: return "5-6 days"; default: return "Every day" }
    }
}

// MARK: - injuries

struct InjuryStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store

    var body: some View {
        let picked = store.answers.injuries
        OBShell(ctx: ctx, title: "Any injuries I should know about?",
                sub: Text("Your plan trains around them, never through them."), canNext: picked != nil) {
            VStack(alignment: .leading, spacing: 0) {
                Choices(options: OBOptions.injury, multi: true, isOn: { o in
                    o == "None" ? picked?.isEmpty == true : picked?.contains(o) == true
                }) { o in
                    let now = picked ?? []
                    if o == "None" { store.answers.injuries = [] }
                    else { store.answers.injuries = now.contains(o) ? now.filter { $0 != o } : now + [o] }
                }
                OBNote(text: Text("This isn't medical advice. If something hurts, stop and see a doctor or physio."))
            }
        }
    }
}

// MARK: - meet Socco

/// Socco introduces himself before the first question.
struct MeetSocco: View {
    let ctx: OBContext
    @State private var talking = true
    @State private var shown = false

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 12) {
                SlowBack(action: ctx.back)
                Spacer()
                LangChip()
            }
            .padding(.horizontal, 16).padding(.top, 4)
            Spacer(minLength: 10)
            ZStack {
                Circle().fill(RadialGradient(colors: [C.brand.opacity(0.55), C.brand.opacity(0.08), .clear],
                                             center: .center, startRadius: 10, endRadius: 170))
                    .frame(width: 340, height: 340)
                Circle().stroke(LinearGradient(colors: [C.brandHi, C.brand.opacity(0.2)], startPoint: .top, endPoint: .bottom), lineWidth: 3)
                    .frame(width: 236, height: 236)
                MascotVideo(talking: talking)
                    .frame(width: 210, height: 210)
                    .scaleEffect(shown ? 1 : 0.6)
                    .opacity(shown ? 1 : 0)
            }
            .accessibilityHidden(true)
            VStack(spacing: 10) {
                Text("Hi, I'm Socco.")
                    .font(.system(size: 30, weight: .heavy)).foregroundStyle(C.brandHi)
                Text("Let's build your training plan.")
                    .font(.system(size: 26, weight: .heavy)).foregroundStyle(C.creme)
                Text("A few quick questions about how you play, and I'll make a plan that fits your position, your days and your goals.")
                    .font(F.round(16, .medium)).foregroundStyle(C.muted)
                    .padding(.top, 4)
            }
            .multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, 28)
            .opacity(shown ? 1 : 0)
            .offset(y: shown ? 0 : 14)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 10)
        }
        .dock {
            Button("Let's go") { ctx.next() }.buttonStyle(.gameLarge(.brand, feel: .kick))
        }
        .task {
            withAnimation(.spring(response: 0.6, dampingFraction: 0.7)) { shown = true }
            Haptics.play(.land)
            try? await Task.sleep(for: .seconds(2.4))
            talking = false
        }
    }
}

// MARK: - why a plan

/// Between the two sets of questions: what training with a plan changes, against random drills. No numbers it
/// can't back up: the bars are a picture, and the three rows are what the app really does.
struct PlanProofStep: View {
    let ctx: OBContext
    @Environment(AppStore.self) private var store
    @State private var grown = false

    var body: some View {
        let a = store.answers
        OBShell(ctx: ctx, title: "Make every session count.", sub: Text("Most players train without a plan. You won't."), socco: false) {
            VStack(spacing: 22) {
                HStack(alignment: .bottom, spacing: 18) {
                    bar(height: 70, label: "Random drills", tint: AnyShapeStyle(C.char700), icon: "shuffle")
                    bar(height: 190, label: "Your Soccer Lab plan",
                        tint: AnyShapeStyle(LinearGradient(colors: [C.brandHi, C.brand, C.brandMid], startPoint: .top, endPoint: .bottom)),
                        icon: "checkmark.seal.fill")
                }
                .frame(height: 250, alignment: .bottom)
                .padding(.horizontal, 10)
                VStack(alignment: .leading, spacing: 14) {
                    row("target", String(localized: "A focus every day, made for your position"))
                    row("chart.line.uptrend.xyaxis", String(localized: "Gets harder as you get better"))
                    row("calendar", String(localized: "Fits the days you can train"))
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char800)
                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
            }
        }
        .onAppear { withAnimation(.spring(response: 0.9, dampingFraction: 0.75).delay(0.2)) { grown = true } }
    }

    private func bar(height: CGFloat, label: String, tint: AnyShapeStyle, icon: String) -> some View {
        VStack(spacing: 10) {
            Image(systemName: icon).font(.system(size: 20, weight: .bold))
                .foregroundStyle(height > 100 ? C.brandHi : C.muted)
                .opacity(grown ? 1 : 0)
            RoundedRectangle(cornerRadius: 18, style: .continuous).fill(tint)
                .frame(height: grown ? height : 8)
                .shadow(color: height > 100 ? C.brand.opacity(0.5) : .clear, radius: 18)
            Text(label).font(F.round(14, .bold)).foregroundStyle(height > 100 ? C.creme : C.muted)
                .multilineTextAlignment(.center).lineLimit(2)
                .frame(height: 38, alignment: .top)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(label)
    }

    private func row(_ icon: String, _ text: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon).font(.system(size: 15, weight: .bold)).foregroundStyle(C.brandHi)
                .frame(width: 34, height: 34).background(Circle().fill(C.brand.opacity(0.16)))
            Text(text).font(F.round(15, .semibold)).foregroundStyle(C.creme)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
    }
}
