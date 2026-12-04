// SOCCER LAB look in SwiftUI (2026-11-13): black surfaces, one electric blue accent, flat cards with a hairline
// border, heavy system type. The cartoon game look (bubble font, 3D buttons, weave) is gone; the names stay.
// The `char*` names are the dark neutrals (navy now, charcoal before the 2026-11-12 blue retheme).
// Same values as the web kit (src/ui/game/game.css) so the brand doesn't change ? only the tech does.
import SwiftUI

extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        self.init(.sRGB,
                  red: Double((hex >> 16) & 0xFF) / 255,
                  green: Double((hex >> 8) & 0xFF) / 255,
                  blue: Double(hex & 0xFF) / 255,
                  opacity: alpha)
    }
}

enum C {
    static let brandHi = Color(hex: 0x7DB8FF)
    static let brand = Color(hex: 0x1E78FF)
    static let brandMid = Color(hex: 0x0F5FE0)
    static let brandLip = Color(hex: 0x0A3FA3)
    static let brandInk = Color(hex: 0x06225C)

    static let char950 = Color(hex: 0x000000)
    static let char900 = Color(hex: 0x000000)
    static let char850 = Color(hex: 0x08090C)
    static let char800 = Color(hex: 0x0E1015)
    static let char700 = Color(hex: 0x181B23)
    static let char600 = Color(hex: 0x2C303C)
    static let charInk = Color(hex: 0x000000)
    /// The hairline around cards and controls.
    static let line = Color(hex: 0x20232C)

    static let creme = Color(hex: 0xFFFFFF)
    static let creme2 = Color(hex: 0xC5CAD6)
    static let muted = Color(hex: 0x808797)
    static let gold = Color(hex: 0xFFC531)
    static let goldHi = Color(hex: 0xFFE48A)
    static let goldMid = Color(hex: 0xF4AB12)
    static let goldLip = Color(hex: 0xB87708)
    static let goldInk = Color(hex: 0x6B4300)
}

enum F {
    /// Headings: the system face, heavy. A little smaller than the old bubble font, which ran wide.
    static func display(_ size: CGFloat) -> Font { .system(size: (size * 0.74).rounded(), weight: .bold) }
    static func round(_ size: CGFloat, _ weight: Font.Weight = .medium) -> Font {
        switch weight {
        case .bold, .heavy, .black: return .system(size: size, weight: .bold)
        case .semibold: return .system(size: size, weight: .semibold)
        default: return .system(size: size, weight: .medium)
        }
    }
}

// MARK: - headings: plain heavy type (was a bubble font with an outline and a drop)

struct Disp: View {
    let text: String
    var size: CGFloat = 28
    var color: Color = C.creme
    var ink: Color = C.charInk
    var outline: CGFloat? = nil

    init(_ text: String, size: CGFloat = 28, color: Color = C.creme, ink: Color = C.charInk) {
        self.text = text
        self.size = size
        self.color = color
        self.ink = ink
    }

    var body: some View {
        Text(text)
            .font(F.display(size))
            .foregroundStyle(color)
            .fixedSize(horizontal: false, vertical: true)
    }
}

// MARK: - background: black, with a faint blue glow at the top

struct AppBackground: View {
    var body: some View {
        ZStack {
            Color.black
            // the glow: a blue light above the screen, and a fainter one low on the left
            RadialGradient(colors: [C.brand.opacity(0.26), C.brand.opacity(0.05), .clear], center: UnitPoint(x: 0.5, y: -0.12), startRadius: 0, endRadius: 380)
        }
        .ignoresSafeArea()
    }
}

// MARK: - game button: a chunky face on a darker lip; press sinks it onto the lip

enum Tint {
    case brand, charcoal, gold, creme

    var hi: Color { switch self { case .brand: C.brandHi; case .charcoal: Color(hex: 0x34497D); case .gold: C.goldHi; case .creme: .white } }
    var face: Color { switch self { case .brand: C.brand; case .charcoal: C.char700; case .gold: C.gold; case .creme: C.creme } }
    var lo: Color { switch self { case .brand: C.brandMid; case .charcoal: Color(hex: 0x14213F); case .gold: C.goldMid; case .creme: C.creme2 } }
    var lip: Color { switch self { case .brand: C.brandLip; case .charcoal: Color(hex: 0x070D1F); case .gold: C.goldLip; case .creme: Color(hex: 0x8C9BBD) } }
    var ink: Color { switch self { case .brand: C.brandInk; case .charcoal: C.charInk; case .gold: C.goldInk; case .creme: Color(hex: 0x1B2540) } }
    var label: Color { switch self { case .creme: C.brandMid; case .charcoal: C.creme; case .gold: .black; default: .white } }
}

