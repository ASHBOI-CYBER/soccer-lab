package com.skillerai.soccerlab.data

// The drill + move library, read from the asset library.json (the iOS app's own file, copied in at build time).
// Images (ImageCache / RemoteImages / covers) are not ported: no art exists, the screens draw their fallbacks.
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.skillerai.soccerlab.SoccerLabApp
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.tr
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** One piece of equipment: the 3D icon name (nil = words only) and its label ("5 cones"). */
@Serializable
data class GearPiece(val item: String? = null, val label: String)

/** The coach's board of a drill (drawn by ui/DrillBoard.kt). Metres, x right, z down the screen; yaw in radians. */
@Serializable
data class Board(
    val side: Boolean? = null,
    val props: List<Prop> = emptyList(),
    val players: List<Man> = emptyList(),
    val balls: List<List<Double>> = emptyList(),
    val paths: List<Path> = emptyList(),
) {
    @Serializable
    data class Prop(
        val k: String, val x: Double, val z: Double, val yaw: Double = 0.0, val rungs: Int? = null,
        /** A cone's colour when the drill calls colours ("red", "blue", "yellow", "green"); null = training orange. */
        val c: String? = null,
        /** A wall's width in metres (centred on x). */
        val w: Double? = null,
    )

    @Serializable
    data class Man(val kit: String, val x: Double, val z: Double, val yaw: Double = 0.0)

    @Serializable
    data class Path(val pts: List<List<Double>>, val ball: Boolean? = null, val both: Boolean? = null)
}

/** A drill is TEXT plus a drawn board (notes/21). */
@Serializable
data class Drill(
    val id: String,
    val name: String,
    val skill: String,
    val level: Int,
    val who: String,
    val min: Int,
    val space: String = "",
    val gear: List<String> = emptyList(),
    val kit: List<GearPiece> = emptyList(),
    val needs: List<String> = emptyList(),
    val setup: String = "",
    /** How to do it, 3-5 plain steps. */
    val how: List<String> = emptyList(),
    val reps: String = "",
    val points: List<String> = emptyList(),
    val progression: String? = null,
    val stats: List<String> = emptyList(),
    val fixes: List<String> = emptyList(),
    val fears: List<String>? = null,
    val tags: List<String>? = null,
    val sources: List<String>? = null,
    val video: Boolean? = null,
    val board: Board? = null,
) {
    val hasVideo: Boolean get() = video ?: false
    /** Ball work = Skills; no ball (runs, core, agility, stretches) = Fitness (2026-10-24). */
    val usesBall: Boolean get() = needs.contains("Ball")
    val levelName: String get() = Library.shared.levelNames.getOrNull(level) ?: ""
    val gearLine: String get() = if (gear.isEmpty()) "nothing" else gear.joinToString(", ") { it.lowercase() }
}

@Serializable
data class MoveStep(val text: String, val k: Int)

@Serializable
data class Move(
    val id: String,
    val name: String,
    val level: Int,
    val use: String,
    val famous: String? = null,
    val scene: String = "",
    val steps: List<MoveStep>,
    val dur: Double,
    val keyTimes: List<Double>,
) {
    /** Which step the loop is on at time t (-1 = still running in). */
    fun step(at: Double): Int {
        val tt = ((at % dur) + dur) % dur
        var s = -1
        for ((i, st) in steps.withIndex()) if (tt >= keyTimes[st.k] - 0.12) s = i
        return s
    }
}

@Serializable
data class Template(
    val id: String,
    val name: String,
    val sub: String,
    val days: List<String>,
    val tint: String = "",
    val perDay: Int,
    val drills: List<String>,
)

/** A training level: one ground on the Sessions tab's stadium carousel (notes/23). */
@Serializable
data class TrainingLevel(
    val id: String,
    val name: String,
    /** About how long a premade session runs at this level. */
    val minutes: Int,
    val line: String = "",
)

/** A real player's photo from Wikimedia Commons (free licence), credited with its licence. */
@Serializable
data class PlayerPhoto(
    val by: String = "",
    val license: String = "",
    val licenseURL: String? = null,
    val page: String = "",
    /** Where the face is (0-1 across, 0-1 down). */
    val focus: List<Double> = emptyList(),
) {
    val focusX: Double get() = focus.getOrNull(0) ?: 0.5
    val focusY: Double get() = focus.getOrNull(1) ?: 0.3
}

@Serializable
data class ProDrill(val id: String, val sets: Int? = null)

