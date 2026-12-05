package com.skillerai.soccerlab.data

// SOCCER LAB data for the Training, Film and Nutrition tabs (2026-11-12). Everything here stays on the phone, in
// Prefs as one small JSON blob per area: no server, no AI service. The "coach" is a set of plain rules:
//   TRAINING  today's session = a warm-up + ball work everyone does + drills for the position picked in onboarding.
//   FILM      the player tags what went wrong in a clip; each mistake maps to drills, which join the Fix List.
//   NUTRITION daily fuel targets from the player's own numbers, and a log of what they ate and drank.
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.skillerai.soccerlab.SoccerLabApp
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import kotlinx.serialization.Serializable
import java.io.File
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

// MARK: - training plan rules

object LabPlan {
    /** Ball work every player does, whatever their position. */
    val core = listOf("toe-taps", "foundations", "sole-rolls", "inside-outside", "juggling", "figure-8")
    val warmups = listOf("walking-knee-hug", "hamstring-sweep", "high-knee-runs")

    /** Position code from onboarding -> the group whose drills fill the rest of the session. */
    fun group(position: String): String = when (position) {
        "GK" -> "Goalkeeper"
        "CB", "LB", "RB", "LWB", "RWB" -> "Defender"
        "CDM", "CM", "LM", "RM" -> "Midfielder"
        else -> "Attacker"
    }

    fun focus(group: String): List<String> = when (group) {
        "Goalkeeper" -> listOf("gk-set-and-catch", "gk-low-dive", "gk-angle-shuffle", "gk-throw-target", "wall-passes", "side-plank", "glute-bridge")
        "Defender" -> listOf("jockey-shuffle", "recovery-run", "press-and-recover", "long-pass-target", "wall-passes", "repeat-sprints", "front-plank")
        "Midfielder" -> listOf("wall-passes", "scan-and-turn", "one-touch-wall", "long-pass-target", "press-and-recover", "wall-first-touch", "figure-8", "diagonals")
        else -> listOf("laces-strike", "touch-and-finish", "check-and-go", "stop-and-go", "shield-and-turn", "cone-slalom", "speed-dribble", "wall-first-touch")
    }

    /**
     * Recovery days (2026-11-18, Fasih: "5 days a week, so two days should show recovery day"): the weekdays a player
     * who trains `days` days a week rests, spread out so no two hard days pile up.
     */
    fun restDays(training: Int): Set<String> = when {
        training <= 2 -> setOf("Mon", "Wed", "Thu", "Fri", "Sun")   // trains Tue and Sat
        training == 3 -> setOf("Tue", "Thu", "Sat", "Sun")          // trains Mon, Wed, Fri
        training == 4 -> setOf("Wed", "Fri", "Sun")                 // trains Mon, Tue, Thu, Sat
        training == 5 -> setOf("Wed", "Sun")
        training == 6 -> setOf("Sun")
        else -> emptySet()
    }
    fun isRest(day: String, training: Int): Boolean = restDays(training).contains(day)

    // MARK: recovery days, all at home (2026-12-03)

    /**
     * Stretches and mobility for a recovery day: no ball, no kit, no pitch (library.json: needs and gear empty, a mat,
     * a wall or 10 m of space).
     */
    val recoveryStretches = listOf("walking-knee-hug", "hamstring-sweep", "hip-flexor-stretch", "leg-swings", "lunge-and-twist",
        "open-the-gate", "quad-stretch", "calf-stretch", "butterfly-stretch")
    /** Gentle core work on a mat, for the same days. */
    val recoveryCore = listOf("glute-bridge", "bird-dog", "dead-bug", "seated-twists", "bridge-march")

    /**
     * A recovery day's light routine: three stretches and two gentle core drills, picked by the date, so it stays the
     * same all day and changes from one recovery day to the next.
     */
    fun recovery(date: LocalDate = LocalDate.now()): List<Drill> {
        val s = seed(date)
        val ids = shuffled(recoveryStretches, s).take(3) + shuffled(recoveryCore, s + 17).take(2)
        return drills(ids)
    }

    /** Easy things to do at home on a recovery day (SF Symbol name, text). Four a day, picked by the date. */
    val recoveryTipPool: List<Pair<String, String>> = listOf(
        "figure.walk" to "Go for an easy 20-minute walk",
        "wind" to "Slow breathing for 5 minutes: in for 4, out for 6",
        "hand.raised.fill" to "Rub your calves and thighs with your hands for 5 minutes",
        "arrow.up.to.line" to "Lie with your legs up the wall for 5 to 10 minutes",
        "bed.double.fill" to "Sleep 8 to 10 hours tonight",
        "drop.fill" to "Drink water through the day, 6 to 8 glasses",
        "fork.knife" to "Eat a proper meal with protein and carbs",
        "shower.fill" to "Take a warm shower or bath to loosen up",
        "iphone.slash" to "Screens off 30 minutes before bed",
    )
    fun recoveryTips(date: LocalDate = LocalDate.now()): List<Pair<String, String>> =
        shuffled(recoveryTipPool, seed(date) + 5).take(4)

    // MARK: my match day (2026-12-03). The player's own weekly match, picked on the Training tab (Answers.matchDay).
    // Not the Matchday tab, which is about watching pro matches.

    /** What a weekday is for this player. */
    enum class DayKind {
        /** a normal session */
        training,
        /** the day before the match: a short, light session */
        sharpen,
        /** match day: warm-up, getting ready, cool-down */
        match,
        /** the day after the match: a recovery day at home */
        afterMatch,
        /** a recovery day from restDays(training:) */
        rest,
    }

    /** The player's match weekday ("Sat"), or null for no match. */
    fun matchDay(a: Answers): String? = a.matchDay?.takeIf { DAYS.contains(it) }

    /** The weekday `by` days after `day` ("Sun" + 1 = "Mon"). */
    fun shift(day: String, by: Int): String {
        val i = DAYS.indexOf(day)
        if (i < 0) return day
        return DAYS[((i + by) % 7 + 7) % 7]
    }

    /**
     * The match comes first: match day beats a rest day, the day after a match is always a recovery day, and the day
     * before is a light session (unless it is already a rest day, which is fine before a match).
     */
    fun kind(day: String, a: Answers): DayKind {
        val rest = isRest(day, a.trainingDaysPerWeek)
        val m = matchDay(a)
        if (m != null) {
            if (day == m) return DayKind.match
            if (day == shift(m, 1)) return DayKind.afterMatch
            if (day == shift(m, -1) && !rest) return DayKind.sharpen
        }
        return if (rest) DayKind.rest else DayKind.training
    }

    /** Dynamic warm-up before kick-off, then a few easy touches on the ball. */
    val matchWarmupIds = listOf("walking-knee-hug", "leg-swings", "open-the-gate", "high-knee-runs", "toe-taps", "sole-rolls")
    fun matchWarmup(): List<Drill> = drills(matchWarmupIds)

    /** Cool-down after the match: four stretches from the recovery pool, picked by the date. */
    fun coolDown(date: LocalDate = LocalDate.now()): List<Drill> =
        drills(shuffled(recoveryStretches, seed(date) + 31).take(4))

