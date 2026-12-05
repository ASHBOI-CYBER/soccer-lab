package com.skillerai.soccerlab.screens

// FREE SESSIONS (2026-11-08): "Whenever somebody starts a session, allow them to select from a dropdown 'dribbling,
// shooting, passing, etc.'. General things. There should also be time in minutes or hours that they worked in that
// area. Then at the end allow them to attach a photo or video of their session. For now this should be saved in their
// session logs."
//
// START SESSION: pick the area -> a running clock (PAUSE / RESUME / FINISH) -> wrap-up: each category's time
// (editable) + up to 4 photos/videos -> SAVE -> the usual SESSION DONE screen. It lands in the LOGGED list
// (`Completion.area` + `.media`) and counts for XP and streak. Photos/videos stay ON THE PHONE only
// (filesDir/SessionMedia), never in the cloud backup. (No Live Activity on Android.)
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.skillerai.soccerlab.SoccerLabApp
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.SessionPart
import com.skillerai.soccerlab.data.complete
import com.skillerai.soccerlab.data.dateKey
import com.skillerai.soccerlab.data.loadJson
import com.skillerai.soccerlab.data.minText
import com.skillerai.soccerlab.data.newUuid
import com.skillerai.soccerlab.data.saveJson
import com.skillerai.soccerlab.ui.AppBackground
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.FullScreen
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.RoundButton
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import kotlin.math.max
import kotlin.math.min

// MARK: - the areas

@Serializable
data class TrainingArea(val id: String, val name: String, val icon: String) {
    companion object {
        val all: List<TrainingArea> = listOf(
            TrainingArea("dribbling", "Dribbling", "figure.soccer"),
            TrainingArea("shooting", "Shooting", "target"),
            TrainingArea("passing", "Passing", "arrow.left.arrow.right"),
            TrainingArea("crossing", "Crossing", "arrow.turn.right.up"),
            TrainingArea("first-touch", "First touch", "soccerball.inverse"),
            TrainingArea("juggling", "Juggling", "soccerball"),
            TrainingArea("weak-foot", "Weak foot", "shoeprints.fill"),
            TrainingArea("defending", "Defending", "shield.fill"),
            TrainingArea("heading", "Heading", "arrow.up.circle.fill"),
            TrainingArea("goalkeeping", "Goalkeeping", "hand.raised.fill"),
            TrainingArea("speed", "Speed", "bolt.fill"),
            TrainingArea("fitness", "Fitness", "figure.run"),
            TrainingArea("strength", "Strength", "dumbbell.fill"),
            TrainingArea("stretching", "Stretching", "figure.flexibility"),
            TrainingArea("game", "Scrimmage", "sportscourt.fill"),
        )

        /** Categories the player made with "+" (2026-11-08): on this phone, after the presets. */
        var custom: List<TrainingArea>
            get() = loadJson<List<TrainingArea>>("sm.customAreas.v1") ?: emptyList()
            set(v) = saveJson("sm.customAreas.v1", v)

        val every: List<TrainingArea> get() = all + custom
        fun of(id: String?): TrainingArea? = every.firstOrNull { it.id == id }

        /** Icons offered when making your own category. */
        val iconChoices = listOf(
            "soccerball", "figure.soccer", "target", "flag.fill", "bolt.fill", "flame.fill", "star.fill",
            "figure.run", "figure.walk", "figure.jumprope", "figure.core.training", "figure.cooldown",
            "dumbbell.fill", "heart.fill", "timer", "brain.head.profile", "eye.fill", "hand.raised.fill",
            "sportscourt.fill", "trophy.fill",
        )
    }
}

// MARK: - small helpers the Training screens share

/** "4:07", "1:02:09" (Swift `clock(_ seconds: Int)`). */
internal fun clockText(seconds: Int): String {
    val s = max(0, seconds)
    return if (s >= 3600) String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
    else String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60)
}

/** One button of a [LabChoiceDialog]. */
internal class LabChoice(val label: String, val destructive: Boolean = false, val action: () -> Unit)