struct GameButtonStyle: ButtonStyle {
    var tint: Tint = .brand
    var height: CGFloat = 58
    var fontSize: CGFloat = 24
    var block = true
    var round = false
    var feel: Haptic? = nil
    @Environment(\.isEnabled) private var enabled

    func makeBody(configuration: Configuration) -> some View {
        let t = enabled ? tint : .charcoal
        let pressed = configuration.isPressed
        let shape = Capsule()
        return configuration.label
            .font(.system(size: 16, weight: .semibold))
            .foregroundStyle(enabled ? t.label : C.muted)
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .padding(.horizontal, round ? 0 : 20)
            .frame(maxWidth: block ? .infinity : nil)
            .frame(width: round ? Swift.min(height, 44) : nil, height: round ? Swift.min(height, 44) : Swift.min(height, 52))
            .background(
                shape.fill(t == .brand ? AnyShapeStyle(LinearGradient(colors: [C.brand, C.brandMid], startPoint: .top, endPoint: .bottom))
                           : AnyShapeStyle(t == .charcoal ? C.char700 : t.face))
            )
            .overlay(shape.stroke(t == .charcoal ? C.line : Color.white.opacity(0.18), lineWidth: 1))
            // the primary action glows
            .shadow(color: t == .brand ? C.brand.opacity(0.35) : .clear, radius: 10, y: 3)
            .opacity(pressed ? 0.82 : 1)
            .scaleEffect(pressed ? 0.98 : 1)
            .animation(.spring(response: 0.18, dampingFraction: 0.7), value: pressed)
            .onChange(of: pressed) { _, down in
                if down { Haptics.play(.press) } else { Haptics.play(feel ?? (tint == .brand && height > 60 ? .kick : .release)) }
            }
    }
}

extension ButtonStyle where Self == GameButtonStyle {
    static var game: GameButtonStyle { GameButtonStyle() }
    static func game(_ tint: Tint, height: CGFloat = 58, font: CGFloat = 24, block: Bool = true, feel: Haptic? = nil) -> GameButtonStyle {
        GameButtonStyle(tint: tint, height: height, fontSize: font, block: block, feel: feel)
    }
    static var gameLarge: GameButtonStyle { GameButtonStyle(tint: .brand, height: 64, fontSize: 27) }
    static func gameLarge(_ tint: Tint, feel: Haptic? = nil) -> GameButtonStyle { GameButtonStyle(tint: tint, height: 64, fontSize: 27, feel: feel) }
    static func gameRound(_ tint: Tint = .charcoal, size: CGFloat = 46) -> GameButtonStyle {
        GameButtonStyle(tint: tint, height: size, fontSize: 18, block: false, round: true, feel: .stud)
    }
}

/// Tappable rows and cards: sink a touch and tick.
struct PressStyle: ButtonStyle {
    var feel: Haptic = .release
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.spring(response: 0.2, dampingFraction: 0.6), value: configuration.isPressed)
            .onChange(of: configuration.isPressed) { _, down in Haptics.play(down ? .press : feel) }
    }
}

extension ButtonStyle where Self == PressStyle {
    static var press: PressStyle { PressStyle() }
    static func press(_ feel: Haptic) -> PressStyle { PressStyle(feel: feel) }
}

// MARK: - surfaces

struct GameCard: ViewModifier {
    var padding: CGFloat = 14
    var radius: CGFloat = 22
    var stroke: Color = C.charInk
    func body(content: Content) -> some View {
        content
            .padding(padding)
            .background(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(LinearGradient(colors: [Color(hex: 0x13161D), C.char850], startPoint: .top, endPoint: .bottom))
                    .overlay(RoundedRectangle(cornerRadius: radius, style: .continuous)
                        .stroke(LinearGradient(colors: [Color.white.opacity(0.10), C.line], startPoint: .top, endPoint: .bottom), lineWidth: 1))
            )
    }
}

