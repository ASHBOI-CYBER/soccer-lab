// REMINDERS (v2, 2026-11-19). Local notifications only: nothing is sent from a server, and nothing leaves the phone.
// Asked for once in onboarding (NotifyStep) and switched on/off in Settings → Streak reminders.
//   1. SOCCO, ONCE A DAY  (2026-12-07) the mascot's own voice, never more than one a day, for the next two weeks:
//                     5 PM on training days, named after that day's session; 11 AM on recovery days (rest, stretch,
//                     sleep); 9 AM on the player's match day (2026-12-03); the first training day of a new week asks
//                     for the weekly check-in instead. Lines rotate by date (Socco below), so they don't repeat daily.
//   2. STREAK         the evening before the streak goes out (AirStreak.deadline), if today hasn't counted yet.
//   3. FREE TRIAL     a day before an Apple free trial turns into the first payment.
//   4. PLAN WAITING   (2026-12-12) finished onboarding, saw the paywall, didn't subscribe: Socco reminds them their plan
//                     is ready, 5 times over a week after the first paywall view (2 h, then days 1, 2, 4, 7 at 17:30),
//                     then never again. Only with the reminders they switched on in onboarding. No prices, no offers.
// The list is rebuilt every time the app opens or closes (`refresh`), so it always matches the plan and the streak.
// iOS keeps at most 64 pending notifications per app; this schedules at most 30.
import UIKit
import UserNotifications

enum Reminders {
    private static let dayCount = 14
    private static var ids: [String] {
        (0..<dayCount).map { "train-\($0)" } + (0..<dayCount).map { "match-\($0)" } + ["streak-end", "trial-end"] + (0..<waitCount).map { "plan-wait-\($0)" }
    }
    private static let waitCount = 5
    private static let paywallKey = "sm.paywall.first"

    /// The first time any paywall showed (the clock for the plan-waiting reminders).
    static func paywallSeen() {
        Tour.paywallSeen()   // whoever gets in from here is shown around (UI/Tour.swift)
        if UserDefaults.standard.object(forKey: paywallKey) == nil { UserDefaults.standard.set(Date(), forKey: paywallKey) }
    }

