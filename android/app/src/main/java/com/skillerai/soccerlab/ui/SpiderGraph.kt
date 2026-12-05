package com.skillerai.soccerlab.ui

// SKILL MAP v2 (UI/SpiderGraph.swift, the parts the Profile tab uses): seven attributes that start low for everyone and
// grow only from real training (sets, sessions, runs, film), with a 4-weeks-ago outline to show progress. The old six
// card stats (STATS, CardMath) are untouched: onboarding still uses them. SpiderCard / SpiderGraph (the old card) are
// not on any screen, so they are not ported.
import com.skillerai.soccerlab.data.AirStreak
import com.skillerai.soccerlab.data.Answers
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.CardMath
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.appleToMillis
import com.skillerai.soccerlab.data.dateKey
import com.skillerai.soccerlab.data.daysBetween
import com.skillerai.soccerlab.data.keyDate
import com.skillerai.soccerlab.data.roundedInt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** One of the seven attributes on the skill map. */
data class SkillAttr(
    val key: String,
    val name: String,
    val short: String,
    /** SF Symbol name (profileIcon() turns it into a Material icon). */
    val icon: String,
    /** The drill colour it borrows (labSkillColor). */
    val tint: String,
    /** How to grow it, in one line. */
    val hint: String,
) { val id: String get() = key }

/** Where the points on an attribute came from. */
data class SkillSource(val id: String, val name: String, val icon: String) {
    companion object {
        val all = listOf(
            SkillSource("sets", "Drill sets", "checkmark.circle.fill"),
            SkillSource("sessions", "Finished sessions", "stopwatch.fill"),
            SkillSource("runs", "GPS runs", "figure.run"),
            SkillSource("film", "Film reviews", "video.fill"),
            SkillSource("fixes", "Fix List drills trained", "wrench.and.screwdriver.fill"),
        )
    }
}

/** The skill map as it stood on one day. */
class SkillSnapshot(
    /** Where the player started (from onboarding). */
    val base: Map<String, Int>,
    /** The rating now, before rounding. */
    val value: Map<String, Double>,
    /** Points each source added: attribute -> source id -> points. */
    val fed: Map<String, Map<String, Double>>,
    /** Sets that fed each attribute, and which drills they were (drill id -> sets). */
    val sets: Map<String, Int>,
    val drills: Map<String, Map<String, Int>>,
    /** Session minutes that went into each attribute. */
    val minutes: Map<String, Double>,
    val km: Double,
    val sessions: Int,
    val reviews: Int,
    val activeDays: Int,
    val activeWeeks: Int,
    /** Weeks from the first training week to this day. */
    val spanWeeks: Int,
    val streak: Int,
    /** 0.7 ... 1.21 */
    val consistency: Double,
    val position: String,
) {
    val trained: Boolean get() = activeDays > 0
    fun rating(k: String): Int = (value[k] ?: (base[k] ?: 0).toDouble()).roundedInt()
    val ratings: Map<String, Int> get() = SkillMap.keys.associateWith { rating(it) }
    fun gain(k: String): Int = rating(k) - (base[k] ?: 0)
    val totalGain: Int get() = SkillMap.keys.sumOf { gain(it) }
    val overall: Int get() = SkillMap.overall(ratings, position)
    val startOverall: Int get() = SkillMap.overall(base, position)
}

object SkillMap {
    val all: List<SkillAttr> = listOf(
        SkillAttr("shooting", "Shooting", "SHOOT", "target", "Shooting", "Shooting drills: finishing, power and weak foot shots."),
        SkillAttr("passing", "Passing", "PASS", "arrow.left.arrow.right", "Passing", "Passing and awareness drills, and film reviews."),
        SkillAttr("dribbling", "Dribbling", "DRIBBLE", "figure.soccer", "Dribbling", "Dribbling and ball mastery drills: cones, moves, close control."),
        SkillAttr("pace", "Pace", "PACE", "bolt.fill", "Runs", "Sprints, runs and fitness drills. GPS runs count too."),
        SkillAttr("touch", "First touch", "TOUCH", "soccerball", "Touch", "First touch drills, ball mastery, juggling and awareness."),
        SkillAttr("defending", "Defending", "DEFEND", "shield.fill", "Defending", "Defending and goalkeeping drills."),
        SkillAttr("physical", "Physical", "PHYSICAL", "dumbbell.fill", "Stretching", "Core, fitness, runs and stretching."),
    )
    val keys: List<String> = all.map { it.key }
    fun attr(k: String): SkillAttr = all.firstOrNull { it.key == k } ?: all[0]

