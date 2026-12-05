package com.skillerai.soccerlab.screens

// The drill library (notes/21, notes/22): a row = the setup picture + the name + one line; a drill page = the drill on
// the coach's board (it plays the drill), the gear, the steps, the keys, harder, the next rung.
// Since 2026-10-23 there's no Drills tab: the library opens as the DrillPicker when building a session or a day.
// (The video and the three.js 3D stage paths are not ported: no videos exist, the board is the picture.)
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.MainActivity
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.DAYS
import com.skillerai.soccerlab.data.Drill
import com.skillerai.soccerlab.data.GearPiece
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.roundedInt
import com.skillerai.soccerlab.data.todayKey
import com.skillerai.soccerlab.ui.BallGlyph
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.DrillBoard
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.LocalPages
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.ScreenTitle
import com.skillerai.soccerlab.ui.SearchField
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.WithDock
import com.skillerai.soccerlab.ui.gameCard
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

/**
 * The whole library to pick from: search, who, grouped by skill (sticky headers), easiest first.
 * Tap a row to add or remove it; the (i) opens the drill page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrillPicker(title: String, picked: Set<String>, toggle: (String) -> Unit, fitness: Boolean = false) {
    val pages = LocalPages.current
    val lib = Library.shared
    var query by remember { mutableStateOf("") }
    var who by remember { mutableStateOf("All") }
    // Skills = ball work, Fitness = no ball (2026-10-24). Opens on the session's own side.
    var side by remember { mutableStateOf(if (fitness) "Fitness" else "Skills") }

    val sided = lib.drills.filter { it.usesBall == (side == "Skills") }
    val pool = if (who == "All") sided else sided.filter { it.who == who }
    val list = lib.search(query, pool)
    val groups = list.groupBy { it.skill }
    // the Fitness side leads with its own groups (runs, core, agility, stretches), then footwork drills
    val lead = if (side == "Fitness") listOf("Runs", "Core", "Fitness", "Stretching") else emptyList()
    val order = (lead + lib.categories.filter { !lead.contains(it) }).filter { groups[it] != null }

    Page {
        WithDock(dock = {
            GameButton(if (picked.isEmpty()) tr("DONE") else trf("DONE · %d DRILLS", picked.size), large = true) { pages.pop() }
        }) {
            Column(Modifier.fillMaxSize()) {
                ScreenTitle(title, onBack = { pages.pop() })
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Segments(listOf("Skills", "Fitness"), side) { side = it }
                            SearchField(
                                query,
                                if (side == "Skills") trf("Search %d skill drills", sided.size) else trf("Search %d fitness drills", sided.size),
                                { query = it },
                            )
                            Segments(listOf("All", "Solo", "Partner", "Group"), who) { who = it }
                        }
                    }
                    if (list.isEmpty()) {
                        item {
                            T(
                                if (query.isEmpty()) tr("No drills here.") else trf("Nothing for \"%s\". Try \"wall\", \"turn\" or \"keeper\".", query),
                                F.round(16f), C.muted, Modifier.padding(30.dp), verbatim = true,
                            )
                        }
                    } else {
                        for (c in order) {
                            stickyHeader(key = "h-$c") { SkillHeader(c, groups[c]!!.size) }
                            items(groups[c]!!.size, key = { "d-$c-${groups[c]!![it].id}" }) { idx ->
                                val d = groups[c]!![idx]
                                val on = picked.contains(d.id)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        Modifier.weight(1f).press(Haptic.stud) {
                                            Haptics.play(if (on) Haptic.unlatch else Haptic.pop)
                                            toggle(d.id)
                                        },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(Modifier.weight(1f)) { DrillRow(d) }
                                        Icon(
                                            if (on) Icons.Filled.CheckCircle else Icons.Filled.Add, null,
                                            tint = if (on) C.brand else C.muted, modifier = Modifier.size(27.dp),
                                        )
                                    }
                                    Box(
                                        Modifier.width(44.dp).height(62.dp).press(Haptic.stud) { pages.push { DrillDetail(d) } }.padding(end = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.Info, null, tint = C.char600, modifier = Modifier.size(22.dp)) }
                                }
                            }
                            item(key = "gap-$c") { Spacer(Modifier.height(18.dp)) }
                        }
                        item(key = "end") { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }
}

/** A sticky skill header over its rows: the name in the bubble face + how many. */
@Composable
fun SkillHeader(title: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().background(C.char900).padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Disp(title.uppercase(), size = 22f)
        Spacer(Modifier.weight(1f))
        T("$count", F.round(15f, W.bold), C.muted, verbatim = true)
    }
}

