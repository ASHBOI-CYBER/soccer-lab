package com.skillerai.soccerlab.data

// Everything saved on the phone: onboarding answers, the week plan, learned moves.
// Card maths and drill picks are straight ports of src/onboarding/state.ts and src/data/recommend.ts.
// Each field is Compose state and saves to Prefs on every change, under the SAME key and JSON shape as iOS' UserDefaults.
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.skillerai.soccerlab.SoccerLabApp
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.lower
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

val STATS = listOf("SHO", "PAS", "DRI", "DEF", "PHY", "BC")
val STAT_NAME = mapOf("SHO" to "Shooting", "PAS" to "Passing", "DRI" to "Dribbling", "DEF" to "Defending", "PHY" to "Physical", "BC" to "Ball control")

/** A new random id as Swift's `UUID().uuidString` (upper case), so saved ids look the same on both phones. */
fun newUuid(): String = UUID.randomUUID().toString().uppercase()

// MARK: - saved state

/** A Compose state field that saves itself on every set (Swift `var x { didSet { save(x, key) } }`). */
class Saved<T>(initial: T, private val persist: (T) -> Unit) : ReadWriteProperty<Any?, T> {
    private val state = mutableStateOf(initial)
    override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value
    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        state.value = value
        persist(value)
    }
}

fun <T> savedState(initial: T, persist: (T) -> Unit) = Saved(initial, persist)

/** `Self.load(key)`: a JSON value saved under `key`, or null (missing or unreadable). */
inline fun <reified T> loadJson(key: String): T? =
    Prefs.string(key)?.let { s -> runCatching { Prefs.json.decodeFromString<T>(s) }.getOrNull() }

/** `save(value, key)`. */
inline fun <reified T> saveJson(key: String, value: T) = Prefs.set(key, Prefs.json.encodeToString(value))

// MARK: - answers

@Serializable
data class Answers(
    val first: String = "",
    val last: String = "",
    val age: String? = null,
    val level: String? = null,
    val position: String = "CM",
    val foot: String? = null,
    /** Onboarding v3 (2026-11-08). Optional so saves from before still decode. */
    val gender: String? = null,
    /** "What do you want most from Soccer Lab?": several picks, social first (onboarding v3). */
    val wants: List<String>? = null,
    val best: List<String> = emptyList(),
    val fix: List<String> = emptyList(),
    val fear: String? = null,
    val selfRating: Map<String, Int> = mapOf("SHO" to 5, "PAS" to 5, "DRI" to 5, "DEF" to 5, "PHY" to 5, "BC" to 5),
    val with: String = "Solo",
    val gear: List<String> = listOf("Ball"),
    val space: String? = null,
    val days: List<String> = listOf("Mon", "Wed", "Fri"),
    val minutes: Int = 30,
    val goal: String? = null,
    /** JSON key "when" (a Kotlin keyword, so the property is `when_`). */
    @kotlinx.serialization.SerialName("when") val when_: String? = null,
    val source: String? = null,
    val notify: Boolean? = null,
    /** When the player ticked the "Before you start" page (onboarding, 2026-11-21). Apple date (Double). */
    val agreedAt: Double? = null,
    val drills: List<String> = emptyList(),
    val pledged: Boolean = false,
    /** Onboarding v4 (2026-11-17): the body and routine behind the personal fuel targets and plan. */
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    /** "1-2 days", "3-4 days", "5-6 days", "Every day" */
    val trainDays: String? = null,
    /** What they want from food: "Build muscle", "Stay lean and fast", "More energy for games", "Just eat better" */
    val fuelGoal: String? = null,
    /** The weekday of the player's own match ("Sat"), picked on the Training tab; null = no match (2026-12-03). */
    val matchDay: String? = null,
) {
    /** Training days a week from the routine answer (for the fuel targets). */
    val trainingDaysPerWeek: Int
        get() = when (trainDays) { "1-2 days" -> 2; "3-4 days" -> 4; "5-6 days" -> 5; "Every day" -> 7; else -> 3 }

    val firstName: String get() = if (first.trim().isEmpty()) "Player" else first.trim()
    /** FC cards show the surname when there is one. */
    val cardName: String get() = if (last.trim().isEmpty()) firstName else last.trim()
    val positionName: String get() = Library.shared.positions[position] ?: position
}

// MARK: - plan