    /** Ratings live in 18...90. 10 is the centre of the radar. */
    const val cap = 90.0
    const val low = 10.0
    /** Work units for ~63% of the way from the start to 90. Bigger = slower. */
    const val growth = 260.0
    /** Units one attribute can take in a day before the rest counts for less. */
    const val dayCap = 14.0

    /** A drill category (library.json `skill`) -> the attributes it trains (shares add up to 1, Stretching less). */
    val fromCategory: Map<String, Map<String, Double>> = mapOf(
        "Shooting" to mapOf("shooting" to 1.0),
        "Passing" to mapOf("passing" to 1.0),
        "Dribbling" to mapOf("dribbling" to 0.8, "touch" to 0.2),
        "Ball mastery" to mapOf("dribbling" to 0.6, "touch" to 0.4),
        "First touch" to mapOf("touch" to 1.0),
        "Defending" to mapOf("defending" to 0.85, "physical" to 0.15),
        "Goalkeeping" to mapOf("defending" to 0.85, "physical" to 0.15),
        "Runs" to mapOf("pace" to 0.6, "physical" to 0.4),
        "Fitness" to mapOf("physical" to 0.6, "pace" to 0.4),
        "Core" to mapOf("physical" to 1.0),
        "Stretching" to mapOf("physical" to 0.6),
        "Awareness" to mapOf("passing" to 0.6, "touch" to 0.4),
    )
    /** A free session's area (TrainingArea.id) -> the attributes it trains. */
    val fromArea: Map<String, Map<String, Double>> = mapOf(
        "dribbling" to mapOf("dribbling" to 0.8, "touch" to 0.2),
        "shooting" to mapOf("shooting" to 1.0),
        "passing" to mapOf("passing" to 1.0),
        "crossing" to mapOf("passing" to 0.7, "shooting" to 0.3),
        "first-touch" to mapOf("touch" to 1.0),
        "juggling" to mapOf("touch" to 0.6, "dribbling" to 0.4),
        "weak-foot" to mapOf("shooting" to 0.4, "passing" to 0.3, "touch" to 0.3),
        "defending" to mapOf("defending" to 0.85, "physical" to 0.15),
        "heading" to mapOf("defending" to 0.5, "physical" to 0.5),
        "goalkeeping" to mapOf("defending" to 0.85, "physical" to 0.15),
        "speed" to mapOf("pace" to 0.8, "physical" to 0.2),
        "fitness" to mapOf("physical" to 0.6, "pace" to 0.4),
        "strength" to mapOf("physical" to 1.0),
        "stretching" to mapOf("physical" to 0.6),
    )
    /** A scrimmage, a custom area, or a session we know nothing about: a bit of everything. */
    val even: Map<String, Double> = keys.associateWith { 1.0 / 7 }

    /** Old card stat behind each attribute's self-rating. */
    private val selfKey = mapOf(
        "shooting" to "SHO", "passing" to "PAS", "dribbling" to "DRI", "pace" to "PHY",
        "touch" to "BC", "defending" to "DEF", "physical" to "PHY",
    )
    private val levelNudge = mapOf(
        "Just for fun" to 0.0, "School team" to 2.0, "Club" to 4.0, "Academy" to 6.0,
        "College" to 7.0, "Semi-pro +" to 8.0,
    )