/** One row of the list: the setup picture, the name, one line. */
@Composable
fun DrillRow(drill: Drill) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Cover(drill, Modifier.size(74.dp).clip(RoundedCornerShape(14.dp)).border(2.dp, C.charInk, RoundedCornerShape(14.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            T(drill.name, F.round(18f, W.bold), C.creme, maxLines = 1)
            T(trf("%s · %s · %d min", drill.levelName, drill.who, drill.min), F.round(14f, W.semibold), C.muted, maxLines = 1, verbatim = true)
        }
    }
}

/** A drill's thumbnail: its flat board, else the icon ball (no videos exist; no Covers stills since 2026-10-30). */
@Composable
fun Cover(drill: Drill, modifier: Modifier = Modifier) {
    Box(modifier.background(C.char900), contentAlignment = Alignment.Center) {
        val board = drill.board
        if (board != null) DrillBoard(board, Modifier.fillMaxSize()) else BallGlyph(30.dp)
    }
}

/** A quiet capsule of choices (one picked, blue). */
@Composable
fun Segments(options: List<String>, pick: String, onPick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(C.char800).border(2.dp, C.charInk, CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (o in options) {
            val on = pick == o
            Box(
                Modifier.weight(1f).height(36.dp).clip(CircleShape).background(if (on) C.brand else Color.Transparent)
                    .press(Haptic.press) { onPick(o) },
                contentAlignment = Alignment.Center,
            ) {
                T(o.uppercase(), F.round(13f, W.bold).copy(letterSpacing = 1.sp), if (on) C.brandInk else C.creme, maxLines = 1)
            }
        }
    }
}

@Composable
fun DrillDetail(drill: Drill) {
    val pages = LocalPages.current
    // The Start Drill timer (2026-11-18).
    var timing by remember { mutableStateOf(false) }
    val lab = Lab.shared
    val done = lab.isDone(drill.id)

    Page {
        WithDock(dock = {
            // 2026-11-18: no more one-tap "Mark as done". The drill is trained with the timer and earns XP for the time.
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GameButton(if (done) "Train again" else "Start Drill", large = true, icon = Icons.Filled.PlayArrow, feel = Haptic.kick) { timing = true }
                if (done) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.CheckCircle, null, tint = C.brandHi, modifier = Modifier.size(14.dp))
                        T("Done today", F.round(13f, W.bold), C.brandHi)
                    }
                }
            }
        }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                // the drill, played on the coach's board; it fades into the page at both edges (no hard seam)
                Box(Modifier.fillMaxWidth().height(330.dp)) {
                    val board = drill.board
                    if (board != null) DrillBoard(board, Modifier.fillMaxSize(), playing = true)
                    else Box(Modifier.fillMaxSize().background(C.char900), contentAlignment = Alignment.Center) { BallGlyph(64.dp) }
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(40.dp).background(Brush.verticalGradient(listOf(C.char900, C.char900.copy(alpha = 0f)))))
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(40.dp).background(Brush.verticalGradient(listOf(C.char900.copy(alpha = 0f), C.char900))))
                }

                Column(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Disp(drill.name.uppercase(), size = 32f)
                        T(trf("%s · %s · %d min · %s", drill.levelName, drill.who, drill.min, drill.space), F.round(15f, W.semibold), C.muted, verbatim = true)
                    }

                    if (drill.kit.isNotEmpty()) Part("YOU NEED") { GearRow(drill.kit) }

                    Part("HOW TO DO IT") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            drill.how.forEachIndexed { i, step ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    T("${i + 1}", F.display(22f), C.brand, Modifier.width(20.dp), verbatim = true)
                                    T(step, F.round(18f), C.creme)
                                }
                            }
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(color = C.creme2)) { append(tr("Do it: ")) }
                                    withStyle(SpanStyle(color = C.brand)) { append(drill.reps) }
                                },
                                style = F.round(18f, W.bold), modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }

                    Part("KEYS") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (p in drill.points) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.padding(top = 9.dp).size(8.dp).clip(CircleShape).background(C.brand))
                                    T(p, F.round(17f), C.creme)
                                }
                            }
                        }
                    }

                    drill.progression?.let { h -> Part("HARDER") { T(h, F.round(17f), C.creme2) } }

                    Library.shared.next(drill)?.let { next ->
                        Row(
                            Modifier.fillMaxWidth().press(Haptic.stud) { pages.push { DrillDetail(next) } }.gameCard(padding = 10.dp, radius = 18.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Cover(next, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                T("NEXT UP", F.round(12f, W.bold).copy(letterSpacing = 1.sp), C.muted)
                                T(next.name.uppercase(), F.display(20f), C.creme, maxLines = 1)
                            }
                            Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.TopStart).fillMaxWidth().background(Brush.verticalGradient(listOf(C.char900.copy(alpha = 0.85f), C.char900.copy(alpha = 0f))))) {
                ScreenTitle("", onBack = { pages.pop() })
            }
        }
    }
    if (timing) {
        com.skillerai.soccerlab.ui.FullScreen(onDismiss = { timing = false }) { DrillTimer(drill, onClose = { timing = false }) }
    }
}

