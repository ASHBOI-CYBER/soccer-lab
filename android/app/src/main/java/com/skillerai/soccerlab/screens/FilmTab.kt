package com.skillerai.soccerlab.screens

import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.skillerai.soccerlab.core.AICall
import com.skillerai.soccerlab.core.AIUsage
import com.skillerai.soccerlab.core.ClipFrames
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.PhotoPrep
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Drill
import com.skillerai.soccerlab.data.FilmAIReport
import com.skillerai.soccerlab.data.FilmFiles
import com.skillerai.soccerlab.data.FilmGuide
import com.skillerai.soccerlab.data.FilmMoment
import com.skillerai.soccerlab.data.FilmQuestion
import com.skillerai.soccerlab.data.FilmReview
import com.skillerai.soccerlab.data.FilmRules
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.appleToDate
import com.skillerai.soccerlab.ui.AIGate
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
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
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.TabHeader
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.labIcon
import com.skillerai.soccerlab.ui.labSkillColor
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

// FILM tab (SOCCER LAB, 2026-11-12). The player reviews their own clip, two ways:
//   AI REVIEW (2026-11-15, the main one): up to 8 still frames from the clip + the phone's body reading go to
//     supabase/functions/film-review (Claude), which returns a score, what went well, what to fix with drills from
//     the app, and cues. Needs sign-in and the AI yes (ui/AIGate.kt); a daily allowance. The video stays here.
//   QUESTIONS (no clip needed): tick what went wrong; a fixed table (FilmRules in data/LabData.kt) picks the drills.
// Either way the drills join the Fix List on the Training tab.

private val GREEN = C.hex(0x2BB673)

private fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null) { onClick() }
}

private fun skillIcon(skill: String?): ImageVector = when (skill) {
    "Dribbling" -> Icons.Filled.SportsSoccer
    "Shooting" -> Icons.Filled.GpsFixed
    "Passing" -> Icons.Filled.SwapHoriz
    "Goalkeeping" -> Icons.Filled.PanTool
    "Fitness" -> Icons.Filled.Favorite
    "Awareness" -> Icons.Filled.Visibility
    "Defending" -> Icons.Filled.Shield
    "Stretching" -> Icons.Filled.SelfImprovement
    "Runs" -> Icons.Filled.DirectionsRun
    "Core" -> Icons.Filled.FitnessCenter
    else -> Icons.Filled.SportsSoccer
}

/** A text box in the app's style (Swift: TextField + padding(12) + char950 rounded background). */
@Composable
private fun InputBox(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    maxLines: Int = 1,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.fillMaxWidth().background(C.char950, shape).border(1.dp, C.line, shape).padding(12.dp)) {
        if (value.isEmpty()) T(hint, F.round(16f, W.semibold), C.muted)
        BasicTextField(
            value, onChange, minLines = minLines, maxLines = maxLines, singleLine = maxLines == 1,
            textStyle = F.round(16f, W.semibold).copy(color = C.creme), cursorBrush = SolidColor(C.brand),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard), modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun WarnLine(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.Warning, null, tint = C.gold, modifier = Modifier.size(18.dp))
        T(text, F.round(14f, W.semibold), C.gold)
    }
}

/** The film tab: its own page stack (Swift: NavigationStack). */
@Composable
fun FilmTab() {
    val pages = remember { Pages() }
    pages.Host { FilmRoot() }
}

@Composable
private fun FilmRoot() {
    val store = AppStore.shared
    val lab = Lab.shared
    val pages = LocalPages.current
    var adding by remember { mutableStateOf(false) }

    Page {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TabHeader("Film")
                T("Review your own game and get the drills that fix it.", F.round(14f, W.medium), C.muted, Modifier.padding(horizontal = 4.dp))
            }
            FilmIntro { adding = true }
            FilmSteps()
            if (lab.reviews.isEmpty()) FilmEmpty() else FilmHistory(lab.reviews) { r -> pages.push { FilmReviewPage(r) } }
        }
    }
    if (adding) Sheet(onDismiss = { adding = false }) {
        FilmReviewSheet(position = store.answers.position, onDismiss = { adding = false })
    }
}

