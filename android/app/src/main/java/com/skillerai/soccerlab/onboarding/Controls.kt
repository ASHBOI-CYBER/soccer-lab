package com.skillerai.soccerlab.onboarding

// Onboarding controls in the game style: big answer rows, chips, a ball-thumb slider, check boxes, the
// slow back button and the progress bar (Onboarding/Controls.swift).
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.R
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The hard shadow under a chunky control (SwiftUI: `.background(shape.fill(lip).offset(y:))`). Drawn outside the bounds. */
internal fun Modifier.obLip(color: Color, dy: Dp, radius: Dp? = null): Modifier = this.drawBehind {
    val r = radius?.toPx() ?: (size.height / 2)
    drawRoundRect(color, topLeft = Offset(0f, dy.toPx()), size = size, cornerRadius = CornerRadius(r, r))
}

internal val obInk = C.hex(0x070D1F)

/** Big tappable answers. Picking one never moves on by itself: CONTINUE does. */
@Composable
fun Options(
    options: List<String>,
    value: String?,
    verbatim: Boolean = false,
    icon: (@Composable (String) -> Unit)? = null,
    pick: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (o in options) {
            val on = value == o
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier.press(Haptic.pop) { pick(o) }
                    .fillMaxWidth().height(54.dp)
                    .clip(shape)
                    .background(if (on) C.brand.copy(alpha = 0.18f) else C.char800)
                    .border(if (on) 1.5.dp else 1.dp, if (on) C.brand else C.line, shape)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) { icon(o); Spacer(Modifier.width(14.dp)) }
                T(o, F.round(16f, W.semibold), C.creme, Modifier.weight(1f), verbatim = verbatim)
                Box(
                    Modifier.size(26.dp).background(if (on) C.brand else Color.Transparent, CircleShape)
                        .border(1.5.dp, if (on) C.brandHi else C.char600, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
fun Chip(label: String, on: Boolean, height: Dp = 44.dp, toggle: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.press(if (on) Haptic.unlatch else Haptic.pop, toggle)
            .padding(bottom = 3.dp)
            .obLip(if (on) C.brandLip else obInk, 3.dp)
            .height(height)
            .clip(shape)
            .background(
                Brush.verticalGradient(if (on) listOf(C.brandHi, C.brand, C.brandMid) else listOf(C.char700, C.char800)),
            )
            .border(2.5.dp, if (on) C.brandInk else C.charInk, shape)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
        T(label, F.round(15.5f, W.semibold), if (on) Color.White else C.creme, maxLines = 1)
    }
}

/** Wraps chips onto as many lines as they need. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Wrap(spacing: Dp = 8.dp, modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/**
 * Notched slider with the ball as its thumb; a stud tick on every notch. ONLY the ball grabs (2026-10-29):
 * a swipe anywhere else on the row scrolls the page.
 */
@Composable
fun BallSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int = 1,
    unit: String = "",
    compact: Boolean = false,
    onGrab: () -> Unit = {},
) {
    var dragging by remember { mutableStateOf(false) }
    val curValue by rememberUpdatedState(value)
    val curChange by rememberUpdatedState(onValueChange)
    val curGrab by rememberUpdatedState(onGrab)
    val grow by animateFloatAsState(if (dragging) 1.12f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "grab")
    val knob = if (compact) 34.dp else 40.dp
    val span = (range.last - range.first).coerceAtLeast(1)
    BoxWithConstraints(
        Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.padding(top = 26.dp)).height(if (compact) 40.dp else 64.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val w = maxWidth - 36.dp
        val wPx = with(androidx.compose.ui.platform.LocalDensity.current) { w.toPx() }
        val frac = (value - range.first).toFloat() / span
        // track
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(14.dp).clip(CircleShape).background(C.char950).border(2.dp, C.charInk, CircleShape))
        // fill
        Box(
            Modifier.padding(start = 18.dp).width(maxOf(14.dp, w * frac + 9.dp)).height(14.dp).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(C.brandHi, C.brand))),
        )
        // the ball
        Box(
            Modifier.offset(x = w * frac).width(36.dp).height(knob)
                .pointerInput(range, step, wPx) {
                    var startFrac = 0f
                    var acc = 0f
                    detectDragGestures(
                        onDragStart = {
                            startFrac = (curValue - range.first).toFloat() / span
                            acc = 0f
                            dragging = true
                            curGrab()
                            Haptics.play(Haptic.press)
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, drag ->
                        change.consume()
                        acc += drag.x
                        val f = (startFrac + acc / wPx).coerceIn(0f, 1f)
                        val raw = range.first + f * span
                        val v = ((raw / step).roundToInt() * step).coerceIn(range.first, range.last)
                        if (v != curValue) {
                            Haptics.play(if (v == range.first || v == range.last) Haptic.wall else Haptic.stud)
                            curChange(v)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (!compact) {
                Box(Modifier.wrapContentWidth(unbounded = true).offset(y = (-38).dp)) {
                    Box(
                        Modifier.background(C.brandMid, CircleShape).border(2.dp, C.brandInk, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) { T("$value${if (unit.isEmpty()) "" else " $unit"}", F.display(17f), Color.White, maxLines = 1, verbatim = true) }
                }
            }
            IconBall(knob, Modifier.rotate(frac * 540f).scale(grow))
        }
    }
}

/** The app icon's ball (blue panel, 3D shading): the ONE ball used across onboarding (2026-10-29). */
@Composable
fun IconBall(size: Dp = 32.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).drawBehind {
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = this.size.width / 2, center = Offset(this.size.width / 2, this.size.height / 2 + 0.06f * this.size.height))
        },
    ) {
        Image(
            painterResource(R.drawable.app_ball), null,
            Modifier.fillMaxSize().padding(size * 0.015f).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    }
}

/** A chunky 3D tile (same lip + ink as the answer rows): blue when on. */
@Composable
fun Tile3D(on: Boolean, height: Dp = 96.dp, radius: Dp = 20.dp, action: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Box(
        Modifier.press(if (on) Haptic.unlatch else Haptic.pop, action)
            .fillMaxWidth().height(height)
            .then(if (on) Modifier.shadow(12.dp, shape, ambientColor = C.brand.copy(alpha = 0.45f), spotColor = C.brand.copy(alpha = 0.45f)) else Modifier)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (on) listOf(C.brand.copy(alpha = 0.32f), C.brand.copy(alpha = 0.14f)) else listOf(C.char700, C.char800),
                ),
            )
            .border(if (on) 1.5.dp else 1.dp, if (on) C.brand else C.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        content()
        if (on) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(7.dp).size(22.dp).background(C.brand, CircleShape).border(2.dp, C.brandInk, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(11.dp)) }
        }
    }
}