/** Swift `.confirmationDialog(title) { buttons } message: { ... }`: a dialog with a stack of buttons and a cancel. */
@Composable
internal fun LabChoiceDialog(title: String, message: String?, choices: List<LabChoice>, cancel: String = "Keep going", onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.char800,
        titleContentColor = C.creme,
        textContentColor = C.creme2,
        title = { T(title, F.round(18f, W.bold)) },
        text = { if (message != null) T(message, F.round(15f), C.creme2) },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                for (c in choices) {
                    TextButton(onClick = { onDismiss(); c.action() }) {
                        T(c.label, F.round(16f, W.bold), if (c.destructive) C.hex(0xFF6B5E) else C.brandHi)
                    }
                }
                TextButton(onClick = onDismiss) { T(cancel, F.round(16f, W.bold), C.muted) }
            }
        },
    )
}

// MARK: - photos + videos on the phone

object SessionMedia {
    val dir: File get() = File(SoccerLabApp.instance.filesDir, "SessionMedia").also { it.mkdirs() }
    fun url(name: String): File = File(dir, name)
    fun exists(name: String): Boolean = url(name).exists()
    fun isVideo(name: String): Boolean = !name.endsWith(".jpg")
    fun remove(names: List<String>) { for (n in names) runCatching { url(n).delete() } }

    /** A picked photo or video: a file in SessionMedia. Returns its file name. */
    suspend fun save(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val type = context.contentResolver.getType(uri) ?: ""
        if (type.startsWith("video")) {
            // videos are too big to load in memory: copy the file straight in
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(type)?.lowercase() ?: "mp4"
            val name = newUuid() + "." + ext
            runCatching {
                context.contentResolver.openInputStream(uri)!!.use { i -> url(name).outputStream().use { o -> i.copyTo(o) } }
                name
            }.getOrNull()
        } else {
            runCatching {
                val bmp = decode(context, uri, 2048)
                val name = newUuid() + ".jpg"
                url(name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                name
            }.getOrNull()
        }
    }

    /** The picture, no side longer than `side`, turned the way the phone held it. */
    private fun decode(context: Context, uri: Uri, side: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= side) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts) }!!
        val turn = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { s ->
                when (ExifInterface(s).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrDefault(0f)
        val k = min(1f, side.toFloat() / max(bmp.width, bmp.height))
        if (k < 1f || turn != 0f) {
            val m = Matrix().apply { postScale(k, k); postRotate(turn) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        return bmp
    }

    /** A still picture of the file (the photo itself, or a video's first frame). */
    suspend fun thumb(name: String): Bitmap? = thumb(url(name))

    suspend fun thumb(file: File): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        if (isVideo(file.name)) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(file.path)
                r.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (e: Exception) {
                null
            } finally {
                runCatching { r.release() }
            }
        } else {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 800) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()
        }
    }
}

/** One square tile: the picture (video = a play mark on it). Missing file (e.g. after a reinstall) = a quiet tile. */
@Composable
fun MediaTile(name: String, modifier: Modifier = Modifier) {
    val img by produceState<Bitmap?>(null, name) { value = SessionMedia.thumb(name) }
    Box(modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(C.char800), contentAlignment = Alignment.Center) {
        val b = img
        if (b != null) {
            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(trainingIcon("star.fill"), null, tint = C.muted, modifier = Modifier.size(22.dp))
        }
        if (SessionMedia.isVideo(name)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(C.char950.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, null, tint = C.creme, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** Full screen: the photo, or the video playing. `file` = a file somewhere else (wins over `name`). */
@Composable
fun MediaViewer(name: String, file: File? = null, onClose: () -> Unit) {
    FullScreen(onDismiss = onClose) {
        val f = file ?: SessionMedia.url(name)
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (SessionMedia.isVideo(f.name)) {
                val context = LocalContext.current
                val exo = remember(f.path) {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(Uri.fromFile(f)))
                        prepare()
                        playWhenReady = true
                    }
                }
                androidx.compose.runtime.DisposableEffect(exo) { onDispose { exo.release() } }
                AndroidView(factory = { c -> PlayerView(c).apply { player = exo; useController = true } }, modifier = Modifier.fillMaxSize())
            } else {
                val img by produceState<Bitmap?>(null, f.path) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(f.path, bounds)
                            var sample = 1
                            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 2048) sample *= 2
                            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
                        }.getOrNull()
                    }
                }
                img?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            }
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)) {
                RoundButton(Icons.Filled.Close, "Close", size = 44.dp, onClick = onClose)
            }
        }
    }
}