@Composable
private fun FilmIntro(onAdd: () -> Unit) {
    LabPanel {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(C.brand.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Videocam, null, tint = C.brandHi, modifier = Modifier.size(22.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Disp("AI film review", size = 24f)
                    T(AIUsage.line("film"), F.round(13f, W.semibold), C.muted, verbatim = true)
                }
            }
            T(
                "Upload a clip of yourself. The AI looks at your technique frame by frame, scores it, and tells you what went well, what to fix and which drills to do.",
                F.round(15f, W.semibold), C.creme2,
            )
            GameButton("REVIEW A CLIP", icon = Icons.Filled.Add, onClick = onAdd)
        }
    }
}

@Composable
private fun FilmSteps() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        T("How it works", F.system(20f, W.heavy), C.creme)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StepCard(1, "Upload", "A clip of a touch, pass, shot, dribble or run.", Icons.Filled.VideoCall, Modifier.weight(1f))
            StepCard(2, "AI review", "Frame by frame: your body, the ball, your choices.", Icons.Filled.AutoAwesome, Modifier.weight(1f))
            StepCard(3, "Your plan", "A score, what to fix, and the drills to do.", Icons.Filled.SportsSoccer, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StepCard(n: Int, title: String, text: String, icon: ImageVector, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.heightIn(min = 138.dp)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(C.hex(0x13161D), C.char850)), shape)
            .border(1.dp, C.line, shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(C.brand.copy(alpha = 0.18f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = C.brandHi, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            T("0$n", F.round(12f, W.bold), C.brand, verbatim = true)
        }
        T(title, F.round(16f, W.bold), C.creme, maxLines = 1)
        T(text, F.round(12f, W.medium), C.muted)
    }
}

@Composable
private fun FilmEmpty() {
    Column(Modifier.fillMaxWidth().padding(vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.Movie, null, tint = C.brand, modifier = Modifier.size(34.dp))
        T("No reviews yet.", F.round(17f, W.bold), C.creme)
        T("Your reviews and the drills they added show up here.", F.round(14f, W.semibold), C.muted, align = TextAlign.Center)
    }
}

private fun dayText(date: Double): String =
    DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(Lang.locale, "dMMM"), Lang.locale).format(date.appleToDate())

/** "4 Dec · AI review · 3 to fix", or "4 Dec · 2 to fix · 5 drills". */
private fun reviewLine(r: FilmReview): String {
    val day = dayText(r.date)
    val ai = r.ai
    if (ai != null) return trf("%s · AI review · %d to fix", day, ai.fixes.size)
    val mistakes = r.mistakes.size
    val drills = r.drills.size
    val fix = if (mistakes == 0) tr("nothing to fix") else trf("%d to fix", mistakes)
    return day + " · " + fix + " · " + com.skillerai.soccerlab.core.plural("%d drills", drills)
}