    /** The day before a match: four drills, short and sharp, no hard fitness. */
    fun sharp(position: String, date: LocalDate = LocalDate.now()): List<Drill> {
        val day = date.dayOfYear
        val lib = Library.shared
        val light = focus(group(position)).filter { id ->
            if (!lib.has(id)) return@filter false
            val d = lib.drill(id)
            !listOf("Runs", "Fitness", "Core").contains(d.skill) && d.level <= 2
        }
        val ids = mutableListOf(listOf("leg-swings", "open-the-gate", "walking-knee-hug")[day % 3])
        ids += pick(core, 1, day)
        ids += pick(if (light.isEmpty()) core else light, 2, day)
        return drills(ids)
    }

    /** The drills a day's session is: the light one before a match, the full one on other days. */
    fun session(a: Answers, date: LocalDate = LocalDate.now()): List<Drill> =
        if (kind(todayKey(date), a) == DayKind.sharpen) sharp(a.position, date) else today(a.position, date)

    /** The day's name, for the Training and Home cards and the reminders. */
    fun dayTitle(a: Answers, date: LocalDate = LocalDate.now()): String =
        if (kind(todayKey(date), a) == DayKind.sharpen) "Light Session" else title(a.position, date)

    /** What finishing the day means (the full-session bonus): match day = the warm-up and cool-down. */
    fun planned(a: Answers, date: LocalDate = LocalDate.now()): List<Drill> =
        if (kind(todayKey(date), a) == DayKind.match) unique(matchWarmup() + coolDown(date)) else session(a, date)

    // helpers

    private fun drills(ids: List<String>): List<Drill> {
        val seen = mutableSetOf<String>()
        return ids.filter { Library.shared.has(it) && seen.add(it) }.map { Library.shared.drill(it) }
    }
    private fun unique(list: List<Drill>): List<Drill> {
        val seen = mutableSetOf<String>()
        return list.filter { seen.add(it.id) }
    }
    /** A number for a calendar day: the same all day, different every day. */
    private fun seed(date: LocalDate): Int = date.year * 372 + date.monthValue * 31 + date.dayOfMonth
    /**
     * The list in an order fixed by `seed` (Fisher-Yates driven by splitmix64), so a day's picks don't change on
     * reopening but the next day's are different.
     */
    private fun <T> shuffled(list: List<T>, seed: Int): List<T> {
        val out = list.toMutableList()
        if (out.size <= 1) return out
        var s = seed.toLong().toULong()
        for (i in out.size - 1 downTo 1) {
            s += 0x9E3779B97F4A7C15uL
            var z = s
            z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
            z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
            z = z xor (z shr 31)
            val j = (z % (i + 1).toULong()).toInt()
            val t = out[i]; out[i] = out[j]; out[j] = t
        }
        return out
    }

    /** Today's six drills. The day of the year turns the lists, so tomorrow is different and the week covers them all. */
    fun today(position: String, date: LocalDate = LocalDate.now()): List<Drill> {
        val day = date.dayOfYear
        val lib = Library.shared
        val ids = mutableListOf(warmups[day % warmups.size])
        ids += pick(core, 2, day)
        ids += pick(focus(group(position)), 3, day)
        val seen = mutableSetOf<String>()
        return ids.filter { lib.has(it) && seen.add(it) }.map { lib.drill(it) }
    }

    /**
     * What the day's session is about, as a name ("Passing & First Touch"): the two skills its position drills
     * train most (2026-11-19, Fasih: show each day's agenda, not just "Midfielder session").
     */
    fun title(position: String, date: LocalDate = LocalDate.now()): String {
        val drills = today(position, date)
        val nice = mapOf("First touch" to "First Touch", "Ball mastery" to "Ball Mastery", "Core" to "Core Strength", "Runs" to "Speed",
            "Stretching" to "Mobility")
        val count = mutableMapOf<String, Int>()
        val order = mutableListOf<String>()
        for (d in drills.takeLast(3)) {
            if (d.skill == "Stretching") continue
            if (count[d.skill] == null) order.add(d.skill)
            count[d.skill] = (count[d.skill] ?: 0) + 1
        }
        val top = order.sortedByDescending { count[it] ?: 0 }.take(2).map { nice[it] ?: it }
        return when (top.size) {
            2 -> "${tr(top[0])} & ${tr(top[1])}"
            1 -> if (top[0] == "Ball Mastery") tr("Ball Mastery") else "${tr(top[0])} & ${tr("Ball Mastery")}"
            else -> trf("%s Session", tr(group(position)))
        }
    }

    private fun pick(list: List<String>, n: Int, from: Int): List<String> {
        if (list.isEmpty()) return emptyList()
        return (0 until min(n, list.size)).map { list[(from + it) % list.size] }
    }
}

// MARK: - film: mistakes and the drills that fix them

data class FilmMistake(
    val id: String,
    val label: String,
    val area: String,
    /** Drill ids from the library that work on this. */
    val drills: List<String>,
    /** Only shown to goalkeepers. */
    val keeper: Boolean = false,
)

object FilmRules {
    val all: List<FilmMistake> = listOf(
        FilmMistake(id = "pass-soft", label = "Pass too soft or short", area = "Passing", drills = listOf("wall-passes", "weak-foot-laces")),
        FilmMistake(id = "pass-wide", label = "Pass off target", area = "Passing", drills = listOf("wall-passes", "long-pass-target")),
        FilmMistake(id = "pass-slow", label = "Held the ball too long", area = "Passing", drills = listOf("scan-and-turn", "wall-first-touch")),
        FilmMistake(id = "touch-heavy", label = "Heavy first touch", area = "First touch", drills = listOf("wall-first-touch", "juggling")),
        FilmMistake(id = "touch-blind", label = "Didn't look before receiving", area = "First touch", drills = listOf("scan-and-turn")),
        FilmMistake(id = "dribble-lost", label = "Lost the ball dribbling", area = "Dribbling", drills = listOf("cone-slalom", "foundations")),
        FilmMistake(id = "dribble-pace", label = "No change of pace", area = "Dribbling", drills = listOf("stop-and-go", "speed-dribble")),
        FilmMistake(id = "weak-foot", label = "Avoided my weak foot", area = "Dribbling", drills = listOf("weak-foot-laces", "inside-outside")),
        FilmMistake(id = "shot-wide", label = "Shot off target", area = "Shooting", drills = listOf("laces-strike")),
        FilmMistake(id = "shot-rushed", label = "Rushed the finish", area = "Shooting", drills = listOf("touch-and-finish")),
        FilmMistake(id = "shot-weak", label = "Shot had no power", area = "Shooting", drills = listOf("laces-strike", "glute-bridge")),
        FilmMistake(id = "def-beaten", label = "Beaten one on one", area = "Defending", drills = listOf("jockey-shuffle")),
        FilmMistake(id = "def-dived", label = "Dived into the tackle", area = "Defending", drills = listOf("jockey-shuffle", "recovery-run")),
        FilmMistake(id = "def-recover", label = "Slow to get back", area = "Defending", drills = listOf("recovery-run", "repeat-sprints")),
        FilmMistake(id = "fit-tired", label = "Tired late in the game", area = "Fitness", drills = listOf("diagonals", "repeat-sprints")),
        FilmMistake(id = "fit-sprint", label = "Lost the sprint", area = "Fitness", drills = listOf("flying-20s", "strides")),
        FilmMistake(id = "gk-dive", label = "Dive was late or short", area = "Goalkeeping", drills = listOf("gk-low-dive", "glute-bridge"), keeper = true),
        FilmMistake(id = "gk-catch", label = "Dropped or spilled the ball", area = "Goalkeeping", drills = listOf("gk-set-and-catch"), keeper = true),
        FilmMistake(id = "gk-position", label = "Out of position for the shot", area = "Goalkeeping", drills = listOf("gk-angle-shuffle", "gk-set-and-catch"), keeper = true),
        FilmMistake(id = "pass-touches", label = "Too many touches before passing", area = "Passing", drills = listOf("one-touch-wall", "wall-passes")),
        FilmMistake(id = "switch-short", label = "Long pass fell short", area = "Passing", drills = listOf("long-pass-target", "weak-foot-laces")),
        FilmMistake(id = "move-static", label = "Standing still off the ball", area = "Movement", drills = listOf("check-and-go", "strides")),
        FilmMistake(id = "move-timing", label = "Run was mistimed", area = "Movement", drills = listOf("check-and-go", "flying-20s")),
        FilmMistake(id = "hold-lost", label = "Lost it with a defender behind me", area = "Movement", drills = listOf("shield-and-turn", "front-plank")),
        FilmMistake(id = "press-late", label = "Late to close down", area = "Defending", drills = listOf("press-and-recover", "repeat-sprints")),
        FilmMistake(id = "track-lost", label = "Lost the player I was marking", area = "Defending", drills = listOf("recovery-run", "jockey-shuffle")),
        FilmMistake(id = "build-panic", label = "Gave it away under pressure", area = "Passing", drills = listOf("wall-first-touch", "scan-and-turn")),
        FilmMistake(id = "clear-weak", label = "Clearance didn't clear the danger", area = "Defending", drills = listOf("long-pass-target", "laces-strike")),
        FilmMistake(id = "gk-set", label = "Not set when the shot came", area = "Goalkeeping", drills = listOf("gk-set-and-catch", "gk-angle-shuffle"), keeper = true),
        FilmMistake(id = "gk-dist", label = "Throw or kick didn't find a teammate", area = "Goalkeeping", drills = listOf("gk-throw-target", "long-pass-target"), keeper = true),
        FilmMistake(id = "gk-feet", label = "Shaky with the ball at my feet", area = "Goalkeeping", drills = listOf("wall-passes", "wall-first-touch"), keeper = true),
    )