@Serializable
data class PlanItem(
    val drill: String,
    val sets: Int,
    val reps: Int? = null,
    val min: Int,
    /** What a rep is counted in: "s", "min", "each foot", "shots" ("" = plain reps, null = an old save). */
    val unit: String? = null,
) {
    class Parsed(val sets: Int, val reps: Int, val unit: String)

    /** Minutes scale with the work picked (more sets or reps = longer), from the drill's own dose and time. */
    fun retime(): PlanItem {
        val d = Library.shared.drill(drill)
        val base = parse(d.reps)
        val r = reps
        if (base == null || r == null || base.sets * base.reps <= 0) {
            return copy(min = max(1, (d.min.toDouble() * sets.toDouble() / 3).roundedInt()))
        }
        return copy(min = max(1, (d.min.toDouble() * (sets * r).toDouble() / (base.sets * base.reps).toDouble()).roundedInt()))
    }

    /** How a rep reads after its number ("45 s", "8 each foot", "10"). */
    val repText: String?
        get() {
            val r = reps ?: return null
            val u = unit
            if (u.isNullOrEmpty()) return "$r"
            return "$r ${tr(u)}"
        }

    val dose: String
        get() = repText?.let { "$sets × $it" } ?: (plural("%d sets", sets) + " · " + trf("%d min", min))

    companion object {
        private val repRe = Regex("^(\\d+)\\s*×\\s*(\\d+)\\s*(.*)$")

        /** "4 x 45 s" -> (4, 45, "s"); "3 x 8 each foot" -> (3, 8, "each foot"); "6 runs" -> null. */
        fun parse(s: String): Parsed? {
            val m = repRe.find(s) ?: return null
            val a = m.groupValues[1].toIntOrNull() ?: return null
            val b = m.groupValues[2].toIntOrNull() ?: return null
            return Parsed(a, b, m.groupValues[3].trim())
        }
    }
}

/** A drill's plan item from the library (Swift `PlanItem(id, sets:)`). */
fun PlanItem(id: String, sets: Int? = null): PlanItem {
    val d = Library.shared.drill(id)
    val base = PlanItem.parse(d.reps)
    return PlanItem(drill = d.id, sets = sets ?: base?.sets ?: 3, reps = base?.reps, min = d.min, unit = base?.unit).retime()
}

/**
 * A named session the player builds: drills with their own sets and reps. Start it any time (no days since
 * 2026-10-24: "remove the days from the sessions").
 */
@Serializable
data class Session(
    val id: String = newUuid(),
    val name: String,
    val items: List<PlanItem> = emptyList(),
    /** The Pro Session this was saved from (null = the player built it). */
    val pro: String? = null,
    /** The side it was made on ("fitness" / null = skills): only decides where an EMPTY session lives. */
    val kind: String? = null,
    /** The training level a saved premade copy was built at (it follows the level until the player changes it). */
    val level: Int? = null,
) {
    /**
     * Skills vs Fitness (2026-10-24): any drill with a ball = Skills; no ball anywhere = Fitness.
     * A saved premade copy goes where it came from.
     */
    val isFitness: Boolean
        get() {
            pro?.let { return Library.shared.isFitness(it) }
            return if (items.isEmpty()) kind == "fitness" else !drills.any { it.usesBall }
        }

    val minutes: Int get() = items.sumOf { it.min }
    val drills: List<Drill> get() = items.map { Library.shared.drill(it.drill) }
    val summary: String get() = plural("%d drills", items.size) + " · " + trf("%d min", minutes)
}

/** Swift `Session(name:, items:, pro:, fitness:)`: a fitness session carries kind "fitness". */
fun Session(name: String, items: List<PlanItem> = emptyList(), pro: String? = null, fitness: Boolean, id: String = newUuid()): Session =
    Session(id = id, name = name, items = items, pro = pro, kind = if (fitness) "fitness" else null)

/** Where a drill on a day comes from: one of the day's sessions, or a raw drill put on the day by itself. */
sealed class EntrySource {
    data class FromSession(val id: String, val index: Int) : EntrySource()
    data class Raw(val index: Int) : EntrySource()
}
data class DayEntry(val item: PlanItem, val source: EntrySource)

typealias Week = Map<String, List<PlanItem>>

/**
 * How a day of the week reads on the Plan tab. `before` = a past day from before the app started tracking
 * (a new install mid-week must never open on "Missed").
 */
enum class DayState { rest, done, today, upcoming, missed, before }

// MARK: - the store