@Composable
private fun FilmHistory(reviews: List<FilmReview>, open: (FilmReview) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabKicker(tr("YOUR REVIEWS"))
        for (r in reviews) {
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier.fillMaxWidth().background(C.char800, shape).border(1.dp, C.line, shape).clip(shape).tap { open(r) }.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val ai = r.ai
                if (ai != null) {
                    Box(Modifier.size(42.dp).background(FilmScore.color(ai.score), CircleShape), contentAlignment = Alignment.Center) {
                        T("${ai.score}", F.round(16f, W.heavy), Color.White, verbatim = true)
                    }
                } else {
                    Box(Modifier.size(42.dp).background(C.brand, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(if (r.clip == null) Icons.Filled.Description else Icons.Filled.SmartDisplay, null, tint = C.brandInk, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    T(r.title, F.round(16f, W.bold), C.creme, maxLines = 1)
                    T(reviewLine(r), F.round(13f, W.semibold), C.muted, maxLines = 1, verbatim = true)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// MARK: - new review (guided: the app asks, the player answers, the app says what to work on)

private enum class Stage { setup, questions, result, analysing, aiResult }

@Composable
fun FilmReviewSheet(position: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lab = Lab.shared
    val store = AppStore.shared

    var stage by remember { mutableStateOf(Stage.setup) }
    // AI review
    var clipKind by remember { mutableStateOf("game") }
    var whoAmI by remember { mutableStateOf("") }
    var aiError by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val moments = remember { mutableStateListOf<String>() }
    val answers = remember { mutableStateMapOf<String, Boolean>() }
    var clip by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var clipError by remember { mutableStateOf(false) }
    /** The saved review, once the questions are done. */
    var saved by remember { mutableStateOf<FilmReview?>(null) }
    /** The questions picked for this review, by part of the game. Picked once, so going Back doesn't reshuffle. */
    val asked = remember { mutableStateMapOf<String, List<FilmQuestion>>() }

    val chosen: List<FilmMoment> = FilmGuide.list(position).filter { moments.contains(it.id) }
    val askedNow: List<FilmQuestion> = chosen.flatMap { asked[it.id] ?: emptyList() }
    val questionCount = askedNow.size
    val answered = askedNow.count { answers[it.id] != null }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        clipError = false
        scope.launch {
            // copy the video into the app's own film folder (a second pick replaces the first copy)
            val name = withContext(Dispatchers.IO) {
                runCatching {
                    val mime = context.contentResolver.getType(uri)
                    val ext = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) } ?: "mp4"
                    val n = UUID.randomUUID().toString().uppercase() + "." + ext
                    context.contentResolver.openInputStream(uri)!!.use { input -> FilmFiles.url(n).outputStream().use { input.copyTo(it) } }
                    n
                }.getOrNull()
            }
            val old = clip
            if (old != null && old != name) withContext(Dispatchers.IO) { runCatching { FilmFiles.url(old).delete() } }
            clip = name
            clipError = name == null
            loading = false
        }
    }

    fun fail(message: String) {
        aiError = message
        Haptics.play(Haptic.post)
        stage = Stage.setup
    }

    /** Who the player is and what the clip is, for the AI. No name, no email. */
    fun aiContext(f: ClipFrames.Result): String {
        val a = store.answers
        val lib = Library.shared
        val l = mutableListOf<String>()
        l.add("Player: ${a.positionName}" + (a.foot?.let { ", $it foot" } ?: "") + (a.age?.let { ", age $it" } ?: "") + (a.level?.let { ", level: $it" } ?: ""))
        l.add(
            "Clip: " + (if (clipKind == "game") "in a game" else if (clipKind == "training") "at team training" else "practising on their own") +
                String.format(Locale.US, ", %.0f seconds long, %d frames sent.", f.seconds, f.frames.size),
        )
        if (clipKind != "solo") {
            val who = whoAmI.trim()
            l.add("Which player they are: " + if (who.isEmpty()) "not said" else who.take(120))
        }
        if (chosen.isNotEmpty()) l.add("What happens in the clip (their pick): " + chosen.joinToString(", ") { it.title })
        val n = note.trim()
        if (n.isNotEmpty()) l.add("Their note: " + n.take(300))
        l.add("Phone body reading (Apple Vision, can be wrong):")
        l += f.notes
        val groups = lib.drills.groupBy { it.skill }
        l.add("App drills, by skill (id = name):")
        for (s in lib.categories) {
            val g = groups[s] ?: continue
            l.add("$s: " + g.joinToString("; ") { "${it.id} = ${it.name}" })
        }
        return l.joinToString("\n")
    }

    fun runAI() {
        val file = clip ?: return
        aiError = null
        progress = "Picking frames and reading your body position…"
        Haptics.play(Haptic.kick)
        stage = Stage.analysing
        scope.launch {
            try {
                val frames = ClipFrames.make(context, Uri.fromFile(FilmFiles.url(file)))
                if (frames.withPerson <= 0) {
                    fail("We couldn't see a player in this clip. Try one where you're clearly in the picture.")
                    return@launch
                }
                progress = "The AI is watching your clip…"
                val body = buildJsonObject {
                    put("frames", JsonArray(frames.frames.map { JsonPrimitive(PhotoPrep.base64(it)) }))
                    put("context", aiContext(frames))
                }
                val reply = AICall.post("film-review", body, "film")
                val r = Prefs.json.decodeFromJsonElement(FilmAIReport.serializer(), (reply as JsonObject)["report"]!!)
                if (!r.usable) {
                    fail(r.problem.ifEmpty { "The AI couldn't review this clip. Try a clearer one of you playing." })
                    return@launch
                }
                val drills = mutableListOf<String>()
                for (f in r.fixes) for (d in f.drills) if (!drills.contains(d)) drills.add(d)
                val name = title.trim()
                val review = FilmReview(
                    title = if (name.isEmpty()) (if (r.action.isEmpty()) "Clip review" else r.action.take(60)) else name.take(60),
                    mistakes = emptyList(), note = note.trim().take(400), clip = file, drills = drills, ai = r,
                )
                lab.add(review)
                saved = review
                Haptics.play(Haptic.goal)
                stage = Stage.aiResult
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ClipFrames.Failure) {
                fail(e.msg)
            } catch (e: AICall.Failure) {
                fail(e.msg)
            } catch (e: Exception) {
                fail("Something went wrong. Try again.")
            }
        }
    }

    fun finish() {
        val found = FilmGuide.mistakes(askedNow, answers)
        val name = title.trim()
        val review = FilmReview(
            title = if (name.isEmpty()) "Clip review" else name.take(60), mistakes = found, note = note.trim().take(400),
            clip = clip, drills = FilmRules.drills(found),
        )
        lab.add(review)
        saved = review
        Haptics.play(Haptic.goal)
        stage = Stage.result
    }

    fun cancel() {
        clip?.let { runCatching { FilmFiles.url(it).delete() } }
        onDismiss()
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()) {
        when (stage) {
            Stage.setup -> SetupStage(
                position, title, { title = it }, clip, loading, clipError, { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                clipKind, { clipKind = it }, whoAmI, { whoAmI = it }, moments, note, { note = it }, aiError,
                onCancel = { cancel() }, onRun = { runAI() },
                onQuestions = {
                    Haptics.play(Haptic.kick)
                    for (m in chosen) if (asked[m.id] == null) asked[m.id] = FilmGuide.ask(m)
                    stage = Stage.questions
                },
            )
            Stage.questions -> QuestionsStage(
                chosen, asked, answers, answered, questionCount, note, { note = it },
                onBack = { stage = Stage.setup }, onFinish = { finish() },
            )
            Stage.result -> ResultStage(saved, onDismiss)
            Stage.analysing -> AnalysingStage(progress)
            Stage.aiResult -> Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                saved?.ai?.let { r ->
                    Box(Modifier.padding(top = 28.dp)) { FilmAIReportView(r) }
                    T(
                        trf("The drills are on your Fix List in Training now. Do each one %d times and it clears.", Lab.fixGoal),
                        F.round(14f, W.semibold), C.muted, verbatim = true,
                    )
                }
                GameButton("DONE", large = true, feel = Haptic.kick, onClick = onDismiss)
            }
        }
    }
}

// step 1: the clip and what is in it

@Composable
private fun SetupStage(
    position: String,
    title: String, onTitle: (String) -> Unit,
    clip: String?, loading: Boolean, clipError: Boolean, onPick: () -> Unit,
    clipKind: String, onKind: (String) -> Unit,
    whoAmI: String, onWho: (String) -> Unit,
    moments: MutableList<String>,
    note: String, onNote: (String) -> Unit,
    aiError: String?,
    onCancel: () -> Unit, onRun: () -> Unit, onQuestions: () -> Unit,
) {
    val chosenCount = moments.size
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Disp("NEW REVIEW", size = 30f)
            Spacer(Modifier.weight(1f))
            T("Cancel", F.round(15f, W.bold), C.muted, Modifier.tap(onCancel).padding(4.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LabKicker(tr("WHAT IS IT?"))
            InputBox(title, onTitle, "Saturday game, second half")
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LabKicker(tr("THE CLIP"))
            Row(
                Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).tap(onPick).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (clip == null) Icons.Filled.VideoCall else Icons.Filled.CheckCircle, null, tint = if (clip == null) C.creme2 else C.brand, modifier = Modifier.size(22.dp))
                T(
                    if (loading) "Adding your clip…" else if (clip == null) "Choose a video from Photos" else "Clip added. Tap to change it.",
                    F.round(15f, W.bold), C.creme,
                )
            }
            if (clipError) T("That video couldn't be added. Try another one.", F.round(13f, W.semibold), C.gold)
            T("Your video stays on this phone. For an AI review, a few still frames from it are sent.", F.round(13f, W.semibold), C.muted)
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabKicker(tr("WHAT TYPE OF CLIP?"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KindChip("game", "In a game", Icons.Filled.Stadium, clipKind == "game", onKind, Modifier.weight(1f))
                KindChip("training", "Training", Icons.Filled.Groups, clipKind == "training", onKind, Modifier.weight(1f))
                KindChip("solo", "On my own", Icons.Filled.SportsSoccer, clipKind == "solo", onKind, Modifier.weight(1f))
            }
        }

        if (clipKind != "solo") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabKicker(tr("WHICH PLAYER ARE YOU?"))
                InputBox(whoAmI, onWho, "Red shirt, number 8, left side")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabKicker(tr("WHAT HAPPENS IN THE CLIP?"))
            T("Pick what you did in it, so the review looks at the right things.", F.round(14f, W.semibold), C.muted)
            for (m in FilmGuide.list(position)) MomentRow(m, moments.contains(m.id)) {
                if (moments.contains(m.id)) moments.remove(m.id) else moments.add(m.id)
                Haptics.play(Haptic.stud)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LabKicker(tr("ANYTHING ELSE? (OPTIONAL)"))
            InputBox(note, onNote, "A shot from outside the box, it went wide", minLines = 1, maxLines = 3)
        }

        if (aiError != null) WarnLine(aiError)

        AIGate(what = "AI film reviews", onNo = {}) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                GameButton(
                    if (clip == null) "ADD A CLIP FIRST" else "GET MY AI REVIEW", large = true, feel = Haptic.goal,
                    enabled = clip != null && !loading, onClick = onRun,
                )
                T(AIUsage.line("film"), F.round(13f, W.semibold), C.muted, verbatim = true)
            }
        }

        val canAsk = chosenCount > 0 && !loading
        T(
            if (chosenCount == 0) "No clip? Pick what happened, then answer questions" else "No clip? Answer questions instead",
            F.round(15f, W.bold), if (chosenCount == 0) C.muted else C.brandHi,
            Modifier.fillMaxWidth().then(if (canAsk) Modifier.tap(onQuestions) else Modifier).padding(vertical = 6.dp),
            align = TextAlign.Center,
        )
    }
}

