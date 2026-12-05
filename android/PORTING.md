# Porting Soccer Lab from iOS (SwiftUI) to Android (Kotlin + Jetpack Compose)

The Android app is a one-for-one port of the iOS app in `../SoccerMax/SoccerMax`. Same screens, same words, same
rules, same backend. When in doubt, do what the Swift code does. Package: `com.skillerai.soccerlab`.

## Ground rules
- **One Kotlin file per Swift file**, same name, same type names (`HomeTab.swift` -> `screens/HomeTab.kt`,
  `Store.swift` -> `data/Store.kt`). Keep the Swift comments that explain *why* (shortened is fine).
- **Port logic exactly**: numbers, XP rules, plan rules, limits, keys, JSON shapes. Do not "improve" behaviour.
- **Do not port dead code**: TapePlayer, MatchdayViews, Matchday, TeamViews (except `AppleSignIn` -> our `SignInButtons`,
  `JoinCodeSheet`), LocalTeamViews, LocalTeams, MapTab, SessionSpot, DebugRoute, `#if DEBUG` blocks, Live Activities,
  widgets, StayOffer quick actions, Stage3DView/three.js. TEAMS_ON is false: skip everything behind it.
- No art files exist (Resources/Players, Technique, Stadiums, Mascot... hold only a README). The iOS code falls back
  to drawn visuals; port the fallbacks (Canvas drawings), not the image paths.
- Inventory of the whole iOS app: `PORTING-INVENTORY.md` (read the section for your files first).

## Words (every string the player reads)
- `tr("English text")` for fixed text and data (keys = the English, as in the iOS catalog).
  `T("Continue")` is a Text that translates for you (`T(name, verbatim = true)` for user text).
- Sentences with values: Swift `String(localized: "Hi, \(name)")` -> `trf("Hi, %s", name)`; Swift `\(n)` with an
  Int -> `%d` (the key in the catalog is `"Hi, %@"` / `"%lld drills"`, converted to `%s` / `%d` at build time).
  Plural keys (`"%lld days trained"`) -> `plural("%d days trained", n)`.
- Never hard-code English that iOS shows through Text(...) without passing it through tr()/T().
- `lower(tr(x))` = Swift `lower(tr(x))`. Language: `Lang.code`, `Lang.englishName` (send as `lang` to the AI functions).

## Look (ui/Theme.kt — read it)
- Colours `C.brand`, `C.creme`, `C.muted`, `C.char700`, `C.line`, `C.gold`... ; `C.hex(0x13161D)` = Swift `Color(hex: 0x13161D)`.
- Type: `F.round(16f, W.semibold)`, `F.display(28f)`, `F.system(15f, W.bold)`. 1 iOS pt = 1 dp / 1 sp.
- `GameButton("Get started") { }` (= `.buttonStyle(.game/.gameLarge)`, `tint = Tint.charcoal/gold/creme`),
  `RoundButton(icon, desc) {}` (= `.gameRound`), `Modifier.press { }` (= `.buttonStyle(.press)`),
  `Modifier.gameCard()` (= `.gameCard()`), `Dock { }` / `WithDock(dock = {..}) {..}` (= `.dock {}`),
  `H("Section")`, `Disp(..)`, `TabHeader("Home") { right }`, `ScreenTitle(title, onBack)`, `SearchField`, `BallGlyph`,
  `AppBackground()`, `Page { }` (full page: background + safe area + max width 600), `Pill(...)`.
- Haptics: `Haptics.play(Haptic.stud)` — same names as Swift.
- SF Symbols -> Material icons (`androidx.compose.material.icons.Icons.Filled/Rounded.*`, extended set is included):
  house.fill->Home, figure.soccer->SportsSoccer, play.rectangle.fill->SmartDisplay, fork.knife->Restaurant,
  person.crop.circle.fill->AccountCircle, flame.fill->LocalFireDepartment, checkmark->Check, xmark->Close,
  chevron.right->ChevronRight, plus->Add, gearshape.fill->Settings, camera.fill->PhotoCamera, timer->Timer,
  figure.run->DirectionsRun, sparkles->AutoAwesome, trophy.fill->EmojiEvents, star.fill->Star, bolt.fill->Bolt,
  drop.fill->WaterDrop, chart.bar.fill->BarChart, video.fill->Videocam, lock.fill->Lock, bell.fill->Notifications.
  Pick the closest one for anything else.
- Shapes/drawing: SwiftUI `Canvas`/`Path` -> Compose `Canvas`/`Path`; `TimelineView(.animation)` -> `withFrameNanos`
  loop or `rememberInfiniteTransition`; gradients -> `Brush.*Gradient`.

## Structure
- `core/` Lang (words), Prefs (= UserDefaults; same key names, JSON via kotlinx.serialization), Supabase (= SupabaseREST:
  `get/send/rpc/function/uploadMedia`, sign in), plus Billing (RevenueCat), Analytics (PostHog) when ported.
- `data/` the models and stores (Store, Stats, Streak, Library, LabData, Purchases...). Stores are Kotlin `object`s or
  classes with Compose state (`mutableStateOf`, `mutableStateListOf`), saving to Prefs on change exactly like the
  Swift `didSet` -> UserDefaults. `AppStore` is a singleton `AppStore.shared` (Swift passes it in the environment).
- `screens/` and `ui/` the views. Each Swift `View` struct -> a `@Composable fun Name(args)`.
- Swift `@Observable` singletons (`Lab.shared`, `Coach.shared`...) -> Kotlin `object Lab` or `class Lab { companion object { val shared } }`
  with state properties; Composables read them directly (state reads recompose).
- Dates: Swift `Date` in saved JSON is a Double of **seconds since 2001-01-01** (Apple reference date). Keep that
  representation in every saved/backed-up model (type `Double`, helpers in data/Streak.kt: `appleNow()`,
  `Double.toMillis()`, `millisToApple()`), so the cloud backup is the same for an iPhone and an Android phone.
  Day keys are "yyyy-MM-dd" strings in the phone's time zone (`dateKey()`), weekday keys "Mon".."Sun".
- Navigation: ui/Nav.kt. Each tab has a `Pages` stack: `LocalPages.current.push { DrillDetail(drill) }`, `pop()`.
  Sheets: `Sheet(onDismiss) { }`. Full-screen covers: `FullScreen(onDismiss) { }`. Alerts: material3 `AlertDialog`.
- Coroutines: Swift `Task { await x() }` -> `rememberCoroutineScope().launch { }` in views, `CoroutineScope(Dispatchers.Main)` in stores.
- iOS-only APIs -> Android: PhotosPicker -> `rememberLauncherForActivityResult(PickVisualMedia())`; camera ->
  `TakePicture()` with a FileProvider uri; AVPlayer -> media3 ExoPlayer; Vision body pose -> ML Kit pose detection;
  AVAssetImageGenerator -> `MediaMetadataRetriever.getFrameAtTime`; AVSpeechSynthesizer -> `TextToSpeech`;
  CoreLocation -> FusedLocation (play-services-location) / LocationManager; UserNotifications -> NotificationManager +
  AlarmManager; StoreKit/RevenueCat -> RevenueCat purchases-android; Keychain -> Prefs; Swift Charts -> Canvas bars;
  keep screen on -> `MainActivity.current?.keepScreenOn(true)`.

## Building
There is no Android SDK on the dev PC: GitHub Actions builds every push (`.github/workflows/android.yml`,
`gradle :app:assembleDebug :app:bundleRelease`). Write code that compiles first time: explicit imports, no
unresolved references, `@OptIn(ExperimentalMaterial3Api::class)` where needed, Kotlin 2.2, Compose BOM 2025.06.