class AppStore private constructor() {
    var answers: Answers by savedState(loadJson<Answers>("sm.answers.v1") ?: Answers()) { saveJson("sm.answers.v1", it) }
    /** Raw drills put straight on a day (no session). */
    var week: Week by savedState(loadJson<Week>("sm.plan.v1") ?: starter) { saveJson("sm.plan.v1", it) }
    /** The player's named sessions. */
    var sessions: List<Session> by savedState(loadJson<List<Session>>("sm.sessions.v1") ?: starterSessions) { saveJson("sm.sessions.v1", it) }
    /** Which sessions are on which day: "Mon" -> session ids. Always empty since 2026-10-24 (legacy). */
    var daySessions: Map<String, List<String>> by savedState(emptyMap<String, List<String>>()) { saveJson("sm.daysessions.v1", it) }
    var learned: List<String> by savedState(loadJson<List<String>>("sm.moves.v1") ?: emptyList()) { saveJson("sm.moves.v1", it) }
    var onboarded: Boolean by savedState(Prefs.bool("sm.onboarded")) { Prefs.set("sm.onboarded", it) }
    /** Sets ticked off, by date: "2026-10-23" -> drill id -> sets. Keyed by date, so every week starts clean. */
    var log: Map<String, Map<String, Int>> by savedState(loadJson<Map<String, Map<String, Int>>>("sm.log.v1") ?: emptyMap()) { saveJson("sm.log.v1", it) }
    /** Dates whose session got done (every set ticked, or FINISH). The streak counts these. */
    var finished: Set<String> by savedState(loadJson<Set<String>>("sm.finished.v1") ?: emptySet()) { saveJson("sm.finished.v1", it) }
    /** The first day tracked. Days before it are never "missed". */
    var since: String by savedState(Prefs.string("sm.since") ?: dateKey()) { Prefs.set("sm.since", it) }
    /** Minutes trained, by date, credited per ticked set (drill time / sets). >= 10 keeps the streak (Data/Stats.kt). */
    var trained: Map<String, Double> by savedState(loadJson<Map<String, Double>>("sm.trained.v1") ?: emptyMap()) { saveJson("sm.trained.v1", it) }
    /** Minutes of Matchday film watched, by date (legacy; stats totals still read it). */
    var film: Map<String, Double> by savedState(loadJson<Map<String, Double>>("sm.film.v1") ?: emptyMap()) { saveJson("sm.film.v1", it) }
    /** Every session finished (FINISH with time trained in it): the XP source for levels. */
    var completions: List<Completion> by savedState(loadJson<List<Completion>>("sm.completions.v1") ?: emptyList()) { saveJson("sm.completions.v1", it) }
    /** The highest level whose badge the player has seen (a newer one wears NEW on the Stats tab). */
    var seenLevel: Int by savedState(max(1, Prefs.int("sm.seenlevel"))) { Prefs.set("sm.seenlevel", it) }
    /**
     * The training level picked on the Sessions tab's stadium carousel (0 Park - 4 World Class); null = not picked
     * yet, so it follows the onboarding level. It only changes the premade sessions (notes/23).
     */
    var pickedLevel: Int? by savedState(if (Prefs.has("sm.level.v1")) Prefs.int("sm.level.v1") else null) {
        if (it == null) Prefs.remove("sm.level.v1") else Prefs.set("sm.level.v1", it)
    }
    /** The player's club, picked on the Profile tab or typed in (Data/Club.kt). */
    var club: Club? by savedState(loadJson<Club>("sm.club.v1")) { if (it == null) Prefs.remove("sm.club.v1") else saveJson("sm.club.v1", it) }
    /** The profile photo (filesDir/avatar.jpg). null = initials. */
    var avatar: ImageBitmap? by mutableStateOf(loadAvatar())
        private set

    init {
        // sessions are no longer put on days (2026-10-24): any old days are dropped
        Prefs.remove("sm.daysessions.v1")
        Prefs.set("sm.since", since)
        week = DAYS.associateWith { d -> (week[d] ?: emptyList()).filter { Library.shared.has(it.drill) } }.let { w -> week + w }
        sessions = sessions.map { s -> s.copy(items = s.items.filter { Library.shared.has(it.drill) }) }
        // Fitness arrived 2026-10-24: every install gets the ready-made fitness sessions once
        if (!Prefs.bool("sm.fitness.v1")) {
            Prefs.set("sm.fitness.v1", true)
            sessions = sessions + fitnessSessions.filter { f -> sessions.none { it.id == f.id } }
        }
    }

    /** Re-read everything from Prefs (after a backup came down from the cloud: Data/Backup). */
    fun reload() {
        answers = loadJson<Answers>("sm.answers.v1") ?: answers
        week = loadJson<Week>("sm.plan.v1") ?: week
        sessions = (loadJson<List<Session>>("sm.sessions.v1") ?: sessions).map { s -> s.copy(items = s.items.filter { Library.shared.has(it.drill) }) }
        learned = loadJson<List<String>>("sm.moves.v1") ?: learned
        log = loadJson<Map<String, Map<String, Int>>>("sm.log.v1") ?: log
        finished = loadJson<Set<String>>("sm.finished.v1") ?: finished
        trained = loadJson<Map<String, Double>>("sm.trained.v1") ?: trained
        film = loadJson<Map<String, Double>>("sm.film.v1") ?: film
        completions = loadJson<List<Completion>>("sm.completions.v1") ?: completions
        club = loadJson<Club>("sm.club.v1") ?: club
        seenLevel = max(1, Prefs.int("sm.seenlevel"))
        pickedLevel = if (Prefs.has("sm.level.v1")) Prefs.int("sm.level.v1") else null
        since = Prefs.string("sm.since") ?: since
        week = week + DAYS.associateWith { d -> (week[d] ?: emptyList()).filter { Library.shared.has(it.drill) } }
    }

    // MARK: profile photo