/** A day of the week as a chunky key (the old buttons were too narrow to show their letters). */
@Composable
fun DayKey(day: String, on: Boolean, modifier: Modifier = Modifier, toggle: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.press(if (on) Haptic.unlatch else Haptic.pop, toggle)
            .offset(y = if (on) 2.dp else 0.dp)
            .obLip(if (on) C.brandLip else C.charInk, 4.dp, 14.dp)
            .fillMaxWidth().height(62.dp)
            .clip(shape)
            .background(Brush.verticalGradient(if (on) listOf(C.brandHi, C.brand, C.brandMid) else listOf(C.char700, C.char800)))
            .border(2.5.dp, if (on) C.brandInk else C.charInk, shape),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        T(day.take(1), F.display(22f), if (on) Color.White else C.creme2, verbatim = true, maxLines = 1)
        T(day.uppercase(), F.round(10f, W.bold), (if (on) Color.White else C.creme2).copy(alpha = 0.8f), verbatim = true, maxLines = 1)
    }
}

/** "Where did you find me?": each answer gets its app's logo on its own app-style tile (drawn here, no image files). */
@Composable
fun SourceLogo(source: String, size: Dp = 36.dp) {
    val r = size * 0.26f
    val shape = RoundedCornerShape(r)
    val face: Brush = when (source) {
        "TikTok" -> Brush.verticalGradient(listOf(Color(0xFF010101), Color(0xFF010101)))
        "Instagram" -> Brush.linearGradient(
            listOf(Color(0xFF4F5BD5), Color(0xFF962FBF), Color(0xFFD62976), Color(0xFFFA7E1E), Color(0xFFFEDA75)),
            start = Offset(0f, Float.POSITIVE_INFINITY), end = Offset(Float.POSITIVE_INFINITY, 0f),
        )
        "YouTube" -> Brush.verticalGradient(listOf(Color.White, Color.White))
        "Play Store", "App Store" -> Brush.verticalGradient(listOf(Color(0xFF1BC0FA), Color(0xFF1C6EF2)))
        "A friend" -> Brush.verticalGradient(listOf(C.brandHi, C.brand, C.brandMid))
        else -> Brush.verticalGradient(listOf(C.char600, C.char700))
    }
    Box(
        Modifier.size(size).padding(bottom = 0.dp).obLip(C.charInk, 3.dp, r).clip(shape).background(face)
            .border(1.5.dp, Color.Black.copy(alpha = 0.35f), shape),
        contentAlignment = Alignment.Center,
    ) {
        when (source) {
            "TikTok" -> Canvas(Modifier.fillMaxSize()) {
                val s = this.size.width
                fun note(color: Color, dx: Float, dy: Float) = translate(dx, dy) {
                    val sw = s * 0.085f
                    // stem + flag + round head: the TikTok note
                    val stem = Path().apply {
                        moveTo(s * 0.54f, s * 0.22f); lineTo(s * 0.54f, s * 0.62f)
                    }
                    drawPath(stem, color, style = Stroke(sw, cap = StrokeCap.Round))
                    val flag = Path().apply {
                        moveTo(s * 0.54f, s * 0.22f)
                        cubicTo(s * 0.56f, s * 0.36f, s * 0.64f, s * 0.40f, s * 0.74f, s * 0.40f)
                    }
                    drawPath(flag, color, style = Stroke(sw, cap = StrokeCap.Round))
                    drawCircle(color, radius = s * 0.13f, center = Offset(s * 0.43f, s * 0.64f), style = Stroke(sw))
                }
                note(Color(0xFF25F4EE), -1f, -1f)
                note(Color(0xFFFE2C55), 1f, 1f)
                note(Color.White, 0f, 0f)
            }
            "Instagram" -> Canvas(Modifier.fillMaxSize()) {
                val s = this.size.width
                val sw = s * 0.07f
                drawRoundRect(Color.White, Offset(s * 0.24f, s * 0.24f), Size(s * 0.52f, s * 0.52f), CornerRadius(s * 0.16f), style = Stroke(sw))
                drawCircle(Color.White, radius = s * 0.12f, center = Offset(s * 0.5f, s * 0.5f), style = Stroke(sw))
                drawCircle(Color.White, radius = s * 0.036f, center = Offset(s * 0.66f, s * 0.34f))
            }
            "YouTube" -> Canvas(Modifier.fillMaxSize()) {
                val s = this.size.width
                drawRoundRect(Color(0xFFFF0000), Offset(s * 0.17f, s * 0.29f), Size(s * 0.66f, s * 0.42f), CornerRadius(s * 0.12f))
                val tri = Path().apply {
                    moveTo(s * 0.43f, s * 0.40f); lineTo(s * 0.43f, s * 0.60f); lineTo(s * 0.62f, s * 0.50f); close()
                }
                drawPath(tri, Color.White)
            }
            "Play Store", "App Store" -> Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(size * 0.62f))
            "A friend" -> Icon(Icons.Filled.Group, null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
            else -> Icon(Icons.Filled.MoreHoriz, null, tint = C.creme, modifier = Modifier.size(size * 0.6f))
        }
    }
}

