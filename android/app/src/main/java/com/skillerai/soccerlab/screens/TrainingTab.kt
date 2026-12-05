package com.skillerai.soccerlab.screens

// TRAINING tab (SOCCER LAB, 2026-11-12; three parts since 2026-11-15).
//   PLAN     this week's calendar, the session for the picked day (built from onboarding: a warm-up, ball work every
//            player does, and drills for the player's position, LabPlan), the Fix List from Film.
//            2026-12-03: the player's own match day (Answers.matchDay, set under the calendar) reshapes the week:
//            match-day routine, a light session the day before, a home recovery day the day after (LabPlan.kind).
//   DRILLS   tools (voice drills, library, Coach), ready-made sessions, quick drills by skill (TrainingHub.kt).
//   FITNESS  the live GPS run, workouts, fitness drills and the free session logger (TrainingHub.kt).
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.MainActivity
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.Reminders
import com.skillerai.soccerlab.core.refreshFromPlan
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.DAYS
import com.skillerai.soccerlab.data.Drill
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.LabPlan
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.ProSession
import com.skillerai.soccerlab.data.appleToDate
import com.skillerai.soccerlab.data.dateKey
import com.skillerai.soccerlab.data.dateOf
import com.skillerai.soccerlab.data.todayKey
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.FullScreen
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.LabPanel
import com.skillerai.soccerlab.ui.LabRing
import com.skillerai.soccerlab.ui.LocalPages
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.Pages
import com.skillerai.soccerlab.ui.ScreenTitle
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.TabHeader
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.labSkillColor
import com.skillerai.soccerlab.ui.press
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.time.temporal.WeekFields
import kotlin.math.max

/**
 * Hooks for the screens that live outside the Training tab (set them where MainTabs is built):
 * `openCoach` = the Coach full-screen (Nav.shared.coach = true), `openNutrition` = switch to the Nutrition tab.
 */
object TrainingLinks {
    var openCoach: (() -> Unit)? = null
    var openNutrition: (() -> Unit)? = null
}

/** "Monday" in the app's language, from the plan's day key ("Mon") (Swift `weekdayName`). */
internal fun trWeekday(day: String): String {
    val i = DAYS.indexOf(day)
    if (i < 0) return day
    val d = java.time.DayOfWeek.of(i + 1)
    return d.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Lang.locale).replaceFirstChar { it.titlecase(Lang.locale) }
}

/** A date in the phone's best pattern for the skeleton ("EEEEdMMMM"), in the app's language. */
internal fun bestDate(skeleton: String, d: TemporalAccessor): String = runCatching {
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Lang.locale, skeleton), Lang.locale).format(d)
}.getOrDefault(d.toString())

private val readyList = listOf(
    Triple("eat", "fork.knife", "Eat a carb meal 3 to 4 hours before"),
    Triple("water", "drop.fill", "Drink water through the day"),
    Triple("kit", "bag.fill", "Kit packed: boots, shin pads, water bottle"),
    Triple("early", "clock.fill", "Get there early, 45 to 60 minutes before"),
    Triple("picture", "sparkles", "Picture three things you will do well"),
)

@Composable
fun TrainingTab() {
    val pages = remember { Pages() }
    pages.Host { TrainingRoot() }
}

