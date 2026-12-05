package com.skillerai.soccerlab.screens

// AI COACH (Screens/Coach.swift). A chat with an AI coach (Claude Haiku 5.5) that knows the player: position, goals,
// today's session, the Fix List from Film, this week's training and today's food. The app sends a short summary of that
// with each message to our server (supabase/functions/coach), which holds the AI key and a daily limit; the
// conversation itself stays on this phone. Needs a sign-in.
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.core.AICall
import com.skillerai.soccerlab.core.AIConsent
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.FilmRules
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.LabPlan
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.air
import com.skillerai.soccerlab.data.appleNow
import com.skillerai.soccerlab.data.appleToDate
import com.skillerai.soccerlab.data.dateOf
import com.skillerai.soccerlab.data.loadJson
import com.skillerai.soccerlab.data.newUuid
import com.skillerai.soccerlab.data.roundedInt
import com.skillerai.soccerlab.data.saveJson
import com.skillerai.soccerlab.data.toApple
import com.skillerai.soccerlab.ui.AIConsentCard
import com.skillerai.soccerlab.ui.AppBackground
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.SignInButtons
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Serializable
data class CoachMessage(
    val id: String = newUuid(),
    /** "user" or "assistant" */
    val role: String,
    val text: String,
    val date: Double = appleNow(),
) {
    val isUser: Boolean get() = role == "user"
}

object Coach {
    var messages by mutableStateOf<List<CoachMessage>>(loadJson<List<CoachMessage>>(KEY) ?: emptyList())
        private set
    var thinking by mutableStateOf(false)
        private set
    /** The last send failed: this says why, and the chat offers to try again. */
    var error by mutableStateOf<String?>(null)
        private set
    /** Messages left today, once the server has said. */
    var remaining by mutableStateOf<Int?>(null)
        private set

    private const val KEY = "coach.chat.v1"
    private const val keep = 60

    /** The player agreed to send their messages and training summary to the AI company (one yes for all AI features). */
    val consented: Boolean get() = AIConsent.given
    fun consent(yes: Boolean) = AIConsent.set(yes)

    /** Ask something new, or with no text, try the last question again. */
    suspend fun send(text: String? = null, store: AppStore) {
        if (thinking || !consented) return
        val t = text?.trim()
        if (!t.isNullOrEmpty()) messages = messages + CoachMessage(role = "user", text = t.take(1500))
        if (messages.lastOrNull()?.isUser != true) return
        error = null
        thinking = true
        try {
            val history = JsonArray(messages.takeLast(16).map { m -> buildJsonObject { put("role", m.role); put("text", m.text) } })
            val body = buildJsonObject { put("messages", history); put("context", context(store)) }
            val data = AICall.post("coach", body, "coach")
            val obj = data as? JsonObject
            (obj?.get("remaining") as? JsonPrimitive)?.intOrNull?.let { remaining = it }
            val reply = (obj?.get("reply") as? JsonPrimitive)?.contentOrNull
            if (!reply.isNullOrEmpty()) {
                messages = messages + CoachMessage(role = "assistant", text = reply)
                Haptics.play(Haptic.pop)
            } else {
                error = tr("Couldn't reach Coach. Try again.")
            }
        } catch (e: AICall.Failure) {
            error = e.msg
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = tr("Couldn't reach Coach. Check your connection.")
        } finally {
            thinking = false
            save()
        }
    }

    fun clear() {
        messages = emptyList()
        error = null
        save()
    }

    /** Account deleted: the chat and the permission go too. */
    fun reset() {
        clear()
        consent(false)
        remaining = null
    }

    private fun save() {
        saveJson(KEY, messages.takeLast(keep))
    }