    /// Asks iOS (the system prompt only ever shows once) and schedules. false = not allowed.
    @MainActor
    static func turnOn(_ store: AppStore) async -> Bool {
        let ok = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])) ?? false
        guard ok else { return false }
        store.answers.notify = true
        await refresh(store)
        return true
    }

    static func turnOff() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ids)
    }

    /// iOS said no earlier: only the Settings app can change it.
    static func denied() async -> Bool {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus == .denied
    }

    /// Rebuilds every pending reminder from the plan, the streak and the subscription. Does nothing unless the player
    /// switched reminders on and iOS still allows them.
    @MainActor
    static func refresh(_ store: AppStore) async {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: ids)
        guard store.answers.notify == true,
              await center.notificationSettings().authorizationStatus == .authorized else { return }
        let a = store.answers
        let cal = Calendar.current
        let now = Date()

        // 4. onboarded but never subscribed: their sessions are locked, so the plan-waiting nudges replace the rest
        if store.onboarded, !Purchases.shared.hasAccess {
            if let first = UserDefaults.standard.object(forKey: paywallKey) as? Date {
                let focus = LabPlan.weekFocus(a)
                for i in 0..<waitCount {
                    let at: Date?
                    if i == 0 {
                        at = first.addingTimeInterval(2 * 3600)
                    } else {
                        let day = [1, 2, 4, 7][i - 1]
                        at = cal.date(byAdding: .day, value: day, to: cal.startOfDay(for: first))
                            .flatMap { cal.date(bySettingHour: 17, minute: 30, second: 0, of: $0) }
                    }
                    guard let at, at > now else { continue }
                    let (t, b) = Socco.waiting(a.firstName, focus, i)
                    await add("plan-wait-\(i)", at: at, title: t, body: b)
                }
            }
            return
        }

        // 1. one Socco message a day (2026-12-07): the training day's session at 5 PM, a rest-day line at 11 AM, the
        //    match-day note at 9 AM; on the first day of a new week, the check-in. Never more than one a day.
        for i in 0..<dayCount {
            guard let day = cal.date(byAdding: .day, value: i, to: cal.startOfDay(for: now)) else { continue }
            let kind = LabPlan.kind(todayKey(day), a)
            let n = Socco.seed(day)
            if kind == .match {
                if let at = cal.date(bySettingHour: 9, minute: 0, second: 0, of: day), at > now {
                    let (t, b) = Socco.match(a.firstName, n)
                    await add("match-\(i)", at: at, title: t, body: b)
                }
                continue
            }
            if kind == .rest || kind == .afterMatch {
                guard let at = cal.date(bySettingHour: 11, minute: 0, second: 0, of: day), at > now else { continue }
                let (t, b) = Socco.rest(a.firstName, n, afterMatch: kind == .afterMatch)
                await add("train-\(i)", at: at, title: t, body: b)
                continue
            }
            guard let at = cal.date(bySettingHour: 17, minute: 0, second: 0, of: day), at > now else { continue }
            // today's is skipped once training has started (they don't need telling)
            if i == 0, !(Lab.shared.done[Lab.shared.today] ?? []).isEmpty { continue }
            let drills = LabPlan.session(a, date: day)
            let minutes = drills.reduce(0) { $0 + LabPlan.minutes($1, a) }
            let title = LabPlan.dayTitle(a, date: day)
            let w = LabPlan.week(of: day)
            let msg: (String, String)
            if kind == .sharpen {
                msg = Socco.sharpen(a.firstName, minutes, n)
            } else if w >= 2, todayKey(day) == firstTrainingDay(a), (a.checkedWeek ?? 0) < w {
                msg = Socco.checkIn(a.firstName, w - 1)
            } else {
                msg = Socco.training(a.firstName, title, minutes, drills.count, n)
            }
            await add("train-\(i)", at: at, title: msg.0, body: msg.1)
        }

        // 2. the streak is about to go out
        let air = store.air
        if air.alive, !air.keptToday, let end = air.deadline {
            let warn = end.addingTimeInterval(-5 * 3600)
            if warn > now {
                await add("streak-end", at: warn, title: String(localized: "Your \(air.days)-day streak ends tonight"),
                          body: String(localized: "10 minutes of training keeps it alive."))
            }
        }

        // 3. the free trial is about to become a paid plan
        if let e = Purchases.shared.entitlement, e.isActive, e.periodType == .trial, e.willRenew, let end = e.expirationDate {
            let warn = end.addingTimeInterval(-24 * 3600)
            if warn > now {
                await add("trial-end", at: warn, title: "Your free trial ends tomorrow",
                          body: "Your Soccer Lab plan starts then. You can manage it in Settings, under your name, Subscriptions.")
            }
        }
    }

    /// The first weekday the player trains (the week's first session).
    private static func firstTrainingDay(_ a: Answers) -> String {
        let rest = LabPlan.restDays(a)
        return DAYS.first { !rest.contains($0) } ?? "Mon"
    }

    private static func add(_ id: String, at date: Date, title: String, body: String) async {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        let parts = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: date)
        try? await UNUserNotificationCenter.current().add(
            UNNotificationRequest(identifier: id, content: content,
                                  trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
    }
}

/// Socco's voice for the reminders (2026-12-07, user: "Socco gives notifications like a personality, max one a day").
/// Warm, a bit cheeky, always short. Each list rotates by date so the same line doesn't come two days running.
enum Socco {
    /// A number for the day (the same all day).
    static func seed(_ d: Date) -> Int { Calendar.current.ordinality(of: .day, in: .era, for: d) ?? 0 }

