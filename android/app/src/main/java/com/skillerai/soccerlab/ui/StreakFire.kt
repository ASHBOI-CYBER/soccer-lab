package com.skillerai.soccerlab.ui

// The streak is a FIRE (2026-10-26, user: "replace the streak icon with a 3d fire that animates really well and is
// interactive because people think of streak as fire"). On iOS a raymarched 3D flame (Metal shader) + embers; here
// layered, wobbling flame shapes drawn with gradients on a Compose Canvas + the same embers.
//   heat  = how much streak time is left (1 = just trained, the flame shrinks as the 3-day window runs down)
//   It is NEVER out: a 0-day streak is a small low flame.
// Touch it: TAP = it flares up and spits embers; DRAG = it leans after your finger; let go and it springs back and
// wobbles.
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun StreakFire(heat: Double = 1.0, size: Dp = 220.dp, interactive: Boolean = true, modifier: Modifier = Modifier) {
    var time by remember { mutableDoubleStateOf(0.0) }
    var flareAt by remember { mutableDoubleStateOf(-100.0) }
    var flares by remember { mutableIntStateOf(0) }
    // drag: lean; on release it springs back in closed form (no per-frame state)
    var dragX by remember { mutableStateOf<Float?>(null) }
    var releaseAt by remember { mutableDoubleStateOf(-100.0) }
    var releaseLean by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { n -> time = (n - start) / 1e9 }
    }

    fun leanFor(x: Float, s: Float): Double = max(-1f, min(1f, x / (s * 0.55f))).toDouble()
    fun stoke() {
        flareAt = time
        flares += 1
        Haptics.play(Haptic.roar)
    }

    val gestures = if (!interactive) Modifier else Modifier
        .pointerInput(Unit) { detectTapGestures(onTap = { stoke() }) }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { dragX = 0f; Haptics.play(Haptic.press) },
                onHorizontalDrag = { _, amount -> dragX = (dragX ?: 0f) + amount },
                onDragEnd = {
                    releaseLean = leanFor(dragX ?: 0f, this.size.width.toFloat())
                    releaseAt = time
                    dragX = null
                    Haptics.play(Haptic.release)
                },
                onDragCancel = { dragX = null },
            )
        }

    Canvas(modifier.size(size).then(gestures)) {
        val s = this.size.width
        val t = time
        val sinceFlare = t - flareAt
        val flare = if (sinceFlare < 4) exp(-sinceFlare * 1.5) * (1 - exp(-sinceFlare * 14)) else 0.0
        val lean = dragX?.let { leanFor(it, s) } ?: run {
            val ss = t - releaseAt
            if (ss < 4) releaseLean * exp(-ss * 3.2) * cos(ss * 11) else 0.0
        }
        val h = max(0.0, min(1.0, heat))
        val k = s / 220f

        // the warm pool of light on the ground
        drawOval(
            Brush.radialGradient(
                listOf(Color(0xFFFF8A1E).copy(alpha = (0.38f + 0.3f * flare.toFloat()).coerceAtMost(1f)), Color.Transparent),
                center = Offset(s / 2, s * 0.84f), radius = s * 0.42f,
            ),
            topLeft = Offset(s * 0.025f, s * 0.84f - s * 0.1f), size = Size(s * 0.95f, s * 0.2f),
        )
        // a soft hot glow round the flame
        val scale = ((0.55 + 0.45 * h) * (1 + 0.25 * flare)).toFloat()
        val fh = s * 0.62f * scale
        val fw = fh * 0.55f
        val baseY = s * 0.80f
        val cx = s / 2
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFFF6A10).copy(alpha = (0.26f + 0.25f * flare.toFloat()) * (0.5f + 0.5f * h.toFloat())), Color.Transparent),
                center = Offset(cx, baseY - fh * 0.4f), radius = s * 0.5f,
            ),
            radius = s * 0.5f, center = Offset(cx, baseY - fh * 0.4f),
        )

        fun tipSway(phase: Double, amount: Double): Float =
            (amount * (0.06 * sin(t * 3.1 + phase) + 0.035 * sin(t * 5.3 + phase * 2) + 0.3 * lean)).toFloat()

        // the side tongues, then the layers from the outside in
        for (side in listOf(-1, 1)) {
            val ph = if (side < 0) 1.3 else 3.9
            val flick = 1f + 0.08f * sin(t * 8 + ph).toFloat()
            val th = fh * 0.55f * flick
            flame(cx + side * fw * 0.3f, baseY, fw * 0.4f, th, th * tipSway(ph, 1.0) / fh * 1.6f + side * fw * 0.05f,
                listOf(Color(0xFFFF9A2E), Color(0xFFD8300A)), 0.85f)
        }
        data class Layer(val w: Float, val hh: Float, val tip: Color, val base: Color, val phase: Double, val alpha: Float)
        val layers = listOf(
            Layer(1.0f, 1.0f, Color(0xFFD8300A), Color(0xFFFF5A0A), 0.0, 0.96f),
            Layer(0.78f, 0.84f, Color(0xFFFF7A14), Color(0xFFFFA81F), 0.9, 0.97f),
            Layer(0.55f, 0.62f, Color(0xFFFFB92E), Color(0xFFFFE08A), 1.8, 0.98f),
            Layer(0.30f, 0.36f, Color(0xFFFFE9A8), Color(0xFFFFFBEA), 2.7, 1f),
        )
        for (l in layers) {
            val flick = 1f + 0.045f * sin(t * 7 + l.phase).toFloat()
            val lh = fh * l.hh * flick
            flame(cx, baseY, fw * l.w, lh, fh * tipSway(l.phase, 1.0) * l.hh, listOf(l.tip, l.base), l.alpha)
        }

        embers(t, s, k, h, flare, sinceFlare, flares, lean)
    }
}