    /** What this player is offered: keepers see keeper mistakes first; everyone else never sees them. */
    fun list(position: String): List<FilmMistake> =
        if (position == "GK") all.filter { it.keeper } + all.filter { !it.keeper } else all.filter { !it.keeper }
    fun areas(position: String): List<String> {
        val out = mutableListOf<String>()
        for (m in list(position)) if (!out.contains(m.area)) out.add(m.area)
        return out
    }
    fun find(id: String): FilmMistake? = all.firstOrNull { it.id == id }
    /** The drills for a set of mistakes, each once, in order. */
    fun drills(mistakes: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (id in mistakes) for (d in find(id)?.drills ?: emptyList()) if (!out.contains(d) && Library.shared.has(d)) out.add(d)
        return out
    }
}

/** One yes/no question about the clip. The answer that means "this went wrong" (`problemIs`) points at a mistake. */
data class FilmQuestion(
    val id: String,
    val text: String,
    /** true = answering Yes is the problem; false = answering No is. */
    val problemIs: Boolean,
    val mistake: String,
)

/**
 * A part of the game the clip shows. Each has a pool of questions; a review asks a few of them, picked fresh each
 * time, so two reviews of the same kind of clip don't read the same.
 */
data class FilmMoment(val id: String, val title: String, /** SF Symbol name; see labIcon() in ui/LabUI.kt */ val icon: String, val pool: List<FilmQuestion>)

/**
 * The guided review (2026-11-12): the app asks, the player answers yes or no, and the app says what to work on and
 * which drills to do. Plain rules, no AI: each answer maps to one entry in FilmRules.all. What is asked depends on
 * the position picked in onboarding (LabPlan.group): a striker is asked about finishing and runs, a centre back
 * about duels and playing out, a keeper about saves, angles and distribution.
 */
object FilmGuide {
    /** How many questions a review asks for each part of the game picked. */
    const val perMoment = 4

    // shared by every outfield player
    private val receive = FilmMoment(id = "receive", title = "Receiving the ball", icon = "arrow.down.to.line", pool = listOf(
        FilmQuestion("r1", "Did the ball bounce away from you when it arrived?", true, "touch-heavy"),
        FilmQuestion("r2", "Did you look around before the ball reached you?", false, "touch-blind"),
        FilmQuestion("r3", "Did your first touch take you away from the nearest defender?", false, "touch-heavy"),
        FilmQuestion("r4", "Did you have to chase your own first touch?", true, "touch-heavy"),
        FilmQuestion("r5", "Did you know where your next pass was before you got the ball?", false, "touch-blind"),
        FilmQuestion("r6", "Did you receive it standing flat, facing your own goal?", true, "touch-blind"),
    ))
    private val pass = FilmMoment(id = "pass", title = "Passing", icon = "arrow.up.right", pool = listOf(
        FilmQuestion("p1", "Did your pass stop short or get cut out?", true, "pass-soft"),
        FilmQuestion("p2", "Did your pass go to your teammate's feet or into their run?", false, "pass-wide"),
        FilmQuestion("p3", "Did you keep the ball while a teammate was free?", true, "pass-slow"),
        FilmQuestion("p4", "Did your teammate have to stretch or stop to reach your pass?", true, "pass-wide"),
        FilmQuestion("p5", "Did you take more touches than you needed before passing?", true, "pass-touches"),
        FilmQuestion("p6", "Could you have played it first time?", true, "pass-touches"),
        FilmQuestion("p7", "Did you use your weaker foot when the pass was on that side?", false, "weak-foot"),
    ))
    private val dribble = FilmMoment(id = "dribble", title = "Dribbling and taking players on", icon = "figure.run", pool = listOf(
        FilmQuestion("d1", "Did a defender take the ball off you?", true, "dribble-lost"),
        FilmQuestion("d2", "Did you change speed to get away from them?", false, "dribble-pace"),
        FilmQuestion("d3", "Did you turn away from your weaker foot when it was the better side?", true, "weak-foot"),
        FilmQuestion("d4", "Was the ball more than a step away from you when the defender arrived?", true, "dribble-lost"),
        FilmQuestion("d5", "Did you have your head down the whole time you ran with it?", true, "touch-blind"),
        FilmQuestion("d6", "Did you slow down, then burst past?", false, "dribble-pace"),
    ))
    private val fitness = FilmMoment(id = "fitness", title = "Late in the game", icon = "timer", pool = listOf(
        FilmQuestion("t1", "Were you slower at the end than at the start?", true, "fit-tired"),
        FilmQuestion("t2", "Did an opponent beat you to a ball you both ran for?", true, "fit-sprint"),
        FilmQuestion("t3", "Did you walk when your team needed you to run?", true, "fit-tired"),
        FilmQuestion("t4", "Could you still sprint flat out in the last ten minutes?", false, "fit-tired"),
        FilmQuestion("t5", "Were you first to the loose balls near you?", false, "fit-sprint"),
    ))

