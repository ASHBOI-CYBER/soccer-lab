"""Writes docs/FILE-MAP.md: every file in the repo as a tree, with one line on what it does.

  python scripts/file_map.py           writes the map
  python scripts/file_map.py --check   changes nothing; fails when the map is out of date, a file has no description
                                       or a link in docs/ or README.md points at nothing

A new file? Add a line to WHAT below and run it again. Pictures, videos and sounds are counted, not listed.
"""
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs/FILE-MAP.md"
MEDIA = {"png", "jpg", "jpeg", "gif", "webp", "mp4", "mov", "m4a", "mp3", "wav", "caf", "ttf", "otf", "usdz", "glb", "ico", "svg", "svga", "bin", "webmanifest"}

WHAT = {
    # app
    "SoccerMax/App.swift": "START HERE. App start, the five tabs (MainTabs), full-screen pages, `Nav`, and `DebugRoute` test routes",
    "SoccerMax/Info.plist": "Permission texts (camera, microphone, location), background modes, fonts",
    "SoccerMax/SoccerMax.entitlements": "Sign in with Apple, app group for the widgets",
    # data
    "SoccerMax/Data/Backup.swift": "Saves a player's progress to the server and brings it back after a reinstall",
    "SoccerMax/Data/Club.swift": "The player's club on the profile",
    "SoccerMax/Data/Library.swift": "Loads library.json: the 155 drills and their animations (`Library`, `Drill`)",
    "SoccerMax/Data/LocalTeams.swift": "Finding teams nearby (teams are switched off)",
    "SoccerMax/Data/Matchday.swift": "Match data for the old Matchday tab",
    "SoccerMax/Data/Purchases.swift": "Plans, prices, buying, restoring and codes, through RevenueCat (`Purchases`, `PayID`, `Legal` links)",
    "SoccerMax/Data/Reminders.swift": "All notifications: training days, streak, unfinished plan",
    "SoccerMax/Data/SessionSpot.swift": "Rough place where a session was played",
    "SoccerMax/Data/ShareLinks.swift": "Links for sharing and invites, and codes that arrive by link",
    "SoccerMax/Data/Stats.swift": "Streak, XP and level maths",
    "SoccerMax/Data/Store.swift": "What the phone remembers: onboarding answers, sessions, week plan (`AppStore`, `Answers`)",
    "SoccerMax/Data/Team.swift": "Everything that talks to Supabase: Apple sign-in, the session token, server functions, teams (`Team`, `SupabaseREST`)",
    "SoccerMax/Data/WidgetSync.swift": "Sends fresh numbers to the home-screen widgets",
    # onboarding
    "SoccerMax/Onboarding/Controls.swift": "Answer rows, chips, sliders and the progress bar",
    "SoccerMax/Onboarding/FutCard.swift": "Old player card (not on a screen now)",
    "SoccerMax/Onboarding/OBIntro.swift": "First page: three video slides with the app on top",
    "SoccerMax/Onboarding/OBKit.swift": "Building blocks: Socco asking, answer cards, language button",
    "SoccerMax/Onboarding/OBQuestions.swift": "The questions Socco asks",
    "SoccerMax/Onboarding/OnboardingFlow.swift": "The order of the steps (`OBStep`), account step, paywall step, photo question",
    "SoccerMax/Onboarding/Paywall.swift": "The paywall: plan boxes, prices, graph, codes",
    # screens
    "SoccerMax/Screens/AIVision.swift": "Shared by the AI features: consent, sign-in gate, server calls, frames from a clip, meal photos",
    "SoccerMax/Screens/Battles.swift": "1v1 battles: Home card, battles page, keeping the score fresh",
    "SoccerMax/Screens/BodyStep.swift": "Onboarding: age, height, weight",
    "SoccerMax/Screens/CancelFlow.swift": "Settings: why someone cancels, then Apple's page",
    "SoccerMax/Screens/CardViews.swift": "SETTINGS page, and one stat's page",
    "SoccerMax/Screens/Coach.swift": "Ask Socco: the AI chat, and what the AI is told about the player (`Coach.context`)",
    "SoccerMax/Screens/DrillLibrary.swift": "Search and filter all drills",
    "SoccerMax/Screens/DrillsViews.swift": "One drill's page (`DrillDetail`), the drill timer, drill rows",
    "SoccerMax/Screens/FilmTab.swift": "FILM tab: AI film review, guided review, review history",
    "SoccerMax/Screens/FoodList.swift": "Built-in foods with their calories and protein",
    "SoccerMax/Screens/FoodScan.swift": "AI food photo scan",
    "SoccerMax/Screens/FreeSession.swift": "Free sessions by area (dribbling, shooting...)",
    "SoccerMax/Screens/HomeTab.swift": "HOME tab",
    "SoccerMax/Screens/LabData.swift": "The rules behind Training, Film and Nutrition: weekly plan (`LabPlan`), Fix List, runs, food log, daily targets (`Lab`)",
    "SoccerMax/Screens/LevelViews.swift": "Old level page (not on a screen now)",
    "SoccerMax/Screens/LiveCall.swift": "Live video call with Socco and the written brief after it (testers only)",
    "SoccerMax/Screens/LocalTeamViews.swift": "Pages for finding teams (teams are switched off)",
    "SoccerMax/Screens/LoggedViews.swift": "List of finished sessions",
    "SoccerMax/Screens/MapTab.swift": "Old map tab (not on a screen now)",
    "SoccerMax/Screens/MatchdayViews.swift": "Old Matchday tab (not on a screen now)",
    "SoccerMax/Screens/NutritionPlan.swift": "AI nutrition plan card and page",
    "SoccerMax/Screens/NutritionTab.swift": "NUTRITION tab: food log, targets, water, meal ideas",
    "SoccerMax/Screens/PlanCards.swift": "Older week-plan cards, some pieces reused",
    "SoccerMax/Screens/PlanReveal.swift": "End of onboarding: agreement, building the plan, plan is ready, growth graph",
    "SoccerMax/Screens/PlanViews.swift": "Shared pieces for running a session",
    "SoccerMax/Screens/ProViews.swift": "Older ready-made sessions with player photos",
    "SoccerMax/Screens/ProfileExtras.swift": "Profile: skill map card, career numbers, achievements",
    "SoccerMax/Screens/ProfileViews.swift": "PROFILE tab",
    "SoccerMax/Screens/Ranks.swift": "Rank card and the global leaderboard",
    "SoccerMax/Screens/RunTracker.swift": "Live run with GPS",
    "SoccerMax/Screens/SessionPlayer.swift": "Full-screen session, drill after drill",
    "SoccerMax/Screens/SessionsTab.swift": "Old sessions tab (not on a screen now)",
    "SoccerMax/Screens/SessionsViews.swift": "Older session pages, some pieces reused",
    "SoccerMax/Screens/Splash.swift": "Opening animation",
    "SoccerMax/Screens/StatsViews.swift": "Older stats page, some pieces reused",
    "SoccerMax/Screens/StayOffer.swift": "Offer for people who leave the paywall",
    "SoccerMax/Screens/Streaks.swift": "Streak page (the flame on Home)",
    "SoccerMax/Screens/TapePlayer.swift": "Old match film player",
    "SoccerMax/Screens/TeamViews.swift": "Team page and chat (teams are switched off)",
    "SoccerMax/Screens/TrainingHub.swift": "TRAINING tab: Drills and Fitness parts, ready-made sessions, voice drills",
    "SoccerMax/Screens/TrainingSettings.swift": "Settings: training days, minutes, injuries",
    "SoccerMax/Screens/TrainingTab.swift": "TRAINING tab: this week, today's session, Fix List, drill rows (`LabDrillRow`)",
    "SoccerMax/Screens/WeeklyCheckIn.swift": "Socco asks how last week felt",
    # shared, stage, ui
    "SoccerMax/Shared/SessionActivity.swift": "Data for the running session on the lock screen",
    "SoccerMax/Shared/Streak.swift": "Streak maths shared with the widgets",
    "SoccerMax/Shared/WidgetSnapshot.swift": "The small file the widgets read",
    "SoccerMax/Stage/stage.html": "Page that holds the 3D drill view",
    "SoccerMax/Stage/stage.js": "The 3D drill view (built file, don't edit)",
    "SoccerMax/UI/BodyMotion.swift": "Drawn player that shows how a drill is done",
    "SoccerMax/UI/DrillBoard.swift": "Moving top-down board of a drill",
    "SoccerMax/UI/DrillVideo.swift": "Drill videos, small drill pictures (`DrillThumb`) and looping video",
    "SoccerMax/UI/Haptics.swift": "Vibrations",
    "SoccerMax/UI/LevelBar.swift": "Level bar and rank",
    "SoccerMax/UI/Mascot.swift": "Socco: drawing, talking, speech bubble (`MascotSays`)",
    "SoccerMax/UI/ProPhoto.swift": "Photos for ready-made sessions",
    "SoccerMax/UI/SpiderGraph.swift": "Skill map drawing and the skill rating maths (`SkillMap`)",
    "SoccerMax/UI/Stage3DView.swift": "Shows the 3D drill view",
    "SoccerMax/UI/StreakFire.metal": "The 3D flame (graphics code)",
    "SoccerMax/UI/StreakFire.swift": "The streak flame",
    "SoccerMax/UI/Theme.swift": "Colours, fonts, buttons, backgrounds, and the LANGUAGE code (`Lang`, `tr()`)",
    "SoccerMax/UI/TouchGlow.swift": "Glow that follows a finger",
    "SoccerMax/UI/Tour.swift": "Socco's tour after the paywall",
    "SoccerMax/UI/WeekBall.swift": "Older week ball drawing",
    # resources
    "SoccerMax/Resources/InfoPlist.xcstrings": "Permission texts in 7 languages",
    "SoccerMax/Resources/Localizable.xcstrings": "Every app text in 7 languages (change it with content/add_translations.py)",
    "SoccerMax/Resources/library.json": "The drills (made by content/make_library.py, don't edit)",
    # widgets
    "SoccerMaxWidgets/Bundle.swift": "Widget list",
    "SoccerMaxWidgets/Info.plist": "Widget settings",
    "SoccerMaxWidgets/SessionLive.swift": "Running session on the lock screen",
    "SoccerMaxWidgets/SoccerMaxWidgets.entitlements": "App group for the widgets",
    "SoccerMaxWidgets/Widgets.swift": "Home-screen widgets",
    # server
    "supabase/make-setup.py": "Joins the dated files into setup-new-project.sql",
    "supabase/setup-new-project.sql": "Database for a new, empty project (made by make-setup.py). Older than the newest dated files: run it again before using it",
    "supabase/functions/_shared/ai.ts": "Shared by the AI functions: who is asking, subscription check, DAILY LIMITS",
    "supabase/functions/coach/index.ts": "Ask Socco chat (Claude)",
    "supabase/functions/creator-auth/index.ts": "Creator accounts for the portal",
    "supabase/functions/film-review/index.ts": "AI film review (Claude)",
    "supabase/functions/food-scan/index.ts": "AI food scan (Claude)",
    "supabase/functions/live-call/index.ts": "Live call: opens it with OpenAI, logs the time, writes the brief (Claude)",
    "supabase/functions/matchday-pull/index.ts": "Nightly match data for the old Matchday tab",
    "supabase/functions/nutrition-plan/index.ts": "AI nutrition plan (Claude)",
    "supabase/functions/revenuecat-webhook/index.ts": "RevenueCat reports every purchase here",
    "supabase/2026-10-25-base.sql": "First tables: profiles, teams, posts",
    "supabase/2026-10-27-multi-teams.sql": "Several teams per player",
    "supabase/2026-10-27-team-streak.sql": "Team streak",
    "supabase/2026-10-28-matchday-pack.sql": "Match data storage",
    "supabase/2026-10-28-numeric-team-codes.sql": "6-digit team codes",
    "supabase/2026-10-29-backups.sql": "Player backups",
    "supabase/2026-10-29-gift-trials.sql": "Gift codes, one trial per account",
    "supabase/2026-10-30-lifetime-codes.sql": "Lifetime codes",
    "supabase/2026-10-30-safety.sql": "Block, report, delete account",
    "supabase/2026-11-01-waitlist-codes.sql": "Discount codes for the waitlist",
    "supabase/2026-11-01-waitlist.sql": "Website waitlist",
    "supabase/2026-11-08-local-teams.sql": "Teams nearby and join requests",
    "supabase/2026-11-08-map-teams.sql": "Teams on the map",
    "supabase/2026-11-08-session-media.sql": "Photos and videos on sessions",
    "supabase/2026-11-12-creators.sql": "Creator program: codes, purchases, commission",
    "supabase/2026-11-13-new-project-finish.sql": "Last step for a new project",
    "supabase/2026-11-14-coach.sql": "Chat's daily limit",
    "supabase/2026-11-14-creator-links.sql": "Creator links on our site",
    "supabase/2026-11-15-ai-and-ranks.sql": "Film and food limits (`ai_take`), leaderboard",
    "supabase/2026-11-17-creator-email.sql": "Creators sign up by email",
    "supabase/2026-11-17-creator-offer-codes.sql": "Apple offer codes for creators",
    "supabase/2026-11-17-creator-portal.sql": "Portal: approval, balances, withdrawals",
    "supabase/2026-11-17-nutrition-plan.sql": "Nutrition plan limit",
    "supabase/2026-11-17-sandbox-switch.sql": "Switch for testing purchases",
    "supabase/2026-11-18-creator-stats-link.sql": "Fixes an old creator link",
    "supabase/2026-11-25-portal-admins.sql": "Who is a portal admin",
    "supabase/2026-11-28-admin-dashboard.sql": "Numbers for the team dashboard",
    "supabase/2026-12-03-leaderboard-periods.sql": "Leaderboard: today, week, total",
    "supabase/2026-12-27-live-call.sql": "Live call log and its limits (45 minutes a day)",
    "supabase/2026-12-31-battles.sql": "1v1 battles: the rules, the score, who can be challenged",
    # content and scripts
    "content/add_translations.py": "Puts translations into Localizable.xcstrings and checks them",
    "content/intro_clips.py": "Cuts the videos for the first onboarding page",
    "content/make_library.py": "WRITE DRILLS HERE. Makes library.json",
    "content/motions.py": "Drill animations",
    "content/tr_onboarding_v5.py": "Translations: onboarding, paywall, tour (add new texts here)",
    "content/tr_training_v2_cues_a.py": "Translations: animation cues A to L",
    "content/tr_training_v2_cues_b.py": "Translations: animation cues M to W",
    "content/tr_training_v2_ui.py": "Translations: training pages",
    "scripts/appstore_page.py": "Fills the App Store page and submits a version",
    "scripts/file_map.py": "Makes this map",
    "scripts/store_images.py": "Makes the App Store pictures",
    "appstore/listing.json": "App Store text, What's New, review notes",
    # jobs
    ".github/workflows/android.yml": "Builds the Android app",
    ".github/workflows/appstore-page.yml": "Checks, fills or submits the App Store page",
    ".github/workflows/check-key.yml": "Checks the App Store Connect key",
    ".github/workflows/dashboard.yml": "Publishes the team dashboard",
    ".github/workflows/screenshots.yml": "Compiles the app and photographs any screen",
    ".github/workflows/strings.yml": "Compiles the app and lists every text to translate",
    ".github/workflows/testflight-status.yml": "Shows TestFlight builds and gives them to testers",
    ".github/workflows/testflight.yml": "Builds for iPhone and uploads to TestFlight",
    # web
    "dashboard/index.html": "Team numbers page",
    "site/_redirects": "Website short links",
    "site/creator.html": "Old creator numbers page",
    "site/creators.html": "Creator program page",
    "site/index.html": "Front page",
    "site/join.html": "Opens a code from a link",
    "site/portal.html": "Creator portal and its admin page",
    "site/privacy.html": "Privacy policy",
    # project files
    ".env.example": "Example of the analytics settings",
    ".gitignore": "Files git leaves out, such as keys",
    ".vvignore": "Files the VibeView cloud build leaves out",
    "Base.xcconfig": "Reads the private key files into the build",
    "README.md": "Front door: where to find things",
    "Secrets.xcconfig.example": "Example of the private key file",
    "SoccerMax.storekit": "Test plans for buying in the simulator",
    "SoccerMax.xcodeproj/project.pbxproj": "The Xcode project. New Swift files and the version number go here",
    "SoccerMax.xcodeproj/project.xcworkspace/contents.xcworkspacedata": "Xcode workspace",
    "SoccerMax.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved": "Exact versions of the packages",
    "SoccerMax.xcodeproj/xcshareddata/xcschemes/SoccerMax.xcscheme": "Build scheme",
    "docs/BUG-GUIDE.md": "What is broken? Which file to open, and how to check a fix",
    "docs/FILE-MAP.md": "This map",
    "docs/HISTORY.md": "Everything built so far, and how",
    "duo-check.sh": "Old Mac script: screenshots on a folding iPhone",
    "netlify.toml": "Publishes site/ from the main branch",
    "project.yml": "Older project description (XcodeGen); the real one is project.pbxproj",
    "release.sh": "Old Mac script for uploads; testflight.yml replaced it",
    "set-identity.py": "Moves the project to another App Store app",
    "sim.sh": "Mac script: opens the app in the simulator on one screen",
    "vibeview.json": "Settings for the VibeView cloud build",
    "android/PLAY-STORE.md": "Checklist for Google Play",
    "android/PORTING.md": "Rules for copying iPhone screens to Android",
    "android/PORTING-INVENTORY.md": "What was copied",
}
FOLDERS = {
    ".github/workflows": "jobs that run on GitHub", "SoccerMax": "the iPhone app", "SoccerMax/Data": "saving, server, payments, notifications",
    "SoccerMax/Onboarding": "first start, questions, paywall", "SoccerMax/Resources": "drills, texts, pictures, videos",
    "SoccerMax/Screens": "the pages", "SoccerMax/Shared": "used by the app and the widgets", "SoccerMax/Stage": "3D drill view",
    "SoccerMax/UI": "look, Socco, drawings", "SoccerMaxWidgets": "home-screen and lock-screen widgets",
    "android": "the Android app: same page names as the iPhone app, in Kotlin. Newer work is on the `android` branch",
    "appstore": "App Store page", "asc": "first App Store scripts, from the older app. Not used now",
    "content": "where drills and translations are written", "dashboard": "team numbers page", "docs": "these documents",
    "scripts": "helper scripts", "site": "the website and creator portal", "supabase": "database changes, by date",
    "supabase/functions": "server code",
}
QUIET = ("android/", "asc/")   # listed by name only