// MARK: - the flow

/**
 * What to open over the whole app (MainTabs shows it): a blank session (Sessions tab START), or one already on a
 * category (START AGAIN).
 */
class FreeRequest(val area: TrainingArea?) {
    val id: String = newUuid()
}

object FreeStart {
    /** Set it to open the free session over everything; [FreeStartHost] (put it once at the root) shows it. */
    var request: FreeRequest? by mutableStateOf<FreeRequest?>(null)
    fun open(a: TrainingArea?) { Haptics.play(Haptic.kick); request = FreeRequest(a) }
}

/** Put this once in MainTabs: it opens the free session as a full-screen cover whenever [FreeStart.request] is set. */
@Composable
fun FreeStartHost() {
    val r = FreeStart.request ?: return
    androidx.compose.runtime.key(r.id) {
        FullScreen(onDismiss = { FreeStart.request = null }) {
            FreeSession(r.area) { FreeStart.request = null }
        }
    }
}

// LIVE SESSIONS v2 (2026-11-08): "sessions should start as a blank canvas. A start session button should be there,
// and then from there let the user pick from presets of the category with their ongoing time and live action saying
// that category, then let them add categories so say they're 30 mins into shooting, they can switch that to
// defending and it should show up in their session. Also add a '+' to create a category."
//
// One clock runs from START. Picking a category marks where it began; switching ends that stretch and starts the
// next (time before the first pick goes to the first category). FINISH -> each category's minutes (-/+ to fix) +
// photos/videos -> SAVE.
private enum class Step { live, wrap, done }
private class Mark(val area: TrainingArea, val at: Double)

private const val MAX_MEDIA = 4