    private fun lean(pos: String): Map<String, Double> = when (pos) {
        "ST" -> mapOf("shooting" to 3.0, "touch" to 1.0, "defending" to -2.0)
        "LW", "RW" -> mapOf("dribbling" to 3.0, "pace" to 2.0, "defending" to -2.0)
        "CAM" -> mapOf("passing" to 2.0, "touch" to 2.0, "defending" to -2.0)
        "LM", "RM" -> mapOf("dribbling" to 1.0, "passing" to 1.0, "pace" to 1.0)
        "CM" -> mapOf("passing" to 3.0, "touch" to 1.0)
        "CDM" -> mapOf("defending" to 2.0, "passing" to 1.0, "shooting" to -2.0)
        "LB", "RB", "LWB", "RWB" -> mapOf("pace" to 2.0, "defending" to 2.0, "shooting" to -2.0)
        "CB" -> mapOf("defending" to 3.0, "physical" to 2.0, "shooting" to -3.0, "dribbling" to -2.0)
        "GK" -> mapOf("defending" to 3.0, "physical" to 1.0, "shooting" to -3.0, "dribbling" to -3.0)
        else -> emptyMap()
    }

    /** Where every player starts: low, with a small nudge from the onboarding answers. */
    fun start(a: Answers): Map<String, Int> {
        val lvl = levelNudge[a.level ?: ""] ?: 2.0
        val pos = lean(a.position)
        val best = a.best.mapNotNull { CardMath.skillStat[it] }.toSet()
        val out = mutableMapOf<String, Int>()
        for (k in keys) {
            val old = selfKey[k] ?: ""
            val rated = (a.selfRating[old] ?: 5).toDouble()
            val nudge = max(-3.0, min(3.0, (rated - 5.5) * 0.7))
            var v = 22 + lvl + (pos[k] ?: 0.0) + nudge
            if (best.contains(old)) v += 1
            out[k] = max(18.0, min(36.0, v)).roundedInt()
        }
        return out
    }

    /** How much each attribute matters for the overall, by position. */
    fun weights(pos: String): Map<String, Double> {
        fun w(sh: Double, pa: Double, dr: Double, pc: Double, to: Double, de: Double, ph: Double) =
            mapOf("shooting" to sh, "passing" to pa, "dribbling" to dr, "pace" to pc, "touch" to to, "defending" to de, "physical" to ph)
        return when (pos) {
            "ST" -> w(3.0, 1.0, 2.0, 2.0, 2.0, 0.3, 1.5)
            "LW", "RW" -> w(2.0, 1.5, 3.0, 2.5, 2.0, 0.3, 1.0)
            "CAM" -> w(1.8, 2.5, 2.5, 1.0, 2.5, 0.4, 0.8)
            "LM", "RM" -> w(1.2, 2.2, 2.2, 2.0, 2.0, 0.8, 1.3)
            "CM" -> w(1.0, 3.0, 1.8, 1.0, 2.5, 1.2, 1.3)
            "CDM" -> w(0.5, 2.5, 1.0, 1.0, 2.0, 2.5, 1.8)
            "LB", "RB", "LWB", "RWB" -> w(0.4, 1.8, 1.4, 2.2, 1.4, 2.6, 1.8)
            "CB" -> w(0.2, 1.5, 0.6, 1.4, 1.2, 3.2, 2.5)
            "GK" -> w(0.1, 1.5, 0.3, 0.8, 2.0, 3.0, 2.0)
            else -> w(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0)
        }
    }

    fun overall(r: Map<String, Int>, pos: String): Int {
        val wt = weights(pos)
        val tot = keys.sumOf { wt[it] ?: 1.0 }
        val sum = keys.sumOf { (r[it] ?: 0).toDouble() * (wt[it] ?: 1.0) }
        return (sum / max(0.01, tot)).roundedInt()
    }

    /** The first day of the calendar week (the phone's first weekday) that holds `d`. */
    private fun weekStart(d: LocalDate): LocalDate = d.with(WeekFields.of(Locale.getDefault()).dayOfWeek(), 1)

