package com.skillerai.soccerlab.screens

// TRAINING tab, Drills and Fitness parts (2026-11-15). The tab has three parts: PLAN (this week, today's session, the
// Fix List - TrainingTab.kt), DRILLS (tools, ready-made sessions, quick drills by skill) and FITNESS (live run,
// workouts, fitness drills, the free session logger). Plus the voice drills: the phone calls out moves or cone
// colours and the player reacts (TextToSpeech, on the phone, no internet).
import android.speech.tts.TextToSpeech
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.MainActivity
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Drill
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.LabPlan
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.PlanItem
import com.skillerai.soccerlab.data.ProSession
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.LocalPages
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.labSkillColor
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max

enum class TrainingPart(val title: String, val icon: String) {
    plan("Plan", "calendar"), drills("Drills", "soccerball"), fitness("Fitness", "bolt.fill")
}

@Composable
fun TrainingPartPicker(part: TrainingPart, onPick: (TrainingPart) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(C.char800).border(1.dp, C.line, CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (p in TrainingPart.values()) {
            val on = p == part
            Row(
                Modifier.weight(1f).height(40.dp).clip(CircleShape).background(if (on) C.brand else Color.Transparent)
                    .press(Haptic.stud) { onPick(p) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(trainingIcon(p.icon), null, tint = if (on) Color.White else C.creme2, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                T(p.title, F.round(14f, W.bold), if (on) Color.White else C.creme2, maxLines = 1)
            }
        }
    }
}

// MARK: - DRILLS

@Composable
fun TrainingDrillsPart() {
    val store = AppStore.shared
    val pages = LocalPages.current
    val lib = Library.shared
    var voice by remember { mutableStateOf<VoiceMode?>(null) }
    var skill by remember { mutableStateOf("For you") }

    val sessions = lib.technique + lib.hybrid
    // Ball-work skills (no-ball ones live under Fitness).
    val skills = listOf("For you") + lib.categories.filter { c ->
        !listOf("Fitness", "Runs", "Core", "Stretching").contains(c) && lib.drills.any { it.skill == c }
    }
    val quick: List<Drill> = if (skill == "For you") {
        val ids = LabPlan.focus(LabPlan.group(store.answers.position)) + LabPlan.core
        ids.distinct().filter { lib.has(it) }.map { lib.drill(it) }
    } else lib.drills.filter { it.skill == skill }.sortedBy { it.level }

    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LabKicker(tr("TRAINING TOOLS"))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { Tool("Live Callouts", "Voice-called moves, you react", "speaker.wave.2.fill", C.hex(0xFF9F43)) { voice = VoiceMode.moves } }
                Box(Modifier.weight(1f)) { Tool("Cone Reaction", "Hands-free colour calls", "cone.fill", C.hex(0x2BB673)) { voice = VoiceMode.cones } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    Tool("Drill Library", trf("Every drill, %d of them", lib.drills.size), "square.grid.2x2.fill", C.brand) { pages.push { LabDrillLibrary() } }
                }
                Box(Modifier.weight(1f)) { Tool("Ask Socco", "Ask anything", "sparkles", C.hex(0xA78BFA)) { TrainingLinks.openCoach?.invoke() } }
            }
        }

        if (sessions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LabKicker(tr("READY-MADE SESSIONS"))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (s in sessions) SessionCard(s) { pages.push { LabSessionPage(s) } }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LabKicker(tr("QUICK DRILLS"))
                Spacer(Modifier.weight(1f))
                T("Browse all", F.round(14f, W.bold), C.brandHi, Modifier.press { pages.push { LabDrillLibrary() } }.padding(4.dp))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in skills) LabChip(s, s == skill) { skill = s }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (d in quick) LabDrillRow(d)
            }
        }
    }

    voice?.let { m ->
        com.skillerai.soccerlab.ui.FullScreen(onDismiss = { voice = null }) { VoiceDrill(m) { voice = null } }
    }
}