@Composable
private fun KindChip(id: String, label: String, icon: ImageVector, on: Boolean, onKind: (String) -> Unit, modifier: Modifier) {
    Column(
        modifier.height(64.dp).background(if (on) C.brand else C.char800, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp))
            .press(Haptic.stud) { onKind(id) },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = if (on) Color.White else C.creme2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        T(label, F.round(13f, W.bold), if (on) Color.White else C.creme2, maxLines = 1)
    }
}

@Composable
private fun MomentRow(m: FilmMoment, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp)
            .background(if (on) C.brand.copy(alpha = 0.16f) else C.char800, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
            .tap(onClick).padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).background(if (on) C.brand else C.char700, CircleShape), contentAlignment = Alignment.Center) {
            Icon(labIcon(m.icon), null, tint = if (on) Color.White else C.creme2, modifier = Modifier.size(20.dp))
        }
        T(m.title, F.round(16f, W.bold), C.creme, Modifier.weight(1f))
        Icon(if (on) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null, tint = if (on) C.brand else C.char600, modifier = Modifier.size(24.dp))
    }
}

// AI: working...

@Composable
private fun AnalysingStage(progress: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(62.dp))
        CircularProgressIndicator(Modifier.size(36.dp), color = C.brandHi, strokeWidth = 3.dp)
        Disp("REVIEWING YOUR CLIP", size = 26f)
        T(progress, F.round(15f, W.semibold), C.creme2, align = TextAlign.Center)
        T("This takes about 20 seconds.", F.round(13f, W.semibold), C.muted)
    }
}