    /**
     * The skill map as it stood at the end of `cutoff`'s day (epoch milliseconds, now by default). Only training dated
     * on or before that day counts.
     */
    fun compute(store: AppStore, cutoff: Long = System.currentTimeMillis()): SkillSnapshot {
        val lab = Lab.shared
        val lib = Library.shared
        val limit = dateKey(cutoff)
        val base = start(store.answers)

        // day -> attribute -> source -> units
        val day = mutableMapOf<String, MutableMap<String, MutableMap<String, Double>>>()
        val sets = mutableMapOf<String, Int>()
        val drills = mutableMapOf<String, MutableMap<String, Int>>()
        val minutes = mutableMapOf<String, Double>()
        var km = 0.0
        var sessions = 0
        var reviews = 0

        fun add(d: String, w: Map<String, Double>, units: Double, src: String) {
            if (units <= 0) return
            for ((k, f) in w) if (f > 0) {
                val m = day.getOrPut(d) { mutableMapOf() }.getOrPut(k) { mutableMapOf() }
                m[src] = (m[src] ?: 0.0) + units * f
            }
        }

        // drills done with the timer (Lab's ticks keep a month; finished sessions keep their timed drills)
        val timed = mutableMapOf<String, MutableSet<String>>()
        for ((d, ids) in lab.done) if (d <= limit) timed.getOrPut(d) { mutableSetOf() }.addAll(ids)
        for (c in store.completions) {
            val d = dateKey(c.date.appleToMillis())
            if (d > limit) continue
            for (ld in c.drills ?: emptyList()) if (ld.seconds >= 30) timed.getOrPut(d) { mutableSetOf() }.add(ld.drill)
        }

        // 1. ticked drill sets
        for ((d, row) in store.log) {
            if (d > limit) continue
            for ((id, n) in row) {
                if (n <= 0 || !lib.has(id)) continue
                val drill = lib.drill(id)
                val w = fromCategory[drill.skill] ?: continue
                val hard = 0.85 + 0.075 * min(max(drill.level, 1), 5).toDouble()
                val withTimer = timed[d]?.contains(id) == true || timed[d]?.contains(drill.id) == true
                add(d, w, n.toDouble() * hard * (if (withTimer) 1.15 else 1.0), "sets")
                for ((k, f) in w) if (f >= 0.3) {
                    sets[k] = (sets[k] ?: 0) + n
                    val m = drills.getOrPut(k) { mutableMapOf() }
                    m[drill.id] = (m[drill.id] ?: 0) + n
                }
            }
        }

        // 2. finished sessions: minutes, split by what was trained
        for (c in store.completions) {
            val d = dateKey(c.date.appleToMillis())
            if (d > limit || c.minutes <= 0) continue
            sessions += 1
            val logged = (c.drills ?: emptyList()).filter { lib.has(it.drill) }
            // a session whose drills were ticked already counted as sets: only a finishing bonus on top
            val units = min(c.minutes, 120).toDouble() / (if (logged.isEmpty()) 5 else 12)
            val pieces = mutableListOf<Pair<Map<String, Double>, Double>>()
            val parts = (c.parts ?: emptyList()).filter { it.seconds > 0 }
            val area = c.area
            val areaMap = if (area != null) fromArea[area] else null
            if (parts.isNotEmpty()) {
                val tot = parts.sumOf { it.seconds }.toDouble()
                for (p in parts) pieces.add((fromArea[p.area] ?: even) to p.seconds.toDouble() / tot)
            } else if (areaMap != null) {
                pieces.add(areaMap to 1.0)
            } else if (logged.isNotEmpty()) {
                val tot = logged.sumOf { max(1, it.seconds) }.toDouble()
                for (ld in logged) pieces.add((fromCategory[lib.drill(ld.drill).skill] ?: even) to max(1, ld.seconds).toDouble() / tot)
            } else {
                pieces.add(even to 1.0)
            }
            for ((w, share) in pieces) {
                add(d, w, units * share, "sessions")
                for ((k, f) in w) minutes[k] = (minutes[k] ?: 0.0) + c.minutes.toDouble() * share * f
            }
        }

        // 3. GPS runs: distance builds Physical and Pace; a quick pace or top speed adds a little Pace
        for (r in lab.runs) {
            val d = dateKey(r.date.appleToMillis())
            if (d > limit || r.meters < 200) continue
            val k = min(r.km, 25.0)
            km += k
            var pace = k * 0.9
            val p = r.pace
            if (p != null && p > 0 && p < 5) pace *= 1.2
            if (r.topSpeed >= 7) pace += 2 else if (r.topSpeed >= 6) pace += 1
            add(d, mapOf("pace" to 1.0), pace, "runs")
            add(d, mapOf("physical" to 1.0), k * 1.2, "runs")
        }

        // 4. film reviews (reading the game), and Fix List drills really trained after the review that added them
        val cleared = mutableSetOf<String>()
        for (rv in lab.reviews) {
            val d = dateKey(rv.date.appleToMillis())
            if (d > limit) continue
            reviews += 1
            add(d, mapOf("passing" to 0.4, "touch" to 0.3, "defending" to 0.3), 1.5, "film")
            for (id in rv.drills) {
                if (cleared.contains(id) || !lib.has(id)) continue
                val doneAfter = store.log.any { (k, row) -> k >= d && k <= limit && (row[id] ?: 0) > 0 }
                if (!doneAfter) continue
                cleared.add(id)
                add(d, fromCategory[lib.drill(id).skill] ?: even, 3.0, "fixes")
            }
        }

        // a day can only add so much to one attribute
        val units = mutableMapOf<String, Double>()
        val bySource = mutableMapOf<String, MutableMap<String, Double>>()
        for ((_, attrs) in day) {
            for ((k, srcs) in attrs) {
                val raw = srcs.values.sum()
                if (raw <= 0) continue
                val soft = if (raw <= dayCap) raw else dayCap + (raw - dayCap) * 0.3
                units[k] = (units[k] ?: 0.0) + soft
                for ((s, u) in srcs) {
                    val m = bySource.getOrPut(k) { mutableMapOf() }
                    m[s] = (m[s] ?: 0.0) + u * soft / raw
                }
            }
        }

        // consistency: weeks with training, how steady, and the streak
        val active = day.keys.toMutableSet()
        for ((d, m) in store.trained) if (d <= limit && m >= 5) active.add(d)
        val cutoffDate = Instant.ofEpochMilli(cutoff).atZone(ZoneId.systemDefault()).toLocalDate()
        val weeks = active.mapNotNull { keyDate(it) }.map { dateKey(weekStart(it)) }.toSet()
        var span = 0
        val firstDay = active.minOrNull()?.let { keyDate(it) }
        if (firstDay != null) span = max(1, daysBetween(weekStart(firstDay), weekStart(cutoffDate)) / 7 + 1)
        val streak = AirStreak.compute(store.trained.filter { it.key <= limit }, now = cutoff).days
        var mult = 1.0
        if (active.isNotEmpty()) {
            val steady = if (span > 0) min(1.0, weeks.size.toDouble() / span) else 0.0
            mult = 0.7 + 0.25 * steady + 0.2 * min(1.0, weeks.size.toDouble() / 12)
            mult += if (streak >= 21) 0.06 else if (streak >= 7) 0.03 else 0.0
        }

        // the curve: quick early gains, slower later, never past 90
        val value = mutableMapOf<String, Double>()
        val fed = mutableMapOf<String, Map<String, Double>>()
        for (k in keys) {
            val b = (base[k] ?: 25).toDouble()
            val work = (units[k] ?: 0.0) * mult
            val v = min(cap, b + (cap - b) * (1 - exp(-work / growth)))
            value[k] = v
            val src = bySource[k] ?: emptyMap()
            val tot = src.values.sum()
            fed[k] = if (tot > 0) src.mapValues { (v - b) * it.value / tot } else emptyMap()
        }

        return SkillSnapshot(
            base = base, value = value, fed = fed, sets = sets, drills = drills, minutes = minutes, km = km,
            sessions = sessions, reviews = reviews, activeDays = active.size, activeWeeks = weeks.size,
            spanWeeks = span, streak = streak, consistency = mult, position = store.answers.position,
        )
    }
}

/** The Profile skill map (SKILL MAP v2) as of the end of the day `daysAgo` days back (0 = today). */
fun AppStore.skillMap(daysAgo: Int = 0): SkillSnapshot =
    SkillMap.compute(this, System.currentTimeMillis() - daysAgo * 86_400_000L)