@Composable
fun FreeSession(area: TrainingArea? = null, onClose: () -> Unit) {
    val store = AppStore.shared
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(Step.live) }
    var since by remember { mutableStateOf<Long?>(System.currentTimeMillis()) }
    var banked by remember { mutableStateOf(0.0) }
    val marks = remember { mutableStateListOf<Mark>().also { if (area != null) it.add(Mark(area, 0.0)) } }
    var parts by remember { mutableStateOf<List<SessionPart>>(emptyList()) }
    var making by remember { mutableStateOf(false) }
    var ending by remember { mutableStateOf(false) }
    val media = remember { mutableStateListOf<String>() }
    var loading by remember { mutableIntStateOf(0) }
    var viewing by remember { mutableStateOf<String?>(null) }
    var customs by remember { mutableStateOf(TrainingArea.custom) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        com.skillerai.soccerlab.core.Analytics.capture("session_started", mapOf("drill_count" to 0, "session_type" to "free", "area" to (area?.id ?: "none")))
    }

    LaunchedEffect(Unit) { while (true) { delay(250); now = System.currentTimeMillis() } }

    fun elapsed(): Double = banked + (since?.let { (now - it) / 1000.0 } ?: 0.0)
    val current: TrainingArea? = marks.lastOrNull()?.area
    val total: Int = parts.sumOf { it.minutes }

    fun segments(e: Double): List<Pair<TrainingArea, Double>> =
        marks.mapIndexed { i, m -> m.area to max(0.0, (if (i + 1 < marks.size) marks[i + 1].at else e) - m.at) }

    fun pick(a: TrainingArea) {
        if (a.id == current?.id) return
        Haptics.play(Haptic.latch)
        marks.add(Mark(a, if (marks.isEmpty()) 0.0 else elapsed()))
    }

    fun pause() { banked = elapsed(); since = null }
    fun resume() { since = System.currentTimeMillis(); now = since!! }

    fun finish() {
        if (current == null) return
        banked = elapsed()
        since = null
        // merge repeat visits to the same category, keep first-seen order
        val out = mutableListOf<SessionPart>()
        for ((a, secs) in segments(banked)) {
            val j = out.indexOfFirst { it.area == a.id }
            if (j >= 0) out[j] = out[j].copy(seconds = out[j].seconds + secs.toInt())
            else out.add(SessionPart(area = a.id, name = a.name, icon = a.icon, seconds = secs.toInt()))
        }
        // anything that ran at all counts as at least a minute
        for (j in out.indices) if (out[j].seconds >= 20 && out[j].minutes == 0) out[j] = out[j].copy(seconds = 60)
        parts = out.filter { it.seconds >= 20 }
        val c = current
        if (parts.isEmpty() && c != null) parts = listOf(SessionPart(area = c.id, name = c.name, icon = c.icon, seconds = 60))
        step = Step.wrap
    }

    fun save() {
        val kept = parts.filter { it.minutes > 0 }
        val top = kept.maxByOrNull { it.seconds }
        if (total < 1 || top == null) return
        val name = if (kept.size <= 2) kept.joinToString(" + ") { it.name } else trf("%s + %d more", kept[0].name, kept.size - 1)
        val secs = kept.sumOf { it.minutes * 60 }
        val k = dateKey()
        store.trained = store.trained + (k to ((store.trained[k] ?: 0.0) + secs.toDouble() / 60))
        store.complete(name, minutes = total.toDouble(), seconds = secs, area = top.area, media = media.toList().ifEmpty { null }, parts = kept)
        com.skillerai.soccerlab.core.Analytics.capture("session_completed", mapOf(
            "completed_drill_count" to 0, "duration_seconds" to secs, "session_type" to "free",
            "area" to top.area, "category_count" to kept.size, "media_count" to media.size,
        ))
        step = Step.done
    }

    fun discard() {
        SessionMedia.remove(media.toList())
        Haptics.play(Haptic.unlatch)
        onClose()
    }

    fun takeMedia(uris: List<Uri>) {
        val room = MAX_MEDIA - media.size - loading
        val list = uris.take(max(0, room))
        if (list.isEmpty()) return
        loading += list.size
        scope.launch {
            for (u in list) {
                SessionMedia.save(context, u)?.let { media.add(it) }
                loading -= 1
            }
            Haptics.play(Haptic.pop)
        }
    }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) takeMedia(listOf(u)) }
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_MEDIA)) { us -> takeMedia(us) }
    val anyMedia = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)

    BackHandler(enabled = step != Step.done) { ending = true }

    Page {
        when (step) {
            Step.live -> LiveStep(
                paused = since == null, current = current, marks = marks, customs = customs,
                elapsed = { elapsed() }, segments = { segments(it) },
                onPick = ::pick, onNew = { making = true }, onPause = ::pause, onResume = ::resume, onFinish = ::finish,
                onEnd = { ending = true },
            )
            Step.wrap -> WrapStep(
                parts = parts, total = total, media = media, loading = loading, canAdd = media.size + loading < MAX_MEDIA,
                onStep = { i, d -> parts = parts.toMutableList().also { it[i] = it[i].copy(seconds = max(0, (it[i].minutes + d) * 60)) } },
                onView = { viewing = it }, onRemove = { n -> SessionMedia.remove(listOf(n)); media.remove(n) },
                onAdd = { if (MAX_MEDIA - media.size - loading >= 2) pickMany.launch(anyMedia) else pickOne.launch(anyMedia) },
                onSave = ::save, onDiscard = ::discard,
            )
            Step.done -> SessionDone(close = onClose)
        }
    }

    if (making) NewCategory(onDismiss = { making = false }) { a -> customs = TrainingArea.custom; pick(a) }
    viewing?.let { v -> MediaViewer(name = v, onClose = { viewing = null }) }
    if (ending) {
        val c = mutableListOf<LabChoice>()
        if (step == Step.live && elapsed() >= 20 && current != null) c.add(LabChoice("Finish and log it") { finish() })
        c.add(LabChoice("Discard session", destructive = true) { discard() })
        LabChoiceDialog("End this session?", "Discard = nothing is logged.", c, cancel = "Keep going") { ending = false }
    }
}