// step 2: the questions

@Composable
private fun QuestionsStage(
    chosen: List<FilmMoment>, asked: Map<String, List<FilmQuestion>>, answers: MutableMap<String, Boolean>,
    answered: Int, questionCount: Int, note: String, onNote: (String) -> Unit, onBack: () -> Unit, onFinish: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.tap(onBack), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ChevronLeft, null, tint = C.muted, modifier = Modifier.size(20.dp))
                T("Back", F.round(15f, W.bold), C.muted)
            }
            Spacer(Modifier.weight(1f))
            T(trf("%d of %d answered", answered, questionCount), F.round(14f, W.bold), C.muted, verbatim = true)
        }
        Disp("WATCH, THEN ANSWER", size = 26f)
        T("Be honest. Nobody else sees this, and it's how your coach picks the right drills.", F.round(14f, W.semibold), C.muted)

        for (m in chosen) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabKicker(tr(m.title.uppercase()))
                for (q in asked[m.id] ?: emptyList()) QuestionRow(q, answers[q.id]) { answers[q.id] = it }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LabKicker(tr("NOTE TO SELF (OPTIONAL)"))
            InputBox(note, onNote, "What will you do differently next time?", minLines = 2, maxLines = 5)
        }

        GameButton(
            if (answered < questionCount) "ANSWER THEM ALL" else "SEE WHAT TO WORK ON", large = true, feel = Haptic.goal,
            enabled = answered >= questionCount, onClick = onFinish,
        )
    }
}

