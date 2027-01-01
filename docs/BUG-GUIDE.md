# Bug guide

Find what is broken, open that file, fix it, then check it. For every file in the repo, see [FILE-MAP.md](FILE-MAP.md).

## 1. What is broken?

### Pages

| Broken | Open first | Then |
|---|---|---|
| App won't open, wrong tab, a page doesn't open | [App.swift](../SoccerMax/App.swift) (`MainTabs`, `Nav`) | [Splash.swift](../SoccerMax/Screens/Splash.swift) |
| Onboarding: order of steps | [OnboardingFlow.swift](../SoccerMax/Onboarding/OnboardingFlow.swift) (`OBStep`) | |
| Onboarding: a question or answer | [OBQuestions.swift](../SoccerMax/Onboarding/OBQuestions.swift) | [OBKit.swift](../SoccerMax/Onboarding/OBKit.swift) |
| Onboarding: first video slides | [OBIntro.swift](../SoccerMax/Onboarding/OBIntro.swift) | [intro_clips.py](../content/intro_clips.py) |
| Onboarding: agreement, "plan is ready" | [PlanReveal.swift](../SoccerMax/Screens/PlanReveal.swift) | |
| Paywall look or price text | [Paywall.swift](../SoccerMax/Onboarding/Paywall.swift) (`SoccerMaxPaywall`) | |
| Buying, restoring, "I paid but it's locked" | [Purchases.swift](../SoccerMax/Data/Purchases.swift) | RevenueCat dashboard, [revenuecat-webhook](../supabase/functions/revenuecat-webhook/index.ts) |
| Socco's tour | [Tour.swift](../SoccerMax/UI/Tour.swift) | the page the step lights up |
| Home | [HomeTab.swift](../SoccerMax/Screens/HomeTab.swift) | |
| Training: week, today's session, Fix List | [TrainingTab.swift](../SoccerMax/Screens/TrainingTab.swift) | [LabData.swift](../SoccerMax/Screens/LabData.swift) |
| Training: Drills and Fitness parts | [TrainingHub.swift](../SoccerMax/Screens/TrainingHub.swift) | |
| Wrong drills or rest days in the plan | [LabData.swift](../SoccerMax/Screens/LabData.swift) (`LabPlan`) | [TrainingSettings.swift](../SoccerMax/Screens/TrainingSettings.swift) |
| A drill's page or timer | [DrillsViews.swift](../SoccerMax/Screens/DrillsViews.swift) (`DrillDetail`, `DrillTimer`) | [SessionPlayer.swift](../SoccerMax/Screens/SessionPlayer.swift) |
| A drill's text | [make_library.py](../content/make_library.py), then run it | never edit library.json |
| A drill's animation | [BodyMotion.swift](../SoccerMax/UI/BodyMotion.swift), [DrillBoard.swift](../SoccerMax/UI/DrillBoard.swift) | [motions.py](../content/motions.py) |
| Live run, GPS | [RunTracker.swift](../SoccerMax/Screens/RunTracker.swift) | |
| Film | [FilmTab.swift](../SoccerMax/Screens/FilmTab.swift) | see AI below |
| Nutrition, calories, targets | [NutritionTab.swift](../SoccerMax/Screens/NutritionTab.swift) | [LabData.swift](../SoccerMax/Screens/LabData.swift) (`FuelTargets`), [FoodList.swift](../SoccerMax/Screens/FoodList.swift) |
| Profile | [ProfileViews.swift](../SoccerMax/Screens/ProfileViews.swift) | [ProfileExtras.swift](../SoccerMax/Screens/ProfileExtras.swift) |
| Skill map numbers | [SpiderGraph.swift](../SoccerMax/UI/SpiderGraph.swift) (`SkillMap`) | |
| Rank, XP, leaderboard | [Ranks.swift](../SoccerMax/Screens/Ranks.swift), [Stats.swift](../SoccerMax/Data/Stats.swift) | [leaderboard database file](../supabase/2026-12-03-leaderboard-periods.sql) |
| 1v1 battles | [Battles.swift](../SoccerMax/Screens/Battles.swift) | [rules and score](../supabase/2026-12-31-battles.sql) |
| Streak | [Streaks.swift](../SoccerMax/Screens/Streaks.swift), [Streak.swift](../SoccerMax/Shared/Streak.swift) | |
| Settings | [CardViews.swift](../SoccerMax/Screens/CardViews.swift) | |

### Things that work on every page

| Broken | Open first |
|---|---|
| Colours, fonts, buttons | [Theme.swift](../SoccerMax/UI/Theme.swift) |
| Socco: drawing, talking, speech bubble | [Mascot.swift](../SoccerMax/UI/Mascot.swift) |
| Text in the wrong language | [Theme.swift](../SoccerMax/UI/Theme.swift) (`Lang`), then the translation files in [content/](../content/) |
| Notifications | [Reminders.swift](../SoccerMax/Data/Reminders.swift) |
| Sign in with Apple, "session expired" | [Team.swift](../SoccerMax/Data/Team.swift) (`Team`, `SupabaseREST`) |
| Progress lost after a reinstall | [Backup.swift](../SoccerMax/Data/Backup.swift) |
| Answers or sessions not saved | [Store.swift](../SoccerMax/Data/Store.swift) (`AppStore`) |
| Widgets | [Widgets.swift](../SoccerMaxWidgets/Widgets.swift), [WidgetSync.swift](../SoccerMax/Data/WidgetSync.swift) |
| Camera or microphone question text | [Info.plist](../SoccerMax/Info.plist) and [InfoPlist.xcstrings](../SoccerMax/Resources/InfoPlist.xcstrings) (change both) |

### AI features