/** A labelled part of the drill page. */
@Composable
fun Part(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        T(title, F.round(13f, W.bold).copy(letterSpacing = 1.4.sp), C.muted)
        content()
    }
}

/** The equipment, each with its count ("5 cones"). No pictures exist: a plain symbol per piece. */
@Composable
fun GearRow(kit: List<GearPiece>) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        for (g in kit) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)).background(C.char850).border(2.dp, C.charInk, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    // a plain symbol instead of a letter (2026-11-13)
                    val l = g.label.lowercase()
                    val sym = if (l.contains("cone")) "cone.fill" else if (l.contains("ball")) "soccerball"
                    else if (l.contains("goal")) "sportscourt" else if (l.contains("wall")) "square.fill" else "checkmark"
                    Icon(trainingIcon(sym), null, tint = C.brandHi, modifier = Modifier.size(28.dp))
                }
                T(g.label, F.round(13f, W.semibold), C.creme2, Modifier.width(80.dp), maxLines = 2, align = TextAlign.Center)
            }
        }
    }
}

/** "Which day?": seven big day buttons. */
@Composable
fun DayPicker(pick: (String) -> Unit, title: String = "WHICH DAY?") {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Disp(title, size = 24f)
        DAYS.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (d in row) {
                    GameButton(d, Modifier.weight(1f), tint = if (d == todayKey()) Tint.brand else Tint.charcoal, feel = Haptic.pop) { pick(d) }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// MARK: - Start Drill timer (2026-11-18)

/** "3:07" (Swift `DrillTimer.clock`). */
internal fun drillClock(t: Double): String {
    val s = max(0, Math.floor(t).toInt())
    return String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60)
}

/**
 * The drill, trained for real: Start the clock when you begin, pause if you need to, Finish when you're done. XP is
 * worked out from the time trained and the drill's level (Lab.drillXP), then shown. Replaces the old "Mark as done".
 * Inside a session (SessionRun): `step` = "drill 2 of 6", `nextName` = the next drill's name, `onNext` = what to do
 * when this one is over (null earned = it was skipped). Alone, all three are null and the result screen closes.
 */
@Composable
fun DrillTimer(
    drill: Drill,
    step: Pair<Int, Int>? = null,
    nextName: String? = null,
    onNext: ((Lab.Earned?) -> Unit)? = null,
    onClose: () -> Unit,
) {
    val store = AppStore.shared
    // When the clock was last started (null = stopped), and the time banked before the last pause.
    var startedAt by remember { mutableStateOf<Long?>(null) }
    var banked by remember { mutableStateOf(0.0) }
    var earned by remember { mutableStateOf<Lab.Earned?>(null) }
    var quitting by remember { mutableStateOf(false) }
    // After Finish: the time trained, waiting for "How did it go?" (2026-11-20).
    var rating by remember { mutableStateOf<Double?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) { while (true) { delay(250); now = System.currentTimeMillis() } }
    DisposableEffect(Unit) {
        MainActivity.current?.keepScreenOn(true)
        onDispose { MainActivity.current?.keepScreenOn(false) }
    }

    val target = drill.min * 60.0
    // Before the clock has ever started: the page shows how to do the drill (2026-11-20, "show it first").
    val ready = startedAt == null && banked == 0.0
    val running = startedAt != null
    fun elapsed(at: Long): Double = banked + (startedAt?.let { (at - it) / 1000.0 } ?: 0.0)

    fun start() { startedAt = System.currentTimeMillis(); now = startedAt!!; Haptics.play(Haptic.stud) }
    fun pause() { banked = elapsed(System.currentTimeMillis()); startedAt = null }
    fun leave() { if (onNext != null) onNext(null) else onClose() }
    fun finish() {
        val t = elapsed(System.currentTimeMillis())
        startedAt = null
        banked = t
        if (t < Lab.minDrillSeconds) { leave(); return }
        rating = t
    }
    fun rated(quality: Double) {
        val t = rating ?: return
        val got = Lab.shared.complete(drill, store, t, quality)
        rating = null
        earned = got
        Haptics.play(Haptic.goal)
    }

    Box(Modifier.fillMaxSize().background(C.char900).systemBarsPadding()) {
        val e = earned
        val r = rating
        when {
            e != null -> TimerResult(drill, e, nextName, onNext, onClose)
            r != null -> TimerRate(drill, r, ::rated)
            ready -> TimerIntro(drill, step, onNext, onClose, onStart = ::start)
            else -> TimerClock(
                drill, step, onNext, elapsed(now), target, running,
                onClose = { if (elapsed(System.currentTimeMillis()) > 0) quitting = true else onClose() },
                onSkip = { onNext?.invoke(null) },
                onStart = ::start, onPause = ::pause, onFinish = ::finish,
            )
        }
    }
    if (quitting) {
        LabChoiceDialog(
            "Stop this drill?", "Your time only counts if you finish.",
            listOf(LabChoice("Finish and get my XP") { finish() }, LabChoice("Leave without saving", destructive = true) { onClose() }),
            cancel = "Keep training",
        ) { quitting = false }
    }
}

@Composable
private fun TimerTop(drill: Drill, step: Pair<Int, Int>?, onClose: () -> Unit, onSkip: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(C.char800).press(Haptic.press, onClose), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, tr("Close"), tint = C.creme, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.weight(1f))
        if (step != null) {
            T(trf("DRILL %d OF %d", step.first, step.second), F.round(13f, W.heavy).copy(letterSpacing = 1.2.sp), C.brandHi, verbatim = true)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(44.dp).press(Haptic.press, onSkip), contentAlignment = Alignment.Center) { T("Skip", F.round(15f, W.bold), C.muted) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Schedule, null, tint = C.muted, modifier = Modifier.size(15.dp))
                T(trf("%d min drill", drill.min), F.round(14f, W.bold), C.muted, verbatim = true)
            }
        }
    }
}

