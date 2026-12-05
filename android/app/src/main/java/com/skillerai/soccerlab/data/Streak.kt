package com.skillerai.soccerlab.data

// Day keys and the streak maths (Shared/Streak.swift), plus the Apple-date helpers: saved JSON dates are Double
// seconds since 2001-01-01 (Swift's Date), so an iPhone backup and an Android phone read each other's saves.
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

// MARK: - Apple dates

/** 2001-01-01T00:00:00Z in epoch milliseconds. */
const val APPLE_EPOCH_MS = 978_307_200_000L

/** Swift `Date()` as it is saved: seconds since 2001-01-01. */
fun appleNow(): Double = System.currentTimeMillis().millisToApple()
fun Double.appleToMillis(): Long = Math.round(this * 1000.0) + APPLE_EPOCH_MS
fun Long.millisToApple(): Double = (this - APPLE_EPOCH_MS) / 1000.0

private fun zone(): ZoneId = ZoneId.systemDefault()

/** A saved date as a date-time in the phone's zone. */
fun Double.appleToDateTime(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(appleToMillis()), zone())
/** A saved date as its calendar day in the phone's zone. */
fun Double.appleToDate(): LocalDate = appleToDateTime().toLocalDate()
/** A calendar day (its start) as a saved date. */
fun LocalDate.toApple(): Double = startMillis().millisToApple()
fun LocalDate.startMillis(): Long = atStartOfDay(zone()).toInstant().toEpochMilli()
fun LocalDateTime.toApple(): Double = atZone(zone()).toInstant().toEpochMilli().millisToApple()
fun Long.millisToDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone()).toLocalDate()
fun Long.millisToDateTime(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), zone())

// MARK: - numbers the Swift way

/** Swift `.rounded()`: halves round away from zero (Kotlin's `round` rounds halves to even). */
fun Double.rounded(): Double = if (this < 0) -Math.floor(-this + 0.5) else Math.floor(this + 0.5)
fun Double.roundedInt(): Int = rounded().toInt()

// MARK: - day keys

/** "2026-10-23" - the key the set log and finished days are saved under (in the phone's zone). */
fun dateKey(d: LocalDate = LocalDate.now()): String = String.format(java.util.Locale.ROOT, "%04d-%02d-%02d", d.year, d.monthValue, d.dayOfMonth)
fun dateKey(millis: Long): String = dateKey(millis.millisToDate())

/** "2026-10-23" -> that day. */
fun keyDate(k: String): LocalDate? {
    val p = k.split("-").mapNotNull { it.toIntOrNull() }
    if (p.size != 3) return null
    return runCatching { LocalDate.of(p[0], p[1], p[2]) }.getOrNull()
}

fun addDays(d: LocalDate, n: Int): LocalDate = d.plusDays(n.toLong())
fun daysBetween(a: LocalDate, b: LocalDate): Int = ChronoUnit.DAYS.between(a, b).toInt()

// MARK: - the streak: 10 min at least once every 3 days keeps the fire lit

class AirStreak(
    /** calendar days the streak has been alive (0 = out) */
    val days: Int = 0,
    val best: Int = 0,
    /** the moment the fire goes out (epoch milliseconds) */
    val deadline: Long? = null,
    /** minutes trained today */
    val today: Double = 0.0,
) {
    val alive: Boolean get() = days > 0
    val keptToday: Boolean get() = today >= keep

    /** 1 = full fire, 0 = out. A full window is 3 days; training today tops it up. */
    fun air(now: Long = System.currentTimeMillis()): Double {
        val d = deadline ?: return 0.0
        if (!alive) return 0.0
        return max(0.0, min(1.0, (d - now) / 1000.0 / (window * 86_400.0)))
    }

    companion object {
        const val keep = 10.0       // minutes in a day that count
        const val window = 3        // at least once every 3 days (was 4 until 2026-10-27)

        /** The streak from the day log (`trained`: day key -> minutes), as it stands at `now`. */
        fun compute(trained: Map<String, Double>, now: Long = System.currentTimeMillis()): AirStreak {
            val today = now.millisToDate()
            val minutesToday = trained[dateKey(today)] ?: 0.0
            val kept = trained.filter { it.value >= keep }.keys.mapNotNull { keyDate(it) }.filter { !it.isAfter(today) }.sorted()
            if (kept.isEmpty()) return AirStreak(today = minutesToday)
            // Chains: two kept days at most 3 apart stay one streak.
            var start = kept[0]
            var best = 1
            for (i in 1 until kept.size) {
                if (daysBetween(kept[i - 1], kept[i]) > window) start = kept[i]
                best = max(best, daysBetween(start, kept[i]) + 1)
            }
            val deadline = addDays(kept.last(), window + 1).startMillis()   // goes out at midnight, 3 days after the last kept day
            var days = 0
            var dl: Long? = null
            if (now < deadline) {
                days = daysBetween(start, today) + 1
                dl = deadline
            }
            return AirStreak(days = days, best = max(best, days), deadline = dl, today = minutesToday)
        }
    }
}