| Feature | App | Server | Runs on |
|---|---|---|---|
| Ask Socco | [Coach.swift](../SoccerMax/Screens/Coach.swift) | [coach](../supabase/functions/coach/index.ts) | Claude |
| Film review | [FilmTab.swift](../SoccerMax/Screens/FilmTab.swift), [AIVision.swift](../SoccerMax/Screens/AIVision.swift) | [film-review](../supabase/functions/film-review/index.ts) | Claude |
| Food scan | [FoodScan.swift](../SoccerMax/Screens/FoodScan.swift) | [food-scan](../supabase/functions/food-scan/index.ts) | Claude |
| Nutrition plan | [NutritionPlan.swift](../SoccerMax/Screens/NutritionPlan.swift) | [nutrition-plan](../supabase/functions/nutrition-plan/index.ts) | Claude |
| Live call | [LiveCall.swift](../SoccerMax/Screens/LiveCall.swift) | [live-call](../supabase/functions/live-call/index.ts) | OpenAI for the call, Claude for the brief |

**All AI stopped at once?** Check the server first, not the app:

1. Supabase > Edge Functions > Logs. "invalid x-api-key" means the key is wrong or was deleted.
2. Supabase > Edge Functions > Secrets. The names must be exactly `ANTHROPIC_API_KEY` and `OPENAI_API_KEY`.
3. Check that the AI account has API credit. A Claude or ChatGPT subscription doesn't count.

A new key works straight away. No app update is needed.

**Daily limits:** film, food and nutrition plan are in [ai.ts](../supabase/functions/_shared/ai.ts) (`LIMITS`). Chat is in [coach](../supabase/functions/coach/index.ts). Live call minutes are in [its database file](../supabase/2026-12-27-live-call.sql) (`live_start`).

### Website, creators, dashboard

| Broken | Open first |
|---|---|
| Website page | the matching file in [site/](../site/) |
| Creator portal | [portal.html](../site/portal.html), [creator-auth](../supabase/functions/creator-auth/index.ts), [its database file](../supabase/2026-11-17-creator-portal.sql) |
| Creator earnings | [creators database file](../supabase/2026-11-12-creators.sql), [revenuecat-webhook](../supabase/functions/revenuecat-webhook/index.ts) |
| Team dashboard | [index.html](../dashboard/index.html), [its database file](../supabase/2026-11-28-admin-dashboard.sql) |

## 2. Check a fix

No Mac is needed. GitHub compiles the app. Commit and push to your branch first, then use its name in place of `BRANCH`.

Compile and photograph any page:

```powershell
gh workflow run screenshots.yml --ref BRANCH -f device=iphone -f routes="home=tab:home:named pay=paywall:named"
```

Each part of `routes` is `picture-name=route`. Use `device=ipad` for iPad. A name starting with `rec-` records a video.

| Route | Shows |
|---|---|
| `tab:home`, `tab:training`, `tab:film`, `tab:nutrition`, `tab:profile` | a tab |
| `paywall` | the paywall |
| `ob:<step>` | one onboarding step (names in `OBStep`) |
| `coach:demo` | Ask Socco with example messages |
| `tab:home:battle` | the battles page with example battles |
| `tour:3` | step 3 of the tour |
| `tour:auto:0` | the tour playing by itself |
| `tourdue` | the tour starting as it does for a new subscriber |
| `livecall:ask`, `livecall:demo`, `livecall:brief` | the live call pages |

Add `:named` to give the test player a name. Routes only work in test builds (`DebugRoute` in [App.swift](../SoccerMax/App.swift)).

## 3. Put it live

| What changed | How it goes live |
|---|---|
| App code | TestFlight, then App Store review |
| Server code in `supabase/functions` | deploy that function: live at once for everyone |
| Database | run the dated `.sql` file: live at once for everyone |
| `site/` | push to `main` |

TestFlight build (its number is the job's run number + 7):

```powershell
gh workflow run testflight.yml --ref BRANCH
```

Give processed builds to the internal testers. This also sends the newest build for outside-tester review:

```powershell
gh workflow run testflight-status.yml --ref main
```

See where a version stands with Apple (changes nothing):

```powershell
gh workflow run appstore-page.yml --ref main -f mode=check -f version=2.3
```

To submit a version, first update [listing.json](../appstore/listing.json), then run the same job with `mode=apply`, `build=...`, `shots=no` and `submit=yes`.

## 4. Traps we already fell into

| Trap | What to do |
|---|---|
| A new Swift file isn't in the app | Add it to `project.pbxproj` too (4 lines, copy how Tour.swift is listed) |
| Pictures looked fine but the build had failed | Fixed: the screenshots job now stops when a build fails |
| "The job was not acquired by Runner" | GitHub has no free Mac. Run the job again |
| The app looks frozen in a recording | Look at the job's `probe` lines first. A very high load means the Mac is slow |
| The compiler gives up on a long line | Split it into smaller parts and write `CGFloat` out |
| Edits to a file fail or change every line | Some files use Windows line endings. Keep the ones the file has |
| A new text stays English | Add it to [tr_onboarding_v5.py](../content/tr_onboarding_v5.py) (order: de, es, fr, it, nl, pt) and run `python content/add_translations.py` |
| Apple rejects the paywall (3.1.2(c)) | The price people really pay must be the biggest one. A note in Paywall.swift says how to switch back |
| Apple rejects a permission text (5.1.1) | Say exactly what the camera, microphone or location is used for |
| A rejected version can't be sent again | The submit script marks the old item as resolved first |
| An AI function answers but doesn't work | An answer isn't proof. Do one real scan or chat message |
| `setup-new-project.sql` is behind | Run `make-setup.py` before using it for a new database |
