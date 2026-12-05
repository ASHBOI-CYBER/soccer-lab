package com.skillerai.soccerlab.core

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

class SupabaseError(message: String) : Exception(message)

/**
 * The backend, as SupabaseREST in the iOS app (Data/Team.swift): the same project and publishable key, PostgREST,
 * Storage and our edge functions over plain HTTPS. Signing in: Google (Credential Manager id token, see Account.kt)
 * or Sign in with Apple through the browser (PKCE, comes back to soccerlab://login). The session is kept in the
 * app's private storage, so the same account comes back after the app restarts.
 */
object Supabase {
    const val URL = "https://pojdwcgicconsiiinyyi.supabase.co"
    /** The publishable key is meant to ship in the app; Row Level Security decides what each player can see. */
    const val KEY = "sb_publishable_HPvVa5jQ9raq6fAHbNAGgA_yUOJRv4A"
    const val REDIRECT = "soccerlab://login"

    @Serializable
    private data class Session(val access: String, val refresh: String, val expires: Long, val user: String)

    private const val SESSION_KEY = "sm.supabase.session"
    private var session by mutableStateOf<Session?>(null)
    private var refreshing: Deferred<Session>? = null

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()
    private val JSON_TYPE = "application/json".toMediaType()

    fun start() { session = Prefs.load(SESSION_KEY, Session.serializer()) }

    val hasAccount get() = session != null
    val userIdOrNull get() = session?.user
    suspend fun userId(): String = token().user

    // ---- sign in ----------------------------------------------------------------------------------------------

    /** Google: the id token from Credential Manager (Supabase > Auth > Providers > Google must be on). */
    suspend fun signInWithGoogle(idToken: String, nonce: String?) {
        store(auth("token?grant_type=id_token", buildJsonObject {
            put("provider", "google"); put("id_token", idToken); nonce?.let { put("nonce", it) }
        }))
    }

    private var verifier: String? = null