// MARK: live

@Composable
private fun LiveStep(
    paused: Boolean,
    current: TrainingArea?,
    marks: List<Mark>,
    customs: List<TrainingArea>,
    elapsed: () -> Double,
    segments: (Double) -> List<Pair<TrainingArea, Double>>,
    onPick: (TrainingArea) -> Unit,
    onNew: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onEnd: () -> Unit,
) {
    val dot = if (paused) C.gold else C.brand
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.size(8.dp))
            T(if (paused) "PAUSED" else "LIVE", F.round(14f, W.heavy).copy(letterSpacing = 1.4.sp), dot)
            Spacer(Modifier.weight(1f))
            RoundButton(Icons.Filled.Close, "End or discard the session", onClick = onEnd)
        }

        val e = elapsed()
        Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (current != null) {
                AreaIcon(current, 96.dp)
                T(current.name.uppercase(), F.display(40f), C.creme, maxLines = 1, verbatim = false)
                T(clockText((e - (marks.lastOrNull()?.at ?: 0.0)).toInt()), F.display(78f), if (paused) C.gold else C.creme, verbatim = true)
                if (marks.size > 1 || (marks.lastOrNull()?.at ?: 0.0) > 0) {
                    T(trf("TOTAL %s", clockText(e.toInt())), F.round(15f, W.heavy).copy(letterSpacing = 1.2.sp), C.muted, verbatim = true)
                }
            } else {
                T(clockText(e.toInt()), F.display(78f), C.creme, verbatim = true)
                T("WHAT ARE YOU WORKING ON?", F.display(24f), C.creme, align = TextAlign.Center)
            }
            if (marks.isNotEmpty()) Strip(segments(e), Modifier.padding(top = 6.dp))
        }

        LazyVerticalGrid(
            GridCells.Fixed(4),
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(TrainingArea.all + customs, key = { it.id }) { a ->
                val on = a.id == current?.id
                Column(
                    Modifier.press(Haptic.stud) { onPick(a) }.scale(if (on) 1.06f else 1f),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    AreaIcon(a, 54.dp, dim = !on)
                    T(a.name, F.round(12f, W.bold), if (on) C.creme else C.muted, maxLines = 1)
                }
            }
            item(key = "new") {
                Column(Modifier.press(Haptic.stud) { onNew() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(C.char800), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, tr("Make a new category"), tint = C.brand, modifier = Modifier.size(24.dp))
                    }
                    T("New", F.round(12f, W.bold), C.muted, maxLines = 1)
                }
            }
        }

        if (!paused) {
            GameButton("PAUSE", tint = Tint.charcoal, large = true, icon = Icons.Filled.Pause, feel = Haptic.latch, onClick = onPause)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GameButton("RESUME", Modifier.weight(1f), tint = Tint.charcoal, large = true, icon = Icons.Filled.PlayArrow, feel = Haptic.latch, onClick = onResume)
                GameButton("FINISH", Modifier.weight(1f), tint = Tint.gold, large = true, enabled = current != null, icon = Icons.Filled.Check, feel = Haptic.goal, onClick = onFinish)
            }
        }
    }
}

/** The session so far: one blue stretch per category, sized by its time. */
@Composable
private fun Strip(segs: List<Pair<TrainingArea, Double>>, modifier: Modifier = Modifier) {
    val sum = max(1.0, segs.sumOf { it.second })
    Row(modifier.widthIn(max = 260.dp).fillMaxWidth().height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        segs.forEachIndexed { i, s ->
            Box(
                Modifier.weight(max(0.03, s.second / sum).toFloat()).height(6.dp).clip(CircleShape)
                    .background(if (i == segs.lastIndex) C.brand else C.brandMid.copy(alpha = 0.55f)),
            )
        }
    }
}

// MARK: wrap-up