/** A premade session (notes/23): a real player's (photo, position) or a technique one (no player). */
@Serializable
data class ProSession(
    val id: String,
    /** The player's name, or the technique ("First Touch"). */
    val title: String,
    val player: String? = null,
    /** The name on small tiles ("DE BRUYNE"). */
    val short: String? = null,
    val position: String? = null,
    /** Onboarding position codes this session is built for; the first one is its main spot (players only). */
    val positions: List<String>? = null,
    val photo: PlayerPhoto? = null,
    /** A fitness session's one word ("Speed", "Engine"); null for skills sessions. */
    val quality: String? = null,
    /** "workout" / "hybrid" for the no-player sessions. */
    val kind: String? = null,
    val levels: List<List<ProDrill>> = emptyList(),
) {
    val isPlayer: Boolean get() = player != null
    fun items(level: Int): List<PlanItem> =
        (levels.getOrNull(level) ?: levels.lastOrNull() ?: emptyList()).map { PlanItem(it.id, sets = it.sets) }
    fun minutes(level: Int): Int = items(level).sumOf { it.min }
    /** Where the face is, for crops: (x, y) in 0..1. Kit scenes: the kit sits low. */
    val focus: Pair<Double, Double>
        get() = photo?.let { it.focusX to it.focusY } ?: (0.5 to (if (kind == null) 0.45 else 0.62))
}

@Serializable
data class Axis(val key: String, val label: String, val builds: String = "")

@Serializable
data class SamplePlayer(
    val name: String, val level: Int, val xp: Int, val xpMax: Int, val streak: Int, val position: String, val foot: String,
)

@Serializable
class Library(
    val categories: List<String> = emptyList(),
    val levelNames: List<String> = emptyList(),
    val drills: List<Drill>,
    val ladders: Map<String, List<String>> = emptyMap(),
    /** Cut drills -> their replacement (a saved plan keeps working). */
    val removed: Map<String, String> = emptyMap(),
    val moves: List<Move> = emptyList(),
    val moveLevels: Map<String, String> = emptyMap(),
    val templates: List<Template> = emptyList(),
    val axes: List<Axis> = emptyList(),
    val start: Map<String, Int> = emptyMap(),
    val now: Map<String, Int> = emptyMap(),
    val player: SamplePlayer? = null,
    val positions: Map<String, String> = emptyMap(),
    val skills: List<String> = emptyList(),
    /** The five training levels, Park -> World Class. */
    val levels: List<TrainingLevel> = emptyList(),
    /** Real-player sessions in shelf order, then the technique sessions. */
    val pros: List<ProSession> = emptyList(),
    val technique: List<ProSession> = emptyList(),
    /** Real-player FITNESS sessions (no ball). */
    val fitness: List<ProSession> = emptyList(),
    /** FITNESS workouts with no player. */
    val workouts: List<ProSession> = emptyList(),
    /** SOCCER + FITNESS: ball drills and runs, one after the other. */
    val hybrid: List<ProSession> = emptyList(),
) {
    @Transient private val byId: Map<String, Drill> = drills.associateBy { it.id }
    @Transient private val hay: Map<String, String> = drills.associate { d ->
        d.id to (listOf(d.name, d.skill, d.who, d.setup) + d.gear + d.how + d.points + (d.tags ?: emptyList()) + d.fixes)
            .joinToString(" ").lowercase()
    }

    fun pro(id: String): ProSession? =
        pros.firstOrNull { it.id == id } ?: technique.firstOrNull { it.id == id } ?: fitness.firstOrNull { it.id == id }
            ?: workouts.firstOrNull { it.id == id } ?: hybrid.firstOrNull { it.id == id }

    /** A premade FITNESS session (its saved copy lives under Fitness in My sessions). Soccer + fitness has the ball: Skills. */
    fun isFitness(pro: String): Boolean = fitness.any { it.id == pro } || workouts.any { it.id == pro }

    /** The Pro Session built for a position: its main spot first, then any that list it (Swift `pro(for:in:)`). */
    fun proFor(position: String, list: List<ProSession>? = null): ProSession? {
        val l = list ?: pros
        return l.firstOrNull { it.positions?.firstOrNull() == position } ?: l.firstOrNull { it.positions?.contains(position) == true }
    }

    /** The shelf: the player's own position first, then the rest (Swift `pros(for:)`). */
    fun prosFor(position: String): List<ProSession> = mineFirst(pros, position)
    /** Swift `fitness(for:)`. */
    fun fitnessFor(position: String): List<ProSession> = mineFirst(fitness, position)
    private fun mineFirst(list: List<ProSession>, position: String): List<ProSession> {
        val mine = proFor(position, list) ?: return list
        return listOf(mine) + list.filter { it.id != mine.id }
    }

    fun drill(id: String): Drill = byId[id] ?: removed[id]?.let { byId[it] } ?: drills[0]
    fun has(id: String): Boolean = byId[id] != null || removed[id]?.let { byId[it] } != null
    fun move(id: String): Move = moves.firstOrNull { it.id == id } ?: moves[0]

    fun ladder(category: String): List<Drill> = (ladders[category] ?: emptyList()).mapNotNull { byId[it] }

    /** The next rung up the drill's ladder. */
    fun next(after: Drill): Drill? {
        val l = ladder(after.skill)
        val i = l.indexOfFirst { it.id == after.id }
        return if (i >= 0 && i + 1 < l.size) l[i + 1] else null
    }

    /** Text search over name, skill, who, gear, steps, keys, tags and what it fixes. Every word must match somewhere. */
    fun search(q: String, list: List<Drill>? = null): List<Drill> {
        val words = q.lowercase().split(" ").filter { it.isNotEmpty() }
        val pool = list ?: drills
        if (words.isEmpty()) return pool
        return pool.filter { d ->
            val h = hay[d.id] ?: d.name.lowercase()
            words.all { h.contains(it) }
        }
    }

    companion object {
        /** The library in the app's language. Compose state: screens redraw when `reload()` swaps it. */
        var shared: Library by mutableStateOf(make())
            private set

        init {
            // a language was picked in the app (Lang.use): the library again, in that language
            Lang.onChange.add { reload() }
        }

        fun reload() { shared = make() }

        private fun make(): Library {
            val text = SoccerLabApp.instance.assets.open("library.json").bufferedReader().use { it.readText() }
            var root = Prefs.json.parseToJsonElement(text).jsonObject
            if (!Lang.isEnglish) root = translated(root)
            return Prefs.json.decodeFromJsonElement(serializer(), root)
        }

        /**
         * The library's words in the app's language: every text a player reads is looked up in the catalog before
         * decoding. Ids and the words the app matches on (skill, gear, fixes, tags, needs) stay English; screens
         * translate those as they show them.
         */
        private fun translated(root: JsonObject): JsonObject {
            val m = root.toMutableMap()
            fun str(e: JsonElement): JsonElement = if (e is JsonPrimitive && e.isString) JsonPrimitive(tr(e.content)) else e
            fun each(key: String, fields: List<String>, also: ((MutableMap<String, JsonElement>) -> Unit)? = null) {
                val list = m[key] as? JsonArray ?: return
                m[key] = JsonArray(list.map { item ->
                    val o = (item as? JsonObject)?.toMutableMap() ?: return@map item
                    for (f in fields) {
                        val v = o[f]
                        if (v is JsonPrimitive && v.isString) o[f] = str(v)
                        else if (v is JsonArray) o[f] = JsonArray(v.map { str(it) })
                    }
                    also?.invoke(o)
                    JsonObject(o)
                })
            }
            fun sub(o: MutableMap<String, JsonElement>, key: String, field: String) {
                val list = o[key] as? JsonArray ?: return
                o[key] = JsonArray(list.map { e ->
                    val k = (e as? JsonObject)?.toMutableMap() ?: return@map e
                    k[field]?.let { k[field] = str(it) }
                    JsonObject(k)
                })
            }
            each("drills", listOf("name", "setup", "space", "how", "points", "progression", "reps")) { sub(it, "kit", "label") }
            each("levels", listOf("name", "line"))
            each("axes", listOf("label", "builds"))
            each("templates", listOf("name", "sub"))
            for (k in listOf("pros", "technique", "fitness", "workouts", "hybrid")) each(k, listOf("title", "position", "quality"))
            each("moves", listOf("name", "use")) { sub(it, "steps", "text") }
            (m["levelNames"] as? JsonArray)?.let { a -> m["levelNames"] = JsonArray(a.map { str(it) }) }
            (m["positions"] as? JsonObject)?.let { p -> m["positions"] = JsonObject(p.mapValues { str(it.value) }) }
            return JsonObject(m)
        }
    }
}

