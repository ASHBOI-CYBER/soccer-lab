// WEEKLY CHECK-IN (2026-12-07). From week 2 on, the first time the player opens Training in a new week, Socco asks how
// last week felt, once for the skill drills and once for the fitness work: Too easy / Just right / Too hard. Each answer
// moves that side one level (1...5): harder drills are picked (LabPlan.pool) and fitness drills get a set more or
// less (LabPlan.reps). Answers.checkedWeek stops it asking twice in a week; the Difficulty card on the plan opens it
// again any time after the first week. Test builds: `-route tab:training:checkin` opens it.
import SwiftUI

struct WeeklyCheckIn: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    /// The week being asked about (the one that just ended).
    let week: Int
    @State private var skill: Int?
    @State private var fitness: Int?

    private let options: [(Int, String, String)] = [(1, "Too easy", "hare.fill"), (0, "Just right", "checkmark"), (-1, "Too hard", "tortoise.fill")]

    var body: some View {
        let a = store.answers
        VStack(alignment: .leading, spacing: 22) {
            HStack {
                Spacer()
                Button { later() } label: {
                    Image(systemName: "xmark").font(.system(size: 15, weight: .bold)).foregroundStyle(C.creme)
                        .frame(width: 40, height: 40).background(Circle().fill(C.char800))
                }
                .accessibilityLabel("Close")
            }
            MascotSays(text: String(localized: "Week \(week) done! How did it feel?"), size: 96, font: F.display(21))
            question("SKILL DRILLS", level: LabPlan.skillLevel(a), pick: $skill)
            question("FITNESS", level: LabPlan.fitnessLevel(a), pick: $fitness)
            Text("I'll make next week harder or easier from your answers. You can change it any time on the plan.")
                .font(F.round(14, .semibold)).foregroundStyle(C.muted)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
            Button { save() } label: { Text("Update my plan") }
                .buttonStyle(.gameLarge(.brand, feel: .goal))
                .disabled(skill == nil || fitness == nil)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 16)
        .background(C.char900.ignoresSafeArea())
    }

    private func question(_ title: LocalizedStringKey, level: Int, pick: Binding<Int?>) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(title).font(F.round(13, .heavy)).kerning(1.3).foregroundStyle(C.brandHi)
                Spacer()
                Text("Level \(level) of 5").font(F.round(13, .bold)).foregroundStyle(C.muted)
            }
            HStack(spacing: 8) {
                ForEach(options, id: \.0) { option in
                    let (value, label, icon) = option
                    let on = pick.wrappedValue == value
                    Button {
                        Haptics.play(.stud)
                        withAnimation(.snappy) { pick.wrappedValue = value }
                    } label: {
                        VStack(spacing: 6) {
                            Image(systemName: icon).font(.system(size: 20, weight: .bold))
                            Text(LocalizedStringKey(label)).font(F.round(14, .bold)).lineLimit(1).minimumScaleFactor(0.8)
                        }
                        .foregroundStyle(on ? Color.white : C.creme)
                        .frame(maxWidth: .infinity, minHeight: 74)
                        .background(RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .fill(on ? AnyShapeStyle(LinearGradient(colors: [C.brandHi, C.brand], startPoint: .top, endPoint: .bottom)) : AnyShapeStyle(C.char800))
                            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(on ? Color.clear : C.line, lineWidth: 1)))
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
        }
    }

    private func save() {
        func moved(_ shift: Int?, _ by: Int, _ level: Int) -> Int {
            // stay inside levels 1...5: a shift that would go past the end is not kept
            let next = max(1, min(5, level + by))
            return (shift ?? 0) + (next - level)
        }
        let a = store.answers
        store.answers.skillShift = moved(a.skillShift, skill ?? 0, LabPlan.skillLevel(a))
        store.answers.fitnessShift = moved(a.fitnessShift, fitness ?? 0, LabPlan.fitnessLevel(a))
        store.answers.checkedWeek = LabPlan.week()
        Haptics.play(.goal)
        Task { await Reminders.refresh(store) }
        dismiss()
    }

    /// Closing without answers still counts as asked this week (no nagging); the plan's Difficulty card reopens it.
    private func later() {
        store.answers.checkedWeek = LabPlan.week()
        dismiss()
    }
}

/// The plan's "Difficulty" card (after the first week): both levels, tap to check in again.
struct DifficultyCard: View {
    @Environment(AppStore.self) private var store
    let open: () -> Void

    var body: some View {
        let a = store.answers
        Button(action: open) {
            HStack(spacing: 12) {
                Image(systemName: "slider.horizontal.3").font(.system(size: 16, weight: .bold)).foregroundStyle(C.brandHi)
                    .frame(width: 34, height: 34).background(Circle().fill(C.brand.opacity(0.18)))
                VStack(alignment: .leading, spacing: 1) {
                    Text("Difficulty").font(F.round(15, .bold)).foregroundStyle(C.creme)
                    Text("Drills level \(LabPlan.skillLevel(a)) · Fitness level \(LabPlan.fitnessLevel(a))")
                        .font(F.round(12, .semibold)).foregroundStyle(C.muted).lineLimit(1).minimumScaleFactor(0.8)
                }
                Spacer(minLength: 0)
                Text("Change").font(F.round(14, .bold)).foregroundStyle(C.brandHi)
            }
            .padding(.vertical, 8).padding(.leading, 8).padding(.trailing, 12)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(C.char800)
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(C.line, lineWidth: 1)))
        }
        .buttonStyle(.plain)
    }
}