extension View {
    func gameCard(padding: CGFloat = 14, radius: CGFloat = 22, stroke: Color = C.charInk) -> some View {
        modifier(GameCard(padding: padding, radius: radius, stroke: stroke))
    }

    /// Pinned bottom action area above the home indicator.
    func dock<D: View>(fade: Color = C.char900, @ViewBuilder _ content: () -> D) -> some View {
        safeAreaInset(edge: .bottom, spacing: 0) {
            content()
                .padding(.horizontal, 16)
                .padding(.top, 10)
                .padding(.bottom, 6)
                .background(
                    LinearGradient(colors: [fade.opacity(0), fade.opacity(0.95), fade], startPoint: .top, endPoint: .center)
                        .ignoresSafeArea()
                )
        }
    }
}

/// Small section heading.
struct H: View {
    let text: String
    init(_ text: String) { self.text = text }
    var body: some View {
        Text(text)
            .font(F.round(17, .bold))
            .foregroundStyle(C.creme)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 18)
            .padding(.bottom, 4)
    }
}

/// The ball glyph used for icons, the toggle knob and the slider thumb.
struct BallGlyph: View {
    var size: CGFloat = 24
    var body: some View {
        Canvas { ctx, s in
            let k = s.width / 40
            func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * k, y: y * k) }
            let circle = Path(ellipseIn: CGRect(x: 1.5 * k, y: 1.5 * k, width: 37 * k, height: 37 * k))
            ctx.fill(circle, with: .color(Color(hex: 0xF7F5EF)))
            ctx.stroke(circle, with: .color(Color(hex: 0x070D1F)), lineWidth: 2.5 * k)
            var pent = Path()
            pent.addLines([p(20, 12.5), p(27, 17.5), p(24.3, 25.7), p(15.7, 25.7), p(13, 17.5)])
            pent.closeSubpath()
            ctx.fill(pent, with: .color(Color(hex: 0x070D1F)))
            var seams = Path()
            for (a, b) in [((20, 12.5), (20, 4)), ((27, 17.5), (35, 15)), ((24.3, 25.7), (29.3, 32.5)), ((15.7, 25.7), (10.7, 32.5)), ((13, 17.5), (5, 15))] as [((CGFloat, CGFloat), (CGFloat, CGFloat))] {
                seams.move(to: p(a.0, a.1)); seams.addLine(to: p(b.0, b.1))
            }
            ctx.stroke(seams, with: .color(Color(hex: 0x070D1F)), lineWidth: 2.2 * k)
        }
        .frame(width: size, height: size)
    }
}

// MARK: - titles (iOS 26 ignores bar-appearance fonts, so titles are drawn in SwiftUI)

/// Big tab title in the bubble face, with an optional control on the right.
struct TabHeader<Right: View>: View {
    let title: String
    @ViewBuilder var right: Right
    @Environment(\.duoTopExtra) private var duoTop
    var body: some View {
        HStack(alignment: .center) {
            Disp(title, size: 40)
            Spacer()
            right
        }
        .padding(.horizontal, 4)
        .padding(.top, 6 + duoTop)
    }
}

extension TabHeader where Right == EmptyView {
    init(_ title: String) { self.init(title: title) { EmptyView() } }
}

extension View {
    /// Detail-page title: small bubble type in the nav bar, native back button and swipe-back kept.
    func screenTitle(_ t: String) -> some View {
        navigationTitle(tr(t))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    Text(t).font(F.display(20)).foregroundStyle(C.creme).lineLimit(1)
                }
            }
    }

    /// Tab root: the title lives in the content, the bar only keeps the status area clear.
    func tabRoot(_ t: String) -> some View {
        navigationTitle(tr(t)).toolbar(.hidden, for: .navigationBar)
    }
}

/// Native search field in the game style.
struct SearchField: View {
    @Binding var text: String
    let prompt: String
    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass").font(.system(size: 17, weight: .bold)).foregroundStyle(C.muted)
            TextField("", text: $text, prompt: Text(prompt).foregroundStyle(C.muted))
                .font(F.round(17, .semibold))
                .foregroundStyle(C.creme)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .submitLabel(.search)
            if !text.isEmpty {
                Button { text = "" } label: { Image(systemName: "xmark.circle.fill").foregroundStyle(C.muted) }
                    .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 16)
        .frame(height: 50)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(C.char950)
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(C.charInk, lineWidth: 2)))
    }
}