    /** Save a new photo (squared + shrunk to 600 px, JPEG q85), or null to go back to initials. */
    fun setAvatar(img: Bitmap?) {
        val f = avatarFile()
        if (img == null) {
            f.delete()
            avatar = null
            return
        }
        val src = if (img.config == Bitmap.Config.HARDWARE) img.copy(Bitmap.Config.ARGB_8888, false) else img
        val side = min(src.width, src.height)
        val out = min(600, side)
        val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val square = if (out < side) Bitmap.createScaledBitmap(cropped, out, out, true) else cropped
        runCatching {
            val tmp = File(f.parentFile, "avatar.tmp")
            tmp.outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            if (f.exists()) f.delete()
            tmp.renameTo(f)
        }
        avatar = square.asImageBitmap()
    }

    // MARK: week

    /** Raw drills on a day (no session). */
    fun raw(day: String): List<PlanItem> = week[day] ?: emptyList()

    /**
     * Everything on a day, in order: its sessions' drills, then the raw drills. A drill shows once a day
     * (the set log is keyed by drill).
     */
    fun entries(day: String): List<DayEntry> {
        val out = mutableListOf<DayEntry>()
        val seen = mutableSetOf<String>()
        for (s in sessions(on = day)) {
            for ((i, it) in s.items.withIndex()) if (seen.add(it.drill)) out.add(DayEntry(it, EntrySource.FromSession(s.id, i)))
        }
        for ((i, it) in raw(day).withIndex()) if (seen.add(it.drill)) out.add(DayEntry(it, EntrySource.Raw(i)))
        return out
    }
    fun items(day: String): List<PlanItem> = entries(day).map { it.item }
    fun minutes(day: String): Int = items(day).sumOf { it.min }
    fun add(id: String, to: String) {
        if (raw(to).any { it.drill == id }) return
        week = week + (to to (raw(to) + PlanItem(id)))
    }
    fun remove(id: String, from: String) { week = week + (from to raw(from).filter { it.drill != id }) }
    fun setRaw(item: PlanItem, day: String, index: Int) {
        val l = raw(day)
        if (index in l.indices) week = week + (day to l.toMutableList().also { it[index] = item })
    }
    /** Reorder: the item at `from` moves so it ends at index `to` (Swift `move(day:from:to:)` with offsets). */
    fun move(day: String, from: Int, to: Int) {
        val l = raw(day).toMutableList()
        if (from !in l.indices) return
        val x = l.removeAt(from)
        l.add(to.coerceIn(0, l.size), x)
        week = week + (day to l)
    }

    /** "Quick Feet", "Quick Feet + 1 drill": null when the day only has raw drills (or nothing). */
    fun label(day: String): String? {
        val names = sessions(on = day).map { it.name }
        if (names.isEmpty()) return null
        val extra = raw(day).size
        return names.joinToString(" + ") + (if (extra > 0) " + " + plural("%d drills", extra) else "")
    }

    // MARK: sessions

    fun session(id: String): Session? = sessions.firstOrNull { it.id == id }
    fun sessions(on: String): List<Session> = (daySessions[on] ?: emptyList()).mapNotNull { session(it) }
    fun days(of: String): List<String> = DAYS.filter { daySessions[it]?.contains(of) == true }
    fun isOn(id: String, day: String): Boolean = daySessions[day]?.contains(id) == true
    fun toggle(id: String, on: String) {
        val cur = daySessions[on] ?: emptyList()
        daySessions = daySessions + (on to (if (isOn(id, on)) cur.filter { it != id } else cur + id))
    }

    fun newSession(name: String, fitness: Boolean = false): Session {
        val n = name.trim()
        val s = Session(name = n.ifEmpty { if (fitness) "My Workout" else "My Session" }, fitness = fitness)
        sessions = listOf(s) + sessions
        return s
    }
    fun deleteSession(id: String) {
        sessions = sessions.filter { it.id != id }
        daySessions = daySessions.mapValues { (_, v) -> v.filter { it != id } }
    }
    fun edit(id: String, change: (Session) -> Session) {
        val i = sessions.indexOfFirst { it.id == id }
        if (i < 0) return
        sessions = sessions.toMutableList().also { it[i] = change(it[i]) }
    }
    fun toggleDrill(drill: String, session: String) {
        edit(session) { s ->
            if (s.items.any { it.drill == drill }) s.copy(items = s.items.filter { it.drill != drill }) else s.copy(items = s.items + PlanItem(drill))
        }
    }
    /** The player's own copy of a premade session, once saved. */
    fun saved(pro: String): Session? = sessions.firstOrNull { it.pro == pro }
    /** Save a premade session to My sessions (once), at the training level: a copy they can re-dose and put on days. */
    fun save(p: ProSession): Session {
        saved(p.id)?.let { return it }
        val s = Session(name = p.title, items = p.items(trainingLevel), pro = p.id, level = trainingLevel)
        sessions = listOf(s) + sessions
        return s
    }
    /** Take a saved premade session back out of My sessions (and off the days it was on). */
    fun unsave(pro: String) { saved(pro)?.let { deleteSession(it.id) } }

    // MARK: training level (the stadium carousel)