    // attackers
    private val finish = FilmMoment(id = "finish", title = "Finishing", icon = "scope", pool = listOf(
        FilmQuestion("s1", "Was your shot on target?", false, "shot-wide"),
        FilmQuestion("s2", "Did you shoot before you were balanced?", true, "shot-rushed"),
        FilmQuestion("s3", "Did the shot have enough power to trouble the keeper?", false, "shot-weak"),
        FilmQuestion("s4", "Did you pick a corner before you hit it?", false, "shot-wide"),
        FilmQuestion("s5", "Did your touch before the shot set it up well?", false, "shot-rushed"),
        FilmQuestion("s6", "Did the shot fly over the bar?", true, "shot-wide"),
        FilmQuestion("s7", "Did you avoid shooting with your weaker foot?", true, "weak-foot"),
    ))
    private val movement = FilmMoment(id = "movement", title = "Runs off the ball", icon = "arrow.triangle.turn.up.right.diamond.fill", pool = listOf(
        FilmQuestion("m1", "Were you standing still when your teammate looked up?", true, "move-static"),
        FilmQuestion("m2", "Did you make a run that gave the passer an option?", false, "move-static"),
        FilmQuestion("m3", "Did you start your run too early and get caught offside or marked?", true, "move-timing"),
        FilmQuestion("m4", "Did you move one way first to lose your marker, then go the other?", false, "move-timing"),
        FilmQuestion("m5", "Were you hiding behind a defender where the ball couldn't reach you?", true, "move-static"),
        FilmQuestion("m6", "Did you arrive in the box as the ball did?", false, "move-timing"),
    ))
    private val holdUp = FilmMoment(id = "holdup", title = "Holding the ball up", icon = "shield.lefthalf.filled", pool = listOf(
        FilmQuestion("h1", "Did the defender win the ball from behind you?", true, "hold-lost"),
        FilmQuestion("h2", "Did you get your body between the defender and the ball?", false, "hold-lost"),
        FilmQuestion("h3", "Were you knocked off the ball easily?", true, "hold-lost"),
        FilmQuestion("h4", "Did you keep it long enough for a teammate to arrive?", false, "hold-lost"),
    ))

    // midfielders
    private val pressure = FilmMoment(id = "pressure", title = "On the ball under pressure", icon = "person.2.wave.2.fill", pool = listOf(
        FilmQuestion("u1", "Did you look over your shoulder before you received it?", false, "touch-blind"),
        FilmQuestion("u2", "Did you get caught on the ball?", true, "pass-slow"),
        FilmQuestion("u3", "Did you turn into a defender you hadn't seen?", true, "touch-blind"),
        FilmQuestion("u4", "Did you play out of the pressure with one or two touches?", false, "pass-touches"),
        FilmQuestion("u5", "Did you receive on your back foot, half turned?", false, "touch-heavy"),
        FilmQuestion("u6", "Did you just kick it away because you were closed down?", true, "build-panic"),
    ))
    private val switchPlay = FilmMoment(id = "switch", title = "Long passes and switches", icon = "arrow.left.arrow.right", pool = listOf(
        FilmQuestion("w1", "Did your long pass reach your teammate?", false, "switch-short"),
        FilmQuestion("w2", "Did your long pass fall short or get intercepted?", true, "switch-short"),
        FilmQuestion("w3", "Did you see the free player on the far side?", false, "touch-blind"),
        FilmQuestion("w4", "Did the pass get off the ground when it needed to?", false, "switch-short"),
        FilmQuestion("w5", "Did it take you several touches to set up the long pass?", true, "pass-touches"),
    ))
    private val press = FilmMoment(id = "press", title = "Pressing and winning it back", icon = "bolt.horizontal.fill", pool = listOf(
        FilmQuestion("q1", "Did you close the player down as the ball travelled to them?", false, "press-late"),
        FilmQuestion("q2", "Did they have time to look up and pick a pass?", true, "press-late"),
        FilmQuestion("q3", "Did you sprint in, then slow down before you got there?", false, "def-dived"),
        FilmQuestion("q4", "Did you react straight away when your team lost the ball?", false, "def-recover"),
        FilmQuestion("q5", "Did they play around you easily?", true, "press-late"),
    ))

    // defenders
    private val duel = FilmMoment(id = "duel", title = "One on one defending", icon = "shield.fill", pool = listOf(
        FilmQuestion("f1", "Did the attacker get past you?", true, "def-beaten"),
        FilmQuestion("f2", "Did you lunge in and miss the ball?", true, "def-dived"),
        FilmQuestion("f3", "Were you side-on, not square, as they came at you?", false, "def-beaten"),
        FilmQuestion("f4", "Did you show them away from goal?", false, "def-beaten"),
        FilmQuestion("f5", "Did you go to ground when you could have stayed on your feet?", true, "def-dived"),
        FilmQuestion("f6", "Were you close enough to touch them when they received it?", false, "press-late"),
        FilmQuestion("f7", "Did they turn you with one change of direction?", true, "def-beaten"),
    ))
    private val track = FilmMoment(id = "track", title = "Tracking runners and getting back", icon = "figure.run.circle.fill", pool = listOf(
        FilmQuestion("g1", "Did you get back behind the ball quickly after your team lost it?", false, "def-recover"),
        FilmQuestion("g2", "Did the player you were marking get free behind you?", true, "track-lost"),
        FilmQuestion("g3", "Were you watching only the ball when your runner went?", true, "track-lost"),
        FilmQuestion("g4", "Did you lose a foot race to the attacker?", true, "fit-sprint"),
        FilmQuestion("g5", "Could you see both the ball and your player?", false, "track-lost"),
        FilmQuestion("g6", "Did you jog back when you needed to sprint?", true, "def-recover"),
    ))
    private val buildOut = FilmMoment(id = "buildout", title = "Playing out from the back", icon = "arrow.up.forward.circle.fill", pool = listOf(
        FilmQuestion("b1", "Did you kick it long because you were closed down?", true, "build-panic"),
        FilmQuestion("b2", "Did your first touch give you room to pass?", false, "touch-heavy"),
        FilmQuestion("b3", "Did you pass to a teammate who was already marked?", true, "touch-blind"),
        FilmQuestion("b4", "Did your pass reach the midfielder's feet?", false, "pass-soft"),
        FilmQuestion("b5", "Did you look for a pass before the ball came to you?", false, "touch-blind"),
        FilmQuestion("b6", "Did you lose the ball in your own third?", true, "build-panic"),
    ))
    private val clear = FilmMoment(id = "clear", title = "Clearing danger", icon = "arrow.up.to.line", pool = listOf(
        FilmQuestion("c1", "Did your clearance go straight back to the other team near your box?", true, "clear-weak"),
        FilmQuestion("c2", "Did your clearance get height and distance?", false, "clear-weak"),
        FilmQuestion("c3", "Did you swing at it with your weaker foot and miss-hit it?", true, "weak-foot"),
        FilmQuestion("c4", "Did you clear it to the side, away from the middle?", false, "clear-weak"),
    ))