@Composable
private fun QuestionRow(q: FilmQuestion, a: Boolean?, onAnswer: (Boolean) -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        T(q.text, F.round(16f, W.bold), C.creme)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnswerButton("Yes", a == true, Modifier.weight(1f)) { onAnswer(true) }
            AnswerButton("No", a == false, Modifier.weight(1f)) { onAnswer(false) }
        }
    }
}

@Composable
private fun AnswerButton(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(46.dp).background(if (on) C.brand else C.char700, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))
            .press(Haptic.stud, onClick),
        contentAlignment = Alignment.Center,
    ) { T(label, F.round(16f, W.bold), if (on) Color.White else C.creme2) }
}

// step 3: what the coach says

@Composable
private fun ResultStage(r: FilmReview?, onDismiss: () -> Unit) {
    val found = r?.mistakes ?: emptyList()
    val lib = Library.shared
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(if (found.isEmpty()) Icons.Filled.ThumbUp else Icons.Filled.Verified, null, tint = C.brand, modifier = Modifier.size(50.dp))
            if (found.isEmpty()) Disp("CLEAN CLIP", size = 28f)
            else T(
                com.skillerai.soccerlab.core.plural("%d THINGS TO WORK ON", found.size), F.display(28f), C.creme, align = TextAlign.Center, verbatim = true,
            )
        }

        if (found.isEmpty()) {
            T(
                "Nothing to fix from your answers. Keep doing what you did here, and review another clip after your next game.",
                F.round(15f, W.semibold), C.creme2, Modifier.fillMaxWidth(), align = TextAlign.Center,
            )
        } else {
            for (id in found) {
                val m = FilmRules.find(id) ?: continue
                Column(Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(16.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    T(m.label, F.round(16f, W.bold), C.gold)
                    T(FilmGuide.feedback[id] ?: "", F.round(15f, W.semibold), C.creme)
                    T(
                        tr("Drills: ") + m.drills.filter { lib.has(it) }.joinToString(", ") { tr(lib.drill(it).name) },
                        F.round(13f, W.semibold), C.muted, verbatim = true,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabKicker(tr("YOUR DRILLS"))
                for (id in (r?.drills ?: emptyList()).filter { lib.has(it) }) {
                    val d = lib.drill(id)
                    Row(
                        Modifier.fillMaxWidth().background(C.char850, RoundedCornerShape(14.dp)).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(38.dp).background(labSkillColor(d.skill).copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(skillIcon(d.skill), null, tint = labSkillColor(d.skill), modifier = Modifier.size(20.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            T(d.name, F.round(16f, W.bold), C.creme)
                            T("${d.reps} · ${d.min} min", F.round(13f, W.semibold), C.muted, verbatim = true)
                        }
                    }
                }
            }
            T(
                trf("They're on your Fix List in Training now. Do each one %d times and it clears.", Lab.fixGoal),
                F.round(14f, W.semibold), C.muted, verbatim = true,
            )
        }
        GameButton("DONE", large = true, feel = Haptic.kick, onClick = onDismiss)
    }
}

// MARK: - one saved review

@Composable
fun FilmReviewPage(review: FilmReview) {
    val pages = LocalPages.current
    val lab = Lab.shared
    var confirmDelete by remember { mutableStateOf(false) }
    val clipFile: File? = review.clip?.let { FilmFiles.url(it) }?.takeIf { it.exists() }

    Page {
        Column(Modifier.fillMaxWidth()) {
            ScreenTitle(tr("Review"), onBack = { pages.pop() })
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Disp(review.title.uppercase(), size = 28f)
                T(
                    DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(Lang.locale, "EEEEdMMMM"), Lang.locale)
                        .format(review.date.appleToDate()),
                    F.round(14f, W.semibold), C.muted, verbatim = true,
                )

                if (clipFile != null) FilmVideo(clipFile)

                val ai = review.ai
                if (ai != null) {
                    FilmAIReportView(ai)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabKicker(tr(if (review.mistakes.isEmpty()) "NOTHING TO FIX" else "WHAT TO WORK ON"))
                        for (id in review.mistakes) {
                            val m = FilmRules.find(id) ?: continue
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Error, null, tint = C.creme, modifier = Modifier.size(18.dp))
                                    T(m.label, F.round(16f, W.bold), C.creme)
                                }
                                FilmGuide.feedback[id]?.let { T(it, F.round(14f, W.semibold), C.creme2) }
                            }
                        }
                    }
                }

                if (review.note.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabKicker(tr("NOTE TO SELF"))
                        T(review.note, F.round(16f, W.semibold), C.creme2, verbatim = true)
                    }
                }

                if (review.drills.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabKicker(tr("DRILLS THIS ADDED"))
                        for (id in review.drills.filter { Library.shared.has(it) }) FilmDrillRow(Library.shared.drill(id))
                    }
                }

                T(
                    "Delete this review", F.round(15f, W.bold), Color(0xFFFF453A),
                    Modifier.fillMaxWidth().padding(top = 8.dp).tap { confirmDelete = true }, align = TextAlign.Center,
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = C.char800,
            title = { T("Delete this review?", F.round(18f, W.bold), C.creme) },
            text = { T("The clip and notes are removed. Drills already on your Fix List stay.", F.round(14f, W.medium), C.creme2) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    lab.delete(review)
                    pages.pop()
                }) { T("Delete", F.round(16f, W.bold), Color(0xFFFF453A)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { T("Cancel", F.round(16f, W.bold), C.brandHi) } },
        )
    }
}

