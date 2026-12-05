package com.skillerai.soccerlab.data

// BACKUP (2026-10-29): delete the app, sign back in, everything is still there. Data/Backup.swift.
// CHEAP ON PURPOSE (user: Caffeine Mog's photos made server costs bigger than the profits):
//   - ONE row per player in Supabase `backups`, ONE small JSON blob of what the app already keeps in its saved settings
//     (answers, sessions, set log, minutes, streak days, settings; usually 5-40 KB). Same row and same JSON shape as the
//     iPhone app: {v:1, data:{key:json}, plain:{key:value}}, so a player can move between an iPhone and an Android phone.
//   - ONE profile picture, 240 px JPEG (~15 KB), sent only when it changes. No Storage bucket, no videos, no files.
//   - Written only when the app goes to the background AND something changed (a hash of the blob). Read once per sign-in.
// SAFETY: a phone never uploads before it has checked the cloud once (`checked`), so a fresh install can't wipe a backup.
// A phone that already has training on it MERGES with the cloud (max minutes per day, union of days/sessions): nothing lost.
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import com.skillerai.soccerlab.SoccerLabApp
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.Profile
import com.skillerai.soccerlab.core.Supabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

object Backup {
    /** null = not looked yet this sign-in; true / false = the cloud had a saved player or not. */
    var found by mutableStateOf<Boolean?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** Saved-settings keys holding JSON (AppStore + Matchday). Everything a player built or earned. */
    private val dataKeys = listOf(
        "sm.answers.v1", "sm.plan.v1", "sm.sessions.v1", "sm.moves.v1", "sm.log.v1", "sm.finished.v1",
        "sm.trained.v1", "sm.film.v1", "sm.completions.v1", "sm.club.v1", "sm.md.watched.v1",
    )
    /** Plain values: dates kept, level picked, settings, the one-free-week flag, the gift code. */
    private val plainKeys = listOf(
        "sm.since", "sm.seenlevel", "sm.level.v1", "sm.remind", "sm.haptics", "sm.units",
        "sm.profile.team", "sm.fireHint", "sm.trial.used", "sm.gift.code", "sm.fitness.v1",
    )
    /** The Android side stores these as numbers / flags (the data layer reads them with Prefs.int / Prefs.bool). */
    private val intKeys = setOf("sm.seenlevel", "sm.level.v1")
    private val boolKeys = setOf("sm.haptics", "sm.fireHint", "sm.trial.used", "sm.fitness.v1", "sm.remind")
    private const val checkedKey = "sm.backup.checked"
    private const val sentKey = "sm.backup.sent"
    private const val picKey = "sm.backup.pic"

    /** The same saved-settings file as Prefs, to read a value whatever its type is. */
    private val raw get() = SoccerLabApp.instance.getSharedPreferences("soccerlab", Context.MODE_PRIVATE)

    /** Forget this phone's backup state (sign out: another account may sign in next). */
    fun reset() {
        found = null
        for (k in listOf(checkedKey, sentKey, picKey)) Prefs.remove(k)
    }

    // MARK: pull (once per sign-in)