    /** 0 Park, 1 Club, 2 Academy, 3 Pro, 4 World Class. */
    val trainingLevel: Int get() = pickedLevel ?: startLevel(answers.level)

    /** Set the level. Saved premade copies the player hasn't changed are rebuilt at it; returns how many moved. */
    fun setLevel(n: Int): Int {
        val old = trainingLevel
        pickedLevel = n
        var moved = 0
        val list = sessions.toMutableList()
        for (i in list.indices) {
            val s = list[i]
            val id = s.pro ?: continue
            val p = Library.shared.pro(id) ?: continue
            if (s.items != p.items(s.level ?: old)) continue
            list[i] = s.copy(items = p.items(n), level = n)
            moved++
        }
        sessions = list
        return moved
    }

    fun sessions(fitness: Boolean): List<Session> = sessions.filter { it.isFitness == fitness }

    // MARK: tracking (this week's dates)

    fun setsDone(day: String, drill: String): Int = log[dateKey(dateOf(day))]?.get(drill) ?: 0
    fun totalSets(day: String): Int = items(day).sumOf { it.sets }
    fun doneSets(day: String): Int = items(day).sumOf { min(it.sets, setsDone(day, it.drill)) }
    fun isDone(day: String): Boolean = items(day).isNotEmpty() && finished.contains(dateKey(dateOf(day)))
    fun progress(day: String): Double {
        val t = totalSets(day)
        return if (isDone(day)) 1.0 else if (t == 0) 0.0 else doneSets(day).toDouble() / t.toDouble()
    }

    /**
     * Tick sets on a drill. Ticking the last set finishes the day; un-ticking it takes that back.
     * `item` = the drill's dose as it is being run (a session run any day may not be on today's plan).
     */
    fun setDone(n: Int, day: String, drill: String, item: PlanItem? = null) {
        val k = dateKey(dateOf(day))
        val was = doneSets(day) >= totalSets(day)
        val it = item ?: items(day).firstOrNull { x -> x.drill == drill }
        if (it != null && it.sets > 0) {
            val old = log[k]?.get(drill) ?: 0
            val delta = (min(n, it.sets) - min(old, it.sets)).toDouble() * it.min.toDouble() / it.sets.toDouble()
            trained = trained + (k to max(0.0, (trained[k] ?: 0.0) + delta))
        }
        log = log + (k to ((log[k] ?: emptyMap()) + (drill to n)))
        if (doneSets(day) >= totalSets(day)) finished = finished + k else if (was) finished = finished - k
    }
    fun finish(day: String) { finished = finished + dateKey(dateOf(day)) }

    /** The session player (2026-10-28): a drill finished with its timer: the real time counts, and its sets tick. */
    fun logDrill(it: PlanItem, seconds: Double) {
        val k = dateKey()
        trained = trained + (k to ((trained[k] ?: 0.0) + max(0.0, seconds) / 60))
        log = log + (k to ((log[k] ?: emptyMap()).let { m -> m + (it.drill to max(m[it.drill] ?: 0, it.sets)) }))
        val day = todayKey()
        if (totalSets(day) > 0 && doneSets(day) >= totalSets(day)) finished = finished + k
    }

    fun state(day: String): DayState {
        if (items(day).isEmpty()) return DayState.rest
        if (isDone(day)) return DayState.done
        val i = DAYS.indexOf(day)
        val t = DAYS.indexOf(todayKey())
        if (i < t) return if (dateKey(dateOf(day)) < since) DayState.before else DayState.missed
        return if (i == t) DayState.today else DayState.upcoming
    }

    /** Training days done in a row, walking back from today. Rest days don't break it; today only counts once done. */
    val streak: Int
        get() {
            var d = LocalDate.now()
            var n = 0
            for (i in 0 until 400) {
                if (items(todayKey(d)).isNotEmpty()) {
                    if (finished.contains(dateKey(d))) n += 1 else if (i > 0) break
                }
                d = d.minusDays(1)
            }
            return n
        }

    /**
     * Sessions finished since Monday, and minutes trained since Monday (sessions have no days now, so these come
     * from what was actually run, not from a weekly plan).
     */
    val sessionsThisWeek: Int
        get() {
            val monday = dateOf("Mon").toApple()
            return completions.count { it.date >= monday }
        }
    val minutesThisWeek: Int get() = DAYS.sumOf { trained[dateKey(dateOf(it))] ?: 0.0 }.roundedInt()

    fun apply(t: Template) {
        val w = empty.toMutableMap()
        var c = 0
        for (d in t.days) {
            val list = mutableListOf<PlanItem>()
            for (x in 0 until t.perDay) {
                val id = t.drills[c % t.drills.size]
                c += 1
                if (list.none { it.drill == id }) list.add(PlanItem(id))
            }
            w[d] = list
        }
        week = w
        daySessions = emptyMap()
    }

    fun setWeek(days: List<WeekDay>) {
        val w = empty.toMutableMap()
        for (d in days) w[d.day] = d.drills.map { PlanItem(it.id) }
        week = w
        daySessions = emptyMap()
    }