@Composable
private fun Tool(title: String, sub: String, icon: String, tint: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().heightIn(min = 124.dp).press(Haptic.stud, onClick).clip(shape).background(C.char800).border(1.dp, C.line, shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(tint), contentAlignment = Alignment.Center) {
            Icon(trainingIcon(icon), null, tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, F.round(16f, W.bold), C.creme)
            T(sub, F.round(12f, W.semibold), C.muted, maxLines = 2)
        }
    }
}

@Composable
private fun SessionCard(s: ProSession, onClick: () -> Unit) {
    val store = AppStore.shared
    val level = Math.min(Math.max(store.trainingLevel, 0), Math.max(0, s.levels.size - 1))
    val items = s.items(level)
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.width(210.dp).height(172.dp).press(Haptic.stud, onClick).clip(shape).background(C.char800).border(1.dp, C.line, shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        T(if (s.kind == "hybrid") "SOCCER + FITNESS" else "TECHNIQUE", F.round(10f, W.heavy).copy(letterSpacing = 1.sp), C.brandHi)
        T(s.title, F.round(17f, W.bold), C.creme, maxLines = 2)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(trainingIcon("square.grid.2x2.fill"), null, tint = C.muted, modifier = Modifier.size(13.dp))
            T(com.skillerai.soccerlab.core.plural("%d drills", items.size), F.round(12f, W.semibold), C.muted, verbatim = true, maxLines = 1)
            Icon(trainingIcon("clock"), null, tint = C.muted, modifier = Modifier.size(13.dp))
            T(trf("%d min", s.minutes(level)), F.round(12f, W.semibold), C.muted, verbatim = true, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(38.dp).clip(CircleShape).background(C.brand), contentAlignment = Alignment.Center) {
            T("Start session", F.round(14f, W.bold), Color.White)
        }
    }
}

/** A filter chip (shared by Drills and Fitness). */
@Composable
fun LabChip(label: String, on: Boolean, action: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (on) C.brand else C.char800).press(Haptic.stud, action).padding(horizontal = 14.dp, vertical = 9.dp),
    ) { T(label, F.round(14f, W.bold), if (on) Color.White else C.creme2, maxLines = 1) }
}

// MARK: - FITNESS

@Composable
fun TrainingFitnessPart(runCard: @Composable () -> Unit, free: @Composable () -> Unit) {
    val pages = LocalPages.current
    val lib = Library.shared
    var kind by remember { mutableStateOf("All") }
    val kinds = listOf("Runs", "Fitness", "Core", "Stretching")
    val drills = lib.drills.filter { if (kind == "All") kinds.contains(it.skill) else it.skill == kind }
        .sortedWith(compareBy<Drill>({ it.skill }, { it.level }))

    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        runCard()
        if (lib.workouts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LabKicker(tr("WORKOUTS"))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (s in lib.workouts) {
                        SessionLink(s.title, "No ball needed", "bolt.fill", labSkillColor("Runs")) { pages.push { LabSessionPage(s) } }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LabKicker(tr("FITNESS DRILLS"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in listOf("All") + kinds.filter { k -> lib.drills.any { it.skill == k } }) LabChip(k, k == kind) { kind = k }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (d in drills) LabDrillRow(d)
            }
        }
        free()
    }
}

/** A tappable card: a coloured icon, a title, a line and a chevron (ready-made and workout sessions). */
@Composable
internal fun SessionLink(title: String, sub: String, icon: String, tint: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().press(Haptic.stud, onClick).clip(shape).background(C.char800).border(1.dp, C.line, shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
            Icon(trainingIcon(icon), null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, F.round(17f, W.bold), C.creme)
            T(sub, F.round(13f, W.semibold), C.muted)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(16.dp))
    }
}

// MARK: - voice drills