@Composable
private fun TimerClock(
    drill: Drill, step: Pair<Int, Int>?, onNext: ((Lab.Earned?) -> Unit)?, t: Double, target: Double, running: Boolean,
    onClose: () -> Unit, onSkip: () -> Unit, onStart: () -> Unit, onPause: () -> Unit, onFinish: () -> Unit,
) {
    val over = t >= target
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        TimerTop(drill, step, onClose, onSkip)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            T(drill.name.uppercase(), F.display(30f), C.creme, maxLines = 2, align = TextAlign.Center)
            T(drill.reps, F.round(15f, W.semibold), C.muted, align = TextAlign.Center)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 16.dp.toPx()
                    val tl = Offset(stroke / 2, stroke / 2)
                    val sz = Size(size.width - stroke, size.height - stroke)
                    drawArc(C.char800, 0f, 360f, false, tl, sz, style = Stroke(stroke))
                    val f = min(1.0, t / max(target, 1.0)).toFloat()
                    if (f > 0f) {
                        drawArc(
                            Brush.verticalGradient(listOf(C.brandHi, C.brand)), -90f, 360f * f, false, tl, sz,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // counts DOWN to zero, then counts the extra time up (2026-11-20)
                    T(if (over) "+" + drillClock(t - target) else drillClock(target - t), F.system(64f, W.heavy), if (over) C.gold else C.creme, maxLines = 1, verbatim = true)
                    T(if (over) tr("Full time! +5 XP bonus") else trf("%s trained", drillClock(t)), F.round(14f, W.bold), if (over) C.gold else C.muted, verbatim = true)
                }
            }
            val enough = t >= Lab.minDrillSeconds
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Bolt, null, tint = if (enough) C.brandHi else C.muted, modifier = Modifier.size(18.dp))
                T(
                    if (!enough) tr("Train 30 seconds to start earning XP") else trf("+%d XP so far", Lab.drillXP(drill, t)),
                    F.round(16f, W.heavy), if (enough) C.brandHi else C.muted, verbatim = true,
                )
            }
        }
        drill.points.firstOrNull()?.let { tip ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.char850).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Filled.Lightbulb, null, tint = C.gold, modifier = Modifier.size(20.dp))
                T(tip, F.round(15f, W.medium), C.creme2)
            }
        }
        Spacer(Modifier.weight(1f))
        if (!running && t == 0.0) {
            GameButton("Start", large = true, icon = Icons.Filled.PlayArrow, feel = Haptic.kick, onClick = onStart)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GameButton(
                    if (running) "Pause" else "Resume", Modifier.weight(1f).height(64.dp), tint = Tint.charcoal,
                    icon = if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                ) { if (running) onPause() else onStart() }
                GameButton("Finish", Modifier.weight(1f).height(64.dp), enabled = t >= Lab.minDrillSeconds, icon = Icons.Filled.Flag, feel = Haptic.goal, onClick = onFinish)
            }
        }
    }
}