    // MARK: moves

    val nextMove: Move get() = Library.shared.moves.firstOrNull { !learned.contains(it.id) } ?: Library.shared.moves[0]
    fun setLearned(id: String, on: Boolean) {
        if (on) { if (!learned.contains(id)) learned = learned + id } else learned = learned.filter { it != id }
    }

    fun resetOnboarding() {
        answers = Answers()
        onboarded = false
    }

    companion object {
        val shared: AppStore by lazy { AppStore() }

        private fun avatarFile(): File = File(SoccerLabApp.instance.filesDir, "avatar.jpg")
        private fun loadAvatar(): ImageBitmap? =
            avatarFile().takeIf { it.exists() }?.let { runCatching { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }.getOrNull() }

        val empty: Week get() = DAYS.associateWith { emptyList<PlanItem>() }
        /** A new install: juggling on its own on Saturday. */
        val starter: Week get() = empty + ("Sat" to listOf(PlanItem("juggling", sets = 3)))
        val starterSessions: List<Session>
            get() = listOf(
                Session(id = "s-quick-feet", name = "Quick Feet", items = listOf(PlanItem("toe-taps", sets = 3), PlanItem("cone-slalom", sets = 4))),
                Session(id = "s-weak-foot", name = "Weak Foot Day", items = listOf(PlanItem("foundations", sets = 2), PlanItem("figure-8", sets = 3), PlanItem("weak-foot-laces", sets = 3))),
                Session(id = "s-pass-go", name = "Pass & Go", items = listOf(PlanItem("wall-passes", sets = 3), PlanItem("speed-dribble", sets = 3))),
            )
        /** Ready-made Fitness sessions (no ball): runs in your cleats, core, and a mix. */
        val fitnessSessions: List<Session>
            get() = listOf(
                Session(id = "s-cleat-runs", name = "Cleat Runs", items = listOf(PlanItem("walking-knee-hug", sets = 1), PlanItem("strides", sets = 1), PlanItem("flying-20s", sets = 1), PlanItem("diagonals", sets = 1))),
                Session(id = "s-core-10", name = "Core 10", items = listOf(PlanItem("dead-bug", sets = 2), PlanItem("front-plank", sets = 3), PlanItem("side-plank", sets = 2), PlanItem("glute-bridge", sets = 2))),
                Session(id = "s-match-fit", name = "Match Fit", items = listOf(PlanItem("high-knee-runs", sets = 1), PlanItem("repeat-sprints", sets = 1), PlanItem("mountain-climbers", sets = 3), PlanItem("plank-shoulder-taps", sets = 2))),
            )

        /** Where a new player starts, from "What level do you play?" in onboarding. */
        fun startLevel(played: String?): Int =
            mapOf("Just for fun" to 0, "School team" to 1, "Club" to 1, "Academy" to 2, "College" to 2, "Semi-pro +" to 3)[played ?: ""] ?: 1
    }
}

// MARK: - the player card (FC-style six stats + overall)

data class PlayerCardStats(val stats: Map<String, Int>, val ovr: Int)
enum class Tier { bronze, silver, gold, max }

