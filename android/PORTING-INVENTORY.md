# Soccer Lab (iOS SwiftUI) -> Android (Kotlin + Compose) porting inventory

Source: D:\projects\Soccer\SoccerMax\SoccerMax (bundle com.skillerai.ios, iOS 17+, MARKETING_VERSION 2.0). 69 Swift files, 30.5k lines in app target
(+ SoccerMaxWidgets/ 538 lines: widgets + Live Activity, separate target). Line numbers are file:line in the SoccerMax/ folder.
Paths below are relative to D:\projects\Soccer\SoccerMax\SoccerMax unless stated.

> NOTE: the repo ALREADY has an untracked scaffold D:\projects\Soccer\SoccerMax\android\ (gradle kts, manifest, launcher icons, locales_config for 7 languages,
> applicationId com.skillerai.soccerlab, minSdk 26, compileSdk 36, Compose + kotlinx-serialization plugins, BuildConfig fields REVENUECAT_API_KEY (from
> REVENUECAT_GOOGLE_API_KEY), POSTHOG_PROJECT_TOKEN, POSTHOG_HOST, GOOGLE_WEB_CLIENT_ID; manifest has CAMERA, POST_NOTIFICATIONS, VIBRATE, FINE/COARSE LOCATION,
> intent-filter soccerlab://login "Supabase sign-in comes back here (Sign in with Apple through the browser)"). No Kotlin sources yet (res/ only). Git branch `android` exists.

====================================================================================================================================
## 0. TL;DR - what matters most for the port
====================================================================================================================================
1. The app is OFFLINE-FIRST: all user data is JSON blobs in UserDefaults (-> DataStore/SharedPreferences or Room). Server (Supabase) is used only for: Apple-sign-in account,
   cloud backup (1 JSON row), XP leaderboard, 4 AI edge functions (coach, film-review, food-scan, nutrition-plan), creator codes, account delete. Teams/Map/Matchday are OFF (dead).
2. Auth is Sign in with Apple (mandatory last onboarding step; `AccountStep`). Android needs Google Sign-In -> supabase `auth/v1/token?grant_type=id_token` with provider "google"
   (needs Google provider enabled in Supabase; scaffold already has GOOGLE_WEB_CLIENT_ID). Server edge functions only need a valid Supabase JWT + RevenueCat entitlement `soccer_lab_pro`
   looked up by Supabase user id as RevenueCat app_user_id (supabase/functions/_shared/ai.ts:44) -> Android must RC `logIn(supabaseUserId)` exactly like iOS (Purchases.swift:240 identify).
3. Hard paywall ON: `Purchases.freeForNow = false` (Data/Purchases.swift:80). Flow: Onboarding -> (account) -> PaywallGate until RevenueCat entitlement `soccer_lab_pro` active (or a creator/team trial).
4. Art assets are MISSING from the repo: Resources/{Covers,DrillVideos,Gear,Mascot,Players,Stadiums,Technique,Matchday} contain only a README.txt ("Soccer Lab ships without the original
   artwork; the code falls back to drawn visuals"). Only app icon/ball PNGs + 2 portrait PNGs + 4 TTFs exist. Everything else is vector/canvas-drawn in code -> must be re-drawn in Compose.
5. three.js (Stage/stage.js 1.7 MB in WKWebView) is effectively UNUSED: every one of the 155 drills has a `board` (top-down 2D), and StageBox/DrillStageView prefer DrillBoard (Canvas).
   Only a never-hit fallback (`Stage3DView(.setup)`) uses WKWebView. Port DrillBoard to Compose Canvas; skip three.js.
6. No custom fonts are actually used (system font, weights medium/semibold/bold; Fredoka/LuckiestGuy are registered in App.swift:30 but never referenced via `.custom`). Use Roboto/Inter.
7. Drill content = Resources/library.json (303 KB, 155 drills, localizable). UI strings = Localizable.xcstrings (3.9 MB, 7 languages, ~3824 keys, English text IS the key).
8. Live (reachable) training flows: Training tab -> SessionRun -> DrillTimer (DrillsViews.swift:380/674) and FreeSession (area/free session logger). `SessionPlayer` (+ its ActivityKit usage
   via ActiveRun.start) is only started from screens that are no longer in any tab (SessionsTab, ProSessionDetail, PlanTab) -> DORMANT. See section 1.4.
9. TEAMS_ON = false (App.swift:269). Teams, team chat/feed, Map tab, Matchday film, local teams, contacts, team streak: hidden/dead. Not to be ported.

DEAD / switched-off (list only): TapePlayer.swift (1375), MatchdayViews.swift (277), Data/Matchday.swift (402), TeamViews.swift (1952), LocalTeamViews.swift (424), Data/LocalTeams.swift (178), MapTab.swift (641).
  ! BUT these dead files still declare a few things LIVE code references - port these separately (don't skip blindly):
    - `AppleSignIn` view (TeamViews.swift:1689) - used by Onboarding AccountStep, SignBackInSheet, AIGate (AIVision), Coach, ProfileViews, Ranks.
    - `JoinCodeSheet` (TeamViews.swift, used by Paywall "HAVE A CODE?" -> creator codes), `SharedSessionSheet` (TeamViews.swift:1312, opened from share links), `TeamCrest` (:1462, ShareLinks/ProfileViews), `ShareButton`.
    - `MatchTape`/`Matchday.shared`/`FilmPlan` referenced by Team.swift, WidgetSync.swift, ShareLinks.swift, App.swift:69 (just warms Matchday) - drop those references on Android.

Other feature flags / switches (values):
  - TEAMS_ON = false (App.swift:269) -> gates Nav.teamsOn, OnboardingFlow `.team` step (OnboardingFlow.swift:21), SessionSpot/map location (Stats.swift:58, FreeSession.swift:495/512,
    SessionPlayer.swift:40), Team.preview (Team.swift:758: only creator codes), Team.log/post (Team.swift:825/839/846).
  - Purchases.freeForNow = false (Purchases.swift:80)  [was true 2026-11-08, flipped 2026-11-17]
  - Purchases.freeTrial = true (Purchases.swift:340) - trial UI shown only if the store product has an intro free trial (checkTrial()).
  - DebugRoute (App.swift:324) - DEBUG-only `-route` launch arg; ignored in release. DebugRoute.freeAccess skips paywall in debug. Do not port.
  - `#if DEBUG` blocks, "REVIEW - DEBUG ONLY" settings group (CardViews.swift:390: Test onboarding, Start onboarding again), "Skip sign-in (test build)" button (OnboardingFlow.swift:742) - debug only.
  - AIUsage.trial/paid limits (AIVision.swift:81): film 2/day, food 2/day (server: film 2, food 2, plan 3; coach has its own limit).
  - Info.plist `UIBackgroundModes: location` (run tracker); `NSSupportsLiveActivities` true.

====================================================================================================================================
## 1. App structure
====================================================================================================================================
### 1.1 Entry + root logic (App.swift)
- `@main SoccerMaxApp` (App.swift:14). WindowGroup root `Group` (App.swift:~96):
    `store.onboarded && purchases.hasAccess` -> `MainTabs`
    `store.onboarded && !hasAccess`          -> `PaywallGate` (paywall only; buying flips hasAccess and app swaps to tabs)
    else                                     -> `OnboardingFlow`
  `.overlay SplashView` once per launch (Screens/Splash.swift, ~2.2 s: ball drops in with blue glow, "SOCCER LAB" letters appear (LAB in brand blue), tagline "Play Like a Pro").
  `.preferredColorScheme(.dark)`, `.tint(C.brand)`, `.environment(\.locale, lang.locale)`.
- `Purchases.hasAccess` (Purchases.swift:83) = freeForNow || RC entitlement `soccer_lab_pro` active (cached in UserDefaults `sm.paid` until RC answers) || `Team.shared.onTrial` (Team.swift:481; server `profiles.trial_until`
  in the future or `free_for_life`) || DebugRoute.freeAccess.
- App launch tasks: init PostHog (App.swift:75 configurePostHog, token+host from Info.plist), register fonts, UIKit bar appearance (dark, brand tint), `Haptics.warm()`, `ImageCache.warm()`, `RemoteImages.warm()`,
  Matchday warm (dead), StreakFire shader compile (iOS 18). `.task`: WidgetSync.push; if not onboarded and signed-in (Keychain survives reinstall) -> `Backup.pull` then `onboarded = true`; if onboarded ->
  `Team.shared.refresh` (pushes profile, claims pending creator code); `QuickActions.refresh`; `Reminders.refresh`.
  scenePhase == .background -> `Backup.push(store)` + `Reminders.refresh`.
- Deep links `.onOpenURL`: `Team.code(from:)` (soccermax://join/<6 digits> or https://soccermax.app/join/<code> -> `Team.pendingCode`, creator code), `ShareLinks.id(from:)` (soccermax.app/s/<id> ->
  `Nav.openShare` -> `GET {site}/api/share/<id>` -> SharedSessionSheet), `Nav.open` (soccermax://stats -> Profile tab; widget taps).
- Global state singletons: `AppStore` (env), `Purchases.shared`, `Team.shared` (auth), `Lab.shared`, `Coach.shared`, `Ranks.shared`, `NutritionPlanStore.shared`, `Backup.shared`, `Nav.shared`
  (tab switching, coach/team cover flags, pending shared session), `ActiveRun`, `FreeStart`, `QuickActions`.
- Portrait only (Info.plist; landscape allowed only on iPhone Duo large screen -> `duoColumn()` centers content at max width 600). Ignore Duo on Android (use max-width column on tablets/foldables).

### 1.2 Onboarding (Onboarding/OnboardingFlow.swift, `OBStep`, ordered; `.team` filtered out because TEAMS_ON=false)
language -> welcome -> agree -> name -> position -> gender -> foot -> body -> level -> routine -> goal -> fuel -> wants -> source -> [team: off] -> notify -> account -> build -> ready
- language (LanguageStep): list of 7 languages, switching live (Lang.use, Theme.swift ~:330) - sets AppleLanguages + reloads Library + RC locale.
- welcome: mascot/ball, "SOCCER LAB", 3 benefit rows, buttons: Get started / "I have a code" (InviteCodeSheet, 6-digit creator code, sets `Team.pendingCode`) / "I already have an account" (SignBackInSheet: Apple sign-in -> Backup.pull -> finish).
- agree (PlanReveal.swift AgreeStep): checkbox legal acknowledgment (age, training safety, AI, terms) -> `Answers.agreedAt`.
- name (first required, last optional, max 14/18), position (PitchLines picker, positions from library.json `positions`), gender, foot, body (BodyStep: 3 scroll wheels age/height/weight, metric/imperial),
  level ("Just for fun","School team","Club","Academy","College","Semi-pro +"), routine ("1-2 days","3-4 days","5-6 days","Every day"), goal (6 options), fuel (4 food goals), wants (multi-select WantsStep),
  source ("TikTok","Instagram","YouTube","A friend","App Store","Other") - PickStep pages with Options rows (Controls.swift).
- notify (NotifyStep): asks notification permission -> `Reminders.turnOn`.
- account (AccountStep, OnboardingFlow.swift:693): CREATE YOUR ACCOUNT - Sign in with Apple; floating ball animation; on success -> next. (Android: Google Sign-In via supabase id_token.)
- build (BuildPlanStep) -> ready (PlanReadyStep) (PlanReveal.swift): fake "building your plan" animation, then plan summary -> `finish()` (OnboardingFlow.swift:106): PostHog `onboarding_completed`,
  `Lab.setBody(from: answers)`, `store.onboarded = true`. Then the paywall gate shows (PaywallGate) if no entitlement.
- Photo nudge (OnboardingFlow.swift:~901, `.photoNudge()` on MainTabs): "ADD A PHOTO" popup (PhotosPicker) first open then every 4th open while no photo (`sm.photo.asked`, `sm.photo.opens`).
- PostHog per page: `onboarding_step` (OBTrack.left) etc. (see section 5).

### 1.3 Main tabs (App.swift:156, `enum AppTab { home, training, film, nutrition, profile }`, default tab = Home; each tab view wrapped in `.duoColumn()`)
Native TabView with 5 items (labels/SF symbols) -> Android: Material3 NavigationBar:
  | tab | label | SF symbol | root view | file |
  | home | Home | house.fill | HomeTab | Screens/HomeTab.swift |
  | training | Training | figure.soccer | TrainingTab (3 parts: Plan / Drills / Fitness via TrainingPartPicker) | Screens/TrainingTab.swift (+TrainingHub.swift) |
  | film | Film | play.rectangle.fill | FilmTab | Screens/FilmTab.swift |
  | nutrition | Nutrition | fork.knife | NutritionTab | Screens/NutritionTab.swift |
  | profile | Profile | person.crop.circle.fill | ProfileTab | Screens/ProfileViews.swift |
  Tab bar style: bg char950 @85% alpha, selected = brand blue C.brand (0x1E78FF), unselected = C.muted (0x808797), 11pt semibold labels. Haptic `.stud` on tab change. Every tab header is drawn in-content
  (`TabHeader`, 40pt-ish bold, optional right control) with `.tabRoot()` hiding the nav bar; detail pages use `screenTitle()` (inline small bold title + back).
  Each tab owns its own NavigationStack (Home, Training(path), Film, Nutrition, Profile(path)). `Nav.shared.tab` lets other code switch tabs.
### Overlays on MainTabs (App.swift:205-250)
  fullScreenCover: SessionPlayer (ActiveRun.request, dormant), FreeSession (FreeStart.request; area sessions), DemoDone/PaywallGate (debug), TeamTab (Nav.team, dead), CoachView (Nav.coach, opened from Home coach card),
  StayOfferView (QuickActions.showing - 40% off page opened from long-press app-icon quick action; see 5), sheet DeleteFeedbackView (QuickActions.asking), sheet SharedSessionSheet (share-link session).

### 1.4 Navigation per tab (live)
- HOME (HomeTab.swift, 313): ScrollView sections: header (greeting, streak flame chip -> sheet StreakSheet), coachCard (opens Coach fullScreenCover), today (today's session card -> switches Training tab / starts), HomeRankCard (level badge
  -> sheet LevelsSheet), GlobalBoardCard (-> sheet LeaderboardView), week (7 day pills), shortcuts (Run -> fullScreenCover RunView; Film; Fuel; Free session), fuel summary, Fix List. Nav: NavigationStack; fullScreenCover RunView; sheet StreakSheet.
- TRAINING (TrainingTab.swift 637 + TrainingHub.swift 459): TabHeader + TrainingPartPicker segmented [Plan | Drills | Fitness].
    Plan: week pills (7 days, picked day), match-day picker (`Answers.matchDay`), today's session (LabPlan.planned) or recovery day (stretches) or match routine, Fix List.
    Drills: TrainingDrillsPart (tools: voice drills (fullScreenCover VoiceDrill), ready-made sessions (ProSession lists technique/hybrid/workouts), quick drills by skill, link to LabDrillLibrary).
    Fitness: run card (fullScreenCover RunView), workouts, fitness drills, free session logger (FreeStart).
    Pushes (navigationDestination): Drill -> DrillDetail; ProSession -> LabSessionPage (level chips Park..World Class + drills list); LabRoute.drills -> LabDrillLibrary (search + skill filter);
    Completion -> LoggedDetail. fullScreenCover: RunView, SessionRun (sequence of DrillTimer per drill: intro -> clock -> rate "How did it go?" -> result XP).
- FILM (FilmTab.swift 829): intro/how-it-works, history list of FilmReview; `+` opens sheet FilmReviewSheet (pick clip via PhotosPicker .movie, pick moments/clip kind, optional note) -> AI review (ClipFrames + Vision) or
  questions flow; pushes FilmReviewPage(review) (FilmAIReportView: score ring, verdict, strengths, fixes w/ drills, cues; VideoPlayer of the clip), DrillDetail.
- NUTRITION (NutritionTab.swift 862 + NutritionPlan.swift + FoodScan.swift + FoodList.swift): day pills, kcal ring/macros/water vs targets, NutritionPlanCard (AI plan -> sheet NutritionPlanSheet),
  FoodScanCard (-> sheet FoodScanSheet: camera/photo -> /food-scan -> review list -> log), meal plans (MealPlan), "+ add food" sheet FoodSheet (search ~270 foods in 9 groups, Recent tab, custom entry), sheet FuelBodySheet (age/height/weight/goal).
- PROFILE (ProfileViews.swift 412 + ProfileExtras.swift 627 + CardViews.swift 664 (settings) + StatsViews parts + SpiderGraph): identity (avatar via PhotosPicker, name alert edit, club chip, team chip off),
  numbers tiles (streak etc -> StreakSheet), SkillMapCard (spider/radar of 6 attrs -> push SkillDetail via SkillRoute), LevelBar (tap -> sheet LevelsSheet), CareerCard (-> sheet YearSheet), AchievementsCard, TrainingChart
  (Swift Charts). Gear button -> push SettingsView (CardRoute.settings). Settings groups: YOU (photo, name), TRAINING (logged sessions -> LoggedPage, training reminders toggle), APP (haptics), SPREAD THE WORD (share app link,
  rate), HELP (email support, billing/subscription (manageSubscriptionsSheet / PlanCard + CancelFlow sheet), restore purchases, redeem App Store code, privacy, terms), ACCOUNT (delete account confirmationDialog -> rpc delete_my_account).
  Sign-in sheet (ProfileViews.swift:251) when not signed in.
- Other presentation: confirmationDialog for destructive actions; .alert for name edit; presentationDetents (.large/.medium/.height) -> Android ModalBottomSheet.
- DORMANT screens (compiled but no entry point in the 5 tabs): SessionsTab/SessionScreen/MySessions/SessionDetail/SessionCard/EditRow (SessionsViews.swift 629), SessionsTab.swift TrainTab/StartHero/RecentRow (AreaIcon is LIVE),
  PlanViews PlanTab/DayDetail/AddDrills/Templates/RunLauncher (SessionDone IS LIVE), PlanCards.swift (WeekBallHero/WeekRow/DayHero - only by dormant), WeekBall.swift, LevelViews.swift (LevelCarousel), ProViews.swift (PremadeShelves/
  ProSessionDetail), SessionPlayer.swift + SessionActivity (via ActiveRun.start - callers all dormant), StatsViews.StatsTab (its sub-views YearSheet/BadgeBook/LevelsSheet/TrainingChart/BadgePatch/FireHero ARE used by Profile/Home),
  FutCard.swift (declared, never used), CardViews.PlayerRadarCard (unused), Data/Club ClubFinder (only dead LocalTeamViews). Port only what a live view instantiates; confirm with the owner whether to resurrect SessionPlayer.

====================================================================================================================================
## 2. Per-file inventory (non-dead files). Format: file (lines) - purpose. TYPES: ... DEPENDS: ... iOS-ONLY: ... -> Android note
====================================================================================================================================
(DEPENDS = main other files; PostHog = PostHog SDK, RC = RevenueCat; "Theme" = UI/Theme.swift C/F/game button; "Haptics" = UI/Haptics.swift used nearly everywhere.)

### App / Shared
- App.swift (351) - entry, root gating, MainTabs, Nav, DebugRoute, StatusBarFade, `page()` modifier, TEAMS_ON. TYPES: SoccerMaxApp, MainTabs, DemoDone(debug), Nav, AppTab, DebugRoute, PostHogExportLogger.
  DEPENDS: Purchases, AppStore, OnboardingFlow, PaywallGate, all tabs, SessionPlayer, FreeSession, CoachView, StayOffer(QuickActions), Team, Backup, Reminders, ShareLinks, WidgetSync, StreakFire.
  iOS-ONLY: PostHog, UIKit appearance proxies, CoreText font registration, UIApplicationDelegateAdaptor, scenePhase, onOpenURL, ShareLink, fullScreenCover/sheet, Metal shader precompile.
- Shared/Streak.swift (62) - dateKey()/keyDate()/addDays()/daysBetween() and `AirStreak` (streak = >=10 min on a day, kept days at most 3 apart chain; deadline = last kept day + 4 days at midnight; air() 0..1). Pure Kotlin port. (Shared with widgets.)
- Shared/WidgetSnapshot.swift (51) - JSON written to App Group `group.com.skillerai.ios` widget.json: {trained:[dayKey:min] (last ~190 days), match?:{id,home,away,homeGoals,awayGoals,league,date,minutes,watched}, updated}. iOS-ONLY: App Group container. (match = dead Matchday)
- Shared/SessionActivity.swift (26) - ActivityKit attributes {session} + ContentState {drill,dose,index,count,startedAt,paused?}; `clock(seconds)` formatter. iOS-ONLY: ActivityKit -> Android foreground-service ongoing notification w/ chronometer.

### Data/
- Data/Store.swift (659) - AppStore (@Observable, saves each field to UserDefaults JSON on didSet), Answers, PlanItem, Session, CardMath (FC-card stats from answers), Recommend (drill scoring/week), tier. DEPENDS: Library, Stats, WidgetSync, Club.
  iOS-ONLY: UIImage avatar (Application Support/avatar.jpg, square 600px JPEG q.85), UIGraphicsImageRenderer, UserDefaults. Fields: see section 3.
- Data/Stats.swift (178) - Completion, LoggedDrill, Level(xp)->lv (need(l)=200+100*(l-1)), LevelBadge (20 badges, SF symbol per level, rarity tier every 5 levels: Bronze/Silver/Gold/Diamond, roman I-V), AppStore.air/xp/complete/week(back:),
  `minText`. DEPENDS: Streak, Lab.bonusXP. Pure logic.
- Data/Library.swift (391) - loads Resources/library.json (translated via tr() when non-English), Drill/Move/Template/ProSession/Axis/... models, ImageCache (bundle images, ImageIO thumbnails), RemoteImages (URL cache in Caches/crests),
  date helpers DAYS/dateOf/todayKey/weekRange. iOS-ONLY: UIImage, ImageIO, NSCache, FileManager caches. See section 3.
- Data/Purchases.swift (359) - RevenueCat wrapper `Purchases` (@Observable), PayID, Legal links. iOS-ONLY: RevenueCat iOS SDK (Android: purchases-android), StoreKit intro-offer eligibility. See section 5.
- Data/Team.swift (1220) - NOT mostly dead: it is the SUPABASE CLIENT + account. LIVE parts: SupabaseConfig (:18), SupabaseREST (:1019; auth/rest/rpc/functions/storage), Nonce, Keychain, Team.signIn(Apple)/signOut/refresh/pushProfile/
  refreshTrial/markTrialUsed/myGiftCode/redeemGift/redeemLifetime/claimCreator/redeemOff40/preview/deleteAccount/report/block, KeptBits. DEAD parts: teams, feed, chat, polling, TeamStreak, Shareable/PostMeta(partly used by share links).
  iOS-ONLY: AuthenticationServices (Sign in with Apple), Security Keychain (session stored under key `sm.supabase.session`), CryptoKit SHA256, UIImage. Android: EncryptedSharedPreferences, Credential Manager/Google.
- Data/Backup.swift (162) - cloud backup of UserDefaults JSON (see section 3/4). iOS-ONLY: CryptoKit SHA256, UIApplication.beginBackgroundTask, UIGraphicsImageRenderer (240px JPEG avatar).
- Data/ShareLinks.swift (244) - share cards 1200x630 rendered with SwiftUI ImageRenderer, POST to site /api/share, UIActivityViewController, PostHog share events. Mostly dead now except `ShareLinks.id(from:)`/`fetch` (open shared session) and
  `ShareCards.gift` (Profile "SEND A FREE WEEK", GiftCard removed). iOS-ONLY: ImageRenderer, UIActivityViewController. Low priority.
- Data/Reminders.swift (104) - local notifications: train-<0..13> 5 PM, match-<i> 9 AM, streak-end (5 h before AirStreak.deadline), trial-end (24 h before RC trial renews). Rebuilt on open/background. DEPENDS: LabPlan, AirStreak, Purchases.
  iOS-ONLY: UserNotifications -> WorkManager/AlarmManager + NotificationManager (exact alarms).
- Data/WidgetSync.swift (62) - writes WidgetSnapshot + reloads WidgetKit. iOS-ONLY: WidgetKit, App Group -> Android Glance/AppWidget (optional).
- Data/SessionSpot.swift (56) - one-shot CLLocationManager fix (rounded to ~100 m) when a session starts. Only used with TEAMS_ON (OFF) -> SKIP.
- Data/Club.swift (142) - Club model (Codable) + ClubFinder/HatTrickLocal (https://api.hattricklocal.com/api/public/v1/clubs, MCP https://hattricklocal.com/mcp); ClubCrest view (initials crest). Search UI is in dead LocalTeamViews -> ClubFinder NOT live.
  Club model IS live (store.club, saved `sm.club.v1`, shown on profile/backed up).

### Onboarding/
- Onboarding/OnboardingFlow.swift (980) - flow + shells. TYPES: OBStep, OnboardingFlow, OBContext, OBShell, PickStep, LanguageStep, MownPitch, Welcome, SignBackInSheet, InviteCodeSheet, NameStep/NameField, PositionStep/PitchLines,
  Wants/WantsStep, JoinTeamStep(off), PaywallStep, PaywallGate, AccountStep, AccountBall, GlowIcon, PhotoAsk, PhotoNudge, OBTrack(PostHog), NotifyStep.
  DEPENDS: Controls, PlanReveal, BodyStep, Paywall, Team/AppleSignIn, Reminders, Backup. iOS-ONLY: PhotosUI PhotosPicker, UserNotifications, StoreKit(requestReview), PasteButton, Contacts (in dead team step), PostHog.
- Onboarding/Controls.swift (357) - Options rows, Chip, Wrap, BallSlider, IconBall (AppBall.png round), Tile3D, DayKey, SourceLogo, CheckBox, GameSegmented, SlowBack, ProgressBar. DEPENDS Theme/Haptics. Pure SwiftUI.
- Onboarding/Paywall.swift (925) - PaywallView (uses RevenueCatUI PaywallView if the offering has a dashboard paywall, else custom SoccerMaxPaywall: headline, outcomes, growth, rating, plans, TrialSteps, trust, dock CTA,
  Privacy/Terms/Restore, "HAVE A CODE?" (JoinCodeSheet), "redeem App Store code" (offerCodeRedemption), FeaturesSheet, PaywallReel (Blender-video reel; videos missing -> fallback), PlanTile, PayIcon/PayGlyph (hand-drawn icons).
  iOS-ONLY: RevenueCatUI, StoreKit offerCodeRedemption, AVPlayer reel, PostHog. Android: RevenueCat paywalls-ui (com.revenuecat.purchases:purchases-ui) or custom.
- Onboarding/FutCard.swift (140) - FC-style shield player card (Shield, TierLook gold/silver/bronze/max). NOT instantiated anywhere live (retired) -> skip.

### Screens/ (live)
- AIVision.swift (328) - AIConsent/AIConsentCard/AIGate (sign-in -> consent -> content), AIUsage (daily remaining in `ai.left.v1`), AICall.post(edge fn) , FilmAIReport/FilmAIFix, ClipFrames.make (8 frames from video), Pose.read (Vision body pose -> knee angles/lean text),
  FoodScanResult/Item, PhotoPrep.jpeg, CameraPicker. iOS-ONLY: Vision VNDetectHumanBodyPoseRequest -> ML Kit Pose Detection / MediaPipe (optional; it is only a hint in the prompt), AVAssetImageGenerator -> MediaMetadataRetriever/MediaExtractor,
  UIImagePickerController -> CameraX/ActivityResultContracts.TakePicture.
- BodyStep.swift (77) - onboarding age/height/weight wheels (metric/imperial). Pure UI.
- CancelFlow.swift (212) - 3-page "why cancel" retention flow ending in Apple's manageSubscriptionsSheet; PostHog cancel_* events; offers discount. iOS-ONLY: StoreKit manageSubscriptionsSheet -> Play subscription deep link. Low priority.
- CardViews.swift (664) - CardRoute, PlayerRadarCard(unused), Hexagon/Radar, StatTile/StatBar, StatDetail, SettingsView, PlanKind/PlanCard (current plan display), SettingRow, TestOnboardingPicker(debug).
  iOS-ONLY: PhotosPicker, RevenueCatUI `presentCustomerCenter` (CardViews.swift:427, Billing & subscription), StoreKit manage subscriptions, Charts, ShareLink (App Store id6814847450), UIApplication.open (rate).
- Coach.swift (417) - AI chat: Coach store (saves last 60 msgs in `coach.chat.v1`, consent `ai.consent.v2`), context builder (`Coach.context`), CoachView (bubbles, typing indicator, clear), CoachBadge/SparkleBadge. Network: edge fn `coach`. DEPENDS Team.api, AIGate, LabData, Mascot. Pure SwiftUI + Supabase.
- DrillLibrary.swift (76) - LabDrillLibrary (search + skill filter list) / LabRoute. Pure UI.
- DrillsViews.swift (726) - DrillPicker, SkillHeader, DrillRow, Cover, Segments, DrillDetail (board/animation, setup, gear, steps, keys, harder, next rung, "Start drill"), Part, GearRow, DayPicker, DrillTimer (intro/clock/rate/result, XP via Lab.drillXP; keeps screen on),
  SessionRun (multi-drill sequence). iOS-ONLY: TimelineView, UIApplication.isIdleTimerDisabled -> FLAG_KEEP_SCREEN_ON. DEPENDS DrillBoard, DrillVideo, Lab, Stage3DView(StageBox).
- FilmTab.swift (829) - Film tab, FilmReviewSheet (setup, analysing, questions, result), FilmReviewPage, FilmScore (word+color for score), FilmAIReportView. TYPES: ClipFile(Transferable). Network: edge fn `film-review`.
  iOS-ONLY: PhotosUI (movie import copies to Documents/film), AVKit VideoPlayer/AVPlayer, CoreTransferable. DEPENDS AIVision, LabData(FilmRules/FilmGuide/Lab), DrillsViews.
- FoodList.swift (251) - extra food table (`Foods.more`), values per serving. Port data as JSON/Kotlin list (~270 items total with LabData Foods.base).
- FoodScan.swift (277) - FoodScanSheet (pick/scanning/review stages, untick items, scale portions, log to Lab) + FoodScanCard. iOS-ONLY: PhotosPicker, fullScreenCover camera (CameraPicker). Network: edge fn `food-scan`.
- FreeSession.swift (600) - TrainingArea (15 presets + custom in `sm.customAreas.v1`), SessionPart, SessionMedia (photos/videos saved to Documents/SessionMedia), PickedMovie, MediaTile, MediaViewer, FreeRequest/FreeStart, FreeSession (timer with category switching,
  pause/resume, attach media at end, wrap -> SessionDone), NewCategory sheet. iOS-ONLY: PhotosPicker, AVKit VideoPlayer, AVAssetImageGenerator thumbs, ActivityKit via LiveRun (live timer on lock screen), PostHog session_started/completed, UIGraphicsImageRenderer.
- HomeTab.swift (313) - see 1.4. DEPENDS Lab, Ranks, StreakSheet, RunView, Coach.
- LabData.swift (1009) - LabPlan (today's session rules by position/rest days/match day; recovery stretches; tips), FilmMistake/FilmRules/FilmGuide (question tables), FilmReview, FilmFiles (Documents/film), FoodItem/Foods (base list), FoodEntry/FuelDay/FuelBody/FuelTargets
  (Mifflin-St Jeor targets), `Lab` store (all `lab.*` keys, XP rules), LabPanel/LabRing/LabKicker/LabBar shared components. THE biggest logic file to port exactly (plan rules, XP, targets). iOS-ONLY: none (Foundation/Observation).
- LevelViews.swift (162) - LevelCarousel/StadiumModel (stadium images missing) - DORMANT.
- LoggedViews.swift (261) - LoggedSessions/LoggedRow/LoggedDetail/LoggedPage: finished sessions list + detail with drills/media. Live (Settings > Logged sessions, Home/Training deep). DEPENDS FreeSession media (MediaViewer).
- NutritionPlan.swift (245) - AIPlan, NutritionPlanStore (`ai.plan.v1`), NutritionPlanCard/Sheet. Network: edge fn `nutrition-plan`.
- NutritionTab.swift (862) - tab + MealPlan, FoodSheet (add food), FuelBodySheet. Pure UI + Lab.
- PlanCards.swift (550) - habit-tracker pieces (Ring, DayMedallion, Halo, CheckBadge, CoverFan, MowedStripes, ChalkLines, DaySurface, WeekRow, StreakChip, DayHero, RestArt, WeekBallHero); mostly dormant (used by PlanTab). `Ring/CheckBadge` may be reused.
- PlanReveal.swift (208) - AgreeStep, BuildPlanStep, PlanReadyStep (onboarding end). Live.
- PlanViews.swift (558) - PlanTab(dormant), RunLauncher(dormant), SessionDone (LIVE: post-session result: XP, level-up, streak fire, confetti), PlanRoute. DEPENDS StreakFire, LevelBar.
- ProViews.swift (359) - premade sessions UI (PremadeShelves, Shelf, PlayerPoster, TechniqueTile, ProSessionDetail, ProHero, PhotoCredit, ProTile) - DORMANT (art missing; `pros`/`fitness` arrays are empty in library.json anyway).
- ProfileExtras.swift (627) - SkillMapCard/SkillRadar/SkillBar/SkillDetail, CareerNumbers/CareerCard, Achievement/AchievementsCard (computed from logs). Live. Canvas drawing for radar.
- ProfileViews.swift (412) - Profile tab, Avatar, GiftCard(unused), ShownTeam/TeamChip/TeamDisplayPicker (team display, TEAMS off), sign-in sheet. iOS-ONLY: PhotosPicker, Charts, ShareLink.
- Ranks.swift (500) - Ranks (xp_sync, leaderboard_period/leaderboard rpc), HomeRankCard, GlobalBoardCard, InitialDot, LeaderboardView (TODAY/WEEK/TOTAL tabs). Network: rpc.
- RunTracker.swift (300) - RunLog (Codable), RunFormat, RunTracker (CLLocationManager, background updates), RunView (distance/time/pace/top speed + MapKit route polyline; confirm end). iOS-ONLY: CoreLocation + UIBackgroundModes location,
  MapKit Map/MapPolyline -> Android FusedLocationProvider + foreground service (location type) + Google Maps Compose/osmdroid. Run stored in `lab.runs.v1`, +1 XP per 50 m (max 100).
- SessionPlayer.swift (457) - DORMANT full-screen player: RunRequest, ActiveRun, LiveRun (Live Activity), SegmentBar, Glass* buttons, DrillInfo sheet, PostHog session_started/completed. iOS-ONLY: ActivityKit, iOS26 glass.
- SessionsTab.swift (157), SessionsViews.swift (629) - DORMANT (AreaIcon in SessionsTab.swift is LIVE: icon tile for TrainingArea).
- Splash.swift (85) - SplashView animation. Pure UI.
- StatsViews.swift (1189) - parts LIVE via Profile/Home (StatsTab + FireHero are dormant), StreakInfo, BadgeBook, BadgePatch (hex patch w/ tier metal rims), RankShield/EmblemMetal (tier colors), WeekMinutes, Totals, YearSheet (year heatmap), LevelsSheet (all levels),
  TrainingChart (Swift Charts bar chart with ChartRange), DaySessions, SoftTile, AllTimeStat, MonthPreview, GlassCapsule/GlassMenuLabel. iOS-ONLY: Charts, `.sensoryFeedback`, TimelineView, Canvas. Metal shader via StreakFire.
- StayOffer.swift (578) - AppDelegate/SceneDelegate (quick action + orientation), QuickActions (dynamic app-icon long-press shortcut "WAIT, DON'T DELETE ME!" -> 40%-OFF page with 10-min timer; after onboarding -> "Deleting? Tell us why"
  PostHog survey), StayOfferView (TicketShape, DigitTile, OfferTile, Confetti), DeleteFeedbackView. iOS-ONLY: UIApplicationShortcutItem, StoreKit, PostHog Surveys. Android: dynamic shortcut / skip entirely (Play policy: likely skip).
- Streaks.swift (226) - StreakSheet: current/best streak, time left, month calendar, milestones. Pure UI.
- TrainingHub.swift (459) - TrainingPart picker, Drills + Fitness parts, VoiceDrill (calls out moves/cone colors). iOS-ONLY: AVSpeechSynthesizer + AVAudioSession -> Android TextToSpeech.
- TrainingTab.swift (637) - Training tab, LabDrillRow, LabSessionPage. Pure UI + Lab/LabPlan.

### UI/
- Theme.swift (478) - C colors, F fonts, Disp, AppBackground, Tint+GameButtonStyle, PressStyle, GameCard, dock(), H, BallGlyph, TabHeader, screenTitle/tabRoot, SearchField, DuoColumn, `Lang`/LangState/LangBundle/tr()/Text overloads, weekdayName.
- Haptics.swift (103) - 13 named haptic patterns; iOS-ONLY CoreHaptics -> Android VibrationEffect.createWaveform/Composition (see section 6).
- DrillBoard.swift (513) - Board Codable (from library.json) + BoardScript timeline + BoardPainter: top-down pitch drawing with cones/ladders/hurdles/goals/walls/players/balls/animated dashed runs and solid ball paths. Canvas + TimelineView(60fps) -> Compose Canvas + withFrameNanos. REQUIRED (all 155 drills use it).
- DrillVideo.swift (225) - DrillVideo (bundled mp4 loop: none exist), LoopingVideo (AVQueuePlayer+AVPlayerLooper), DrillStageView (video | board | WebGL stage), DrillFrames/DrillFrameImage (poster frames). iOS-ONLY: AVFoundation -> ExoPlayer; mostly fallback path only.
- LevelBar.swift (174) - LevelBar, XPBar, RankCard, StreakStrip, ProgressRow. Pure UI.
- Mascot.swift (295) - Mascot drawn in code (MascotDrawn: turf ball with eyes/brows/smile, MascotMouth, SpeechBubble, Typer typewriter text), MascotVideo (missing .mov -> fallback). TimelineView/Canvas.
- ProPhoto.swift (43) - FocalFill/PremadeArt (crop images keeping focus) - dormant. UIKit UIImage.
- SpiderGraph.swift (684) - SpiderStats/SpiderCard/SpiderCenter/SpiderGraph/SkillAttr/SkillSource/SkillSnapshot/SkillMap: 6-axis radar (start dashed outline vs now), snapshot from answers + training. Canvas.
- Stage3DView.swift (221) - StageParams JSON, WKWebView host for Stage/stage.html (three.js), StageBox. FALLBACK ONLY -> skip (see TL;DR 5).
- StreakFire.swift (171) + StreakFire.metal (126 lines, `streakFire` colorEffect raymarched flame; iOS 18 `ShaderLibrary`) + Embers - flame hero (heat 1..0.35; never fully out). LIVE only on SessionDone (PlanViews.swift:504); Home header uses a plain flame.fill SF symbol + count chip; StatsTab/LevelBar StreakStrip (dormant) use it too -> port as animated Canvas flame, shader optional. iOS-ONLY: Metal ShaderLibrary -> AGSL RuntimeShader (API 33+) with Canvas particle fallback (minSdk 26).
- TouchGlow.swift (211) - PageGlow (green glow follows finger), CodeEntry/CodeBox/Keypad/KeyCap (6-digit code entry), UIPasteboard, UIScreen. Used by InviteCodeSheet/JoinCodeSheet (creator codes).
- WeekBall.swift (405) - truncated-icosahedron week ball drawn in Canvas (BallGeometry, PanelState, StitchBorder); dormant (PlanTab/PlanCards). Skip unless reinstated.

====================================================================================================================================
## 3. Data model & persistence
====================================================================================================================================
All persistence = UserDefaults (JSON `Data` blobs encoded with JSONEncoder, default Date strategy = seconds since 2001-01-01 as Double!) + a few files. Android: DataStore/Room/files; keep JSON shapes if backup compat with iOS is desired
(NOTE Backup merge compares `completions[].date` as Double (Swift reference-date seconds) - Backup.swift:95; an Android client sharing the same Supabase backup row must write/read that same representation, or version the blob `v`).

### 3.1 UserDefaults keys (live code) -> Swift type
| key | type | where / notes |
| sm.answers.v1 | Answers (JSON) | Store.swift:119 (backed up) |
| sm.plan.v1 | Week = [String(day "Mon".."Sun"): [PlanItem]] | raw drills put on a day; default `starter` (Sat: juggling) |
| sm.sessions.v1 | [Session] | named sessions; defaults starterSessions (3) + fitnessSessions (3, added once, flag sm.fitness.v1) |
| sm.daysessions.v1 | [String:[String]] | REMOVED at init (legacy) |
| sm.moves.v1 | [String] learned move ids |
| sm.onboarded | Bool | plain |
| sm.log.v1 | [String(dateKey): [String(drillId): Int(sets)]] |
| sm.finished.v1 | Set<String> dateKeys of finished days |
| sm.since | String dateKey, first day tracked |
| sm.trained.v1 | [String(dateKey): Double minutes] -> drives streak/stats; also pushed to widgets |
| sm.film.v1 | [String: Double] film minutes (Matchday legacy; still read by stats totals) |
| sm.completions.v1 | [Completion] |
| sm.seenlevel | Int | highest badge level seen (NEW badge) |
| sm.level.v1 | Int? | training level picked 0..4 (Park..World Class); nil -> from Answers.level (Store.startLevel) |
| sm.club.v1 | Club? |
| sm.fitness.v1 | Bool | one-time fitness sessions seeded |
| sm.haptics | Bool (default true) | Settings > Haptics |
| sm.units | (listed in backup plainKeys; BodyStep metric/imperial) |
| sm.remind | (backup plain key; reminders on/off is Answers.notify) |
| sm.fireHint | (backup plain key; hint seen) |
| sm.paid | Bool | cached RC entitlement active |
| sm.trial.used | Bool | one free week used on this phone/account |
| sm.gift.code | String | my gift/invite code (rpc my_gift_code) |
| sm.team.pending | String | pending 6-digit code (creator/team) from link/onboarding |
| sm.creator.name | String | creator linked via claim_creator |
| sm.team.trial / sm.team.trialused / sm.team.freelife | Date? / Bool / Bool | server trial state cache (profiles.trial_until/trial_used/free_for_life) |
| sm.team.cache2, cache, seen, blocked, hidden, picsent, avatars, profile.team | team feed caches - DEAD (cleared on account delete) |
| sm.backup.checked / .sent / .pic | Bool / String(sha256 of blob) / String | backup bookkeeping |
| sm.photo.asked / sm.photo.opens | Bool / Int | ADD A PHOTO nudge |
| sm.customAreas.v1 | [TrainingArea] | user-made free-session categories |
| sm.offer40.start | Date | 40% off clock start (10 min) |
| sm.paywall.seen | Bool | enables app-icon long-press offer |
| sm.map.share, sm.widget.crests, sm.md.*, sm.contacts.*, sm.kit.* | DEAD |
| lab.done.v1 | [String(dateKey): [String(drillId)]] ticked drills (keeps ~31 days) |
| lab.fix.v1 | [String] Fix List drill ids (max 12, newest first) |
| lab.fixcount.v1 | [String:Int] times each Fix List drill done (3 clears it, Lab.fixGoal) |
| lab.film.v1 | [FilmReview] |
| lab.fuel.v1 | [String(dateKey): FuelDay] (keeps last ~90 days) |
| lab.body.v1 | FuelBody |
| lab.runs.v1 | [RunLog] (max 200) |
| lab.xp.v1 | Int bonusXP ; lab.xp.session : String (last day full-session bonus given) ; lab.start : Date (training start = week 1) |
| lab.mymatch.ready | String "2026-12-03:eat,2026-12-03:kit" pre-match checklist ticks (@AppStorage) |
| ai.consent.v2 | Bool | one yes for Coach+film+food (App Store 5.1.2(i)) |
| ai.left.v1 | [String "kind|dateKey": Int] AI uses remaining |
| ai.plan.v1 | AIPlan |
| coach.chat.v1 | [CoachMessage] last 60 |
| AppleLanguages | [String] set by Lang.use |
NOT BACKED UP: all `lab.*` keys, ai.*, coach.chat, runs, film reviews, food log, media files (Backup.dataKeys covers only the sm.* AppStore data - Backup.swift:23-27). So nutrition/film/runs/XP bonus are device-local only.

### 3.2 Files
- Application Support/avatar.jpg (profile photo, 600 px square JPEG q.85) - Store.swift:172
- Documents/film/<uuid>.<ext> (film clips, kept) - LabData.swift:563 FilmFiles
- Documents/SessionMedia/ (free-session photos/videos) - FreeSession.swift:65 (not backed up)
- Caches/crests (RemoteImages), Caches/DrillFrames, Caches/TeamMedia (dead)
- Keychain `sm.supabase.session` = JSON {access, refresh, expires(Date), user(id)} (Team.swift:1026) -> Android EncryptedSharedPreferences.
- App Group widget.json + crest PNGs (widgets) - optional.

### 3.3 AppStore (Data/Store.swift:139) - @Observable; persisted fields (each didSet -> UserDefaults)
answers: Answers; week: [String:[PlanItem]]; sessions: [Session]; daySessions: [String:[String]] (always []); learned: [String]; onboarded: Bool; log: [String:[String:Int]]; finished: Set<String>; since: String;
trained: [String:Double]; film: [String:Double]; completions: [Completion]; seenLevel: Int; pickedLevel: Int?; club: Club?; avatar: UIImage? (file).
Derived: trainingLevel (pickedLevel ?? startLevel(answers.level)), air (AirStreak.compute(trained)), xp = sum(completion.xp) + Lab.bonusXP, level (Level(xp)), streak, sessionsThisWeek, minutesThisWeek, keptDays, keptBitmap (400-day hex bitmap).
Key funcs: logDrill(PlanItem, seconds) (adds minutes to `trained`+`log`), complete(name, minutes, seconds, drills, area, media, parts) (appends Completion if minutes>=1), setLevel, apply(Template), nextMove, resetOnboarding.
### 3.4 Answers (Store.swift:11) Codable
first="", last="", age: String?, level: String?, position="CM", foot: String?, gender: String?, wants: [String]?, best: [String]=[], fix: [String]=[], fear: String?, selfRating: [String:Int]= {SHO,PAS,DRI,DEF,PHY,BC: 5},
with="Solo", gear: [String]=["Ball"], space: String?, days: [String]=["Mon","Wed","Fri"], minutes=30, goal: String?, when: String?, source: String?, notify: Bool?, agreedAt: Date?, drills: [String]=[], pledged=false,
heightCm: Double?, weightKg: Double?, trainDays: String? ("1-2 days"|"3-4 days"|"5-6 days"|"Every day"), fuelGoal: String? ("Build muscle"|"Stay lean and fast"|"More energy for games"|"Just eat better"), matchDay: String? ("Sat"; set on Training tab).
Computed: trainingDaysPerWeek (2/4/5/7, default 3), firstName ("Player" fallback), cardName, positionName (Library.positions[position]). All optional fields decode when missing (old saves).
### 3.5 Other Store types
- PlanItem {drill: String, sets: Int, reps: Int?, min: Int, unit: String?}  (reps parsed from Drill.reps "4 × 45 s" via /^(\d+)\s*×\s*(\d+)\s*(.*)$/; retime(): min scales with sets*reps).
- Session {id: String(UUID), name, items:[PlanItem], pro: String?, kind: String? ("fitness"|nil), level: Int?}  (isFitness: pro->Library.isFitness; else no drill needs "Ball")
- Completion {date: Date, name, minutes: Int, seconds: Int?, drills: [LoggedDrill]?, area: String?, media: [String]?, lat/lng: Double?, parts: [SessionPart]?}; xp = 50 + 10*minutes (Stats.swift:6-22)
- LoggedDrill {drill, name, dose: String, seconds: Int}; SessionPart {area, name, icon, seconds}; TrainingArea {id,name,icon}
- Club {name, town?, lat?, lon?, key?, state?}; Level(xp): lv, into, need; need(l)=200+100*(l-1).
- Lab (LabData.swift:701) fields: done, fixList, fixCount, reviews:[FilmReview], fuel:[String:FuelDay], body:FuelBody, runs:[RunLog], bonusXP, sessionBonusDay, startDate. XP constants: xpSession 50 (all of today's plan done, once/day), xpReview 40, xpFoodDay 10 (first food of day),
  drill XP = round(min(t,cap)/60 * (2+level)) + 5 if t >= drill.min*60 (min 30 s counts; cap = max(2*min*60,120) s), x quality 0.6..1.15; run XP min(100, meters/50).
- FilmReview {id: UUID, date, title, mistakes:[String], note, clip: String?, drills:[String], ai: FilmAIReport?}; FilmAIReport {usable: Bool, problem, action, score: Int, verdict, strengths:[String], fixes:[{title,detail,drill_ids:[String]}], cues:[String]}
- FoodEntry {id: UUID, name, kcal: Int, protein, carbs, fat: Double, time: Date}; FuelDay {entries:[FoodEntry], water: Int (250 ml glasses, max 30)}; FuelBody {weightKg, heightCm: Double, age: Int, trainingDays: Int=3, goal: String?, position: String?}
  FuelTargets.make: Mifflin rest = 10w+6.25h-5a-78; active=1.4+0.075*days (+.05 CM, -.05 GK); +300 kcal build muscle, +150 more energy; clamp 1800..4500; protein 1.6 g/kg (1.8 build muscle); fat 25% kcal/9; carbs rest; water glasses = w*35/250 clamped 6..16; no body -> 2400/100/330/70/8.
- RunLog {id, date, meters, seconds, topSpeed (m/s)}
- CoachMessage {id, role "user"|"assistant", text, date}; AIPlan {summary, meals:[{when,name,foods:[String],kcal,protein}], matchday:[String], habits:[String], made: Date, kcal: Int}
- AirStreak (Shared/Streak.swift): keep=10 min, window=3 days (see above).
- CardMath (Store.swift:518) / Recommend (Store.swift:577): FC-card stats (STATS SHO PAS DRI DEF PHY BC), tier (>=75 gold, >=65 silver, else bronze), drill scoring for plan (Recommend.week/top).
### 3.6 Library (Data/Library.swift) - Codable models decoded from Resources/library.json (JSON keys == Swift property names)
Drill {id, name, skill, level:Int, who, min:Int, space, gear:[String], kit:[GearPiece{item:String?,label}], needs:[String], setup, how:[String], reps, points:[String], progression:String?, stats:[String], fixes:[String], fears:[String]?, tags:[String]?, sources:[String]?, video:Bool?, board:Board?}
Board {side: Bool?, props:[{k, x, z, yaw, rungs:Int?, c:String? (cone colour), w:Double? (wall width)}], players:[{kit, x, z, yaw}], balls:[[x,z]], paths:[{pts:[[x,z]], ball:Bool?, both:Bool?}]}  (metres, x right, z down screen; yaw radians; players[0]= "you")
Move {id, name, level, use, famous?, scene, steps:[{text,k}], dur, keyTimes:[Double]} ; Template {id,name,sub,days:[String],tint,perDay,drills:[String]}; TrainingLevel {id,name,minutes,line}
PlayerPhoto {by,license,licenseURL?,page,focus:[Double]}; ProDrill {id, sets?}; ProSession {id,title,player?,short?,position?,positions?:[String],photo?,quality?,kind?,levels:[[ProDrill]]}; Axis {key,label,builds}; SamplePlayer {name,level,xp,xpMax,streak,position,foot}
library.json top-level keys (counts): categories[12] (Ball mastery, Dribbling, First touch, Passing, Shooting, Defending, Awareness, Goalkeeping, Fitness, Runs, Core, Stretching), levelNames[6] (Starter..World Class), drills[155] (ALL have `board`; 0 have `video`),
ladders{12: skill -> ordered drill ids}, removed{} (old id -> new id), moves[1] (Drag-Back Turn), moveLevels{1:Starter}, templates[1] (3-Day Start), axes[6] (shooting,passing,... label+builds), start{6 axes: 40}, now{6: 45}, player{sample}, positions{14: code->name, e.g. GK Goalkeeper, CB Centre Back, CM...},
skills[12], levels[5] (park 15 min, club 20, academy 30, pro 40, world-class 50 with `line`), pros[0] (empty), technique[10] (ProSession kind null, 5 levels each), fitness[0], workouts[6] (kind "workout"), hybrid[2] (kind "hybrid").
Level index mapping: levels[0..4] = Park..World Class; ProSession.levels is indexed by this level (Library.levels names, LabSessionPage default "Club").
Localization of library: when Lang != en, Library.translated() maps string fields through tr() (drills: name,setup,space,how,points,progression,reps, kit labels; levels name/line; axes; templates; pros/technique/fitness/workouts/hybrid title,position,quality; moves name,use,steps.text; levelNames; positions).

====================================================================================================================================
## 4. Networking
====================================================================================================================================
Base: Supabase project https://pojdwcgicconsiiinyyi.supabase.co (Team.swift:19), publishable anon key hard-coded at Team.swift:21 (SupabaseConfig.key) (`sb_publishable_...`; meant to ship). No Supabase SDK: hand-rolled REST client SupabaseREST (Team.swift:1019).
Headers: `apikey: <publishable>`; `Authorization: Bearer <access_token>`; JSON. Timeout 15 s (rest/rpc), 75 s (functions), 120 s (storage).
### 4.1 Auth
- POST auth/v1/token?grant_type=id_token  body {provider:"apple", id_token, nonce(raw; Apple got SHA-256)} -> {access_token, refresh_token, expires_in, user:{id}}  (Team.swift:1033). Android: provider "google" (id_token + nonce) - needs Supabase Google provider + client ids.
- POST auth/v1/token?grant_type=refresh_token  {refresh_token} (Team.swift:1045-1049). Refresh when < 60 s left; 401 -> force refresh; dead refresh -> signOut.
- After sign-in: Purchases.identify(userId) (RC logIn), PostHog.identify(userId), Backup.pull -> refresh -> Backup.push; first/last name filled from Apple's fullName.
### 4.2 PostgREST tables (live)
- `backups`: GET backups?select=data,photo&user_id=eq.<uid> -> [{data:{v:1,data:{<sm.* json>},plain:{<plain keys>}}, photo: base64 240px JPEG}]; POST backups?on_conflict=user_id  Prefer: resolution=merge-duplicates,return=minimal  body {user_id, data:<snapshot>, updated_at(ISO8601), photo?}.
  Rules: never upload before first successful pull (`sm.backup.checked`); push on app background if SHA256(sortedKeys JSON) changed, blob < 280,000 bytes; pull merges (max minutes per day, union of finished/moves, completions by date, sessions by id) unless fresh install -> replace.
  Backup.dataKeys (JSON): sm.answers.v1, sm.plan.v1, sm.sessions.v1, sm.moves.v1, sm.log.v1, sm.finished.v1, sm.trained.v1, sm.film.v1, sm.completions.v1, sm.club.v1, sm.md.watched.v1.  plainKeys: sm.since, sm.seenlevel, sm.level.v1, sm.remind, sm.haptics, sm.units, sm.profile.team, sm.fireHint, sm.trial.used, sm.gift.code, sm.fitness.v1.
- `profiles`: POST profiles?on_conflict=id (merge-duplicates) body {id, name (<=40), position, streak, week_minutes, week_start, last_active (ISO), club (<=60)|null, level (<=999), avatar?(base64, only when changed), avatar_v?}; PATCH profiles?id=eq.<uid> {kept (400-day hex bitmap), kept_end};
  GET profiles?select=trial_until,trial_used,free_for_life&id=eq.<uid> (Team.refreshTrial). (Also GET profiles with members columns - team, dead.)
- RPC (POST rpc/<fn>, JSON args): xp_sync {p_xp, p_name, p_position, p_hidden?} -> {rank,total,xp,hidden}; leaderboard_period {p_scope: today|week|total, p_limit:50} -> [{place,name,pos?,xp,me}] ; leaderboard {p_limit} (fallback);
  delete_my_account {} ; report_post/report_player {p_post|p_user, p_reason}; mark_trial_used {} ; my_gift_code {} -> String; redeem_gift {p_code} -> {trial_granted}; redeem_lifetime {p_code} -> {lifetime:Bool,error?};
  claim_creator {p_code} -> {ok,name?,error?}; redeem_off40 {p_code} -> {ok,error?}; creator_preview {p_code} -> String name (used by paywall/onboarding code sheet when !TEAMS_ON); team_preview/gift_preview/lifetime_preview/off40_preview (gated by TEAMS_ON).
  Live set for Android: xp_sync, leaderboard_period, leaderboard, delete_my_account, claim_creator, creator_preview, mark_trial_used (+ optionally redeem_lifetime/redeem_gift/my_gift_code if "HAVE A CODE" keeps them).
- DEAD: teams, team_members, feed, blocks, create_team/join_team/leave_team, Storage bucket session-media (upload `storage/v1/object/session-media/<uid>/<name>`, download `.../object/authenticated/session-media/<path>`).
### 4.3 Edge functions (POST functions/v1/<name>; supabase/functions/*; model claude-haiku-5-5; reply language from body.lang = English language name e.g. "German")
Errors: JSON {error: String, remaining?: Int}; 403 no subscription (RC entitlement soccer_lab_pro checked server-side via api.revenuecat.com/v1/subscribers/<supabase uid>); 429 daily limit; 401 -> re-sign-in.
- `coach`  req {messages:[{role:"user"|"assistant", text}] (last 16), context: String (multi-line summary built in Coach.context(), Coach.swift:~95), lang} -> {reply: String, remaining: Int}
- `film-review` req {frames:[base64 JPEG <=340 KB each, up to 8, max 768px], context: String (FilmTab.aiContext: player, clip kind, which player, chosen moments, note, Vision body-pose notes per frame, list of "drill_id = Name" by skill), lang} -> {report: FilmAIReport, remaining} (limit 2/day)
- `food-scan` req {photo: base64 JPEG (<=550 KB, longest side 1024), note?: String(<=200), lang} -> {scan: {is_food: Bool, message, items:[{name,portion,grams,kcal,protein,carbs,fat}]}, remaining} (2/day)
- `nutrition-plan` req {context: String (age/gender/height/weight/position/level/goal/targets/recent foods/country), lang} -> {plan: {summary, meals:[{when,name,foods:[String],kcal,protein}], matchday:[String], habits:[String]}, remaining} (3/day)
- Server-only (not called by app): creator-auth, matchday-pull, revenuecat-webhook (creator payouts using subscriber attribute `creator_code` set by Purchases.tagCreator).
### 4.4 Other HTTP
- Share site (Netlify) https://glittery-banoffee-bbbd05.netlify.app : POST /api/share (header X-SM-Key: sm-share-1; body {kind,title,sub,img(base64 JPEG 1200x630),code?,open?,data?}) -> {url}; GET /api/share/<id> -> {kind,title?,open?,data?: PostMeta}. LOW priority (card sharing mostly dead).
  Privacy https://glittery-banoffee-bbbd05.netlify.app/privacy ; Terms: Apple EULA (use Google Play terms on Android); support email in Legal.supportEmail (Purchases.swift:52). App Store id6814847450 (rate/share).
- Hat Trick Local clubs API (Club.swift:69) + MCP (:70): NOT used by live code (search UI is dead).
- api-sports / highlightly / unsplash: only in dead Matchday/TapePlayer (Secrets.xcconfig.example lists APISPORTS_KEY, HIGHLIGHTLY_KEY, UNSPLASH_ACCESS_KEY) -> not needed. No live code reads them.
- RevenueCat SDK network, PostHog SDK network (https://us.i.posthog.com).
### 4.5 Info.plist keys read at runtime (Bundle.main.object(forInfoDictionaryKey:))
POSTHOG_PROJECT_TOKEN ($(POSTHOG_PROJECT_TOKEN) from Secrets/.env xcconfig; App.swift:76 token / :84 host), POSTHOG_HOST (https://us.i.posthog.com; App.swift:84), REVENUECAT_API_KEY (Purchases.swift:105; key starting `test_` = RC Test Store, `appl_` for prod; Android uses a `goog_` key -> BuildConfig.REVENUECAT_API_KEY).
Other Info.plist: URL scheme `soccermax` (soccermax://join/<code>, /s/<id>, /stats), universal links soccermax.app, UILaunchScreen color LaunchBackground, usage strings: Location (runs, background `location` mode), Camera (food scan). Entitlements: Sign in with Apple, App Group group.com.skillerai.ios.
Supported localizations: en, de, nl, pt, es, fr, it. Android scaffold already has locales_config.xml.
