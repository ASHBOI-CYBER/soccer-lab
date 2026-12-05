# Putting Soccer Lab on Google Play: what only you can do

The Android app is being built in `android/` (branch `android`). GitHub Actions builds it on every push
(workflow **Android**). Each build produces two files:
- a debug APK you can install on any Android phone to test;
- a release bundle (`.aab`) for Google Play. The bundle is only signed once the upload key below exists.

These steps need your accounts. Do them in this order.

## 1. Google Play Console (one-time, $25)
1. Create a developer account at https://play.google.com/console. A personal account needs ID verification.
   A new **personal** account must also run a closed test with at least 12 testers for 14 days before it can
   publish to everyone. An **organization** account (needs a D-U-N-S number) skips that rule.
2. **Create app**: name "Soccer Lab - AI Soccer Coach", type App, Free (with in-app purchases).
   - Package name: `com.skillerai.soccerlab` (set in `android/app/build.gradle.kts`; it can't change after the first upload).

## 2. Upload key (signs the bundle)
Make it once on any PC with Java installed:

```powershell
keytool -genkeypair -v -keystore upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

Then add these GitHub repository secrets (Settings → Secrets and variables → Actions):
- `ANDROID_KEYSTORE_BASE64`: the file, base64. In PowerShell:
  `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload.jks")) | Set-Clipboard`
- `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`upload`), `ANDROID_KEY_PASSWORD`

Keep `upload.jks` and its password safe, outside git. Play App Signing (on by default) holds the real app key.

## 3. Subscriptions (Play Console → Monetize → Subscriptions)
Create the same plans as on iOS, with the same prices:
- weekly, $7.99
- yearly, $39.99 (optional free-trial offer)

Use product ids that RevenueCat can map, e.g. `soccer_lab_weekly` and `soccer_lab_yearly`, each with a base plan.

## 4. RevenueCat
1. In the same project as iOS (**SOCCER LAB**), choose **+ App → Google Play**.
   - Package name: `com.skillerai.soccerlab`.
   - Upload the Play service-account JSON (RevenueCat's guide "Google Play service credentials").
2. Import the Play products and attach them to the entitlement **`soccer_lab_pro`**.
3. Add them to the **default** offering, as packages `$rc_weekly` and `$rc_annual`.
4. Copy the app's public SDK key (starts with `goog_`) into the GitHub secret **`REVENUECAT_GOOGLE_API_KEY`**.
5. If the paywall is designed in RevenueCat, it shows on Android too. Add the six languages to it there.

The AI server functions check `soccer_lab_pro` by the Supabase user id. That works for Android too, as long as
the app logs in to RevenueCat with that id, which it does.

## 5. Sign-in (Supabase → Authentication → Providers)
Android has no Sign in with Apple button, so the app offers **Continue with Google** first, and Apple through the browser.
- **Google**:
  1. In Google Cloud Console, make OAuth clients: a **Web application** client and an **Android** client
     (package `com.skillerai.soccerlab`, SHA-1 of the Play app-signing key and of the upload key).
  2. In Supabase, turn on Google and paste the Web client id and secret.
  3. Put the Web client id in the GitHub secret **`GOOGLE_WEB_CLIENT_ID`**.
- **Apple on Android** (optional):
  1. Supabase → Authentication → URL Configuration → add `soccerlab://login` to the Redirect URLs.
  2. The Apple provider needs a Services ID + key for the web flow (Supabase's Apple guide).
- Players who made their account with Apple on iPhone can sign in with Apple on Android and get their backup back.

## 6. Store listing (Play Console → Grow → Store presence)
- **App icon:** `android/play-icon-512.png` (made from the iOS icon).
- **Feature graphic:** 1024×500. Make one from the App Store art.
- **Phone screenshots:** at least 2. Take them from the debug APK on a phone.
- **Text:** reuse `app-store-listing.txt`. Short description (80 chars):
  "AI soccer coach: a plan for your position, 150+ drills, film review and nutrition."
- **Translations:** add them for German, Dutch, Portuguese, Spanish, French and Italian.
- **Privacy policy:** https://glittery-banoffee-bbbd05.netlify.app/privacy. Make sure it mentions Android and Google Play billing.

## 7. App content forms (Play Console → Policy → App content)
- **Data safety:**
  - Collected: name, email (account), photos/videos (sent for AI review, not stored), health and fitness (training, food),
    app activity (PostHog analytics), purchase history (RevenueCat).
  - Location: precise location is used **only on the phone** while a run is being tracked (Training → Run), and is
    not sent anywhere. Declare it as "collected: no" unless that changes. It is foreground only, so no background
    location declaration is needed.
  - Camera: used for food photos and film clips the player picks.
  - Encrypted in transit: yes.
  - Account deletion: yes, in the app (Settings → Delete account) plus a web link if Play asks.
- **Content rating questionnaire.**
- **Target audience:** the app is used by teenagers. If you pick under-13 ages, the Families policy applies and limits ads
  and analytics, so choose **13+** unless you mean it.
- **Ads:** none.
- **Health apps declaration:** if asked, fitness/nutrition, not medical.

## 8. Upload
- Run the **Android** workflow by hand (Actions → Android → Run workflow) on branch `android` with **upload** ticked.
  It sends the bundle to the **internal testing** track. That needs the `PLAY_SERVICE_ACCOUNT_JSON` secret
  (a service account with Release permissions in Play Console → Users and permissions).
- Or download the `android` artifact from the run and upload `app-release.aab` by hand in
  Play Console → Testing → Internal testing.
- The very first upload of a new app must be done by hand in the Play Console. After that the workflow can upload.