    // goalkeepers
    private val shotStop = FilmMoment(id = "shotstop", title = "Shot stopping", icon = "hand.raised.fill", pool = listOf(
        FilmQuestion("k1", "Did the ball go past you before you got down to it?", true, "gk-dive"),
        FilmQuestion("k2", "Were your feet set and still when the shot was hit?", false, "gk-set"),
        FilmQuestion("k3", "Were you still moving when they struck it?", true, "gk-set"),
        FilmQuestion("k4", "Did you take a step toward the ball before you dived?", false, "gk-dive"),
        FilmQuestion("k5", "Did you fall backward instead of going across?", true, "gk-dive"),
        FilmQuestion("k6", "Did a low shot go under your body?", true, "gk-dive"),
    ))
    private val handling = FilmMoment(id = "handling", title = "Handling", icon = "hands.and.sparkles.fill", pool = listOf(
        FilmQuestion("n1", "Did the ball come back out of your hands?", true, "gk-catch"),
        FilmQuestion("n2", "Did you get your body behind the ball as well as your hands?", false, "gk-catch"),
        FilmQuestion("n3", "Did you push a shot back into the middle of the box?", true, "gk-catch"),
        FilmQuestion("n4", "Did you bring the ball into your chest after you caught it?", false, "gk-catch"),
    ))
    private val angles = FilmMoment(id = "angles", title = "Positioning", icon = "angle", pool = listOf(
        FilmQuestion("a1", "Were you in the middle of the angle when the shot came?", false, "gk-position"),
        FilmQuestion("a2", "Were you standing on your goal line when you could have come out?", true, "gk-position"),
        FilmQuestion("a3", "Did the shot go in at the post nearest to you?", true, "gk-position"),
        FilmQuestion("a4", "Did you move across your goal as the ball moved?", false, "gk-position"),
        FilmQuestion("a5", "Did you cross your feet when you moved across?", true, "gk-set"),
    ))
    private val distribution = FilmMoment(id = "distribution", title = "Throws and kicks", icon = "arrow.up.right.circle.fill", pool = listOf(
        FilmQuestion("x1", "Did your throw or kick reach a teammate?", false, "gk-dist"),
        FilmQuestion("x2", "Did you give the ball straight back to the other team?", true, "gk-dist"),
        FilmQuestion("x3", "Did you look for a free teammate before you released it?", false, "touch-blind"),
        FilmQuestion("x4", "Did your goal kick get past the first line of players?", false, "gk-dist"),
        FilmQuestion("x5", "Did you take too long and lose the chance to start an attack?", true, "pass-slow"),
    ))
    private val keeperFeet = FilmMoment(id = "feet", title = "With the ball at your feet", icon = "shoeprints.fill", pool = listOf(
        FilmQuestion("y1", "Was your first touch from a back pass under control?", false, "gk-feet"),
        FilmQuestion("y2", "Did you kick it away when a simple pass was on?", true, "build-panic"),
        FilmQuestion("y3", "Did your pass reach your defender's feet?", false, "gk-feet"),
        FilmQuestion("y4", "Were you comfortable using either foot?", false, "weak-foot"),
    ))

    /** The parts of the game offered to a player, most relevant for their position first. */
    fun list(position: String): List<FilmMoment> = when (LabPlan.group(position)) {
        "Goalkeeper" -> listOf(shotStop, handling, angles, distribution, keeperFeet)
        "Defender" -> listOf(duel, track, buildOut, clear, pass, receive, fitness)
        "Midfielder" -> listOf(pressure, pass, switchPlay, press, dribble, finish, fitness)
        else -> listOf(finish, movement, holdUp, dribble, receive, pass, fitness)
    }

    /** A fresh pick of questions for one part of the game. */
    fun ask(m: FilmMoment): List<FilmQuestion> = m.pool.shuffled().take(perMoment)

    /** The mistakes the answers point to, in the order the questions were asked. */
    fun mistakes(asked: List<FilmQuestion>, answers: Map<String, Boolean>): List<String> {
        val out = mutableListOf<String>()
        for (q in asked) {
            val a = answers[q.id]
            if (a != null && a == q.problemIs && !out.contains(q.mistake)) out.add(q.mistake)
        }
        return out
    }

    /** What the coach says about each mistake: what is happening and the one thing to change. */
    val feedback: Map<String, String> = mapOf(
        "pass-soft" to "Your passes are dying before they arrive. Strike through the middle of the ball and follow through to your target.",
        "pass-wide" to "Your passes are missing the target. Point your standing foot where you want the ball to go.",
        "pass-slow" to "You are holding the ball too long. Look before it arrives, so you already know your pass.",
        "pass-touches" to "You are taking too many touches. Decide early and play it in one or two.",
        "touch-heavy" to "Your first touch is getting away from you. Soften your foot as the ball arrives and take it into space.",
        "touch-blind" to "You are playing without knowing what is around you. Check over your shoulder while the ball is travelling.",
        "dribble-lost" to "You are losing the ball when you dribble. Keep it closer with more, smaller touches.",
        "dribble-pace" to "You are dribbling at one speed, which is easy to defend. Slow down, then explode past.",
        "weak-foot" to "You are avoiding your weaker foot, so opponents know which way you will go. Use it every session.",
        "shot-wide" to "Your shots are missing the goal. Keep your head over the ball and pick a corner before you strike.",
        "shot-rushed" to "You are shooting before you are set. One good touch out of your feet first, then strike.",
        "shot-weak" to "Your shots lack power. Lock your ankle, hit through the ball with your laces and land on your kicking foot.",
        "move-static" to "You are standing still when your team has the ball. Keep moving so the passer always has you as an option.",
        "move-timing" to "Your runs are mistimed. Move away first to lose your marker, then go as the passer looks up.",
        "hold-lost" to "You are losing the ball with a defender on your back. Get side-on, arm out, and keep the ball on your far foot.",
        "switch-short" to "Your long passes are falling short. Get your standing foot beside the ball and strike its bottom half.",
        "press-late" to "You are arriving late when you press. Go as the ball travels, and slow down for the last two steps.",
        "def-beaten" to "Attackers are getting past you. Stay side-on, stay on your toes and let them make the first move.",
        "def-dived" to "You are diving into tackles. Hold your ground and only go when their touch gets away from them.",
        "def-recover" to "You are slow to get back when the ball is lost. Turn and sprint straight away, then slow down as you arrive.",
        "track-lost" to "You are losing the player you are marking. Stand so you can see the ball and your player at once.",
        "build-panic" to "You are giving the ball away under pressure. Take a touch into space and find the simple pass.",
        "clear-weak" to "Your clearances are not getting the ball out of danger. Go for height and distance, toward the side.",
        "fit-tired" to "You are fading late in games. Build your engine with repeated runs and short rests.",
        "fit-sprint" to "You are losing races to the ball. Work on your top speed with short, full-effort sprints.",
        "gk-dive" to "You are getting down late. Take a small step toward the ball first and lead with your hands.",
        "gk-catch" to "The ball is coming out of your hands. Get your hands behind it, thumbs together, and bring it into your chest.",
        "gk-position" to "You are off your angle when shots come. Keep moving so you are always on the line between ball and goal.",
        "gk-set" to "You are still moving when the shot is hit. Get your feet set and your weight forward just before they strike.",
        "gk-dist" to "Your throws and kicks are not reaching teammates. Pick your target first, then throw or strike through it.",
        "gk-feet" to "You are not comfortable with the ball at your feet. Treat back passes like an outfield player: touch, look, pass.",
    )
}

/** What the AI film review returns (supabase/functions/film-review). Swift: Screens/AIVision.swift. */
@Serializable
data class FilmAIFix(
    val title: String,
    val detail: String,
    val drill_ids: List<String> = emptyList(),
) {
    /** Only drills this app has. */
    val drills: List<String> get() = drill_ids.filter { Library.shared.has(it) }
}

