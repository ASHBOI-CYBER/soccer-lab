package com.skillerai.soccerlab.core

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.skillerai.soccerlab.BuildConfig
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/** What `pushProfile` sends: the numbers come from the data layer (Swift reads AppStore here). */
data class Profile(
    /** Display name, already made ("Alex K.") and at most 40 characters. */
    val name: String,
    val position: String,
    val streak: Int,
    val weekMinutes: Int,
    /** dateKey of this week's Monday ("yyyy-MM-dd"). */
    val weekStart: String,
    /** Club name or null. */
    val club: String?,
    val level: Int,
    /** The avatar as base64 JPEG, or null when there is none. Sent only when it changed. */
    val avatarBase64: String? = null,
)

/**
 * The account and the live parts of Team.swift (sign-in, profile, free-week trial, codes, delete). Teams, feed and
 * chat are dead (TEAMS_ON is false) and not ported. Sign-in: Google (Credential Manager) or Apple (browser).
 */
object Account {
    /** Last error to show under the sign-in buttons / code field (a translated sentence). */
    var error by mutableStateOf<String?>(null)

    /** Signed in? (Supabase.hasAccount is Compose state.) */
    val signedIn: Boolean get() = Supabase.hasAccount

    /** A code from an invite link or typed on the welcome screen, waiting to be used. */
    var pendingCode by mutableStateOf(Prefs.string("sm.team.pending"))
        private set

    fun setPendingCode(code: String?) {
        pendingCode = code
        Prefs.set("sm.team.pending", code)
        // it may be a creator's code: tag the RevenueCat customer now, so a purchase made before signing in still counts
        code?.let { Purchases.tagCreator(it) }
    }

    /** The creator (affiliate) whose code this account used: their name, for analytics. One per account. */
    var creatorName by mutableStateOf(Prefs.string("sm.creator.name"))
        private set

    /** Free access from a code (server time, epoch millis), mirrored here so the paywall can skip. */
    var trialUntil by mutableStateOf(Prefs.long("sm.team.trial", 0L).takeIf { it > 0 })
        private set
    /** The server says this account already had its ONE free week (gift or Google's trial). */
    var trialUsed by mutableStateOf(Prefs.bool("sm.team.trialused"))
        private set
    /** A free LIFETIME code was redeemed on this account. */
    var freeForLife by mutableStateOf(Prefs.bool("sm.team.freelife"))
        private set

    val onTrial: Boolean get() = (trialUntil ?: 0L) > System.currentTimeMillis()

    init { Purchases.trialAccess = onTrial }

    private fun setTrialUntil(v: Long?) {
        trialUntil = v
        if (v == null) Prefs.remove("sm.team.trial") else Prefs.set("sm.team.trial", v)
        Purchases.trialAccess = onTrial
    }
    private fun setTrialUsed(v: Boolean) { trialUsed = v; Prefs.set("sm.team.trialused", v) }
    private fun setFreeForLife(v: Boolean) { freeForLife = v; Prefs.set("sm.team.freelife", v) }
    private fun setCreatorName(v: String?) { creatorName = v; Prefs.set("sm.creator.name", v) }

    // ---- sign in -----------------------------------------------------------------------------------------------

    /** The words for an error (as Team.say). */
    fun say(e: Throwable): String = when (e) {
        is SupabaseError -> e.message ?: tr("Something went wrong. Try again.")
        is IOException -> tr("No connection. Try again.")
        else -> tr("Something went wrong. Try again.")
    }