    /** Read the cloud copy and bring it onto the phone. Returns true when there was a saved player. */
    suspend fun pull(): Boolean {
        val store = AppStore.shared
        if (!Supabase.hasAccount || busy) return false
        val uid = try { Supabase.userId() } catch (e: CancellationException) { throw e } catch (e: Exception) { return false }
        busy = true
        try {
            val rows = try { Supabase.get("backups?select=data,photo&user_id=eq.$uid") as? JsonArray }
            catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (rows == null) {
                found = false      // offline, or the table isn't there yet: carry on, and look again before any upload
                return false       // (never marked checked, so nothing is ever sent over a backup this phone hasn't seen)
            }
            Prefs.set(checkedKey, true)
            val row = rows.firstOrNull() as? JsonObject
            val blob = row?.get("data") as? JsonObject
            if (blob == null) { found = false; return false }
            val fresh = !store.onboarded || (store.trained.isEmpty() && store.completions.isEmpty())
            apply(blob, fresh)
            store.reload()
            val photo = (row?.get("photo") as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (store.avatar == null && photo != null) {
                runCatching {
                    val bytes = Base64.decode(photo, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { store.setAvatar(it) }
                }
            }
            Prefs.remove(sentKey)    // a merge may have added to it: send the merged copy next time
            found = true
            return true
        } finally {
            busy = false
        }
    }

    private fun apply(blob: JsonObject, replace: Boolean) {
        val data = blob["data"] as? JsonObject ?: JsonObject(emptyMap())
        val plain = blob["plain"] as? JsonObject ?: JsonObject(emptyMap())
        for ((k, remote) in data) {
            if (k !in dataKeys) continue
            val local = Prefs.string(k)?.let { s -> runCatching { Prefs.json.parseToJsonElement(s) }.getOrNull() }
            val out = if (replace || local == null) remote else merge(k, local, remote)
            Prefs.set(k, out.toString())
        }
        val all = raw.all
        for ((k, remote) in plain) {
            if (k !in plainKeys || remote !is JsonPrimitive || remote is JsonNull) continue
            val has = all.containsKey(k)
            if (replace || !has) { putPlain(k, remote); continue }
            val local = all[k]
            if (k == "sm.since" && local is String && remote.isString) Prefs.set(k, minOf(local, remote.content))
            if (k == "sm.trial.used" && remote.booleanOrNull == true) Prefs.set(k, true)   // one free week per account
        }
    }

    /** A plain value from the cloud, saved with the type the Android data layer reads it with. */
    private fun putPlain(k: String, v: JsonPrimitive) {
        when {
            k in intKeys -> (v.intOrNull ?: v.doubleOrNull?.toInt())?.let { Prefs.set(k, it) }
            k in boolKeys -> (v.booleanOrNull ?: v.intOrNull?.let { it != 0 })?.let { Prefs.set(k, it) }
            v.isString -> Prefs.set(k, v.content)
            v.booleanOrNull != null -> Prefs.set(k, v.booleanOrNull!!)
            v.intOrNull != null -> Prefs.set(k, v.intOrNull!!)
            v.doubleOrNull != null -> Prefs.set(k, v.doubleOrNull!!)
        }
    }

    /** Both phones trained: keep the most of everything, never less. */
    private fun merge(key: String, local: JsonElement, remote: JsonElement): JsonElement {
        fun num(e: JsonElement?): Double? = (e as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
        when (key) {
            "sm.trained.v1", "sm.film.v1" -> {          // date -> minutes
                val l = local as? JsonObject ?: return local
                val r = remote as? JsonObject ?: return local
                if (l.values.any { num(it) == null } || r.values.any { num(it) == null }) return local
                val out = LinkedHashMap<String, JsonElement>(l)
                for ((d, v) in r) out[d] = JsonPrimitive(max(num(out[d]) ?: 0.0, num(v)!!))
                return JsonObject(out)
            }
            "sm.log.v1" -> {                             // date -> drill -> sets
                val l = local as? JsonObject ?: return local
                val r = remote as? JsonObject ?: return local
                val out = LinkedHashMap<String, JsonElement>(l)
                for ((d, drills) in r) {
                    val rd = drills as? JsonObject ?: return local
                    val ld = LinkedHashMap<String, JsonElement>((out[d] as? JsonObject) ?: JsonObject(emptyMap()))
                    for ((id, n) in rd) {
                        val rn = num(n) ?: return local
                        ld[id] = JsonPrimitive(max(num(ld[id]) ?: 0.0, rn).toInt())
                    }
                    out[d] = JsonObject(ld)
                }
                return JsonObject(out)
            }
            "sm.finished.v1", "sm.moves.v1", "sm.md.watched.v1" -> {   // sets kept as arrays
                val l = local as? JsonArray ?: return local
                val r = remote as? JsonArray ?: return local
                return JsonArray((l + r).distinct())
            }
            "sm.completions.v1" -> {                     // finished sessions, one per moment
                val l = local as? JsonArray ?: return local
                val r = remote as? JsonArray ?: return local
                fun date(e: JsonElement) = num((e as? JsonObject)?.get("date"))
                val seen = l.mapNotNull { date(it) }.toSet()
                return JsonArray((l + r.filter { (date(it) ?: -1.0) !in seen }).sortedBy { date(it) ?: 0.0 })
            }
            "sm.sessions.v1" -> {                        // my sessions: this phone's, plus any only the cloud has
                val l = local as? JsonArray ?: return local
                val r = remote as? JsonArray ?: return local
                fun id(e: JsonElement) = ((e as? JsonObject)?.get("id") as? JsonPrimitive)?.content
                val ids = l.mapNotNull { id(it) }.toSet()
                return JsonArray(l + r.filter { (id(it) ?: "") !in ids })
            }
            else -> return local
        }
    }

    // MARK: push (going to the background, only when something changed)

    suspend fun push() {
        val store = AppStore.shared
        if (!Supabase.hasAccount || !store.onboarded || busy) return
        if (!Prefs.bool(checkedKey)) {
            pull()                                       // never overwrite a backup this phone hasn't seen
            if (!Prefs.bool(checkedKey)) return
        }
        val snap = snapshot()
        val body = canonical(snap)
        if (body.toByteArray().size >= 280_000) return
        val uid = try { Supabase.userId() } catch (e: CancellationException) { throw e } catch (e: Exception) { return }
        val sig = MessageDigest.getInstance("SHA-256").digest(body.toByteArray()).joinToString("") { "%02x".format(it) }
        val pic = photo(store.avatar?.asAndroidBitmap())
        val picSig = pic?.let { "${it.length}-${stableSeed(it)}" } ?: "none"
        val dataChanged = Prefs.string(sentKey) != sig
        val picChanged = Prefs.string(picKey) != picSig
        if (!dataChanged && !picChanged) return

        val row = buildJsonObject {
            put("user_id", uid)
            put("data", snap)
            put("updated_at", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString())
            if (picChanged) { if (pic != null) put("photo", pic) else put("photo", JsonNull) }
        }
        // finish the upload even if the player swipes the app away
        try {
            withContext(NonCancellable) {
                Supabase.send("POST", "backups?on_conflict=user_id", row, "resolution=merge-duplicates,return=minimal")
                Prefs.set(sentKey, sig)
                if (picChanged) Prefs.set(picKey, picSig)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // offline: the next background tries again
        }
    }

    private fun snapshot(): JsonObject {
        val data = LinkedHashMap<String, JsonElement>()
        val plain = LinkedHashMap<String, JsonElement>()
        for (k in dataKeys) {
            val j = Prefs.string(k)?.let { s -> runCatching { Prefs.json.parseToJsonElement(s) }.getOrNull() } ?: continue
            data[k] = j
        }
        val all = raw.all
        for (k in plainKeys) {
            when (val v = all[k]) {
                is String -> plain[k] = JsonPrimitive(v)
                is Boolean -> plain[k] = JsonPrimitive(v)
                is Int -> plain[k] = JsonPrimitive(v)
                is Long -> plain[k] = JsonPrimitive(v)
                is Float -> plain[k] = JsonPrimitive(v)
                else -> {}
            }
        }
        return buildJsonObject {
            put("v", 1)
            put("data", JsonObject(data))
            put("plain", JsonObject(plain))
        }
    }

    /** JSON with sorted keys (Swift: JSONSerialization .sortedKeys), so the same data always hashes the same. */
    private fun canonical(e: JsonElement): String = when (e) {
        is JsonObject -> e.entries.sortedBy { it.key }.joinToString(",", "{", "}") { JsonPrimitive(it.key).toString() + ":" + canonical(it.value) }
        is JsonArray -> e.joinToString(",", "[", "]") { canonical(it) }
        else -> e.toString()
    }

    /** The same number on every launch (hashCode of a String is stable here, but keep Swift's formula). */
    private fun stableSeed(s: String): Int {
        var acc = 7
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            acc = (acc * 31 + cp) and 0x7fffffff
            i += Character.charCount(cp)
        }
        return acc
    }

    /** 240 px square JPEG, base64 (~15 KB): the whole backed-up picture. */
    fun photo(img: Bitmap?, out: Int = 240): String? {
        if (img == null) return null
        val src = if (img.config == Bitmap.Config.HARDWARE) img.copy(Bitmap.Config.ARGB_8888, false) else img
        val side = min(src.width, src.height)
        val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val square = if (side != out) Bitmap.createScaledBitmap(cropped, out, out, true) else cropped
        for (q in listOf(72, 50, 30)) {
            val bytes = ByteArrayOutputStream().also { square.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray()
            val s = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (s.length < 39_000) return s
        }
        return null
    }

    // MARK: the player's profile row (Swift: Team.pushProfile builds it from the store)

    /** What `Account.refresh(profile)` sends: name, position, streak, minutes this week, club, level and a 96 px picture. */
    fun profile(): Profile {
        val store = AppStore.shared
        val a = store.answers
        val name = (if (a.last.isEmpty()) a.firstName else "${a.firstName} ${a.last.take(1)}.").take(40)
        val pic = runCatching { photo(store.avatar?.asAndroidBitmap(), 96) }.getOrNull()
        return Profile(
            name = name,
            position = a.position,
            streak = store.air.days,
            weekMinutes = store.minutesThisWeek,
            weekStart = dateKey(dateOf("Mon")),
            club = store.club?.name?.take(60),
            level = min(999, store.level.lv),
            avatarBase64 = pic,
        )
    }
}
