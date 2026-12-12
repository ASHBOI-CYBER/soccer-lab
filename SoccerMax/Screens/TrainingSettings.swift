// Settings ? TRAINING (2026-12-12): the onboarding v5 answers that change the plan, changeable any time. A new set of
// days = new rest days, a new plan, new reminders and new fuel targets; healed injuries come off the list here.
import SwiftUI

/// The weekdays the player trains.
struct TrainingDaysPage: View {
    @Environment(AppStore.self) private var store
    @State private var days: [String] = []

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Team practice and training on your own both count. The other days are for recovery.")
                    .font(F.round(15, .medium)).foregroundStyle(C.muted)
                    .fixedSize(horizontal: false, vertical: true)
                WeekdayPicker(days: $days)
            }
            .padding(16)
        }
        .scrollIndicators(.hidden)
        .screenTitle("TRAINING DAYS")
        .page()
        .onAppear { days = store.answers.trainWeekdays ?? DAYS.filter { !LabPlan.restDays(store.answers).contains($0) } }
        .onChange(of: days) { _, d in
            guard !d.isEmpty, d != store.answers.trainWeekdays else { return }
            store.answers.trainWeekdays = d
            store.answers.trainDays = DaysStep.range(d.count)
            Lab.shared.body.trainingDays = d.count
            Task { await Reminders.refresh(store) }
        }
    }

    /// "Mon · Wed · Fri" for the Settings row.
    static func summary(_ a: Answers) -> String {
        let d = a.trainWeekdays ?? DAYS.filter { !LabPlan.restDays(a).contains($0) }
        return d.count == 7 ? String(localized: "Every day") : d.map { String(weekdayName($0).prefix(3)) }.joined(separator: " · ")
    }
}

/// Injuries the plan trains around.
struct InjuriesPage: View {
    @Environment(AppStore.self) private var store

    var body: some View {
        let picked = store.answers.injuries ?? []
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Your plan leaves out the hardest sprints, jumps and strikes for these. Take an injury off once it's healed.")
                    .font(F.round(15, .medium)).foregroundStyle(C.muted)
                    .fixedSize(horizontal: false, vertical: true)
                Choices(options: OBOptions.injury, multi: true, isOn: { o in o == "None" ? picked.isEmpty : picked.contains(o) }) { o in
                    if o == "None" {
                        store.answers.injuries = []
                    } else {
                        store.answers.injuries = picked.contains(o) ? picked.filter { $0 != o } : picked + [o]
                    }
                }
                OBNote(text: Text("This isn't medical advice. If something hurts, stop and see a doctor or physio."))
            }
            .padding(16)
        }
        .scrollIndicators(.hidden)
        .screenTitle("INJURIES")
        .page()
    }
}