    private fun sha256Hex(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    /**
     * Google: a Credential Manager id token, traded for a Supabase session. `onNames` gets the given and family name
     * Google knows (Swift fills Answers.first/last from Apple's fullName when they are empty).
     * true = signed in; false = cancelled or failed (see `error`). Afterwards the caller pulls the backup and, with
     * `refresh(profile)`, pushes it (Swift: Backup.pull, Team.refresh, Backup.push).
     */
    suspend fun signInWithGoogle(activity: Activity, onNames: (given: String, family: String) -> Unit = { _, _ -> }): Boolean {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) { error = tr("Sign-in isn't switched on yet."); return false }
        return try {
            val raw = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .setNonce(sha256Hex(raw))
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val cred = result.credential
            if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                error = tr("Couldn't sign in with Google (no token). Try again."); return false
            }
            val g = GoogleIdTokenCredential.createFrom(cred.data)
            Supabase.signInWithGoogle(g.idToken, raw)
            onNames(g.givenName.orEmpty(), g.familyName.orEmpty())
            afterSignIn()
            true
        } catch (e: GetCredentialCancellationException) {
            false
        } catch (e: NoCredentialException) {
            error = tr("No Google account on this phone. Add one in Settings, then try again."); false
        } catch (e: GetCredentialException) {
            error = tr("Couldn't sign in with Google. Try again."); false
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = say(e); false
        }
    }

    /** Apple: opens the browser; the answer comes back to MainActivity (soccerlab://login), which calls afterSignIn(). */
    fun signInWithApple(context: Context) {
        error = null
        Supabase.openBrowserSignIn(context, "apple")
    }

    /** After any sign-in: RevenueCat + PostHog know who this is (Swift: identifyUser, error = nil). */
    suspend fun afterSignIn() {
        try {
            identifyUser(Supabase.userId())
            Prefs.remove("sm.team.picsent")   // a new account has no picture yet
            error = null
            runCatching { com.skillerai.soccerlab.ui.Haptics.play(com.skillerai.soccerlab.ui.Haptic.goal) }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = say(e)
        }
    }


    private fun identifyUser(userId: String) {
        Purchases.identify(userId)   // RevenueCat: the plan follows the account
        if (Analytics.distinctId() != userId) Analytics.identify(userId)
    }

    fun signOut() {
        Analytics.reset()
        Purchases.signOut()
        Supabase.signOut()
        // the caller also resets its backup state (Swift: Backup.shared.reset())
    }

    /** Delete my account for good: the server removes my profile and backup; then sign out. Training stays on the phone. */
    suspend fun deleteAccount(): Boolean {
        try { Supabase.rpc("delete_my_account", JsonObject(emptyMap())) } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return false
        }
        Analytics.capture("account_deleted")
        for (k in listOf("sm.team.cache2", "sm.team.cache", "sm.team.seen", "sm.team.blocked", "sm.team.hidden", "sm.team.picsent")) Prefs.remove(k)
        signOut()
        runCatching { com.skillerai.soccerlab.ui.Haptics.play(com.skillerai.soccerlab.ui.Haptic.latch) }
        return true
    }

    // ---- loading / profile -------------------------------------------------------------------------------------

    /** Push my stats (signed in only), claim a creator code that was waiting, refresh the trial. */
    suspend fun refresh(profile: Profile?) {
        if (!Supabase.hasAccount) return
        try {
            val userId = Supabase.userId()
            identifyUser(userId)
            if (profile != null) pushProfile(profile)
            val c = pendingCode
            if (c != null && c.length == 6 && creatorName == null) claimCreator(c, quiet = true)
            error = null
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = say(e)
        }
    }

    suspend fun pushProfile(p: Profile) {
        val uid = Supabase.userId()
        // the picture goes up only when it changed (keyed by its bytes), with a new version so others re-download once
        val sig = p.avatarBase64?.let { "${it.length}-${it.hashCode()}" } ?: "none"
        val sentKey = "sm.team.picsent"
        val changed = Prefs.string(sentKey) != sig
        val body = buildJsonObject {
            put("id", uid)
            put("name", p.name.take(40))
            put("position", p.position)
            put("streak", p.streak)
            put("week_minutes", p.weekMinutes)
            put("week_start", p.weekStart)
            put("last_active", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString())
            if (p.club != null) put("club", p.club.take(60)) else put("club", JsonNull)
            put("level", minOf(999, p.level))
            if (changed) {
                if (p.avatarBase64 != null) put("avatar", p.avatarBase64) else put("avatar", JsonNull)
                put("avatar_v", (System.currentTimeMillis() / 1000 - 1_790_000_000L))
            }
        }
        Supabase.send("POST", "profiles?on_conflict=id", body, "resolution=merge-duplicates,return=minimal")
        if (changed) Prefs.set(sentKey, sig)
        refreshTrial()
    }

    private fun parseTime(s: String): Long? = runCatching { OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()

    /** trial_until + trial_used + free_for_life from the server (signed in only). */
    suspend fun refreshTrial() {
        if (!Supabase.hasAccount) return
        val uid = runCatching { Supabase.userId() }.getOrNull() ?: return
        if (Prefs.bool("sm.trial.used") && !trialUsed) markTrialUsed()
        val rows = runCatching { Supabase.get("profiles?select=trial_until,trial_used,free_for_life&id=eq.$uid") }.getOrNull() as? JsonArray
        val r = rows?.firstOrNull()?.jsonObject ?: return
        r["trial_until"]?.let { (it as? JsonPrimitive)?.contentOrNull }?.let { s -> parseTime(s)?.let { setTrialUntil(it) } }
        (r["trial_used"] as? JsonPrimitive)?.booleanOrNull?.let { setTrialUsed(it) }
        (r["free_for_life"] as? JsonPrimitive)?.booleanOrNull?.let { setFreeForLife(it) }
    }

    suspend fun markTrialUsed() {
        if (!Supabase.hasAccount) return
        runCatching { Supabase.rpc("mark_trial_used", JsonObject(emptyMap())) }
        setTrialUsed(true)
    }

    // ---- codes -------------------------------------------------------------------------------------------------

    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement?.flag(): Boolean? = (this as? JsonPrimitive)?.booleanOrNull

    /** Your own gift code: friends who type it get 7 days free, no card, once per account. */
    suspend fun myGiftCode(): String? {
        if (!Supabase.hasAccount) return null
        Prefs.string("sm.gift.code")?.let { return it }
        val c = runCatching { Supabase.rpc("my_gift_code", JsonObject(emptyMap())).str() }.getOrNull() ?: return null
        Prefs.set("sm.gift.code", c)
        return c
    }

    /** Use a friend's gift code. true = the free week started, false = this account already had its free week, null = error. */
    suspend fun redeemGift(code: String, profile: Profile? = null): Boolean? = try {
        Supabase.userId()
        profile?.let { pushProfile(it) }
        val r = Supabase.rpc("redeem_gift", buildJsonObject { put("p_code", code) }).jsonObject
        setPendingCode(null)
        refreshTrial()
        error = null
        r["trial_granted"].flag() ?: false
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        error = say(e); null
    }

    /** Use a free LIFETIME code. true = free for life on this account; null = error (in `error`). */
    suspend fun redeemLifetime(code: String, profile: Profile? = null): Boolean? = try {
        Supabase.userId()
        profile?.let { pushProfile(it) }
        val r = Supabase.rpc("redeem_lifetime", buildJsonObject { put("p_code", code) }).jsonObject
        if (r["lifetime"].flag() != true) {
            error = r["error"].str()?.let { tr(it) } ?: tr("That code doesn't work."); null
        } else {
            setPendingCode(null)
            setFreeForLife(true)
            setTrialUntil(32_503_680_000_000L)   // 2999 until the server answers
            refreshTrial()
            Analytics.capture("lifetime_code_redeemed", mapOf("code" to code))
            error = null
            true
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        error = say(e); null
    }

    /**
     * Use a creator's code: this account's purchases now count for that creator. true = tied (now or already).
     * `quiet` = the code came from a link and may be a team code, so a "no" says nothing and keeps the code waiting.
     */
    suspend fun claimCreator(code: String, quiet: Boolean = false): Boolean = try {
        Supabase.userId()
        val r = Supabase.rpc("claim_creator", buildJsonObject { put("p_code", code) }).jsonObject
        if (r["ok"].flag() != true) {
            if (!quiet) error = r["error"].str()?.let { tr(it) } ?: tr("That code doesn't work.")
            false
        } else {
            if (pendingCode == code) setPendingCode(null)
            r["name"].str()?.let { setCreatorName(it) }
            Purchases.tagCreator(code)
            Analytics.capture("creator_code_used", mapOf("code" to code, "from_link" to quiet))
            if (!quiet) error = null
            true
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        if (!quiet) error = say(e)
        false
    }

    /** The creator's name for a code (the paywall / onboarding code sheet), or null when it isn't a creator's code. */
    suspend fun creatorPreview(code: String): String? {
        if (!signedIn) return null
        return runCatching { Supabase.rpc("creator_preview", buildJsonObject { put("p_code", code) }).str() }
            .getOrNull()?.takeIf { it.isNotEmpty() }
    }

    /** Use a launch-list 40% OFF code. true = the 40% plans can open; null = error. */
    suspend fun redeemOff40(code: String, profile: Profile? = null): Boolean? = try {
        Supabase.userId()
        profile?.let { pushProfile(it) }
        val r = Supabase.rpc("redeem_off40", buildJsonObject { put("p_code", code) }).jsonObject
        if (r["ok"].flag() != true) {
            error = r["error"].str()?.let { tr(it) } ?: tr("That code doesn't work."); null
        } else {
            setPendingCode(null)
            Analytics.capture("off40_code_redeemed")
            error = null
            true
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        error = say(e); null
    }

    /** soccerlab://join/123456 or https://soccermax.app/join/123456 -> "123456" (6 letters or digits), else null. */
    fun codeFrom(url: android.net.Uri): String? {
        val app = url.scheme == "soccerlab" || url.scheme == "soccermax"
        if (!app && url.host?.endsWith("soccermax.app") != true) return null
        val parts = (listOf(if (app) url.host.orEmpty() else "") + url.pathSegments).filter { it.isNotEmpty() }
        if (parts.firstOrNull() != "join") return null
        return parts.getOrNull(1)?.let { clean(it) }
    }
    fun clean(s: String): String = s.uppercase().filter { it.isLetterOrDigit() }.take(6)
}