/** The clip, with the player's own controls (Swift: AVKit VideoPlayer). */
@Composable
private fun FilmVideo(file: File) {
    val context = LocalContext.current
    val exo = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
        }
    }
    DisposableEffect(exo) { onDispose { exo.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { exo.pause() }
    AndroidView(
        factory = { c -> PlayerView(c).apply { this.player = exo; useController = true } },
        modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(18.dp)),
    )
}

/** A drill in a list (Swift: LabDrillRow, canTick = false). */
@Composable
private fun FilmDrillRow(drill: Drill) {
    val pages = LocalPages.current
    val tint = labSkillColor(drill.skill)
    Row(
        Modifier.fillMaxWidth().background(C.char850, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
            .tap { pages.push { DrillDetail(drill) } }
            .padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).background(tint.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(skillIcon(drill.skill), null, tint = tint, modifier = Modifier.size(21.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(drill.name, F.round(16f, W.bold), C.creme)
            T(drill.reps + " · " + trf("%d min", drill.min), F.round(13f, W.semibold), C.muted, maxLines = 1, verbatim = true)
        }
    }
}

// MARK: - the AI report (the result screen and a saved review)

object FilmScore {
    fun color(s: Int): Color = if (s >= 80) C.brand else if (s >= 60) C.hex(0x2BB673) else if (s >= 40) C.gold else C.hex(0xE5484D)
    fun word(s: Int): String = if (s >= 85) "Excellent" else if (s >= 70) "Good" else if (s >= 50) "Getting there" else "Lots to work on"
}

@Composable
fun FilmAIReportView(report: FilmAIReport) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LabRing(report.score.toDouble(), 100.0, Modifier.size(92.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T("${report.score}", F.round(26f, W.heavy), C.creme, verbatim = true)
                    T("/ 100", F.round(11f, W.bold), C.muted, verbatim = true)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T(tr(FilmScore.word(report.score).uppercase()), F.round(13f, W.heavy), FilmScore.color(report.score), verbatim = true)
                T(if (report.action.isEmpty()) "Your clip" else report.action, F.round(18f, W.bold), C.creme)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, null, tint = C.brandHi, modifier = Modifier.size(13.dp))
                    T("AI review", F.round(12f, W.bold), C.brandHi)
                }
            }
        }

        T(report.verdict, F.round(16f, W.semibold), C.creme2)

        if (report.strengths.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabKicker(tr("WHAT WENT WELL"))
                for (s in report.strengths) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.CheckCircle, null, tint = C.brand, modifier = Modifier.size(20.dp))
                        T(s, F.round(15f, W.semibold), C.creme)
                    }
                }
            }
        }

        if (report.fixes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabKicker(tr("WHAT TO FIX"))
                report.fixes.forEachIndexed { i, f ->
                    Column(
                        Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(16.dp)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.size(22.dp).background(C.gold, CircleShape), contentAlignment = Alignment.Center) {
                                T("${i + 1}", F.round(13f, W.heavy), C.char900, verbatim = true)
                            }
                            T(f.title, F.round(16f, W.bold), C.gold)
                        }
                        T(f.detail, F.round(15f, W.semibold), C.creme)
                        for (id in f.drills) FilmDrillRow(Library.shared.drill(id))
                    }
                }
            }
        }

        if (report.cues.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabKicker(tr("NEXT TIME, THINK"))
                for (c in report.cues) T("“$c”", F.round(15f, W.bold), C.brandHi, verbatim = true)
            }
        }

        T(
            "AI reviews can get things wrong. They look at still frames, not the whole video.",
            F.round(12f, W.medium), C.muted,
        )
    }
}