object CardMath {
    val base = mapOf("Just for fun" to 60.0, "School team" to 66.0, "Club" to 71.0, "Academy" to 76.0, "College" to 78.0, "Semi-pro +" to 82.0)
    val skillStat = mapOf(
        "Dribbling" to "DRI", "1v1s" to "DRI", "Passing" to "PAS", "Crossing" to "PAS", "Long balls" to "PAS", "Vision" to "PAS",
        "Shooting" to "SHO", "Finishing" to "SHO", "Free kicks" to "SHO", "Weak foot" to "SHO",
        "First touch" to "BC", "Ball control" to "BC", "Composure" to "BC",
        "Defending" to "DEF", "Tackling" to "DEF", "Positioning" to "DEF", "Heading" to "PHY", "Speed" to "PHY", "Stamina" to "PHY", "Strength" to "PHY",
    )
    private fun w(a: Double, b: Double, c: Double, d: Double, e: Double, f: Double): Map<String, Double> =
        mapOf("SHO" to a, "PAS" to b, "DRI" to c, "DEF" to d, "PHY" to e, "BC" to f)
    val weight: Map<String, Map<String, Double>> = mapOf(
        "ST" to w(3.0, 1.0, 2.0, 0.2, 1.5, 2.0), "LW" to w(2.0, 1.5, 3.0, 0.2, 1.2, 2.2), "RW" to w(2.0, 1.5, 3.0, 0.2, 1.2, 2.2),
        "CAM" to w(1.8, 2.5, 2.5, 0.3, 0.8, 2.5), "LM" to w(1.2, 2.2, 2.4, 0.8, 1.5, 2.0), "RM" to w(1.2, 2.2, 2.4, 0.8, 1.5, 2.0),
        "CM" to w(1.0, 3.0, 2.0, 1.0, 1.2, 2.5), "CDM" to w(0.5, 2.5, 1.0, 2.5, 1.8, 2.0),
        "LWB" to w(0.6, 2.0, 2.0, 2.0, 2.0, 1.5), "RWB" to w(0.6, 2.0, 2.0, 2.0, 2.0, 1.5), "LB" to w(0.4, 1.8, 1.5, 2.8, 2.0, 1.4), "RB" to w(0.4, 1.8, 1.5, 2.8, 2.0, 1.4),
        "CB" to w(0.2, 1.5, 0.6, 3.2, 2.5, 1.2), "GK" to w(0.1, 1.5, 0.3, 3.0, 2.0, 2.0),
    )
    val lean: Map<String, Map<String, Double>> = mapOf(
        "ST" to mapOf("SHO" to 4.0, "DEF" to -6.0), "LW" to mapOf("DRI" to 4.0, "DEF" to -5.0), "RW" to mapOf("DRI" to 4.0, "DEF" to -5.0),
        "CAM" to mapOf("PAS" to 3.0, "DRI" to 2.0, "DEF" to -5.0),
        "LM" to mapOf("DRI" to 2.0, "PAS" to 2.0), "RM" to mapOf("DRI" to 2.0, "PAS" to 2.0), "CM" to mapOf("PAS" to 3.0),
        "CDM" to mapOf("DEF" to 3.0, "PAS" to 2.0, "SHO" to -3.0),
        "LWB" to mapOf("PHY" to 3.0, "DEF" to 1.0, "SHO" to -3.0), "RWB" to mapOf("PHY" to 3.0, "DEF" to 1.0, "SHO" to -3.0),
        "LB" to mapOf("DEF" to 3.0, "PHY" to 2.0, "SHO" to -4.0), "RB" to mapOf("DEF" to 3.0, "PHY" to 2.0, "SHO" to -4.0),
        "CB" to mapOf("DEF" to 5.0, "PHY" to 3.0, "SHO" to -6.0, "DRI" to -4.0), "GK" to mapOf("DEF" to 4.0, "SHO" to -10.0, "DRI" to -8.0),
    )
    fun clamp(v: Double, lo: Double = 40.0, hi: Double = 99.0): Int = max(lo, min(hi, v.rounded())).toInt()

    fun stat(a: Answers, s: String, selfRating: Int? = null): Int {
        val b = base[a.level ?: ""] ?: 70.0
        var v = b + ((selfRating ?: a.selfRating[s] ?: 5).toDouble() - 5.5) * 2.8 + (lean[a.position]?.get(s) ?: 0.0)
        if (a.best.any { skillStat[it] == s }) v += 2
        return clamp(v)
    }
    fun overall(stats: Map<String, Int>, pos: String): Int {
        val wt = weight[pos] ?: weight["CM"]!!
        val tot = STATS.sumOf { wt[it]!! }
        return clamp(STATS.sumOf { stats[it]!!.toDouble() * wt[it]!! } / tot)
    }
    fun card(a: Answers): PlayerCardStats {
        val s = mutableMapOf<String, Int>()
        for (k in STATS) s[k] = stat(a, k)
        return PlayerCardStats(s, overall(s, a.position))
    }
    /** The 6-week target if they stick to the plan. */
    fun projection(a: Answers): PlayerCardStats {
        val now = card(a)
        val focus = a.fix.mapNotNull { skillStat[it] }.toSet()
        val effort = max(1, a.days.size).toDouble() * 2 + a.minutes.toDouble() / 20
        val s = mutableMapOf<String, Int>()
        for (k in STATS) s[k] = clamp(now.stats[k]!!.toDouble() + effort * (if (focus.contains(k)) 2.1 else 1.5) + 2)
        return PlayerCardStats(s, max(now.ovr + 1, overall(s, a.position)))
    }
    fun tier(ovr: Int): Tier = if (ovr >= 75) Tier.gold else if (ovr >= 65) Tier.silver else Tier.bronze
}

// MARK: - drill picks from the answers

data class Scored(val drill: Drill, val score: Double, val why: String, val feasible: Boolean) { val id: String get() = drill.id }
data class WeekDay(val day: String, val drills: List<Drill>, val minutes: Int) { val id: String get() = day }

