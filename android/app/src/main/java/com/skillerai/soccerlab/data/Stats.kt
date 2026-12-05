package com.skillerai.soccerlab.data

// The Stats tab's maths: the AIR streak (10 min of training at least once every 3 days keeps the ball pumped) and
// XP + levels from finished sessions. A level IS a badge: every level up sews on a new one.
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** One finished session: FINISH pressed with training time in it. XP = 50 + 10 per minute. `date` = Apple seconds. */
@Serializable
data class Completion(
    val date: Double,
    val name: String,
    val minutes: Int,
    /** Since the session player (2026-10-28): the exact time and each drill done: the LOGGED list shows them. */
    val seconds: Int? = null,
    val drills: List<LoggedDrill>? = null,
    /** Free sessions: the area picked at START (`TrainingArea.id`) and the photos/videos added at the end. */
    val area: String? = null,
    val media: List<String>? = null,
    /** Where it was played (rounded to ~100 m), if location was allowed (dead: TEAMS_ON is false). */
    val lat: Double? = null,
    val lng: Double? = null,
    /** Live sessions v2: every category done in this session, in order (switching mid-session). */
    val parts: List<SessionPart>? = null,
) {
    val xp: Int get() = 50 + 10 * minutes
}

/** One drill inside a logged session: what it was, the dose, and how long it really took. */
@Serializable
data class LoggedDrill(val drill: String, val name: String, val dose: String, val seconds: Int)

/** One category done inside a free session (Swift: Screens/FreeSession.swift, needed here by Completion). */
@Serializable
data class SessionPart(val area: String, val name: String, val icon: String, val seconds: Int) {
    val minutes: Int get() = maxOf(0, (seconds.toDouble() / 60).roundedInt())
}

/** "84 min", "3 h 20" */
fun minText(m: Double): String {
    val n = m.roundedInt()
    return if (n < 120) trf("%d min", n) else "${n / 60} h ${if (n % 60 < 10) "0" else ""}${n % 60}"
}

// MARK: - the streak (AirStreak itself is in Data/Streak.kt)

val AppStore.keptDays: List<LocalDate>
    get() = trained.filter { it.value >= AirStreak.keep }.keys.mapNotNull { keyDate(it) }.sorted()

val AppStore.air: AirStreak get() = AirStreak.compute(trained)

// MARK: levels

/** Finished sessions plus what Soccer Lab's tabs earn (Lab.bonusXP: drills, full sessions, film, runs, food). */
val AppStore.xp: Int get() = completions.sumOf { it.xp } + Lab.shared.bonusXP
val AppStore.level: Level get() = Level(xp)

/** Record a finished session (only when it put training time in). */
fun AppStore.complete(
    name: String?, minutes: Double, seconds: Int? = null, drills: List<LoggedDrill>? = null,
    area: String? = null, media: List<String>? = null, parts: List<SessionPart>? = null,
) {
    if (minutes < 1) return
    completions = completions + Completion(
        date = appleNow(), name = name ?: "Today", minutes = minutes.roundedInt(), seconds = seconds,
        drills = drills, area = area, media = media, parts = parts,
    )
}

// MARK: totals

val AppStore.totalTrained: Double get() = trained.values.sum()
val AppStore.totalFilm: Double get() = film.values.sum()
fun AppStore.addFilm(minutes: Double) {
    if (minutes <= 0.1) return
    val k = dateKey()
    film = film + (k to ((film[k] ?: 0.0) + minOf(minutes, 180.0)))
}

/** One day of the stats week: its date, training minutes and film minutes. */
data class DayMinutes(val date: LocalDate, val train: Double, val film: Double)

/** The seven days of a Mon-Sun week, `back` weeks ago (Swift `week(back:)`; named weekStats here: `week` is the plan). */
fun AppStore.weekStats(back: Int): List<DayMinutes> {
    val mon = addDays(dateOf("Mon"), -7 * back)
    return (0 until 7).map { i ->
        val d = addDays(mon, i)
        val k = dateKey(d)
        DayMinutes(d, trained[k] ?: 0.0, film[k] ?: 0.0)
    }
}

// MARK: - levels

class Level(xp: Int) {
    val lv: Int
    /** XP into this level */
    val into: Int
    /** XP this level takes */
    val need: Int

    init {
        var l = 1
        var left = xp
        while (left >= Level.need(l)) { left -= Level.need(l); l += 1 }
        lv = l; into = left; need = Level.need(l)
    }

    val progress: Double get() = into.toDouble() / need.toDouble()
    val badge: LevelBadge get() = LevelBadge.of(lv)
    val title: String get() = badge.name.uppercase()

    companion object {
        fun need(l: Int): Int = 200 + 100 * (l - 1)
    }
}

// MARK: - badges: one per level

enum class Rarity {
    common, rare, epic, legend;
    val rawValue: Int get() = ordinal
    val title: String get() = listOf("BRONZE", "SILVER", "GOLD", "DIAMOND")[ordinal]
}

data class LevelBadge(
    val lv: Int,
    /** SF Symbol name, or a short word when `word` is true (the screens map the symbol to a Material icon). */
    val icon: String,
    val word: Boolean = false,
) {
    val id: Int get() = lv
    /** Tier + roman numeral (2026-11-08, user: "rename all the badges to be like silver I, gold III"). */
    val name: String
        get() {
            val tier = tr(listOf("Bronze", "Silver", "Gold", "Diamond")[rarity.rawValue])
            return "$tier ${listOf("I", "II", "III", "IV", "V")[(lv - 1) % 5]}"
        }
    /** Every 5 levels the patch gets rarer: bronze, silver, gold, shimmering diamond. */
    val rarity: Rarity get() = Rarity.values()[minOf(3, (lv - 1) / 5)]

    companion object {
        val all: List<LevelBadge> = listOf(
            LevelBadge(1, "soccerball"),
            LevelBadge(2, "shoeprints.fill"),
            LevelBadge(3, "figure.run"),
            LevelBadge(4, "arrow.left.arrow.right"),
            LevelBadge(5, "sun.max.fill"),
            LevelBadge(6, "graduationcap.fill"),
            LevelBadge(7, "eye.fill"),
            LevelBadge(8, "3", word = true),
            LevelBadge(9, "moon.stars.fill"),
            LevelBadge(10, "tshirt.fill"),
            LevelBadge(11, "lungs.fill"),
            LevelBadge(12, "shoe.2.fill"),
            LevelBadge(13, "C", word = true),
            LevelBadge(14, "binoculars.fill"),
            LevelBadge(15, "flame.fill"),
            LevelBadge(16, "globe.europe.africa.fill"),
            LevelBadge(17, "star.fill"),
            LevelBadge(18, "building.columns.fill"),
            LevelBadge(19, "crown.fill"),
            LevelBadge(20, "trophy.fill"),
        )
        /** Past the last level the top badge stays (the level number keeps climbing). */
        fun of(lv: Int): LevelBadge = all[minOf(maxOf(lv, 1), all.size) - 1]
    }
}