enum class VoiceMode(val title: String, val drillID: String, val steps: List<String>) {
    moves(
        "Live Callouts", "coach-calls",
        listOf(
            "Dribble in a small space, about 10 big steps square.",
            "When you hear a move, do it straight away.",
            "Keep the ball close and go again until the next call.",
            "Prop your phone up nearby so you can hear it.",
        ),
    ),
    cones(
        "Cone Reaction", "colour-cones",
        listOf(
            "Put 4 cones (red, blue, yellow, green) in a square, about 6 big steps across. Any 4 objects work: say which is which.",
            "Stand in the middle with the ball.",
            "When a colour is called, dribble round that cone and back to the middle.",
            "Be back before the next call.",
        ),
    ),
}

private val CALL_MOVES = listOf(
    "Cruyff turn", "Step-over", "Drag back", "Scissors", "Inside cut", "Outside cut",
    "Sole roll", "Stop and go", "Fake shot", "Burst", "La croqueta", "Hop turn",
)
private val CALL_COLOURS = listOf("Red" to C.hex(0xE5484D), "Blue" to C.hex(0x1E78FF), "Yellow" to C.hex(0xF5C542), "Green" to C.hex(0x2BB673))
private val CALL_PACES = listOf("Easy" to 6.0, "Medium" to 4.0, "Hard" to 3.0)