@Composable
private fun TrainingRoot() {
    val store = AppStore.shared
    val lab = Lab.shared
    // The day whose session is showing ("Mon".."Sun"); today when the tab opens.
    var day by remember { mutableStateOf(todayKey()) }
    var part by remember { mutableStateOf(TrainingPart.plan) }
    var running by remember { mutableStateOf(false) }
    // Today's session, drill after drill (SessionRun). Snapshot of what is left when it starts.
    var sessionRun by remember { mutableStateOf<List<Drill>?>(null) }
    // Days the player chose "Train anyway" on (this visit only).
    var trainAnyway by remember { mutableStateOf(setOf<String>()) }
    // Pre-match checklist ticks, "2026-12-03:eat,2026-12-03:kit" (only today's count).
    var readyRaw by remember { mutableStateOf(Prefs.string("lab.mymatch.ready") ?: "") }

    val date = dateOf(day)
    val isToday = day == todayKey()
    val plan = LabPlan.session(store.answers, date)
    fun kind(d: String) = LabPlan.kind(d, store.answers)
    fun isRest(d: String): Boolean { val k = kind(d); return k == LabPlan.DayKind.rest || k == LabPlan.DayKind.afterMatch }
    val trainedToday = run {
        val easy = LabPlan.recovery(date).map { it.id }.toSet()
        isToday && plan.any { lab.isDone(it.id) && !easy.contains(it.id) }
    }
    val fixes = lab.fixList.filter { Library.shared.has(it) }.map { Library.shared.drill(it) }

    fun startRun(drills: List<Drill>) { sessionRun = drills.filter { !lab.isDone(it.id) } }

    Page {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            TabHeader("Training")
            TrainingPartPicker(part) { part = it }
            when (part) {
                TrainingPart.plan -> {
                    WeekBlock(day, { day = it }, { kind(it) }, { isRest(it) })
                    if (kind(day) == LabPlan.DayKind.match) {
                        MatchRoutine(date, isToday, readyRaw, { readyRaw = it; Prefs.set("lab.mymatch.ready", it) }) { startRun(LabPlan.matchWarmup()) }
                    } else if (isRest(day) && !trainAnyway.contains(day) && !trainedToday) {
                        Recovery(day, date, isToday, kind(day) == LabPlan.DayKind.afterMatch) { trainAnyway = trainAnyway + day }
                    } else {
                        SessionBlock(day, date, isToday, plan, kind(day) == LabPlan.DayKind.sharpen) { startRun(LabPlan.session(store.answers)) }
                    }
                    if (fixes.isNotEmpty()) FixList(fixes)
                }
                TrainingPart.drills -> TrainingDrillsPart()
                TrainingPart.fitness -> TrainingFitnessPart(runCard = { RunCard { running = true } }, free = { FreeBlock() })
            }
        }
    }
    if (running) FullScreen(onDismiss = { running = false }) { RunView { running = false } }
    sessionRun?.let { list -> FullScreen(onDismiss = { sessionRun = null }) { SessionRun(list) { sessionRun = null } } }
}

// MARK: this week

@Composable
private fun WeekBlock(day: String, onDay: (String) -> Unit, kind: (String) -> LabPlan.DayKind, isRest: (String) -> Boolean) {
    val store = AppStore.shared
    val lab = Lab.shared
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Disp(trf("WEEK %d", lab.week()), size = 24f)
            Spacer(Modifier.weight(1f))
            T(bestDate("EEEEdMMMM", LocalDate.now()), F.round(14f, W.semibold), C.muted, verbatim = true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (d in DAYS) Box(Modifier.weight(1f)) { DayPill(d, day, onDay, kind(d), isRest(d)) }
        }
        MatchPicker(store)
    }
}

/**
 * "Match day: Saturday · Change": the player's own weekly match (not the Matchday films). The plan works around
 * it: match-day routine, a light session the day before, recovery the day after.
 */