    /** What Coach knows about the player, in plain lines. Only what the app already keeps on the phone. */
    fun context(store: AppStore): String {
        val a = store.answers
        val lab = Lab.shared
        val lib = Library.shared
        val l = mutableListOf<String>()
        l += "Position: ${a.positionName}"
        a.foot?.let { l += "Strong foot: $it" }
        a.age?.let { l += "Age: $it" }
        a.level?.let { l += "Level: $it" }
        a.wants?.let { if (it.isNotEmpty()) l += "Wants from the app: ${it.joinToString(", ")}" }
        a.goal?.let { l += "Goal: $it" }
        if (a.fix.isNotEmpty()) l += "Said they want to improve: ${a.fix.joinToString(", ")}"
        l += "Usually trains: ${a.days.joinToString(", ")}, about ${a.minutes} min, ${a.with.lowercase()}"
        if (a.gear.isNotEmpty()) l += "Has: ${a.gear.joinToString(", ")}"
        l += "Today: ${StatsKit.date("EEEEdMMMM", LocalDate.now())}"

        val plan = LabPlan.today(a.position)
        if (plan.isNotEmpty()) {
            l += "Today's session: " + plan.joinToString("; ") { "${it.name} (${it.reps})${if (lab.isDone(it.id)) " - done" else ""}" }
        }
        val fixes = lab.fixList.filter { lib.has(it) }
        if (fixes.isNotEmpty()) {
            l += "Fix List from film: " + fixes.joinToString("; ") { "${lib.drill(it).name} (${lab.fixCount[it] ?: 0} of ${Lab.fixGoal} done)" }
        }
        for (r in lab.reviews.take(3)) {
            val whenText = StatsKit.date("dMMM", r.date.appleToDate())
            val ai = r.ai
            if (ai != null) {
                l += "AI film review \"${r.title}\" on $whenText: ${ai.action}, score ${ai.score}/100. To fix: " +
                    (if (ai.fixes.isEmpty()) "nothing" else ai.fixes.joinToString("; ") { it.title })
            } else {
                val found = r.mistakes.mapNotNull { FilmRules.find(it)?.label }
                l += "Film review \"${r.title}\" on $whenText: " + (if (found.isEmpty()) "nothing to fix" else found.joinToString(", "))
            }
        }
        l += "Training this week: ${store.minutesThisWeek} min. Streak: ${store.air.days} days."
        val weekStart = dateOf("Mon").toApple()
        val runs = lab.runs.filter { it.date >= weekStart }
        if (runs.isNotEmpty()) {
            l += "Running this week: ${String.format(Locale.US, "%.1f", runs.sumOf { it.km })} km in ${runs.size} runs"
        }
        val d = lab.fuelToday
        val t = lab.targets
        val kcal = d.entries.sumOf { it.kcal }
        val protein = d.entries.sumOf { it.protein }.roundedInt()
        // every drill in the app, by skill, so Coach recommends ones the player can open and follow
        val groups = lib.drills.groupBy { it.skill }
        val skills = lib.categories.filter { groups[it] != null } + groups.keys.filter { it !in lib.categories }.sorted()
        l += "Drills in the app, by skill: " + skills.joinToString(" | ") { s -> "$s: " + (groups[s] ?: emptyList()).joinToString(", ") { it.name } }
        l += "Food today: $kcal of ${t.kcal} kcal, $protein of ${t.protein} g protein, water ${d.water} of ${t.water} glasses"
        if (d.entries.isNotEmpty()) l += "Eaten today: " + d.entries.takeLast(8).joinToString(", ") { it.name }
        return l.joinToString("\n")
    }
}

// MARK: - the chat screen

private val coachStarters = listOf(
    "What should I train today?",
    "How do I fix what my film review found?",
    "What should I eat before a match?",
    "Plan my week for me",
)