@Serializable
data class FilmAIReport(
    val usable: Boolean,
    val problem: String = "",
    val action: String = "",
    val score: Int = 0,
    val verdict: String = "",
    val strengths: List<String> = emptyList(),
    val fixes: List<FilmAIFix> = emptyList(),
    val cues: List<String> = emptyList(),
)

/** One saved film review. `date` = Apple seconds (Double), `id` = a UUID string. */
@Serializable
data class FilmReview(
    val id: String = newUuid(),
    val date: Double = appleNow(),
    val title: String,
    val mistakes: List<String> = emptyList(),
    val note: String = "",
    /** File name of the clip inside filesDir/film, if one was attached. */
    val clip: String? = null,
    val drills: List<String> = emptyList(),
    /** The AI film review (2026-11-15), when the player asked for one; null for answer-the-questions reviews. */
    val ai: FilmAIReport? = null,
)

/** One GPS run (Swift: Screens/RunTracker.swift). `date` = Apple seconds. */
@Serializable
data class RunLog(
    val id: String = newUuid(),
    val date: Double = appleNow(),
    val meters: Double,
    val seconds: Double,
    /** Fastest moment, metres per second. */
    val topSpeed: Double,
) {
    val km: Double get() = meters / 1000
    /** Minutes per kilometre, null for a run too short to say. */
    val pace: Double? get() = if (meters >= 50) (seconds / 60) / (meters / 1000) else null
}

/** Where attached clips live: filesDir/film/<name>. */
object FilmFiles {
    val folder: File
        get() = File(SoccerLabApp.instance.filesDir, "film").also { it.mkdirs() }
    fun url(name: String): File = File(folder, name)
}

// MARK: - nutrition

data class FoodItem(
    val name: String,
    val serving: String,
    val kcal: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val group: String,
) {
    val id: String get() = name
}

/** Common foods with rounded, typical values per serving. A guide for a training log, not a lab measurement. */
object Foods {
    val groups = listOf("Meals", "South Asian", "Breakfast", "Protein", "Carbs", "Fruit and veg", "Snacks", "Drinks", "Fast food")
    /** The first 39 plus data/FoodList.kt's 227 (2026-11-15). */
    val all: List<FoodItem> by lazy { base + more }
    val more: List<FoodItem> get() = FOODS_MORE
    val base: List<FoodItem> = listOf(
        FoodItem(name = "Chicken and rice", serving = "1 plate", kcal = 550, protein = 40.0, carbs = 65.0, fat = 12.0, group = "Meals"),
        FoodItem(name = "Pasta with tomato sauce", serving = "1 bowl", kcal = 480, protein = 16.0, carbs = 85.0, fat = 8.0, group = "Meals"),
        FoodItem(name = "Beef burger", serving = "1 burger", kcal = 520, protein = 28.0, carbs = 40.0, fat = 27.0, group = "Meals"),
        FoodItem(name = "Pizza", serving = "2 slices", kcal = 560, protein = 24.0, carbs = 66.0, fat = 22.0, group = "Meals"),
        FoodItem(name = "Chicken wrap", serving = "1 wrap", kcal = 430, protein = 28.0, carbs = 42.0, fat = 15.0, group = "Meals"),
        FoodItem(name = "Rice and beans", serving = "1 plate", kcal = 450, protein = 16.0, carbs = 80.0, fat = 7.0, group = "Meals"),
        FoodItem(name = "Omelette", serving = "3 eggs", kcal = 290, protein = 19.0, carbs = 2.0, fat = 22.0, group = "Meals"),
        FoodItem(name = "Tuna sandwich", serving = "1 sandwich", kcal = 380, protein = 25.0, carbs = 38.0, fat = 13.0, group = "Meals"),
        FoodItem(name = "Chicken breast", serving = "1 piece, 150 g", kcal = 250, protein = 46.0, carbs = 0.0, fat = 5.0, group = "Protein"),
        FoodItem(name = "Eggs", serving = "2 eggs", kcal = 150, protein = 13.0, carbs = 1.0, fat = 10.0, group = "Protein"),
        FoodItem(name = "Salmon", serving = "1 fillet, 130 g", kcal = 270, protein = 28.0, carbs = 0.0, fat = 17.0, group = "Protein"),
        FoodItem(name = "Greek yogurt", serving = "1 pot, 170 g", kcal = 130, protein = 17.0, carbs = 6.0, fat = 4.0, group = "Protein"),
        FoodItem(name = "Lentils", serving = "1 cup cooked", kcal = 230, protein = 18.0, carbs = 40.0, fat = 1.0, group = "Protein"),
        FoodItem(name = "Beef mince", serving = "125 g cooked", kcal = 270, protein = 30.0, carbs = 0.0, fat = 16.0, group = "Protein"),
        FoodItem(name = "White rice", serving = "1 cup cooked", kcal = 205, protein = 4.0, carbs = 45.0, fat = 0.0, group = "Carbs"),
        FoodItem(name = "Pasta", serving = "1 cup cooked", kcal = 220, protein = 8.0, carbs = 43.0, fat = 1.0, group = "Carbs"),
        FoodItem(name = "Bread", serving = "2 slices", kcal = 160, protein = 6.0, carbs = 30.0, fat = 2.0, group = "Carbs"),
        FoodItem(name = "Oats", serving = "1 bowl with milk", kcal = 300, protein = 13.0, carbs = 45.0, fat = 8.0, group = "Carbs"),
        FoodItem(name = "Potato", serving = "1 medium, baked", kcal = 160, protein = 4.0, carbs = 37.0, fat = 0.0, group = "Carbs"),
        FoodItem(name = "Cereal with milk", serving = "1 bowl", kcal = 250, protein = 9.0, carbs = 45.0, fat = 4.0, group = "Carbs"),
        FoodItem(name = "Roti or chapati", serving = "2 pieces", kcal = 240, protein = 7.0, carbs = 44.0, fat = 4.0, group = "Carbs"),
        FoodItem(name = "Banana", serving = "1 medium", kcal = 105, protein = 1.0, carbs = 27.0, fat = 0.0, group = "Fruit and veg"),
        FoodItem(name = "Apple", serving = "1 medium", kcal = 95, protein = 0.0, carbs = 25.0, fat = 0.0, group = "Fruit and veg"),
        FoodItem(name = "Orange", serving = "1 medium", kcal = 60, protein = 1.0, carbs = 15.0, fat = 0.0, group = "Fruit and veg"),
        FoodItem(name = "Mixed salad", serving = "1 bowl", kcal = 60, protein = 3.0, carbs = 10.0, fat = 1.0, group = "Fruit and veg"),
        FoodItem(name = "Cooked vegetables", serving = "1 cup", kcal = 80, protein = 4.0, carbs = 14.0, fat = 1.0, group = "Fruit and veg"),
        FoodItem(name = "Dates", serving = "3 dates", kcal = 200, protein = 1.0, carbs = 54.0, fat = 0.0, group = "Fruit and veg"),
        FoodItem(name = "Peanut butter toast", serving = "1 slice", kcal = 190, protein = 7.0, carbs = 17.0, fat = 10.0, group = "Snacks"),
        FoodItem(name = "Mixed nuts", serving = "1 handful, 30 g", kcal = 180, protein = 5.0, carbs = 6.0, fat = 16.0, group = "Snacks"),
        FoodItem(name = "Protein bar", serving = "1 bar", kcal = 210, protein = 20.0, carbs = 22.0, fat = 7.0, group = "Snacks"),
        FoodItem(name = "Granola bar", serving = "1 bar", kcal = 120, protein = 2.0, carbs = 20.0, fat = 4.0, group = "Snacks"),
        FoodItem(name = "Crisps", serving = "1 small bag", kcal = 160, protein = 2.0, carbs = 15.0, fat = 10.0, group = "Snacks"),
        FoodItem(name = "Chocolate bar", serving = "1 bar, 45 g", kcal = 235, protein = 3.0, carbs = 26.0, fat = 13.0, group = "Snacks"),
        FoodItem(name = "Milk", serving = "1 glass, 250 ml", kcal = 150, protein = 8.0, carbs = 12.0, fat = 8.0, group = "Drinks"),
        FoodItem(name = "Chocolate milk", serving = "1 glass, 250 ml", kcal = 200, protein = 8.0, carbs = 26.0, fat = 7.0, group = "Drinks"),
        FoodItem(name = "Orange juice", serving = "1 glass, 250 ml", kcal = 110, protein = 2.0, carbs = 26.0, fat = 0.0, group = "Drinks"),
        FoodItem(name = "Sports drink", serving = "1 bottle, 500 ml", kcal = 130, protein = 0.0, carbs = 32.0, fat = 0.0, group = "Drinks"),
        FoodItem(name = "Protein shake", serving = "1 scoop with water", kcal = 120, protein = 24.0, carbs = 3.0, fat = 2.0, group = "Drinks"),
        FoodItem(name = "Fizzy drink", serving = "1 can, 330 ml", kcal = 140, protein = 0.0, carbs = 35.0, fat = 0.0, group = "Drinks"),
    )
}