@Composable
private fun MatchPicker(store: AppStore) {
    val m = LabPlan.matchDay(store.answers)
    var open by remember { mutableStateOf(false) }
    val tint = if (m == null) C.muted else C.gold
    fun setMatch(d: String?) {
        if (store.answers.matchDay == d) return
        store.answers = store.answers.copy(matchDay = d)
        Haptics.play(Haptic.stud)
        MainActivity.current?.let { Reminders.refreshFromPlan(it) }   // reminders follow the plan
    }
    val shape = RoundedCornerShape(16.dp)
    Box {
        Row(
            Modifier.fillMaxWidth().press(Haptic.stud) { open = true }.clip(shape).background(C.char800).border(1.dp, C.line, shape)
                .padding(top = 8.dp, bottom = 8.dp, start = 8.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(trainingIcon("soccerball"), null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                T(
                    if (m != null) trf("Match day: %s", trWeekday(m)) else tr("Got a match this week?"),
                    F.round(15f, W.bold), C.creme, verbatim = true, maxLines = 1,
                )
                T(
                    if (m == null) "Pick the day and your plan works around it." else "Light session the day before, rest the day after.",
                    F.round(12f, W.semibold), C.muted, maxLines = 1,
                )
            }
            T(if (m == null) "Set" else "Change", F.round(14f, W.bold), C.brandHi)
            Icon(Icons.Filled.UnfoldMore, null, tint = C.brandHi, modifier = Modifier.size(16.dp))
        }
        DropdownMenu(open, { open = false }, containerColor = C.char800) {
            DropdownMenuItem(text = { T("No match", F.round(16f), if (m == null) C.brandHi else C.creme) }, onClick = { open = false; setMatch(null) })
            for (d in DAYS) {
                DropdownMenuItem(
                    text = { T(trWeekday(d), F.round(16f), if (m == d) C.brandHi else C.creme, verbatim = true) },
                    onClick = { open = false; setMatch(d) },
                )
            }
        }
    }
}

@Composable
private fun DayPill(d: String, picked: String, onDay: (String) -> Unit, kind: LabPlan.DayKind, restDay: Boolean) {
    val store = AppStore.shared
    val whenDay = dateOf(d)
    val trained = (store.trained[dateKey(whenDay)] ?: 0.0) >= 1
    val today = d == todayKey()
    val isPicked = d == picked
    val future = whenDay.isAfter(LocalDate.now())
    val match = kind == LabPlan.DayKind.match
    val rest = !trained && restDay
    val icon = if (match) "soccerball" else if (trained) "checkmark.circle.fill" else if (rest) "moon.zzz.fill" else "circle.fill"
    val tint = if (match) (if (isPicked) Color.White else C.gold)
    else if (trained) (if (isPicked) Color.White else C.brand)
    else if (rest) (if (isPicked) Color.White else C.muted)
    else (if (today) C.brandHi else Color.Transparent)
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth()
            .press(Haptic.stud) { onDay(d) }
            .then(if (isPicked) Modifier.shadow(12.dp, shape, ambientColor = C.brand.copy(alpha = 0.65f), spotColor = C.brand.copy(alpha = 0.65f)) else Modifier)
            .clip(shape)
            .background(if (isPicked) Brush.verticalGradient(listOf(C.brandHi, C.brand)) else Brush.verticalGradient(listOf(C.char800, C.char800)))
            .border(if (today) 1.5.dp else 1.dp, if (today) C.brandHi else C.line, shape)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        T(d.take(1), F.round(12f, W.bold), if (isPicked) Color.White else C.muted, verbatim = true)
        T("${whenDay.dayOfMonth}", F.round(17f, W.bold), if (isPicked) Color.White else if (future) C.muted else C.creme, verbatim = true)
        Box(Modifier.height(14.dp), contentAlignment = Alignment.Center) {
            Icon(trainingIcon(icon), null, tint = tint, modifier = Modifier.size(if (match || trained || rest) 13.dp else 6.dp))
        }
    }
}

// MARK: the day's session

@Composable
private fun SessionBlock(day: String, date: LocalDate, isToday: Boolean, list: List<Drill>, light: Boolean, onStart: () -> Unit) {
    val store = AppStore.shared
    val lab = Lab.shared
    val doneCount = if (isToday) list.count { lab.isDone(it.id) } else 0
    val minutes = list.sumOf { it.min }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabKicker(
            if (light) (if (isToday) tr("TODAY · MATCH TOMORROW") else trf("%s · MATCH TOMORROW", trWeekday(day).uppercase()))
            else if (isToday) tr("TODAY'S SESSION") else trf("%s'S SESSION", trWeekday(day).uppercase()),
        )
        LabPanel {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    LabRing(doneCount.toDouble(), max(1, list.size).toDouble(), Modifier.size(62.dp)) {
                        T("$doneCount/${list.size}", F.round(15f, W.bold), C.creme, verbatim = true)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // the day's agenda, big (2026-11-19): "Passing & First Touch", not just "Midfielder session"
                        T(
                            if (light) tr("SHORT AND SHARP") else trf("%s PROGRAM", tr(LabPlan.group(store.answers.position)).uppercase()),
                            F.round(12f, W.heavy).copy(letterSpacing = 1.2.sp), if (light) C.gold else C.brandHi, verbatim = true,
                        )
                        T(LabPlan.dayTitle(store.answers, date), F.system(25f, W.heavy), C.creme, maxLines = 2, verbatim = true)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Schedule, null, tint = C.muted, modifier = Modifier.size(15.dp))
                            T("${trf("%d min", minutes)} · ${plural("%d drills", list.size)}", F.round(14f, W.semibold), C.muted, verbatim = true)
                        }
                    }
                }
                if (light) {
                    T("Match tomorrow, so keep it easy: a few clean touches, no hard running. Save your legs.", F.round(14f, W.semibold), C.creme2)
                }
                if (isToday && doneCount < list.size) {
                    GameButton(
                        if (doneCount == 0) "Start Session" else "Continue Session", Modifier.height(56.dp), icon = Icons.Filled.PlayArrow,
                        feel = Haptic.kick, onClick = onStart,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (d in list) LabDrillRow(d, canTick = isToday)
                }
                if (!isToday) {
                    T("You can train these on the day itself.", F.round(13f, W.semibold), C.muted)
                } else if (doneCount == list.size && list.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Verified, null, tint = C.gold, modifier = Modifier.size(18.dp))
                        T("Session done. Nice work.", F.round(15f, W.bold), C.gold)
                    }
                }
            }
        }
    }
}