@Composable
fun CoachView(onClose: () -> Unit) {
    val store = AppStore.shared
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val canChat = Account.signedIn && Coach.consented
    val listState = rememberLazyListState()
    val messages = Coach.messages

    fun ask(text: String) {
        val t = text.trim()
        if (t.isEmpty() || Coach.thinking || !canChat) return
        draft = ""
        Haptics.play(Haptic.stud)
        scope.launch { Coach.send(t, store) }
    }

    val itemCount = (if (messages.isEmpty()) 1 else 0) + messages.size + (if (Coach.thinking) 1 else 0) + (if (Coach.error != null) 1 else 0) + 1
    LaunchedEffect(itemCount) { listState.animateScrollToItem(itemCount - 1) }

    Box(Modifier.fillMaxSize()) {
        AppBackground()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            // header
            Row(
                Modifier.fillMaxWidth().background(C.char900.copy(alpha = 0.6f)).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CoachBadge(46.dp, talking = Coach.thinking)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    T("Socco", F.system(20f, W.bold), C.creme)
                    T(if (Coach.thinking) "Typing…" else "Your football buddy", F.round(13f, W.medium), if (Coach.thinking) C.brandHi else C.muted)
                }
                if (messages.isNotEmpty()) {
                    Box(Modifier.size(44.dp).plainTap { confirmClear = true }.semantics { contentDescription = tr("Clear chat") }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Delete, null, tint = C.muted, modifier = Modifier.size(18.dp))
                    }
                }
                Box(
                    Modifier.size(40.dp).background(C.char700, CircleShape).plainTap(onClose).semantics { contentDescription = tr("Close") },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, null, tint = C.creme, modifier = Modifier.size(16.dp)) }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (messages.isEmpty()) item("intro") { CoachIntro(store.answers.firstName, canChat) { ask(it) } }
                items(messages.size, key = { messages[it].id }) { CoachBubble(messages[it]) }
                if (Coach.thinking) item("thinking") {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CoachBadge(30.dp, talking = true)
                        Row(
                            Modifier.background(C.char800, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(color = C.brandHi, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            T("Socco is thinking…", F.round(14f, W.medium), C.muted)
                        }
                    }
                }
                Coach.error?.let { e ->
                    item("error") {
                        Row(
                            Modifier.fillMaxWidth().background(C.gold.copy(alpha = 0.10f), RoundedCornerShape(14.dp)).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.Error, null, tint = C.gold, modifier = Modifier.size(18.dp))
                            T(e, F.round(14f, W.semibold), C.creme2, Modifier.weight(1f), verbatim = true)
                            if (messages.lastOrNull()?.isUser == true && Coach.remaining != 0) {
                                T("Try again", F.round(14f, W.bold), C.brandHi, Modifier.plainTap { scope.launch { Coach.send(null, store) } })
                            }
                        }
                    }
                }
                item("end") { Spacer(Modifier.height(4.dp)) }
            }

            // bottom
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
            Column(
                Modifier.fillMaxWidth().background(C.char900.copy(alpha = 0.92f)).padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (Account.signedIn && !Coach.consented) {
                    AIConsentCard(onNo = onClose)
                } else if (canChat) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val shape = RoundedCornerShape(22.dp)
                        Box(
                            Modifier.weight(1f).background(C.char800, shape)
                                .border(1.dp, if (focused) C.brand.copy(alpha = 0.6f) else C.line, shape)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            if (draft.isEmpty()) T("Ask Socco…", F.round(16f, W.medium), C.muted)
                            BasicTextField(
                                draft, { draft = it }, maxLines = 5, textStyle = F.round(16f, W.medium).copy(color = C.creme),
                                cursorBrush = SolidColor(C.brand),
                                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                            )
                        }
                        val empty = draft.trim().isEmpty()
                        Box(
                            Modifier.size(44.dp).background(if (empty || Coach.thinking) C.char700 else C.brand, CircleShape)
                                .plainTap { ask(draft) }.semantics { contentDescription = tr("Send") },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.ArrowUpward, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        T("Socco can get things wrong. Not medical advice.", F.round(11f, W.medium), C.muted, Modifier.weight(1f))
                        Coach.remaining?.let { T(trf("%d left today", it), StatsKit.digits(F.round(11f, W.medium)), C.muted, verbatim = true) }
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        T(
                            "Sign in to talk to Socco. It keeps your chats safe and your daily messages fair.",
                            F.round(14f, W.medium), C.muted, align = TextAlign.Center,
                        )
                        SignInButtons()
                        Account.error?.let { T(it, F.round(13f, W.semibold), C.gold, verbatim = true) }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("Clear this chat?")) },
            text = { Text(tr("The messages are removed from this phone.")) },
            confirmButton = { TextButton({ confirmClear = false; Coach.clear() }) { Text(tr("Clear chat"), color = Color(0xFFFF6B5E)) } },
            dismissButton = { TextButton({ confirmClear = false }) { Text(tr("Cancel")) } },
        )
    }
}