/** See the drill first. */
@Composable
private fun TimerIntro(drill: Drill, step: Pair<Int, Int>?, onNext: ((Lab.Earned?) -> Unit)?, onClose: () -> Unit, onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TimerTop(drill, step, onClose) { onNext?.invoke(null) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(20.dp))) {
                val board = drill.board
                if (board != null) DrillBoard(board, Modifier.fillMaxSize(), playing = true)
                else Box(Modifier.fillMaxSize().background(C.char800), contentAlignment = Alignment.Center) { BallGlyph(56.dp) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T(drill.name.uppercase(), F.display(28f), C.creme, maxLines = 2)
                T("${drill.reps} · ${trf("%d min", drill.min)}", F.round(15f, W.semibold), C.muted, verbatim = true)
            }
            if (drill.setup.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    T("SET UP", F.round(12f, W.bold).copy(letterSpacing = 1.4.sp), C.muted)
                    T(drill.setup, F.round(16f), C.creme2)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                T("HOW TO DO IT", F.round(12f, W.bold).copy(letterSpacing = 1.4.sp), C.muted)
                drill.how.forEachIndexed { i, line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        T("${i + 1}", F.round(15f, W.heavy), C.brandHi, Modifier.width(18.dp), verbatim = true)
                        T(line, F.round(16f), C.creme)
                    }
                }
            }
        }
        GameButton("I'm ready. Start the timer", large = true, icon = Icons.Filled.PlayArrow, feel = Haptic.kick, onClick = onStart)
    }
}

private class RateOption(val title: String, val sub: String, val icon: String, val q: Double, val tint: Color)

/** How did it go? */
@Composable
private fun TimerRate(drill: Drill, t: Double, rated: (Double) -> Unit) {
    val base = Lab.drillXP(drill, t)
    val options = listOf(
        RateOption("Tough one", "Messy today, but I showed up.", "cloud.rain.fill", 0.6, C.muted),
        RateOption("Okay", "Some good reps, some rushed.", "hand.thumbsup.fill", 0.85, C.creme2),
        RateOption("Good", "Clean reps most of the time.", "checkmark.circle.fill", 1.0, C.brandHi),
        RateOption("Game speed", "Clean and fast, like a match.", "bolt.fill", 1.15, C.gold),
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        // Socco, the mascot, asks (2026-11-20: the mascot's name is Socco)
        SoccoSays(listOf("Nice work!", "How did that one go?"), 110.dp, Modifier.fillMaxWidth())
        T("HOW DID IT GO?", F.display(30f), C.creme)
        T("Be honest. Clean reps earn more XP than rushed ones.", F.round(15f, W.medium), C.muted)
        for (o in options) {
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier.fillMaxWidth().press(Haptic.stud) { rated(o.q) }.clip(shape).background(C.char850).border(1.dp, C.line, shape).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(o.tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(trainingIcon(o.icon), null, tint = o.tint, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    T(o.title, F.round(17f, W.bold), C.creme)
                    T(o.sub, F.round(13f, W.medium), C.muted)
                }
                T(trf("+%d XP", max(1, (base * o.q).roundedInt())), F.round(15f, W.heavy), o.tint, verbatim = true)
            }
        }
    }
}