@Serializable
data class FoodEntry(
    val id: String = newUuid(),
    val name: String,
    val kcal: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    /** Apple seconds. */
    val time: Double = appleNow(),
)

@Serializable
data class FuelDay(
    val entries: List<FoodEntry> = emptyList(),
    /** Glasses of water (250 ml each). */
    val water: Int = 0,
) {
    val kcal: Int get() = entries.sumOf { it.kcal }
    val protein: Double get() = entries.sumOf { it.protein }
    val carbs: Double get() = entries.sumOf { it.carbs }
    val fat: Double get() = entries.sumOf { it.fat }
}

/** What the targets are worked out from. Nothing is asked for that isn't used. */
@Serializable
data class FuelBody(
    val weightKg: Double = 0.0,
    val heightCm: Double = 0.0,
    val age: Int = 0,
    val trainingDays: Int = 3,
    /** From onboarding (2026-11-17): "Build muscle" / "Stay lean and fast" / "More energy for games" / "Just eat better" */
    val goal: String? = null,
    /** Position code ("ST", "CM", "GK"...): midfielders run the most, keepers the least. */
    val position: String? = null,
) {
    val isSet: Boolean get() = weightKg > 0 && heightCm > 0 && age > 0
}

data class FuelTargets(val kcal: Int, val protein: Int, val carbs: Int, val fat: Int, val water: Int) {
    companion object {
        /**
         * Energy to train and recover on, never a diet: resting energy (Mifflin-St Jeor, the middle of its two
         * constants) times an activity factor that rises with training days, a little more for midfielders (they run the
         * most) and a little less for keepers, plus the player's food goal: building muscle adds 300 kcal and more
         * protein, "more energy" adds carbs. "Stay lean" never cuts below what training needs (no weight-loss mode:
         * many players are teenagers). Protein 1.6 g/kg (1.8 to build muscle), fat a quarter of the energy, carbs the
         * rest. Without the player's numbers, a typical active teenager's day.
         */
        fun make(b: FuelBody): FuelTargets {
            if (!b.isSet) return FuelTargets(kcal = 2400, protein = 100, carbs = 330, fat = 70, water = 8)
            val rest = 10 * b.weightKg + 6.25 * b.heightCm - 5 * b.age.toDouble() - 78
            var active = 1.4 + 0.075 * min(max(b.trainingDays, 0), 7).toDouble()
            when (b.position?.let { LabPlan.group(it) }) {
                "Midfielder" -> active += 0.05
                "Goalkeeper" -> active -= 0.05
            }
            val extra = if (b.goal == "Build muscle") 300.0 else if (b.goal == "More energy for games") 150.0 else 0.0
            val kcal = max(1800.0, min(4500.0, rest * active + extra))
            val protein = (if (b.goal == "Build muscle") 1.8 else 1.6) * b.weightKg
            val fat = kcal * 0.25 / 9
            val carbs = max(0.0, (kcal - protein * 4 - fat * 9) / 4)
            val water = (b.weightKg * 35 / 250).roundedInt()
            return FuelTargets(
                kcal = (kcal / 50).roundedInt() * 50, protein = protein.roundedInt(), carbs = carbs.roundedInt(),
                fat = fat.roundedInt(), water = min(16, max(6, water)),
            )
        }
    }
}

// MARK: - the store

class Lab private constructor() {
    /** Drills the player ticked off, by day ("2026-11-12" -> drill ids). */
    var done: Map<String, List<String>> by savedState(loadJson<Map<String, List<String>>>("lab.done.v1") ?: emptyMap()) { saveJson("lab.done.v1", it) }
    /** Drills added by Film reviews, newest first. They stay until the player has done each one three times. */
    var fixList: List<String> by savedState(loadJson<List<String>>("lab.fix.v1") ?: emptyList()) { saveJson("lab.fix.v1", it) }
    /** How many times each Fix List drill has been done. */
    var fixCount: Map<String, Int> by savedState(loadJson<Map<String, Int>>("lab.fixcount.v1") ?: emptyMap()) { saveJson("lab.fixcount.v1", it) }
    var reviews: List<FilmReview> by savedState(loadJson<List<FilmReview>>("lab.film.v1") ?: emptyList()) { saveJson("lab.film.v1", it) }
    var fuel: Map<String, FuelDay> by savedState(loadJson<Map<String, FuelDay>>("lab.fuel.v1") ?: emptyMap()) { saveJson("lab.fuel.v1", it) }
    var body: FuelBody by savedState(loadJson<FuelBody>("lab.body.v1") ?: FuelBody()) { saveJson("lab.body.v1", it) }
    /** GPS runs, newest first. */
    var runs: List<RunLog> by savedState(loadJson<List<RunLog>>("lab.runs.v1") ?: emptyList()) { saveJson("lab.runs.v1", it) }
    /**
     * XP earned in Soccer Lab's tabs (2026-11-15): drills ticked, full sessions, film reviews, runs, days with food
     * logged. Added to the finished-session XP for levels, badges and the global leaderboard (Data/Stats.kt).
     */
    var bonusXP: Int by savedState(Prefs.int("lab.xp.v1")) { Prefs.set("lab.xp.v1", it) }
    /** The last day the full-session bonus was given ("2026-11-15"). */
    private var sessionBonusDay: String by savedState(Prefs.string("lab.xp.session") ?: "") { Prefs.set("lab.xp.session", it) }

    /** The first day the player opened Training: week 1 starts on that week's Monday. */
    val startDate: LocalDate = run {
        if (Prefs.has("lab.start")) Prefs.double("lab.start").appleToDate()
        else {
            val now = LocalDate.now()
            Prefs.set("lab.start", appleNow())
            now
        }
    }

    // training

    val today: String get() = dateKey()
    fun isDone(drill: String): Boolean = done[today]?.contains(drill) == true