def tracked():
    out = subprocess.run(["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard"], cwd=ROOT, capture_output=True, check=True).stdout.decode()
    return sorted({f for f in out.split("\0") if f and not f.startswith(".claude/") and "__pycache__" not in f and (ROOT / f).is_file()} | {"docs/FILE-MAP.md"})


def build():
    files = tracked()
    tree, missing = {}, []
    for f in files:
        node = tree
        *dirs, name = f.split("/")
        for d in dirs:
            node = node.setdefault(d, {})
        node[name] = None
    lines = []

    def count(n):
        return sum(count(v) if v is not None else 1 for v in n.values())

    def media_only(n, path):
        return all(media_only(v, f"{path}/{k}") if v is not None else k.rsplit(".", 1)[-1].lower() in MEDIA or k in ("README.txt", "Contents.json") or k.startswith(("LICENSE", "OFL"))
                   for k, v in n.items())

    def walk(n, path, depth):
        pad = "  " * depth
        dirs = sorted((k for k, v in n.items() if v is not None), key=str.lower)
        names = sorted((k for k, v in n.items() if v is None), key=str.lower)
        media = 0
        for k in names:
            p = f"{path}{k}"
            if k.rsplit(".", 1)[-1].lower() in MEDIA:
                media += 1
                continue
            link = f"[{k}](../{p})"
            if p in WHAT:
                lines.append(f"{pad}- {link}: {WHAT[p]}")
            else:
                if not p.startswith(QUIET):
                    missing.append(p)
                lines.append(f"{pad}- {link}")
        if media:
            lines.append(f"{pad}- *{media} pictures, videos or fonts*")
        for k in dirs:
            p, sub, label = f"{path}{k}", n[k], k
            while len(sub) == 1 and next(iter(sub.values())) is not None:   # a folder holding only one folder: one line
                inner = next(iter(sub))
                p, sub, label = f"{p}/{inner}", sub[inner], f"{label}/{inner}"
            note = f": {FOLDERS[p]}" if p in FOLDERS else ""
            if media_only(sub, p):
                lines.append(f"{pad}- **[{label}/](../{p}/)**{note} *({count(sub)} files, mostly pictures, videos or fonts)*")
                continue
            lines.append(f"{pad}- **[{label}/](../{p}/)**{note}")
            walk(sub, p + "/", depth + 1)

    walk(tree, "", 0)
    head = ("# File map\n\nEvery file in the repo and what it does. Click a name to open it, or press Ctrl+F and type a word such as `paywall`.\n"
            "Something broken? Start with [BUG-GUIDE.md](BUG-GUIDE.md).\n\n"
            "This page is made by a script. After adding, moving or deleting a file, add its line in "
            "[scripts/file_map.py](../scripts/file_map.py) and run:\n\n```\npython scripts/file_map.py\n```\n\n")
    return head + "\n".join(lines) + "\n", missing, [p for p in WHAT if p not in files]


def bad_links():
    bad = []
    for doc in [ROOT / "README.md", *sorted((ROOT / "docs").glob("*.md"))]:
        if not doc.exists():
            continue
        for link in re.findall(r"\]\(([^)#\s]+)(?:#[^)]*)?\)", doc.read_text(encoding="utf-8")):
            if not link.startswith("http") and not (doc.parent / link).exists():
                bad.append(f"{doc.name}: {link}")
    return bad


if __name__ == "__main__":
    text, missing, gone = build()
    check = "--check" in sys.argv
    problems = [f"no description: {p}" for p in missing] + [f"described but gone: {p}" for p in gone]
    if check:
        if not OUT.exists() or OUT.read_text(encoding="utf-8") != text:
            problems.append("docs/FILE-MAP.md is out of date: run python scripts/file_map.py")
    else:
        OUT.write_text(text, encoding="utf-8", newline="\n")
    problems += [f"broken link: {b}" for b in bad_links()]
    print("\n".join(problems) or "File map is complete.")
    sys.exit(1 if problems else 0)
