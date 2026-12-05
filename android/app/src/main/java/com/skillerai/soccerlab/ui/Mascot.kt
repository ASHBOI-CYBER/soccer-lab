package com.skillerai.soccerlab.ui

// The SOCCER LAB mascot (UI/Mascot.swift): Socco, the logo's ball with two eyes and a smile. It lives on empty pages and
// asks every onboarding question, talking through a speech bubble. The iOS video loops don't exist (no art files), so
// only the drawn character is ported (MascotDrawn); MascotVideo is not ported.
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.R
import com.skillerai.soccerlab.core.tr
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The Soccer Lab mascot, drawn in code: the logo's ball with two eyes and a mouth. It bobs gently, blinks, and its
 * mouth opens and closes while `talking`. Everything is sized from the frame it is given (108 to 200 dp).
 */
@Composable
fun MascotDrawn(talking: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // animations switched off in the phone's settings = a still mascot (Swift: Reduce Motion)
    val still = remember { runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    val ball: ImageBitmap = ImageBitmap.imageResource(R.drawable.app_ball)
    var time by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(still) {
        if (!still) while (true) androidx.compose.runtime.withFrameNanos { time = it / 1_000_000_000.0 }
    }
    BoxWithConstraints(modifier) {
        Canvas(Modifier.size(maxWidth, maxHeight)) {
            val t = if (still) 0.0 else time
            val s = min(size.width, size.height)
            val bob = (sin(t * 2.2) * s * 0.018).toFloat()
            // a blink every ~3.4 s, lasting about a tenth of a second
            val blink = t % 3.4 < 0.12
            val open = if (talking) (0.35 + 0.65 * abs(sin(t * 11))).toFloat() else 0f
            val cx = size.width / 2
            val cy = size.height / 2
            // the shadow on the ground
            drawOval(Color.Black.copy(alpha = 0.35f), Offset(cx - s * 0.25f, cy + s * 0.43f - s * 0.035f), Size(s * 0.5f, s * 0.07f))
            // SOCCO: the logo is the character. Its eyes and smile are part of the picture, so only the changes are
            // drawn on top: closed eyes for a blink, and an open mouth while it talks (fractions of the picture).
            val b = s * 0.9f
            val left = cx - b / 2
            val top = cy - b / 2 + bob - s * 0.03f
            rotate(degrees = (sin(t * 1.3) * 2.5).toFloat(), pivot = Offset(cx, top + b / 2)) {
                drawImage(
                    ball, IntOffset.Zero, IntSize(ball.width, ball.height),
                    IntOffset(left.roundToInt(), top.roundToInt()), IntSize(b.roundToInt(), b.roundToInt()),
                    filterQuality = FilterQuality.High,
                )
                if (blink) {
                    for ((ex, ey) in listOf(0.3125f to 0.453f, 0.6875f to 0.447f)) {
                        val c = Offset(left + b * ex, top + b * ey)
                        val r = b * 0.227f / 2
                        drawCircle(Color.White, r, c)
                        drawCircle(C.charInk, r, c, style = Stroke(b * 0.018f))
                        drawRoundRect(C.charInk, Offset(c.x - b * 0.08f, c.y - b * 0.01f), Size(b * 0.16f, b * 0.02f), CornerRadius(b * 0.01f))
                    }
                }
                if (talking) {
                    translate(left, top) {
                        val mouth = soccoMouth(b, open)
                        drawPath(mouth, C.hex(0x7A1020))
                        drawPath(mouth, C.charInk, style = Stroke(b * 0.012f, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}

/**
 * Socco's open mouth: the top lip is the smile in the artwork, and the lower lip drops as `open` goes 0 to 1.
 * Drawn in the picture's own square (b = its side).
 */
fun soccoMouth(b: Float, open: Float): Path {
    val left = Offset(b * 0.378f, b * 0.625f)
    val right = Offset(b * 0.62f, b * 0.621f)
    return Path().apply {
        moveTo(left.x, left.y)
        quadraticTo(b * 0.5f, b * 0.708f, right.x, right.y)
        quadraticTo(b * 0.5f, b * (0.758f + 0.22f * open), left.x, left.y)
        close()
    }
}

/** A smile whose lower lip drops as `open` goes 0 to 1 (the plain mouth of the Swift file; Socco uses `soccoMouth`). */
fun MascotMouth(size: Size, open: Float): Path {
    val top = size.height * 0.15f
    val drop = size.height * (0.28f + 0.6f * open)
    return Path().apply {
        moveTo(0f, top)
        quadraticTo(size.width / 2, top + size.height * 0.22f, size.width, top)
        quadraticTo(size.width / 2, top + drop * 2, 0f, top)
        close()
    }
}

/** Types `text` out a few characters at a time; `talking` is true while it types. Cancelled with its coroutine. */
object Typer {
    suspend fun run(text: String, shown: (Int) -> Unit, talking: (Boolean) -> Unit, stop: () -> Boolean = { false }): Boolean {
        shown(0)
        delay(220)
        talking(true)
        var i = 0
        for (ch in text) {
            if (stop()) break
            i += 1
            shown(i)
            delay(if (ch == ' ') 40 else 28)
        }
        talking(false)
        return true
    }
}

/** The mascot with its speech bubble above. Lines play in turn; tap it to skip to the next one. (Empty pages.) */
@Composable
fun Mascot(lines: List<String>, size: Dp = 200.dp, modifier: Modifier = Modifier) {
    var line by remember { mutableStateOf(0) }
    var shown by remember { mutableStateOf(0) }
    var talking by remember { mutableStateOf(false) }
    var poke by remember { mutableStateOf(false) }
    var skipped by remember { mutableStateOf(false) }
    val pokeScale by animateFloatAsState(if (poke) 0.92f else 1f, spring(dampingRatio = 0.4f, stiffness = 300f), label = "poke")
    val text = tr(lines.getOrNull(line) ?: "")

    LaunchedEffect(line, lines) {
        skipped = false
        if (!Typer.run(text, { shown = it }, { talking = it }, { skipped })) return@LaunchedEffect
        delay(3200)
        if (lines.size < 2) return@LaunchedEffect
        line = (line + 1) % lines.size
    }
    LaunchedEffect(poke) { if (poke) { delay(120); poke = false } }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-8).dp)) {
        SpeechBubble(text, shown, Modifier.padding(horizontal = 8.dp))
        MascotDrawn(
            talking,
            Modifier.size(size).scale(pokeScale)
                .clickable(remember { MutableInteractionSource() }, indication = null) {
                    Haptics.play(Haptic.pop)
                    poke = true
                    if (shown < text.length) { shown = text.length; talking = false; skipped = true }
                    else if (lines.size > 1) line = (line + 1) % lines.size
                },
        )
    }
}

/**
 * The mascot on the left, asking `text` in a bubble on its right (onboarding questions). Types it once; re-types when
 * the text changes. Tap to finish the line at once.
 */
@Composable
fun MascotSays(text: String, size: Dp = 108.dp, style: TextStyle = F.display(22f), modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(0) }
    var talking by remember { mutableStateOf(false) }
    var poke by remember { mutableStateOf(false) }
    var skipped by remember { mutableStateOf(false) }
    val pokeScale by animateFloatAsState(if (poke) 0.92f else 1f, spring(dampingRatio = 0.4f, stiffness = 300f), label = "poke")
    val words = tr(text)

    LaunchedEffect(words) {
        skipped = false
        Typer.run(words, { shown = it }, { talking = it }, { skipped })
    }
    LaunchedEffect(poke) { if (poke) { delay(120); poke = false } }

    Row(
        modifier.clickable(remember { MutableInteractionSource() }, indication = null) {
            Haptics.play(Haptic.pop)
            poke = true
            shown = words.length
            talking = false
            skipped = true
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MascotDrawn(talking, Modifier.size(size).graphicsLayer { scaleX = pokeScale; scaleY = pokeScale; transformOrigin = TransformOrigin(0.5f, 1f) })
        SpeechBubble(words, shown, Modifier.offset(x = (-2).dp).weight(1f, fill = false), tail = BubbleTail.Leading, style = style, align = TextAlign.Start)
        Spacer(Modifier.width(0.dp))
    }
}

enum class BubbleTail { Bottom, Leading }

/**
 * A rounded bubble with a tail pointing at the mascot (down, or left). The whole line is laid out from the start (the
 * untyped part is invisible) so the bubble never changes size while it types.
 */
@Composable
fun SpeechBubble(
    text: String,
    shown: Int,
    modifier: Modifier = Modifier,
    tail: BubbleTail = BubbleTail.Bottom,
    style: TextStyle = F.round(17f, W.bold),
    align: TextAlign = TextAlign.Center,
) {
    val n = shown.coerceIn(0, text.length)
    val typed = buildAnnotatedString {
        withStyle(SpanStyle(color = C.charInk)) { append(text.substring(0, n)) }
        withStyle(SpanStyle(color = Color.Transparent)) { append(text.substring(n)) }
    }
    Text(
        typed,
        modifier
            .padding(start = if (tail == BubbleTail.Leading) 12.dp else 0.dp, bottom = if (tail == BubbleTail.Bottom) 12.dp else 0.dp)
            .drawBehind {
                val shape = bubblePath(tail, Rect(0f, 0f, size.width, size.height), density)
                translate(0f, 4.dp.toPx()) { drawPath(shape, C.charInk) }
                drawPath(shape, C.creme)
                drawPath(shape, C.line, style = Stroke(1.dp.toPx()))
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        style = style,
        textAlign = align,
    )
}

/** One outline: rounded box with the tail cut into one edge (so the stroke has no line across the tail). */
private fun bubblePath(tail: BubbleTail, r: Rect, density: Float): Path {
    fun dp(v: Float) = v * density
    val c = if (tail == BubbleTail.Leading) min(dp(14f), r.height / 2) else min(dp(20f), r.height / 2)
    val t = if (tail == BubbleTail.Leading) dp(8f) else dp(11f)
    return Path().apply {
        moveTo(r.left + c, r.top)
        arcTo(Rect(r.right - 2 * c, r.top, r.right, r.top + 2 * c), -90f, 90f, false)
        arcTo(Rect(r.right - 2 * c, r.bottom - 2 * c, r.right, r.bottom), 0f, 90f, false)
        if (tail == BubbleTail.Bottom) {
            lineTo(r.center.x + t, r.bottom)
            lineTo(r.center.x, r.bottom + dp(12f))
            lineTo(r.center.x - t, r.bottom)
        }
        arcTo(Rect(r.left, r.bottom - 2 * c, r.left + 2 * c, r.bottom), 90f, 90f, false)
        if (tail == BubbleTail.Leading) {
            val y = r.center.y
            lineTo(r.left, y + t)
            lineTo(r.left - dp(13f), y + dp(3f))
            lineTo(r.left, y - t)
        }
        arcTo(Rect(r.left, r.top, r.left + 2 * c, r.top + 2 * c), 180f, 90f, false)
        close()
    }
}