/** One teardrop of flame: base centre (cx, baseY), width w, height h, the tip pushed `tipDx` sideways. */
private fun DrawScope.flame(cx: Float, baseY: Float, w: Float, h: Float, tipDx: Float, colors: List<Color>, alpha: Float) {
    val p = Path().apply {
        moveTo(cx, baseY)
        cubicTo(cx - w * 0.62f, baseY, cx - w * 0.64f, baseY - h * 0.42f, cx - w * 0.26f + tipDx * 0.3f, baseY - h * 0.66f)
        cubicTo(cx - w * 0.10f + tipDx * 0.6f, baseY - h * 0.82f, cx + tipDx * 0.9f, baseY - h * 0.88f, cx + tipDx, baseY - h)
        cubicTo(cx + w * 0.12f + tipDx * 0.7f, baseY - h * 0.84f, cx + w * 0.32f + tipDx * 0.4f, baseY - h * 0.70f, cx + w * 0.50f + tipDx * 0.2f, baseY - h * 0.45f)
        cubicTo(cx + w * 0.64f, baseY - h * 0.20f, cx + w * 0.62f, baseY, cx, baseY)
        close()
    }
    drawPath(p, Brush.verticalGradient(listOf(colors[0], colors[1]), startY = baseY - h, endY = baseY), alpha = alpha)
}

/**
 * Sparks drifting up out of the flame. Deterministic per ember (seeded by its index), so no per-frame state:
 * a steady trickle + a burst on every tap.
 */
private fun DrawScope.embers(t: Double, s: Float, k: Float, heat: Double, flare: Double, burst: Double, seed: Int, lean: Double) {
    val base = Offset(s / 2, s * 0.8f)
    fun rnd(i: Int, kk: Int): Double {
        val v = sin(i * 12.9898 + kk * 78.233) * 43758.5453
        return v - floor(v)
    }
    fun spark(p: Offset, r: Float, life: Double, hot: Boolean = true) {
        val a = max(0.0, 1 - life).toFloat()
        val col = if (hot) (if (life < 0.35) Color(0xFFFFF0B0) else if (life < 0.7) Color(0xFFFFC531) else Color(0xFFFF7A1A)) else Color(0xFFB0A89A)
        drawCircle(col.copy(alpha = 0.18f * a), r * 2.2f, p, blendMode = BlendMode.Plus)
        drawCircle(col.copy(alpha = a), r, p, blendMode = BlendMode.Plus)
    }
    // steady trickle
    val count = (7 + 7 * heat).toInt()
    for (i in 0 until count) {
        val period = 1.6 + rnd(i, 1) * 1.4
        val life = ((t + rnd(i, 2) * period) / period) % 1.0
        val rise = (life * s * (0.62 + 0.15 * heat)).toFloat()
        val x0 = ((rnd(i, 3) - 0.5) * s * 0.28).toFloat()
        val wig = (sin(t * (2 + rnd(i, 4) * 3) + i) * 9 * life * k).toFloat()
        val drift = (lean * rise * rise / s * 0.6).toFloat()
        spark(Offset(base.x + x0 + wig + drift, base.y - 20 * k - rise), ((1 + rnd(i, 5) * 1.6) * k).toFloat(), life)
    }
    // tap burst: embers thrown up and out, falling back under gravity
    if (burst < 2.2) {
        for (i in 0 until 18) {
            val kk = seed * 31 + i
            val ang = -PI / 2 + (rnd(kk, 6) - 0.5) * 2.2
            val speed = (180 + rnd(kk, 7) * 260) * k
            val tt = burst * (0.8 + rnd(kk, 8) * 0.4)
            val x = base.x + (cos(ang) * speed * tt).toFloat()
            val throwUp = sin(ang) * speed * tt
            val fall = 260 * tt * tt * k
            val top = base.y - s * 0.25f
            spark(Offset(x, top + (throwUp + fall).toFloat()), ((1.2 + rnd(kk, 9) * 1.8) * k).toFloat(), burst / 2.2)
        }
    }
}