@Composable
private fun WrapStep(
    parts: List<SessionPart>,
    total: Int,
    media: List<String>,
    loading: Int,
    canAdd: Boolean,
    onStep: (Int, Int) -> Unit,
    onView: (String) -> Unit,
    onRemove: (String) -> Unit,
    onAdd: () -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(30.dp),
    ) {
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Disp("NICE WORK", size = 40f)
            T(minText(total.toDouble()), F.display(26f), C.brand, verbatim = true)
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            parts.forEachIndexed { i, p ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AreaIcon(TrainingArea(p.area, p.name, p.icon), 48.dp)
                    T(p.name, F.round(18f, W.bold), C.creme, Modifier.weight(1f), maxLines = 1)
                    StepButton(Icons.Filled.Remove, "One less minute") { onStep(i, -1) }
                    T("${p.minutes}", F.display(24f), C.creme, Modifier.widthIn(min = 40.dp), align = TextAlign.Center, verbatim = true)
                    T("min", F.round(14f, W.semibold), C.muted)
                    StepButton(Icons.Filled.Add, "One more minute") { onStep(i, 1) }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Disp("PHOTOS + VIDEOS", size = 20f)
            val cells = media.map { it as String? } + List(loading) { null } + (if (canAdd) listOf("+") else emptyList())
            cells.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (c in row) {
                        Box(Modifier.weight(1f)) {
                            when {
                                c == "+" -> Box(
                                    Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(C.char850).press(Haptic.stud) { onAdd() },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Filled.Add, tr("Add a photo or video"), tint = C.brand, modifier = Modifier.size(28.dp)) }
                                c == null -> Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(C.char800), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = C.creme, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                                }
                                else -> Box {
                                    Box(Modifier.press(Haptic.stud) { onView(c) }) { MediaTile(c) }
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape).background(C.char950.copy(alpha = 0.8f))
                                            .press { onRemove(c) },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.Close, tr("Remove"), tint = C.creme, modifier = Modifier.size(13.dp)) }
                                }
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val ok = total >= 1 && loading == 0
            GameButton("SAVE SESSION", large = true, enabled = ok, icon = Icons.Filled.Check, feel = Haptic.goal, onClick = onSave)
            T("Discard session", F.round(16f, W.bold), C.muted, Modifier.press { onDiscard() }.padding(8.dp))
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(C.char800).press(Haptic.stud, onClick), contentAlignment = Alignment.Center) {
        Icon(icon, tr(desc), tint = C.creme, modifier = Modifier.size(15.dp))
    }
}

// MARK: - the new category sheet

/** "+": make your own category: a name and an icon. Saved on this phone, shows up after the presets. */
@Composable
fun NewCategory(onDismiss: () -> Unit, made: (TrainingArea) -> Unit) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("soccerball") }
    val focus = remember { FocusRequester() }
    val clean = name.trim()
    LaunchedEffect(Unit) { delay(350); runCatching { focus.requestFocus() } }
    Sheet(onDismiss = onDismiss, skipPartial = false) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                AreaIcon(TrainingArea("new", clean, icon), 64.dp)
                Box(Modifier.weight(1f)) {
                    if (name.isEmpty()) T("Name it", F.display(28f), C.muted)
                    BasicTextField(
                        value = name,
                        onValueChange = { v -> name = if (v.length > 20) v.take(20) else v },
                        singleLine = true,
                        textStyle = F.display(28f).copy(color = C.creme),
                        cursorBrush = SolidColor(C.brand),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
            }
            TrainingArea.iconChoices.chunked(5).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    for (sym in row) {
                        Box(Modifier.weight(1f).press(Haptic.stud) { icon = sym }, contentAlignment = Alignment.Center) {
                            AreaIcon(TrainingArea(sym, "", sym), 52.dp, dim = sym != icon)
                        }
                    }
                }
            }
            val ok = clean.isNotEmpty()
            GameButton("ADD", large = true, enabled = ok, icon = Icons.Filled.Add, feel = Haptic.goal) {
                val a = TrainingArea("c-" + newUuid().take(8).lowercase(), clean, icon)
                TrainingArea.custom = TrainingArea.custom + a
                made(a)
                onDismiss()
            }
        }
    }
}