// MARK: recovery day

/**
 * A recovery day, all at home (2026-12-03): a few easy things to do, and five stretches and gentle core drills
 * that change from one recovery day to the next (LabPlan.recovery). The day after a match is always one.
 */
@Composable
private fun Recovery(day: String, date: LocalDate, isToday: Boolean, afterMatch: Boolean, onTrainAnyway: () -> Unit) {
    val store = AppStore.shared
    val n = store.answers.trainingDaysPerWeek
    val light = LabPlan.recovery(date)
    val minutes = light.sumOf { it.min }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabKicker(if (isToday) tr("TODAY · RECOVERY DAY") else trf("%s · RECOVERY DAY", trWeekday(day).uppercase()))
        LabPanel {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(62.dp).clip(CircleShape).background(C.brand.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(trainingIcon("moon.zzz.fill"), null, tint = C.brandHi, modifier = Modifier.size(28.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Disp("RECOVERY DAY", size = 22f)
                        T(
                            if (afterMatch) tr("You played yesterday. Today your legs recover. Everything here is done at home.")
                            else if (n >= 7) tr("Today your body gets stronger. Everything here is done at home.")
                            else trf("You train %d days a week. Today your body gets stronger. Everything here is done at home.", n),
                            F.round(14f, W.semibold), C.muted, verbatim = true,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (t in LabPlan.recoveryTips(date)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Icon(trainingIcon(t.first), null, tint = C.creme2, modifier = Modifier.size(18.dp))
                            T(t.second, F.round(15f, W.semibold), C.creme2)
                        }
                    }
                }
                if (light.isNotEmpty()) {
                    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(trf("EASY STRETCHES AT HOME · ABOUT %d MIN", minutes), F.round(12f, W.bold).copy(letterSpacing = 1.sp), C.muted, verbatim = true)
                        T("No ball, no kit, no pitch. Just a bit of floor.", F.round(13f, W.semibold), C.muted)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (d in light) LabDrillRow(d, canTick = isToday)
                    }
                }
                GameButton("Train anyway", tint = Tint.charcoal, icon = trainingIcon("figure.soccer"), onClick = onTrainAnyway)
            }
        }
    }
}

// MARK: match day

