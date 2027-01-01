# What we built, and how

Newest last. Dates and versions come from the git history. To see the exact change behind a line, run `git log --oneline` and open the commit.

## Where things stand (31 December 2026)

| | State |
|---|---|
| App Store | 2.2 (build 53) is live |
| With Apple | Build 59, for outside testers only. No new App Store version has been sent |
| In testing | 2.3 (build 59): Socco's tour and the live call, from the `live-coach` branch |
| Not proven yet | A real live call. It needs `OPENAI_API_KEY` in Supabase |
| Android | Screens are built on the `android` branch. This history shows no release |

| Branch | Holds |
|---|---|
| `main` | what was last sent to Apple, and the website |
| `onboarding-v5` | `main` plus the tour |
| `live-coach` | `onboarding-v5` plus the live call and these documents |
| `battles` | `live-coach` plus 1v1 battles |
| `android` | the Android app |

## How it is put together

- **iPhone app:** SwiftUI. Most player data stays on the phone.
- **Server:** Supabase holds accounts, backups, the leaderboard, creator data and the AI functions. AI keys live only there, never in the app.
- **AI:** Claude does chat, film review, food scan, nutrition plans and call briefs. OpenAI runs the live video call.
- **Payments:** Apple takes the money, and RevenueCat tells the app and the server who has a plan.
- **Builds:** GitHub's Macs compile the app, take pictures and upload to TestFlight, so no Mac of our own is needed.

## Timeline

### 12 to 13 November: Soccer Lab starts
- Turned an existing soccer app into Soccer Lab: new name, own drills, new server, black and blue look.
- Built the Training, Film, Nutrition and Profile tabs, then Home.
- Added the live GPS run, skill map, achievements and drill library.
- **How:** set up a GitHub job that compiles the app and takes screenshots.

### 14 to 16 November: AI and TestFlight
- Ask Socco chat, AI film review and AI food scan, each with a daily limit.
- Ranks and the global leaderboard.
- 115 new drills, 155 in total, with animated boards.
- First TestFlight uploads, the website and the creator portal.
- **How:** the app calls a server function, which checks sign-in, plan and limit before asking Claude.

### 17 to 21 November: payments and launch work
- Weekly and yearly plans through RevenueCat, and the first paywalls.
- AI nutrition plan, opening animation, streak page.
- Drill timer that gives XP, and sessions that run one drill after another.
- Reminders. The mascot became Socco.
- A job that fills the App Store page through Apple's API.

### 23 to 28 November: 2.0 and 2.0.1
- App Store name, pictures and test data for store screenshots.
- Free trial on Yearly, shown only when Apple has one set up.
- Team numbers dashboard.

### 3 to 11 December: 2.1, languages and Android
- New leaderboard (today, week, total), rank crests, match day and recovery days.
- The app in seven languages: English, German, Dutch, Portuguese, Spanish, French, Italian.
- Training v2: weekly sessions by position, drawn animations, fitness circuits, weekly check-in.
- The Android version, page by page.
- Fixed Apple's 5.1.1 rejection by rewriting the camera and location texts.

### 12 to 15 December: new onboarding
- Three video slides, then Socco asks every question. Agreement comes just before the paywall.
- Paywall with a graph that draws itself, and reminders for people who didn't finish.
- New player videos. Fix List only shows on training days.
- "Become a better player in 30 days" on the first page.

### 19 to 25 December: paywall fixes, 2.1 goes live
- Apple rejected 2.1 (3.1.2(c)): a worked-out price stood out more than the real one. Made the real price the biggest.
- Slimmer paywall that fills the whole page.
- AI limits went up to 5 film reviews and 10 food scans a day.
- The submit script learned to resend a rejected version.
- AI stopped working because the server's Claude key was no longer valid. A new key fixed it without an app update.

### 25 to 26 December: 2.2
- Yearly shows its price per week in large type, with the yearly price smaller below it. This was a deliberate choice.
- Sent to Apple with build 53. Apple approved it (seen live on 31 December).

### 27 December: Socco's tour (2.3)
- After the paywall, Socco shows new players ten features on the real pages.
- Can be replayed in Settings > Help > App tour.
- **How:** pages mark their features with `tourSpot`, and `TourOverlay` darkens everything else. See [Tour.swift](../SoccerMax/UI/Tour.swift).
- **Checked:** pictures on iPhone and iPad, and the tour playing by itself. It looked frozen once, but the test Mac was overloaded.

### 27 to 28 December: live call with Socco (2.3, testers only)
- Video call where Socco sees, hears and talks. Up to 45 minutes a day.
- Coaches like a real session: asks, watches, fixes one thing at a time, remembers past calls.
- Written brief afterwards with strengths, weaknesses and drills. Drills for weaknesses go on the Fix List.
- Asks for consent first, and under-18s must confirm a parent said yes.
- **How:** the server opens the call, then sound and video go straight from the phone to OpenAI (WebRTC). The words of the call go to Claude for the brief. See [LiveCall.swift](../SoccerMax/Screens/LiveCall.swift) and [live-call](../supabase/functions/live-call/index.ts).
- **Checked:** it compiles, the pages look right in pictures, and the limits work in the database. No real call yet.
- **Before selling it:** the server must be able to end a call that runs too long, and check the call plan. It also needs its own paywall and translations.

### 28 December: these documents
- README, file map, bug guide and this history.

### 31 December to 2 January: 1v1 battles (not released)
- Tap a player on the leaderboard to challenge them. They have 48 hours to accept, then the most XP gained in 7 days wins. Equal XP is a draw. One battle at a time, no chat.
- **Draft rules:** the founders still have to confirm them.
- Players can switch challenges off, block and report. The app never gets another player's account id.
- Socco's tour has a new step for battles.
- **How:** the server keeps the score whenever XP arrives, and it freezes by itself at the end. See [Battles.swift](../SoccerMax/Screens/Battles.swift) and [the database file](../supabase/2026-12-31-battles.sql).
- **Checked:** 42 checks of the rules on a local test database. Not tried with two real phones.
- **Before release:** run the database file on Supabase. Until then the battles page can't load.

## Adding to this page

Copy this under the newest entry:

```
### DATE: what it is (version)
- What changed, in plain words.
- **How:** the idea, and the main file.
- **Checked:** what was tested, and what wasn't.
```