/** The phone calls out a move (Coach calls) or a cone colour (Colour cones) every few seconds; the player reacts. */
@Composable
fun VoiceDrill(mode: VoiceMode, onClose: () -> Unit) {
    val store = AppStore.shared
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var minutes by remember { mutableIntStateOf(4) }
    var pace by remember { mutableIntStateOf(1) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var call by remember { mutableStateOf("") }
    var left by remember { mutableIntStateOf(0) }
    var calls by remember { mutableIntStateOf(0) }
    val loop = remember { arrayOfNulls<Job>(1) }
    val ttsReady = remember { booleanArrayOf(false) }
    val tts = remember { TextToSpeech(context) { status -> ttsReady[0] = status == TextToSpeech.SUCCESS } }
    DisposableEffect(Unit) {
        onDispose {
            loop[0]?.cancel()
            tts.stop(); tts.shutdown()
            MainActivity.current?.keepScreenOn(false)
        }
    }

    /** Calls are spoken in the app's language, the same words the screen shows. */
    fun say(text: String) {
        if (!ttsReady[0]) return
        val local = mapOf("de" to Locale("de", "DE"), "nl" to Locale("nl", "NL"), "pt" to Locale("pt", "BR"), "es" to Locale("es", "ES"),
            "fr" to Locale("fr", "FR"), "it" to Locale("it", "IT"))[Lang.code]
        var r = tts.setLanguage(local ?: Locale.UK)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) r = tts.setLanguage(Locale.UK)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.US)
        tts.speak(tr(text), TextToSpeech.QUEUE_FLUSH, null, "call")
    }

    fun stop() {
        loop[0]?.cancel()
        loop[0] = null
        if (running) { running = false; call = "" }
        tts.stop()
        MainActivity.current?.keepScreenOn(false)
    }

    fun finish() {
        running = false
        finished = true
        call = ""
        say("Time. Well done.")
        Haptics.play(Haptic.goal)
        MainActivity.current?.keepScreenOn(false)
        if (Library.shared.has(mode.drillID)) {
            Lab.shared.complete(Library.shared.drill(mode.drillID), store, (minutes * 60).toDouble())
        } else {
            store.logDrill(PlanItem(mode.drillID), (minutes * 60).toDouble())
        }
    }

    fun start() {
        MainActivity.current?.keepScreenOn(true)
        running = true
        finished = false
        calls = 0
        call = ""
        left = minutes * 60
        val gap = CALL_PACES[pace].second
        val total = (minutes * 60).toDouble()
        loop[0] = scope.launch {
            say("Get ready")
            delay(2000)
            val began = System.currentTimeMillis()
            var next = 0.0
            var last = ""
            while (isActive) {
                val t = (System.currentTimeMillis() - began) / 1000.0
                left = max(0, Math.ceil(total - t).toInt())
                if (t >= total) break
                if (t >= next) {
                    val pool = if (mode == VoiceMode.moves) CALL_MOVES else CALL_COLOURS.map { it.first }
                    var c = pool.random()
                    while (c == last && pool.size > 1) c = pool.random()
                    last = c
                    call = c
                    calls += 1
                    say(c)
                    Haptics.play(Haptic.kick)
                    next += gap
                }
                delay(150)
            }
            if (isActive) finish()
        }
    }

    Box(Modifier.fillMaxSize().background(C.char900).systemBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Disp(mode.title.uppercase(), size = 30f)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(40.dp).clip(CircleShape).background(C.char800).press(Haptic.press) { stop(); onClose() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, tr("Close"), tint = C.creme, modifier = Modifier.size(18.dp))
                }
            }

            // the big picture: what's being called
            Column(
                Modifier.fillMaxWidth().heightIn(min = if (mode == VoiceMode.moves) 180.dp else 300.dp).clip(RoundedCornerShape(22.dp)).background(C.char800).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            ) {
                if (mode == VoiceMode.cones) {
                    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                        val offs = listOf(0 to -80, 90 to 0, 0 to 80, -90 to 0)
                        CALL_COLOURS.forEachIndexed { i, c ->
                            val lit = running && call == c.first
                            val sz by animateDpAsState(if (lit) 46.dp else 34.dp, label = "cone")
                            val alpha by animateFloatAsState(if (running && !lit) 0.35f else 1f, label = "coneAlpha")
                            Canvas(Modifier.offset(offs[i].first.dp, offs[i].second.dp).size(sz)) {
                                val w = size.width
                                if (lit) drawCircle(c.second.copy(alpha = 0.35f), w * 0.8f, Offset(w / 2, w / 2))
                                val p = Path().apply { moveTo(w / 2, w * 0.08f); lineTo(w * 0.95f, w * 0.88f); lineTo(w * 0.05f, w * 0.88f); close() }
                                drawPath(p, c.second.copy(alpha = alpha))
                            }
                        }
                        Box(Modifier.size(60.dp).clip(CircleShape).background(C.char800), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.SportsSoccer, null, tint = C.creme, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                val callColour = CALL_COLOURS.firstOrNull { it.first == call }?.second
                T(
                    if (running) (if (call.isEmpty()) tr("Get ready…") else tr(call).uppercase()) else if (finished) tr("DONE!") else tr("READY?"),
                    F.system(if (mode == VoiceMode.moves) 40f else 34f, W.heavy), if (mode == VoiceMode.cones) (callColour ?: C.creme) else C.creme,
                    align = TextAlign.Center, maxLines = 2, verbatim = true,
                )
                if (running) {
                    T(trf("%d:%02d left · %d calls", left / 60, left % 60, calls), F.round(15f, W.bold), C.muted, verbatim = true)
                } else if (finished) {
                    T(trf("%d calls in %d minutes. It's done for today.", calls, minutes), F.round(15f, W.semibold), C.creme2, align = TextAlign.Center, verbatim = true)
                }
            }

            if (!running && !finished) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabKicker(tr("HOW LONG"))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (m in listOf(2, 4, 6)) LabChip(trf("%d min", m), minutes == m) { minutes = m }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabKicker(tr("HOW FAST"))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CALL_PACES.forEachIndexed { i, p -> LabChip("${tr(p.first)} · ${p.second.toInt()} s", pace == i) { pace = i } }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabKicker(tr("HOW IT WORKS"))
                        mode.steps.forEachIndexed { i, s ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Box(Modifier.size(22.dp).clip(CircleShape).background(C.brandHi), contentAlignment = Alignment.Center) {
                                    T("${i + 1}", F.round(13f, W.heavy), C.char900, verbatim = true)
                                }
                                T(s, F.round(14f, W.semibold), C.creme2)
                            }
                        }
                    }
                }
            }

            if (running) GameButton("STOP", large = true, tint = Tint.charcoal) { stop() }
            else GameButton(if (finished) "GO AGAIN" else "START", large = true, feel = Haptic.kick) { start() }
        }
    }
}