    /// The plan is built but they haven't started (onboarded, no subscription). In order, one each time.
    static func waiting(_ name: String, _ focus: String, _ n: Int) -> (String, String) {
        let lines: [(String, String)] = [
            (String(localized: "Your plan is ready, \(name) ⚽"),
             String(localized: "Day 1 is \(focus). I've set up the cones. Tap to start.")),
            (String(localized: "Socco here, \(name) 👋"),
             String(localized: "Your first \(focus) session is still waiting. Today's a good day to start.")),
            (String(localized: "Your plan misses you"),
             String(localized: "Every session is built for your position. Ready when you are, \(name).")),
            (String(localized: "I saved your plan, \(name)"),
             String(localized: "Your days, your space, your goals. It's all still here. Come and start it.")),
            (String(localized: "One last nudge from me"),
             String(localized: "Your plan is still here, \(name). After this I'll stop asking. Promise.")),
        ]
        return lines[min(n, lines.count - 1)]
    }

    static func training(_ name: String, _ title: String, _ minutes: Int, _ count: Int, _ n: Int) -> (String, String) {
        let lines: [(String, String)] = [
            (String(localized: "Socco here, \(name) 👋"),
             String(localized: "\(title) is on today. \(minutes) minutes. I've warmed up already, have you?")),
            (String(localized: "Boots on, \(name)!"),
             String(localized: "Today: \(title). \(count) drills, \(minutes) minutes. Let's make the ball do what you say.")),
            (String(localized: "I've been bouncing all day"),
             String(localized: "Waiting for you, \(name). \(title), \(minutes) minutes. Ready when you are.")),
            (String(localized: "Psst... training time ⚽"),
             String(localized: "\(title) today. Do it now and tomorrow-you says thanks.")),
            (String(localized: "Socco's whistle: PEEP!"),
             String(localized: "\(minutes) minutes of \(title). Small steps, big player. Go!")),
            (String(localized: "Your plan misses you"),
             String(localized: "\(title) is ready, \(name). Just \(minutes) minutes. I'll count the touches.")),
        ]
        return lines[n % lines.count]
    }

    static func rest(_ name: String, _ n: Int, afterMatch: Bool) -> (String, String) {
        if afterMatch {
            return (String(localized: "Good game yesterday, \(name)?"),
                    String(localized: "Today is for your legs: a walk, a stretch, lots of water. I'm resting too. Sort of."))
        }
        let lines: [(String, String)] = [
            (String(localized: "Rest day, \(name) 😴"),
             String(localized: "Even I stop bouncing sometimes. Stretch, drink water, sleep well. Tomorrow we go again.")),
            (String(localized: "Socco's tip of the day"),
             String(localized: "Muscles get stronger on rest days, not training days. Put your feet up.")),
            (String(localized: "Recovery mode: ON"),
             String(localized: "Ten minutes of stretching today keeps the hamstrings happy. Your plan has some ready.")),
            (String(localized: "No training today"),
             String(localized: "But nobody said you can't juggle while the kettle boils. Just saying. 😄")),
            (String(localized: "Fuel check, \(name)"),
             String(localized: "Rest days still need good food. Protein, carbs, fruit, water. I'll have a pizza. Joking.")),
        ]
        return lines[n % lines.count]
    }

    static func match(_ name: String, _ n: Int) -> (String, String) {
        let lines: [(String, String)] = [
            (String(localized: "Match day, \(name)! ⚽"),
             String(localized: "Eat 3 to 4 hours before kick-off, drink water, pack your kit and warm up well. Socco believes in you!")),
            (String(localized: "It's game day!"),
             String(localized: "Warm up properly, play brave, have fun. Tell me how it went after. Good luck, \(name)!")),
        ]
        return lines[n % lines.count]
    }

    static func sharpen(_ name: String, _ minutes: Int, _ n: Int) -> (String, String) {
        (String(localized: "Match tomorrow, \(name)"),
         String(localized: "Just a light \(minutes)-minute session today. Sharp touches, fresh legs. Save the rest for the game."))
    }

    static func checkIn(_ name: String, _ week: Int) -> (String, String) {
        (String(localized: "Week \(week) done! 🎉"),
         String(localized: "How did it feel, \(name)? Tell me in Training and I'll make this week harder or easier."))
    }
}
