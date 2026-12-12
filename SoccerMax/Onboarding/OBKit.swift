// Onboarding v5 building blocks (2026-12-12): Socco asking the question, answer cards with a line under each, a
// pick-up-to-three grid, the language chip in the top corner and the training-weekday picker.
import SwiftUI

// MARK: - Socco asks

/// The page's question, asked by Socco: the mascot on the left, the question typed into a bubble, the reason under it.
struct SoccoAsks: View {
    let title: String
    var sub: Text? = nil

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            MascotSays(text: tr(title), size: 76, font: .system(size: 19, weight: .bold))
            if let sub {
                sub.font(F.round(15, .medium)).foregroundStyle(C.muted)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.leading, 4)
            }
        }
    }
}

// MARK: - language chip

extension Lang {
    /// The flag shown beside a language.
    static func flag(_ code: String) -> String {
        switch code {
        case "de": return "🇩🇪"
        case "nl": return "🇳🇱"
        case "pt": return "🇧🇷"
        case "es": return "🇪🇸"
        case "fr": return "🇫🇷"
        case "it": return "🇮🇹"
        default: return "🇬🇧"
        }
    }
}

/// Top-right corner of every onboarding page: the app's language, tap to switch it there and then.
struct LangChip: View {
    @State private var lang = LangState.shared

    var body: some View {
        Menu {
            ForEach(Lang.all, id: \.code) { l in
                Button {
                    Lang.use(l.code)
                    Haptics.play(.pop)
                } label: {
                    if l.code == lang.code {
                        Label { Text(verbatim: l.name) } icon: { Image(systemName: "checkmark") }
                    } else {
                        Text(verbatim: "\(Lang.flag(l.code))  \(l.name)")
                    }
                }
            }
        } label: {
            HStack(spacing: 5) {
                Text(verbatim: Lang.flag(lang.code)).font(.system(size: 15))
                Text(verbatim: lang.code.uppercased()).font(F.round(13, .bold))
                Image(systemName: "chevron.down").font(.system(size: 9, weight: .bold))
            }
            .foregroundStyle(C.creme)
            .padding(.horizontal, 10)
            .frame(height: 32)
            .background(Capsule().fill(C.char800).overlay(Capsule().stroke(C.line, lineWidth: 1)))
            .contentShape(Capsule())
        }
        .accessibilityLabel("Language")
        .accessibilityValue(Text(verbatim: Lang.all.first { $0.code == lang.code }?.name ?? ""))
    }
}

// MARK: - answer cards

/// One answer: what it is, a short line saying what it means, and an icon.
struct OBChoice: Hashable {
    let title: String
    var sub: String? = nil
    var icon: String? = nil
    var tint: Color = C.brandHi
}

/// Answer cards, one tap each. `multi` draws check boxes instead of round ticks.
struct Choices: View {
    let options: [OBChoice]
    var multi = false
    let isOn: (String) -> Bool
    let tap: (String) -> Void

    var body: some View {
        VStack(spacing: 10) {
            ForEach(options, id: \.title) { o in
                ChoiceRow(choice: o, on: isOn(o.title), multi: multi) { tap(o.title) }
            }
        }
    }
}

struct ChoiceRow: View {
    let choice: OBChoice
    let on: Bool
    var multi = false
    let tap: () -> Void

    var body: some View {
        Button {
            Haptics.play(on ? .unlatch : .pop)
            tap()
        } label: {
            HStack(spacing: 14) {
                if let icon = choice.icon {
                    Image(systemName: icon)
                        .font(.system(size: 18, weight: .bold))
                        .foregroundStyle(on ? .white : choice.tint)
                        .frame(width: 42, height: 42)
                        .background(RoundedRectangle(cornerRadius: 13, style: .continuous)
                            .fill(on ? AnyShapeStyle(C.brand) : AnyShapeStyle(choice.tint.opacity(0.14))))
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(choice.title).font(F.round(17, .bold)).foregroundStyle(C.creme)
                    if let sub = choice.sub {
                        Text(sub).font(F.round(13, .medium)).foregroundStyle(C.muted)
                    }
                }
                .multilineTextAlignment(.leading)
                .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 8)
                Tick(on: on, square: multi)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 11)
            .frame(minHeight: 64)
            .background(
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .fill(on ? C.brand.opacity(0.16) : C.char800)
                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .stroke(on ? C.brand : C.line, lineWidth: on ? 1.5 : 1))
            )
            .contentShape(Rectangle())
        }
        .buttonStyle(.press(.pop))
        .accessibilityAddTraits(on ? .isSelected : [])
        .animation(.snappy(duration: 0.2), value: on)
    }
}

/// The round (one answer) or square (several) tick at the end of an answer card.
struct Tick: View {
    let on: Bool
    var square = false

    var body: some View {
        ZStack {
            if square {
                RoundedRectangle(cornerRadius: 7, style: .continuous).fill(on ? C.brand : .clear)
                    .overlay(RoundedRectangle(cornerRadius: 7, style: .continuous).stroke(on ? C.brandHi : C.char600, lineWidth: 1.5))
            } else {
                Circle().fill(on ? C.brand : .clear)
                    .overlay(Circle().stroke(on ? C.brandHi : C.char600, lineWidth: 1.5))
            }
            if on { Image(systemName: "checkmark").font(.system(size: 12, weight: .heavy)).foregroundStyle(.white) }
        }
        .frame(width: 26, height: 26)
        .accessibilityHidden(true)
    }
}