    /** What one timed drill earned (the drill timer shows it). */
    data class Earned(val drill: Int = 0, val session: Int = 0, val seconds: Double = 0.0) {
        val total: Int get() = drill + session
    }

    /**
     * A drill trained with the timer: the real minutes count toward the streak and stats, XP for the time trained.
     * The first time today also ticks the drill off (today's plan, the Fix List, the full-session bonus).
     */
    fun complete(drill: Drill, store: AppStore, seconds: Double, quality: Double = 1.0): Earned {
        val t = min(seconds, drillCap(drill))
        if (t < minDrillSeconds) return Earned()
        // `quality` is the player's own rating after the drill (DrillTimer's "How did it go?"): 0.6 ... 1.15
        var got = Earned(drill = max(1, (drillXP(drill, t).toDouble() * quality).roundedInt()), seconds = t)
        store.logDrill(PlanItem(drill.id), t)
        if (!isDone(drill.id)) {
            done = done + (today to ((done[today] ?: emptyList()) + drill.id))
            // the whole of today's session done: a bonus, once a day
            val plan = LabPlan.planned(store.answers)   // the light session before a match, the warm-up and cool-down on match day
            if (sessionBonusDay != today && plan.isNotEmpty() && plan.all { isDone(it.id) }) {
                sessionBonusDay = today
                got = got.copy(session = xpSession)
            }
            if (fixList.contains(drill.id)) {
                val n = (fixCount[drill.id] ?: 0) + 1
                fixCount = fixCount + (drill.id to n)
                if (n >= fixGoal) {
                    fixList = fixList.filter { it != drill.id }
                    fixCount = fixCount - drill.id
                }
            }
        }
        bonusXP += got.total
        // keep a month of ticks, not forever
        if (done.size > 40) done = done - done.keys.sorted().dropLast(31).toSet()
        return got
    }

    // runs and the calendar

    fun add(run: RunLog) {
        runs = (listOf(run) + runs).take(200)
        bonusXP += min(100, (run.meters / 50).toInt())   // 1 XP per 50 m, up to 100 a run
    }

    /** Which training week this is, counting from the week the player started (1, 2, 3...). */
    fun week(of: LocalDate = LocalDate.now()): Int {
        val a = dateOf("Mon", startDate)
        val b = dateOf("Mon", of)
        return max(1, daysBetween(a, b) / 7 + 1)
    }

    // film

    /** Save a review: its drills go to the top of the Fix List. Returns the drills that were added. */
    fun add(review: FilmReview): List<String> {
        reviews = listOf(review) + reviews
        bonusXP += xpReview
        val list = fixList.toMutableList()
        for (d in review.drills.reversed()) {
            list.removeAll { it == d }
            list.add(0, d)
        }
        fixList = list.take(12)
        return review.drills
    }

    fun delete(review: FilmReview) {
        review.clip?.let { runCatching { FilmFiles.url(it).delete() } }
        reviews = reviews.filter { it.id != review.id }
    }

    // nutrition

    val targets: FuelTargets get() = FuelTargets.make(body)

    /** The end of onboarding: the player's own numbers become their fuel targets. */
    fun setBody(from: Answers) {
        var b = body
        from.weightKg?.let { b = b.copy(weightKg = it) }
        from.heightCm?.let { b = b.copy(heightCm = it) }
        from.age?.toIntOrNull()?.let { b = b.copy(age = it) }
        if (from.trainDays != null) b = b.copy(trainingDays = from.trainingDaysPerWeek)
        b = b.copy(goal = from.fuelGoal ?: b.goal, position = from.position)
        body = b
    }
    val fuelToday: FuelDay get() = fuel[today] ?: FuelDay()

    fun eat(f: FoodItem, servings: Double = 1.0) {
        val e = FoodEntry(name = f.name, kcal = (f.kcal.toDouble() * servings).roundedInt(), protein = f.protein * servings,
            carbs = f.carbs * servings, fat = f.fat * servings)
        foodDayXP()
        val day = fuelToday
        fuel = fuel + (today to day.copy(entries = day.entries + e))
        trimFuel()
    }
    fun eatCustom(name: String, kcal: Int, protein: Double, carbs: Double, fat: Double) {
        foodDayXP()
        val day = fuelToday
        fuel = fuel + (today to day.copy(entries = day.entries + FoodEntry(name = name, kcal = kcal, protein = protein, carbs = carbs, fat = fat)))
        trimFuel()
    }
    /** Log a meal plan: every food in it, and its glasses of water (NutritionTab's MealPlan: pass its `items` and `water`). */
    fun eatPlan(items: List<FoodItem>, water: Int) {
        foodDayXP()
        val day = fuelToday
        val added = items.map { FoodEntry(name = it.name, kcal = it.kcal, protein = it.protein, carbs = it.carbs, fat = it.fat) }
        fuel = fuel + (today to day.copy(entries = day.entries + added, water = min(30, day.water + water)))
        trimFuel()
    }
    /** Foods logged in the last 30 days, most-logged first (the add-food sheet's Recent tab). */
    val recentFoods: List<FoodItem>
        get() {
            val byName = LinkedHashMap<String, FoodItem>()
            for (f in Foods.all) if (!byName.containsKey(f.name)) byName[f.name] = f
            val since = dateKey(LocalDate.now().minusDays(30))
            val count = mutableMapOf<String, Int>()
            for ((k, day) in fuel) if (k >= since) for (e in day.entries) if (byName[e.name] != null) count[e.name] = (count[e.name] ?: 0) + 1
            return count.entries.sortedWith(compareBy<Map.Entry<String, Int>>({ -it.value }, { it.key }))
                .take(15).mapNotNull { byName[it.key] }
        }

    fun remove(e: FoodEntry) {
        val day = fuelToday
        fuel = fuel + (today to day.copy(entries = day.entries.filter { it.id != e.id }))
    }
    fun water(change: Int) {
        val day = fuelToday
        fuel = fuel + (today to day.copy(water = min(30, max(0, day.water + change))))
    }
    /** Called before a food is added: the first one of the day earns the food-day XP. */
    private fun foodDayXP() { if (fuelToday.entries.isEmpty()) bonusXP += xpFoodDay }

    private fun trimFuel() {
        if (fuel.size > 100) fuel = fuel - fuel.keys.sorted().dropLast(90).toSet()
    }

    companion object {
        val shared: Lab by lazy { Lab() }

        const val xpSession = 50
        const val xpReview = 40
        const val xpFoodDay = 10
        const val fixGoal = 3

        /** The shortest timed drill that counts, and how far past the drill's own time the clock keeps earning. */
        const val minDrillSeconds = 30.0
        fun drillCap(drill: Drill): Double = max(drill.min.toDouble() * 60 * 2, 120.0)

        /**
         * XP for timed training (2026-11-18, the Start Drill timer): harder drills earn more per minute (level 1 = 3 XP a
         * minute ... level 5 = 7), plus 5 for reaching the drill's full time. Time past twice the drill's length earns
         * nothing, so a clock left running doesn't farm XP.
         */
        fun drillXP(drill: Drill, seconds: Double): Int {
            val t = min(seconds, drillCap(drill))
            if (t < minDrillSeconds) return 0
            val perMinute = (2 + min(max(drill.level, 1), 5)).toDouble()
            return max(1, (t / 60 * perMinute).roundedInt()) + (if (t >= drill.min.toDouble() * 60) 5 else 0)
        }
    }
}