@Composable
private fun TimerResult(drill: Drill, e: Lab.Earned, nextName: String?, onNext: ((Lab.Earned?) -> Unit)?, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Icon(
            Icons.Filled.Verified, null, tint = C.brand,
            modifier = Modifier.size(76.dp).shadow(24.dp, CircleShape, ambientColor = C.brand, spotColor = C.brand),
        )
        T("DRILL DONE", F.display(34f), C.creme)
        T(drill.name, F.round(17f, W.semibold), C.muted, align = TextAlign.Center)
        T(trf("+%d XP", e.total), F.system(56f, W.heavy), C.gold, verbatim = true)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.char850).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TimerLine("Time trained", drillClock(e.seconds))
            TimerLine("Drill XP", "+${e.drill}")
            if (e.session > 0) TimerLine("Today's session done", "+${e.session}")
        }
        Spacer(Modifier.weight(1f))
        if (onNext != null) {
            GameButton(if (nextName != null) trf("Next: %s", nextName) else tr("Finish session"), large = true, feel = Haptic.kick) { onNext(e) }
            if (nextName != null) T("End session", F.round(15f, W.bold), C.muted, Modifier.press { onClose() }.padding(12.dp))
        } else {
            GameButton("Done", large = true, onClick = onClose)
        }
    }
}

@Composable
private fun TimerLine(a: String, b: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(a, F.round(15f, W.semibold), C.creme2)
        Spacer(Modifier.weight(1f))
        T(b, F.round(16f, W.heavy), C.creme, verbatim = true)
    }
}

/** Socco, the mascot, with what it says (UI/Mascot.swift). */
@Composable
internal fun SoccoSays(lines: List<String>, size: Dp, modifier: Modifier = Modifier) {
    com.skillerai.soccerlab.ui.Mascot(lines, size, modifier)
}

// MARK: - Start Session (2026-11-19)

/**
 * Today's session in one go: the drills that are still to do, one timer after another. Each drill is a DrillTimer;
 * its result screen leads to the next drill, and the last one shows what the whole session earned.
 */
@Composable
fun SessionRun(drills: List<Drill>, onClose: () -> Unit) {
    var i by remember { mutableIntStateOf(0) }
    var xp by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableStateOf(0.0) }
    var done by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    if (finished || drills.isEmpty()) {
        Box(Modifier.fillMaxSize().background(C.char900).systemBarsPadding()) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Spacer(Modifier.weight(1f))
                val all = done == drills.size && done > 0
                SoccoSays(
                    if (all) listOf("That's the whole session!", "See you at the next one.") else listOf("Good work today.", "Come back for the rest."),
                    130.dp,
                )
                T(if (all) "SESSION DONE" else "SESSION OVER", F.display(34f), C.creme)
                T(trf("+%d XP", xp), F.system(56f, W.heavy), C.gold, verbatim = true)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.char850).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TimerLine("Drills trained", trf("%d of %d", done, drills.size))
                    TimerLine("Time trained", drillClock(seconds))
                }
                Spacer(Modifier.weight(1f))
                GameButton("Done", large = true, onClick = onClose)
            }
        }
    } else {
        key(drills[i].id) {
            DrillTimer(
                drills[i], step = (i + 1) to drills.size, nextName = if (i + 1 < drills.size) drills[i + 1].name else null,
                onNext = { got ->
                    if (got != null) { xp += got.total; seconds += got.seconds; done += 1 }
                    if (i + 1 < drills.size) i += 1 else finished = true
                },
                onClose = onClose,
            )
        }
    }
}