    /** Apple (or any provider) in the browser. The answer comes back to MainActivity as soccerlab://login?code=... */
    fun openBrowserSignIn(context: Context, provider: String) {
        val v = ByteArray(32).also { SecureRandom().nextBytes(it) }.let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
        verifier = v
        Prefs.set("sm.supabase.verifier", v)
        val challenge = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(MessageDigest.getInstance("SHA-256").digest(v.toByteArray()))
        val url = Uri.parse("$URL/auth/v1/authorize").buildUpon()
            .appendQueryParameter("provider", provider)
            .appendQueryParameter("redirect_to", REDIRECT)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "s256")
            .build()
        CustomTabsIntent.Builder().build().launchUrl(context, url)
    }

    /** The browser came back with ?code=...: trade it for a session. */
    suspend fun finishBrowserSignIn(uri: Uri): Boolean {
        val code = uri.getQueryParameter("code") ?: return false
        val v = verifier ?: Prefs.string("sm.supabase.verifier") ?: return false
        store(auth("token?grant_type=pkce", buildJsonObject { put("auth_code", code); put("code_verifier", v) }))
        Prefs.remove("sm.supabase.verifier")
        return true
    }

    fun signOut() {
        session = null
        Prefs.remove(SESSION_KEY)
    }

    private fun store(s: Session) {
        session = s
        Prefs.save(SESSION_KEY, Session.serializer(), s)
    }

    private suspend fun token(): Session {
        val s = session ?: throw SupabaseError(tr("Sign in first."))
        if (s.expires > System.currentTimeMillis() + 60_000) return s
        refreshing?.let { return it.await() }
        return coroutineScope {
            val job = async { auth("token?grant_type=refresh_token", buildJsonObject { put("refresh_token", s.refresh) }) }
            refreshing = job
            try {
                job.await().also { store(it) }
            } catch (e: SupabaseError) {
                signOut()   // the refresh token is dead: sign in again
                throw e
            } finally {
                refreshing = null
            }
        }
    }

    private suspend fun auth(path: String, body: JsonObject): Session = withContext(Dispatchers.IO) {
        val r = Request.Builder().url("$URL/auth/v1/$path")
            .header("apikey", KEY)
            .post(body.toString().toRequestBody(JSON_TYPE)).build()
        http.newCall(r).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (resp.code != 200) {
                if ("provider_disabled" in text || "is not enabled" in text || "Unsupported provider" in text)
                    throw SupabaseError(tr("Sign-in isn't switched on yet."))
                throw SupabaseError(trf("Couldn't sign in (%d). Try again.", resp.code))
            }
            val o = Prefs.json.parseToJsonElement(text).jsonObject
            Session(
                access = o["access_token"]!!.jsonPrimitive.content,
                refresh = o["refresh_token"]!!.jsonPrimitive.content,
                expires = System.currentTimeMillis() + (o["expires_in"]!!.jsonPrimitive.content.toDouble() * 1000).toLong(),
                user = o["user"]!!.jsonObject["id"]!!.jsonPrimitive.content,
            )
        }
    }

    // ---- data -------------------------------------------------------------------------------------------------

    private suspend fun request(method: String, path: String, body: JsonElement?, prefer: String? = null): String {
        val s = token()
        return withContext(Dispatchers.IO) {
            val b = Request.Builder().url("$URL/rest/v1/$path")
                .header("apikey", KEY)
                .header("Authorization", "Bearer ${s.access}")
                .header("Content-Type", "application/json")
            prefer?.let { b.header("Prefer", it) }
            b.method(method, body?.toString()?.toRequestBody(JSON_TYPE) ?: if (method == "GET") null else "".toRequestBody(JSON_TYPE))
            http.newCall(b.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (resp.code !in 200..299) {
                    if (resp.code == 401) session = session?.copy(expires = 0)
                    val m = runCatching { Prefs.json.parseToJsonElement(text).jsonObject["message"]?.jsonPrimitive?.content }.getOrNull().orEmpty()
                    throw SupabaseError(friendly(m))
                }
                text
            }
        }
    }

    private fun friendly(m: String): String {
        val known = mapOf(
            "no team with that code" to "No team has that code.",
            "no gift with that code" to "No team or gift has that code.",
            "already on a team" to "You're already on a team.",
            "slow down" to "Slow down — a few posts a minute.",
            "check constraint" to "That's too long.",
        )
        return tr(known.entries.firstOrNull { it.key in m }?.value ?: "Something went wrong. Try again.")
    }

    suspend fun get(path: String): JsonElement = Prefs.json.parseToJsonElement(request("GET", path, null))
    suspend fun send(method: String, path: String, body: JsonElement?, prefer: String = "return=minimal") {
        request(method, path, body, prefer)
    }
    suspend fun rpc(fn: String, args: JsonObject): JsonElement =
        request("POST", "rpc/$fn", args).let { if (it.isBlank()) JsonObject(emptyMap()) else Prefs.json.parseToJsonElement(it) }

    /** One of our server functions (supabase/functions/<name>), as the signed-in player: the status code and JSON. */
    suspend fun function(name: String, body: JsonObject): Pair<Int, JsonElement?> {
        val s = token()
        return withContext(Dispatchers.IO) {
            val r = Request.Builder().url("$URL/functions/v1/$name")
                .header("apikey", KEY)
                .header("Authorization", "Bearer ${s.access}")
                .post(body.toString().toRequestBody(JSON_TYPE)).build()
            http.newCall(r).execute().use { resp ->
                if (resp.code == 401) session = session?.copy(expires = 0)
                val text = resp.body?.string().orEmpty()
                resp.code to runCatching { Prefs.json.parseToJsonElement(text) }.getOrNull()
            }
        }
    }

    /** Upload one file to the `session-media` bucket under the player's own folder. Returns the stored path. */
    suspend fun uploadMedia(bytes: ByteArray, name: String, mime: String): String {
        val s = token()
        val path = "${s.user}/$name"
        withContext(Dispatchers.IO) {
            val r = Request.Builder().url("$URL/storage/v1/object/session-media/$path")
                .header("apikey", KEY).header("Authorization", "Bearer ${s.access}")
                .post(bytes.toRequestBody(mime.toMediaType())).build()
            http.newCall(r).execute().use { if (it.code !in 200..299) throw SupabaseError(tr("Upload failed.")) }
        }
        return path
    }
}