object Recommend {
    val posCats: Map<String, Map<String, Double>> = mapOf(
        "ST" to mapOf("Shooting" to 3.0, "First touch" to 2.0, "Dribbling" to 1.5, "Ball mastery" to 1.0, "Awareness" to 1.0),
        "LW" to mapOf("Dribbling" to 3.0, "Shooting" to 2.0, "Ball mastery" to 1.5, "Fitness" to 1.0, "First touch" to 1.0),
        "RW" to mapOf("Dribbling" to 3.0, "Shooting" to 2.0, "Ball mastery" to 1.5, "Fitness" to 1.0, "First touch" to 1.0),
        "CAM" to mapOf("First touch" to 2.5, "Passing" to 2.0, "Awareness" to 2.0, "Dribbling" to 1.5, "Shooting" to 1.5),
        "LM" to mapOf("Dribbling" to 2.0, "Passing" to 2.0, "Fitness" to 1.5, "First touch" to 1.5, "Shooting" to 1.0),
        "RM" to mapOf("Dribbling" to 2.0, "Passing" to 2.0, "Fitness" to 1.5, "First touch" to 1.5, "Shooting" to 1.0),
        "CM" to mapOf("Passing" to 3.0, "Awareness" to 2.5, "First touch" to 2.0, "Ball mastery" to 1.0, "Fitness" to 1.0),
        "CDM" to mapOf("Passing" to 2.5, "Defending" to 2.5, "Awareness" to 2.0, "First touch" to 1.0, "Fitness" to 1.0),
        "LWB" to mapOf("Fitness" to 2.0, "Defending" to 2.0, "Dribbling" to 1.5, "Passing" to 1.5, "First touch" to 1.0),
        "RWB" to mapOf("Fitness" to 2.0, "Defending" to 2.0, "Dribbling" to 1.5, "Passing" to 1.5, "First touch" to 1.0),
        "LB" to mapOf("Defending" to 3.0, "Fitness" to 2.0, "Passing" to 1.5, "First touch" to 1.0),
        "RB" to mapOf("Defending" to 3.0, "Fitness" to 2.0, "Passing" to 1.5, "First touch" to 1.0),
        "CB" to mapOf("Defending" to 3.0, "Passing" to 1.5, "Awareness" to 1.5, "Fitness" to 1.0),
        "GK" to mapOf("Goalkeeping" to 4.0, "Fitness" to 1.5, "Passing" to 1.0),
    )
    val levelTarget = mapOf("Just for fun" to 1.5, "School team" to 2.0, "Club" to 3.0, "Academy" to 3.5, "College" to 4.0, "Semi-pro +" to 4.5)

    fun canDo(d: Drill, a: Answers): Boolean {
        val gear = a.gear.map { it.lowercase() }.toSet()
        val needGear = d.needs.filter { it !in listOf("Solo", "Partner", "Group") }
        if (!needGear.all { gear.contains(it.lowercase()) }) return false
        if (d.who == "Partner" && a.with == "Solo") return false
        if (d.who == "Group" && a.with != "Team") return false
        return true
    }

    fun score(d: Drill, a: Answers): Scored {
        var score = 0.0
        val reasons = mutableListOf<Pair<Double, String>>()
        for ((i, f) in a.fix.withIndex()) {
            if (!d.fixes.contains(f)) continue
            val v = (5 - i).toDouble()
            score += v
            reasons.add(v to trf("Fixes your %s", lower(tr(f))))
        }
        val fear = a.fear
        if (fear != null && d.fears?.contains(fear) == true) {
            score += 3
            reasons.add(3.0 to trf("For \"%s\"", lower(tr(fear))))
        }
        val pw = posCats[a.position]?.get(d.skill) ?: 0.0
        score += pw
        if (pw >= 2) reasons.add(pw to trf("Built for your position: %s", lower(a.positionName)))
        if (d.skill == "Goalkeeping" && a.position != "GK") score -= 8
        val target = levelTarget[a.level ?: ""] ?: 2.5
        val gap = abs(d.level.toDouble() - target)
        if (gap > 1) score -= gap - 1
        if (d.min > a.minutes) score -= 3
        val feasible = canDo(d, a)
        if (!feasible) score -= 6
        if (a.best.any { d.fixes.contains(it) } && !a.fix.any { d.fixes.contains(it) }) score -= 1
        val sorted = reasons.sortedByDescending { it.first }
        val why = sorted.firstOrNull()?.second ?: (if (d.level <= 2) "A solid base" else "Good for your level")
        return Scored(d, score, why, feasible)
    }

    fun top(a: Answers, n: Int = 8): List<Scored> =
        Library.shared.drills.map { score(it, a) }.sortedByDescending { it.score }.filter { it.feasible }.take(n)

    /** Their first week: training days filled to their minutes from the picks, rotating so no two days match. */
    fun week(a: Answers): List<WeekDay> {
        val pool = a.drills.filter { Library.shared.has(it) }.map { Library.shared.drill(it) }.toMutableList()
        for (s in top(a)) if (pool.none { it.id == s.drill.id }) pool.add(s.drill)
        if (pool.isEmpty()) pool.add(Library.shared.drills[0])
        var cursor = 0
        return DAYS.filter { a.days.contains(it) }.map { day ->
            val drills = mutableListOf<Drill>()
            var minutes = 0
            var tries = 0
            while (minutes.toDouble() < a.minutes.toDouble() * 0.85 && drills.size < 4 && tries < pool.size) {
                val d = pool[cursor % pool.size]
                cursor += 1
                tries += 1
                if (drills.any { it.id == d.id }) continue
                if (minutes + d.min > a.minutes + 4 && drills.isNotEmpty()) continue
                drills.add(d)
                minutes += d.min
            }
            WeekDay(day, drills, minutes)
        }
    }
}