/// Two columns of short answers, up to `limit` picked (the oldest pick drops off when a new one goes over).
struct PickGrid: View {
    let options: [OBChoice]
    let picked: [String]
    var limit = 3
    let set: ([String]) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                ForEach(options, id: \.title) { o in
                    let on = picked.contains(o.title)
                    Button {
                        Haptics.play(on ? .unlatch : .pop)
                        if on { set(picked.filter { $0 != o.title }) } else { set(Array((picked + [o.title]).suffix(limit))) }
                    } label: {
                        HStack(spacing: 10) {
                            Image(systemName: o.icon ?? "circle")
                                .font(.system(size: 15, weight: .bold))
                                .foregroundStyle(on ? .white : o.tint)
                                .frame(width: 32, height: 32)
                                .background(Circle().fill(on ? AnyShapeStyle(C.brand) : AnyShapeStyle(o.tint.opacity(0.14))))
                            Text(o.title).font(F.round(15, .bold)).foregroundStyle(C.creme)
                                .multilineTextAlignment(.leading)
                                .lineLimit(2).minimumScaleFactor(0.8)
                            Spacer(minLength: 0)
                        }
                        .padding(.horizontal, 10)
                        .frame(maxWidth: .infinity, minHeight: 58)
                        .background(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(on ? C.brand.opacity(0.16) : C.char800)
                                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .stroke(on ? C.brand : C.line, lineWidth: on ? 1.5 : 1))
                        )
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.press(.pop))
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            Text("\(picked.count) of \(limit) picked")
                .font(F.round(13, .semibold)).foregroundStyle(picked.isEmpty ? C.muted : C.brandHi)
                .contentTransition(.numericText())
                .animation(.snappy, value: picked.count)
        }
    }
}

/// A small blue note under the answers ("Your drills are picked to fit this space.").
struct OBNote: View {
    let text: Text
    var body: some View {
        HStack(alignment: .top, spacing: 8) {
            Circle().fill(C.brand).frame(width: 7, height: 7).padding(.top, 6)
            text.font(F.round(13, .medium)).foregroundStyle(C.creme2)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.top, 14)
    }
}

// MARK: - training weekdays

/// The weekday in the app's language: full ("Monday") or one letter ("M").
func weekdayName(_ day: String, short: Bool = false) -> String {
    var cal = Calendar(identifier: .gregorian)
    cal.locale = Lang.locale
    let i = ((DAYS.firstIndex(of: day) ?? 0) + 1) % 7   // Calendar's symbols start on Sunday
    return short ? cal.veryShortStandaloneWeekdaySymbols[i] : cal.standaloneWeekdaySymbols[i].capitalized(with: Lang.locale)
}

/// Tap the days you train: a summary on top (how many days, the week as bars), then the seven days.
struct WeekdayPicker: View {
    @Binding var days: [String]

    var body: some View {
        VStack(spacing: 12) {
            summary
            VStack(spacing: 8) {
                ForEach(DAYS, id: \.self) { d in row(d) }
            }
        }
    }

    private var summary: some View {
        let n = days.count
        return HStack(alignment: .center, spacing: 14) {
            VStack(alignment: .leading, spacing: 3) {
                Text(n == 1 ? String(localized: "1 day a week") : String(localized: "\(n) days a week"))
                    .font(.system(size: 22, weight: .heavy)).foregroundStyle(C.creme)
                    .contentTransition(.numericText())
                Text(7 - n == 1 ? String(localized: "1 rest day to recover") : String(localized: "\(7 - n) rest days to recover"))
                    .font(F.round(13, .medium)).foregroundStyle(C.muted)
            }
            Spacer(minLength: 8)
            HStack(alignment: .bottom, spacing: 4) {
                ForEach(DAYS, id: \.self) { d in
                    let on = days.contains(d)
                    VStack(spacing: 4) {
                        Capsule().fill(on ? AnyShapeStyle(LinearGradient(colors: [C.brandHi, C.brand], startPoint: .top, endPoint: .bottom))
                                          : AnyShapeStyle(C.char700))
                            .frame(width: 8, height: on ? 30 : 12)
                        Text(verbatim: weekdayName(d, short: true)).font(F.round(10, .bold)).foregroundStyle(on ? C.creme2 : C.char600)
                    }
                }
            }
            .accessibilityHidden(true)
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char850)
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.line, lineWidth: 1)))
        .animation(.spring(response: 0.35, dampingFraction: 0.7), value: days)
    }

    private func row(_ d: String) -> some View {
        let on = days.contains(d)
        return Button {
            Haptics.play(on ? .unlatch : .pop)
            days = on ? days.filter { $0 != d } : DAYS.filter { $0 == d || days.contains($0) }
        } label: {
            HStack(spacing: 12) {
                Text(verbatim: String(weekdayName(d).prefix(3)).uppercased(with: Lang.locale))
                    .font(F.round(11, .heavy)).foregroundStyle(on ? .white : C.muted)
                    .frame(width: 38, height: 26)
                    .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(on ? C.brand : C.char700))
                Text(verbatim: weekdayName(d)).font(F.round(16, .bold)).foregroundStyle(on ? C.creme : C.creme2)
                Spacer(minLength: 8)
                Label(on ? "Training" : "Rest", systemImage: on ? "soccerball" : "moon.zzz.fill")
                    .font(F.round(13, .bold))
                    .foregroundStyle(on ? C.brandHi : C.muted)
            }
            .padding(.horizontal, 12)
            .frame(height: 50)
            .background(RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(on ? C.brand.opacity(0.14) : C.char800)
                .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(on ? C.brand.opacity(0.7) : C.line, lineWidth: 1)))
            .contentShape(Rectangle())
        }
        .buttonStyle(.press(.pop))
        .accessibilityLabel(Text(verbatim: weekdayName(d)))
        .accessibilityValue(on ? Text("Training") : Text("Rest"))
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}