// MARK: - iPhone Duo (2026-11-01, notes/19 top)

/// iPhone Duo inner display (horizontal size class REGULAR): every page stays a centered phone-width column and the
/// dark page colour fills the rest edge to edge, so nothing stretches across the big screen. On every other iPhone
/// (compact) it does nothing. One view either way (only the max width changes), so unfolding never resets a page.
struct DuoColumn: ViewModifier {
    @Environment(\.horizontalSizeClass) private var h
    var width: CGFloat = 600
    /// false = the caller draws its own full-width background behind (onboarding)
    var fill = true
    /// The top safe area. On the Duo's OUTER display the status bar sits on a side rail, so the top inset is 0 and
    /// tab titles hit the screen edge (seen on the Duo simulator 2026-11-01). The missing room goes to `TabHeader`
    /// through `\.duoTopExtra` (safeAreaPadding here never reached the scroll views inside the tabs). Normal iPhones
    /// have ~59 pt up there ? 0 extra.
    @State private var top: CGFloat = 100
    private let minTop: CGFloat = 22
    func body(content: Content) -> some View {
        content
            .environment(\.duoTopExtra, max(0, minTop - top))
            .onGeometryChange(for: CGFloat.self) { $0.safeAreaInsets.top } action: { top = $0 }
            .frame(maxWidth: h == .regular ? width : .infinity)
            .frame(maxWidth: .infinity)
            .background { AppBackground().opacity(fill && h == .regular ? 1 : 0) }
    }
}

extension EnvironmentValues {
    /// Extra room above tab titles where the screen has no top safe area (iPhone Duo outer display). See DuoColumn.
    @Entry var duoTopExtra: CGFloat = 0
}

extension View {
    /// Tab roots, onboarding and the paywall: a centered column on the iPhone Duo inner display (DuoColumn).
    func duoColumn(_ width: CGFloat = 600, fill: Bool = true) -> some View { modifier(DuoColumn(width: width, fill: fill)) }
}

// MARK: - languages (2026-12-04)
// The app speaks English, German, Dutch, Portuguese, Spanish, French and Italian: Resources/Localizable.xcstrings
// (permission prompts: Resources/InfoPlist.xcstrings). The phone's language picks one; Settings > Soccer Lab >
// Language switches it for this app only.
//   - Text("literal"), Button("literal"), Label("literal", ...) are translated by SwiftUI as always.
//   - Text the app builds from data (drill steps from library.json, food names, tips, answers, the day names) is shown
//     through `tr`: it looks the English up in the same catalog and falls back to the English when there is none.
//     The Text / Label / Button overloads below do that for every String that is not a literal, so a screen showing
//     `Text(drill.name)` needs no change. User content (names, chat) is never a catalog key, so it shows as typed.
//   - Sentences with numbers or names in them are String(localized: "...\(n)...") where they are built.
//   - The drill library is translated as it loads (Library.shared), so search works in the player's language.

enum Lang {
    /// The app's languages, each in its own words, in the order the first onboarding page lists them.
    static let all: [(code: String, name: String)] = [
        ("en", "English"), ("de", "Deutsch"), ("nl", "Nederlands"), ("pt", "Português"),
        ("es", "Español"), ("fr", "Français"), ("it", "Italiano"),
    ]
    /// The language the app is showing: "en", "de", "nl", "pt", "es", "fr" or "it". Set at launch from the phone (or
    /// the app's own language in Settings); `use` changes it while the app runs.
    private(set) static var code: String = {
        let c = String((Bundle.main.preferredLocalizations.first ?? "en").prefix(2)).lowercased()
        return all.contains { $0.code == c } ? c : "en"
    }()
    static var isEnglish: Bool { code == "en" }
    /// Its name in English ("German"), for the AI functions: they answer in this language.
    static var englishName: String { Locale(identifier: "en_US").localizedString(forLanguageCode: code) ?? "English" }
    /// The compiled catalog for this language (<code>.lproj/Localizable.strings).
    private(set) static var table: [String: String] = load(code)
    /// The same, keyed by the English in capitals.
    private(set) static var upper: [String: String] = capitals(table)
    /// For dates and month names in the app's language (with the phone's region).
    static var locale: Locale {
        guard picked else { return .current }
        return Locale(identifier: code + (Locale.current.region.map { "_" + $0.identifier } ?? ""))
    }
    /// True once the player picked a language in the app this launch (the first onboarding page).
    private(set) static var picked = false
    /// The picked language's folder, for text looked up through Bundle.main (`LangBundle`); nil = as launched.
    fileprivate static var bundle: Bundle?