/** The player's own match (2026-12-03): warm up, get ready, then cool down and refuel. */
@Composable
private fun MatchRoutine(date: LocalDate, isToday: Boolean, readyRaw: String, setReady: (String) -> Unit, onWarmup: () -> Unit) {
    val lab = Lab.shared
    val warm = LabPlan.matchWarmup()
    val cool = LabPlan.coolDown(date)
    val warmDone = if (isToday) warm.count { lab.isDone(it.id) } else 0
    val day = com.skillerai.soccerlab.data.todayKey(date)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabKicker(if (isToday) tr("TODAY · MATCH DAY") else trf("%s · MATCH DAY", trWeekday(day).uppercase()))
        LabPanel {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(62.dp).clip(CircleShape).background(C.gold.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(trainingIcon("soccerball"), null, tint = C.gold, modifier = Modifier.size(30.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Disp("MATCH DAY", size = 22f)
                        T("No training today. Warm up well, play hard, then recover.", F.round(14f, W.semibold), C.muted)
                    }
                }

                MatchStep(1, "WARM-UP BEFORE KICK-OFF", "About 15 minutes. Easy, then a little faster.")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { for (d in warm) LabDrillRow(d, canTick = isToday) }
                if (isToday && warmDone < warm.size) {
                    GameButton(if (warmDone == 0) "Start Warm-up" else "Continue Warm-up", icon = Icons.Filled.PlayArrow, feel = Haptic.kick, onClick = onWarmup)
                }

                MatchStep(2, "GET READY", if (isToday) "Tick them off as you go." else "On the day, tick them off as you go.")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (r in readyList) ReadyRow(r.first, r.second, r.third, isToday, readyRaw, setReady)
                }

                MatchStep(3, "AFTER THE MATCH", "Cool down, then refuel.")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (t in listOf(
                        "drop.fill" to "Drink water straight away, and keep sipping",
                        "fork.knife" to "Eat protein and carbs within 30 to 60 minutes",
                        "bed.double.fill" to "Sleep 8 to 10 hours tonight",
                    )) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Icon(trainingIcon(t.first), null, tint = C.creme2, modifier = Modifier.size(18.dp))
                            T(t.second, F.round(15f, W.semibold), C.creme2)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { for (d in cool) LabDrillRow(d, canTick = isToday) }
                GameButton("What to eat today", tint = Tint.charcoal, icon = trainingIcon("fork.knife")) { TrainingLinks.openNutrition?.invoke() }
            }
        }
    }
}

@Composable
private fun MatchStep(n: Int, title: String, line: String) {
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(C.gold), contentAlignment = Alignment.Center) {
            T("$n", F.round(14f, W.heavy), Color.Black, verbatim = true)
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            T(title, F.round(13f, W.heavy).copy(letterSpacing = 1.1.sp), C.creme)
            T(line, F.round(12f, W.semibold), C.muted)
        }
    }
}

@Composable
private fun ReadyRow(id: String, icon: String, text: String, isToday: Boolean, readyRaw: String, setReady: (String) -> Unit) {
    val prefix = dateKey()
    val key = "$prefix:$id"
    val ticks = readyRaw.split(",").filter { it.isNotEmpty() }
    val on = isToday && ticks.contains(key)
    val tint = if (on) C.muted else C.gold
    Row(
        Modifier.fillMaxWidth().press(Haptic.stud) {
            if (!isToday) return@press
            // keep only today's ticks
            val list = ticks.filter { it.startsWith(prefix) }.toMutableList()
            if (on) list.removeAll { it == key } else list.add(key)
            setReady(list.joinToString(","))
        }.clip(RoundedCornerShape(16.dp)).background(C.char850).padding(vertical = 6.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(trainingIcon(icon), null, tint = tint, modifier = Modifier.size(17.dp))
        }
        T(
            text, F.round(15f, W.semibold).copy(textDecoration = if (on) TextDecoration.LineThrough else TextDecoration.None),
            if (on) C.muted else C.creme, Modifier.weight(1f),
        )
        if (isToday) {
            Icon(if (on) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null, tint = if (on) C.brand else C.muted, modifier = Modifier.size(26.dp))
        }
    }
}

// MARK: fix list

@Composable
private fun FixList(fixes: List<Drill>) {
    val lab = Lab.shared
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabKicker(tr("FIX LIST · FROM YOUR FILM"))
        LabPanel {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                T(trf("Do each one %d times and it leaves the list.", Lab.fixGoal), F.round(14f, W.semibold), C.muted, verbatim = true)
                for (d in fixes) LabDrillRow(d, note = trf("%d of %d done", lab.fixCount[d.id] ?: 0, Lab.fixGoal))
            }
        }
    }
}

// MARK: live run