// MARK: - days

val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
val FULL_DAY = mapOf("Mon" to "MONDAY", "Tue" to "TUESDAY", "Wed" to "WEDNESDAY", "Thu" to "THURSDAY", "Fri" to "FRIDAY", "Sat" to "SATURDAY", "Sun" to "SUNDAY")

/** "Mon".."Sun" for a date (today by default). */
fun todayKey(date: LocalDate = LocalDate.now()): String = DAYS[date.dayOfWeek.value - 1]

/** The date of a weekday in this Mon-Sun week. */
fun dateOf(day: String, now: LocalDate = LocalDate.now()): LocalDate {
    val today = now.dayOfWeek.value - 1   // Mon = 0
    val i = DAYS.indexOf(day).let { if (it < 0) 0 else it }
    return now.plusDays((i - today).toLong())
}

/** "OCT 23" */
fun shortDate(day: String): String {
    val d = dateOf(day)
    return "${DateTimeFormatter.ofPattern("MMM", Lang.locale).format(d).uppercase(Lang.locale)} ${d.dayOfMonth}"
}

fun dayNumber(day: String): Int = dateOf(day).dayOfMonth

/** "OCT 19 - 25", or "SEP 28 - OCT 4" across a month. */
fun weekRange(): String {
    val a = shortDate("Mon")
    val b = shortDate("Sun")
    return if (a.take(3) == b.take(3)) "$a–${dayNumber("Sun")}" else "$a – $b"
}