    /// The player picked a language on the first onboarding page (2026-12-04): everything switches now, without a
    /// restart, and the app opens in it from now on (AppleLanguages is the same setting as Settings > Soccer Lab >
    /// Language). The drill library is translated again; RevenueCat's paywall follows (Purchases.language);
    /// the AI answers in it.
    @MainActor static func use(_ c: String) {
        guard c != code, all.contains(where: { $0.code == c }) else { return }
        code = c
        picked = true
        table = load(c)
        upper = capitals(table)
        bundle = Bundle.main.path(forResource: c, ofType: "lproj").flatMap(Bundle.init(path:))
        LangBundle.install()
        UserDefaults.standard.set([c], forKey: "AppleLanguages")
        Library.reload()
        Purchases.shared.language(c)
        LangState.shared.code = c
    }

    private static func load(_ c: String) -> [String: String] {
        guard c != "en",
              let path = Bundle.main.path(forResource: "Localizable", ofType: "strings", inDirectory: nil, forLocalization: c),
              let d = NSDictionary(contentsOfFile: path) as? [String: String] else { return [:] }
        return d
    }
    private static func capitals(_ t: [String: String]) -> [String: String] {
        var u: [String: String] = [:]
        for (k, v) in t where k != k.uppercased() { u[k.uppercased()] = v.uppercased(with: locale) }
        return u
    }
}

/// The language for SwiftUI to watch: the app's root sets its locale from it, so every Text redraws in the new
/// language the moment one is picked.
@Observable final class LangState {
    static let shared = LangState()
    var code = Lang.code
    /// The locale for the views: the phone's own until a language is picked in the app.
    var locale: Locale { _ = code; return Lang.locale }
}

/// Bundle.main, answering text lookups (String(localized:), NSLocalizedString) in the language picked in the app
/// rather than the one it launched in. Installed only when a language is picked.
private final class LangBundle: Bundle, @unchecked Sendable {
    static func install() {
        if !(Bundle.main is LangBundle) { object_setClass(Bundle.main, LangBundle.self) }
    }
    override func localizedString(forKey key: String, value: String?, table tableName: String?) -> String {
        if let b = Lang.bundle { return b.localizedString(forKey: key, value: value, table: tableName) }
        if Lang.picked && Lang.isEnglish { return (value?.isEmpty == false ? value! : key) }   // no en folder: the key is the English
        return super.localizedString(forKey: key, value: value, table: tableName)
    }
}

/// The text in the app's language, if the catalog has it; else the text as it is. Text shown in capitals
/// ("SHOOTING", from "Shooting".uppercased()) is found through the catalog's capitalised copy.
func tr(_ s: String) -> String {
    guard !Lang.isEnglish, !s.isEmpty else { return s }
    return Lang.table[s] ?? Lang.upper[s] ?? s
}

extension Text {
    /// A String that isn't a literal (data, a variable): translated through the catalog when it is known text.
    @_disfavoredOverload
    init(_ content: String) { self.init(verbatim: tr(content)) }
}

extension Label where Title == Text, Icon == Image {
    @_disfavoredOverload
    init(_ title: String, systemImage name: String) {
        self.init { Text(verbatim: tr(title)) } icon: { Image(systemName: name) }
    }
}

extension Button where Label == Text {
    @_disfavoredOverload
    init(_ title: String, action: @escaping @MainActor () -> Void) {
        self.init(action: action) { Text(verbatim: tr(title)) }
    }
}

/// A word from the catalog in lower case, for the middle of a sentence ("your passing"). German keeps its capitals.
func lower(_ s: String) -> String { Lang.code == "de" ? s : s.lowercased() }

/// "Monday" in the app's language, from the plan's day key ("Mon").
func weekdayName(_ day: String) -> String {
    guard let i = DAYS.firstIndex(of: day) else { return day }
    var cal = Calendar(identifier: .gregorian)
    cal.locale = Lang.locale
    return cal.standaloneWeekdaySymbols[(i + 1) % 7].capitalized(with: Lang.locale)
}