@Composable
fun CheckBox(label: String, on: Boolean, toggle: () -> Unit) {
    Row(
        Modifier.press(if (on) Haptic.unlatch else Haptic.pop, toggle).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(32.dp).background(if (on) C.brand else C.char950, RoundedCornerShape(9.dp))
                .border(2.5.dp, if (on) C.brandInk else C.char600, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
        T(label, F.round(18f, W.semibold), C.creme, Modifier.weight(1f))
    }
}

/** Game-style segmented control. */
@Composable
fun GameSegmented(options: List<String>, value: String, verbatim: Boolean = false, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(C.char950, CircleShape).border(2.dp, C.charInk, CircleShape).padding(4.dp),
    ) {
        for (o in options) {
            val sel = o == value
            Box(
                Modifier.weight(1f).height(44.dp)
                    .clip(CircleShape)
                    .then(if (sel) Modifier.background(Brush.verticalGradient(listOf(C.brandHi, C.brand, C.brandMid))).border(2.dp, C.brandInk, CircleShape) else Modifier)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { if (o != value) { Haptics.play(Haptic.stud); onChange(o) } },
                contentAlignment = Alignment.Center,
            ) { T(o, F.display(17f), if (sel) Color.White else C.muted, maxLines = 1, align = TextAlign.Center, verbatim = verbatim) }
        }
    }
}

/**
 * Back is slow on purpose, but silent (2026-10-29, user: no ring closing, "just make it suddenly delayed"):
 * the tap gives one haptic, then a short wait, then it goes.
 */
@Composable
fun SlowBack(action: () -> Unit) {
    var waiting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val act by rememberUpdatedState(action)
    Box(
        Modifier.size(48.dp).clickable(remember { MutableInteractionSource() }, indication = null) {
            if (waiting) return@clickable
            waiting = true
            Haptics.play(Haptic.unlatch)
            scope.launch {
                delay(200)   // was 0.9 s (user, 2026-11-08: "a lot quicker")
                act()
                waiting = false
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(40.dp).background(C.char800, CircleShape).border(1.dp, C.line, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.ChevronLeft, com.skillerai.soccerlab.core.tr("Back"), tint = C.muted, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun ProgressBar(value: Float, modifier: Modifier = Modifier) {
    val v by animateFloatAsState(value.coerceIn(0f, 1f), spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "progress")
    BoxWithConstraints(modifier.fillMaxWidth().height(6.dp).background(C.char700, CircleShape)) {
        Box(
            Modifier.width(maxOf(8.dp, maxWidth * v)).height(6.dp)
                .shadow(6.dp, CircleShape, ambientColor = C.brand.copy(alpha = 0.8f), spotColor = C.brand.copy(alpha = 0.8f))
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(C.brandHi, C.brand))),
        )
    }
}