@Composable
private fun CoachIntro(name: String, canChat: Boolean, ask: (String) -> Unit) {
    var line by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(3200); line = 1 - line } }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.background(C.char800, RoundedCornerShape(16.dp)).border(1.dp, C.line, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    T(
                        if (line == 0) trf("Hey %s! I'm Socco.", name) else tr("Ask me anything about your game."),
                        F.round(15f, W.semibold), C.creme, verbatim = true,
                    )
                }
                CoachBadge(120.dp, talking = false)
            }
            T(trf("Hi %s, ask me anything.", name), F.system(22f, W.bold), C.creme, verbatim = true)
            T(
                "I know your position, today's session, your Fix List and what you've eaten today, so my answers fit you. Ask for a drill and I'll pick from the ones in the app.",
                F.round(15f, W.medium), C.muted,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in coachStarters) {
                val shape = RoundedCornerShape(14.dp)
                Row(
                    Modifier.fillMaxWidth().height(48.dp).background(C.char800, shape).border(1.dp, C.line, shape)
                        .then(if (canChat) Modifier.plainTap { ask(tr(s)) } else Modifier).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    T(s, F.round(15f, W.semibold), C.creme, Modifier.weight(1f))
                    Icon(Icons.Filled.CallMade, null, tint = C.brandHi, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun CoachBubble(m: CoachMessage) {
    val shape = RoundedCornerShape(18.dp)
    val bubble = @Composable {
        SelectionContainer {
            Text(
                m.text, style = F.round(15f, W.medium), color = if (m.isUser) Color.White else C.creme,
                modifier = Modifier
                    .then(
                        if (m.isUser) Modifier.background(Brush.verticalGradient(listOf(C.brand, C.brandMid)), shape)
                        else Modifier.background(C.char800, shape).border(1.dp, C.line, shape),
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
    if (m.isUser) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(Modifier.padding(start = 48.dp).widthIn(max = 600.dp)) { bubble() }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CoachBadge(30.dp)
            Box(Modifier.padding(end = 24.dp).weight(1f, fill = false)) { bubble() }
        }
    }
}

/**
 * Coach's little round mark: Socco, the mascot (a ball with two eyes and a smile), drawn in code. His mouth moves while
 * he is answering. (The iOS app draws the app-icon artwork; there is no artwork on Android, so this is the drawn face.)
 */
@Composable
fun CoachBadge(size: Dp = 40.dp, talking: Boolean = false) {
    val clock = if (talking) rememberInfiniteTransition(label = "socco") else null
    val t = clock?.animateFloat(0f, PI.toFloat(), infiniteRepeatable(tween(286, easing = LinearEasing), RepeatMode.Restart), label = "mouth")
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val c = Offset(s / 2, s / 2)
        val r = s * 0.46f
        val ink = C.hex(0x070D1F)
        drawCircle(C.hex(0xF7F5EF), r, c)
        drawCircle(ink, r, c, style = Stroke(s * 0.03f))
        // a few ball patches around the face
        for (a in listOf(-2.35f, -0.8f, 2.4f, 0.75f)) {
            val p = Offset(c.x + r * 0.82f * kotlin.math.cos(a), c.y + r * 0.82f * sin(a))
            drawCircle(ink.copy(alpha = 0.85f), s * 0.05f, p)
        }
        // eyes
        for (dx in listOf(-0.19f, 0.19f)) {
            val e = Offset(c.x + s * dx, c.y - s * 0.07f)
            drawOval(Color.White, Offset(e.x - s * 0.085f, e.y - s * 0.1f), Size(s * 0.17f, s * 0.2f))
            drawOval(ink, Offset(e.x - s * 0.085f, e.y - s * 0.1f), Size(s * 0.17f, s * 0.2f), style = Stroke(s * 0.018f))
            drawCircle(ink, s * 0.045f, Offset(e.x, e.y + s * 0.02f))
        }
        // mouth: the lower lip drops while he talks
        val open = if (talking) 0.35f + 0.65f * abs(sin(t?.value ?: 0f)) else 0f
        val left = Offset(s * 0.34f, s * 0.62f)
        val right = Offset(s * 0.66f, s * 0.62f)
        val path = Path().apply {
            moveTo(left.x, left.y)
            with(StatsKit) { quad(left, Offset(s * 0.5f, s * 0.7f), right) }
            if (open > 0f) with(StatsKit) { quad(right, Offset(s * 0.5f, s * (0.70f + 0.2f * open)), left) }
            close()
        }
        if (open > 0f) drawPath(path, C.hex(0x7A1020))
        drawPath(path, ink, style = Stroke(s * 0.022f, cap = StrokeCap.Round))
    }
}