@Composable
private fun RunCard(onRun: () -> Unit) {
    val lab = Lab.shared
    val weekStart = dateOf("Mon")
    val mine = lab.runs.filter { it.date.appleToDate() >= weekStart }
    val km = mine.sumOf { it.km }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabKicker(tr("RUNNING"))
        LabPanel {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(CircleShape).background(labSkillColor("Runs")), contentAlignment = Alignment.Center) {
                        Icon(trainingIcon("figure.run"), null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        T("Live run", F.round(18f, W.bold), C.creme)
                        T(
                            if (mine.isEmpty()) tr("Track distance, pace and your route with GPS.")
                            else trf("%s km this week", String.format(java.util.Locale.ROOT, "%.1f", km)) + " · " + plural("%d runs", mine.size),
                            F.round(14f, W.semibold), C.muted, verbatim = true,
                        )
                    }
                }
                GameButton("START A RUN", icon = trainingIcon("location.fill"), onClick = onRun)
                lab.runs.firstOrNull()?.let { last ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        T("Last run", F.round(13f, W.bold), C.creme2)
                        Spacer(Modifier.weight(1f))
                        T(
                            "${RunFormat.distance(last.meters)} km · ${RunFormat.time(last.seconds)} · ${RunFormat.pace(last.pace)} /km",
                            F.round(13f, W.semibold), C.muted, verbatim = true,
                        )
                    }
                }
            }
        }
    }
}

// MARK: free session

@Composable
private fun FreeBlock() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabKicker(tr("TRAINED ON YOUR OWN?"))
        GameButton("LOG A FREE SESSION", tint = Tint.charcoal, icon = Icons.Filled.PlayArrow) { FreeStart.request = FreeRequest(null) }
    }
}

/**
 * One drill: its skill's coloured icon, the name and dose (opens the drill page), and a play / tick on the right
 * (the drill is trained with the Start Drill timer on the drill page).
 */
@Composable
fun LabDrillRow(drill: Drill, note: String? = null, canTick: Boolean = true) {
    val pages = LocalPages.current
    val done = canTick && Lab.shared.isDone(drill.id)
    val tint = labSkillColor(drill.skill)
    val shade = if (done) C.muted else tint
    Row(
        Modifier.fillMaxWidth().press(Haptic.stud) { pages.push { DrillDetail(drill) } }
            .clip(RoundedCornerShape(16.dp)).background(C.char850).padding(top = 6.dp, bottom = 6.dp, start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(shade.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(trainingIcon(skillIcon(drill.skill)), null, tint = shade, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T(
                    drill.name, F.round(16f, W.bold).copy(textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None),
                    if (done) C.muted else C.creme, maxLines = 1,
                )
                T(note ?: (drill.reps + " · " + trf("%d min", drill.min)), F.round(13f, W.semibold), C.muted, maxLines = 1, verbatim = true)
            }
        }
        // 2026-11-18: no tick button. Drills are done with the Start Drill timer on the drill page.
        if (canTick) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Icon(
                    if (done) Icons.Filled.CheckCircle else Icons.Filled.PlayArrow, tr(if (done) "Train again" else "Start Drill"),
                    tint = if (done) C.brand else C.brandHi, modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

/** A ready-made session: pick a level, then tick its drills off. */
@Composable
fun LabSessionPage(session: ProSession) {
    val pages = LocalPages.current
    var level by remember { mutableStateOf("Club") }
    val lib = Library.shared
    val names = lib.levels.map { it.name }
    val index = max(0, names.indexOf(level))
    val rows = session.levels.getOrNull(index) ?: session.levels.lastOrNull() ?: emptyList()
    Page {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle(session.title, onBack = { pages.pop() })
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Disp(session.title.uppercase(), size = 32f)
                T(lib.levels.getOrNull(index)?.line ?: "", F.round(15f, W.semibold), C.muted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (n in names) {
                        Box(
                            Modifier.clip(CircleShape).background(if (n == level) C.brand else C.char800).press(Haptic.press) { level = n }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) { T(n, F.round(14f, W.bold), if (n == level) Color.White else C.creme2, maxLines = 1) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (r in rows) {
                        val d = lib.drill(r.id)
                        LabDrillRow(d, note = plural("%d sets", r.sets ?: 3) + " · ${d.reps} · " + trf("%d min", d.min))
                    }
                }
            }
        }
    }
}
