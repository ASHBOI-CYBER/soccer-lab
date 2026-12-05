package com.skillerai.soccerlab.ui

// The coach's board (2026-10-27, notes/25 "Video or board"; animated since 2026-11-16). Drills are drawn from ABOVE
// on a mown pitch: disc cones, ladders, hurdles, goals, the ball and you. On the drill page it PLAYS the drill: you
// run each dashed line in order (with the ball at your feet when it starts there), the ball rolls along each solid
// line (passes, shots), the line draws itself as you go, then it loops. Drills with no lines (toe taps, rolls) show
// the ball tapping side to side. Thumbnails stay still (the whole diagram), and so does "no animations" in settings.
// Data = `board` in library.json (the Board model is in data/Library.kt).
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.data.Board
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The drill board. `playing` = play the drill (the drill page); off for thumbnails (the still diagram).
 * Animates with the frame clock; stays still when the phone has animations turned off.
 */
@Composable
fun DrillBoard(board: Board, modifier: Modifier = Modifier, playing: Boolean = false) {
    val script = remember(board) { BoardScript(board) }
    val context = LocalContext.current
    val reduceMotion = remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    val live = playing && !reduceMotion && board.side != true
    var t by remember { mutableStateOf(0.0) }
    LaunchedEffect(live, script) {
        if (live) {
            val start = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                androidx.compose.runtime.withFrameNanos { n -> t = ((n - start) / 1e9) % script.cycle }
            }
        }
    }
    val measurer = rememberTextMeasurer()
    val label = tr("Diagram of the drill")
    Canvas(modifier.semantics { contentDescription = label }) {
        BoardPainter.grass(this)
        if (board.side == true) {
            BoardPainter.side(this)
        } else {
            val painter = BoardPainter(board, script, size, measurer)
            with(painter) { draw(if (live) t else null) }
        }
    }
}

// MARK: - the script: who moves where, when

/** A point in world metres (x right, y = z down the screen). */
data class Pt(val x: Double, val y: Double)

/** The drill as a timeline: each line of the board in order, how long it takes, and whether the ball goes along. */
class BoardScript(b: Board) {
    class Leg(
        /** world metres */
        val pts: List<Pt>,
        /** the ball travels this line (a pass or a shot) */
        val ball: Boolean,
        /** you run it with the ball at your feet */
        val dribble: Boolean,
        val start: Double,
        val dur: Double,
        val length: Double,
        /** which board path (for its number) */
        val index: Int,
    )

    val legs: List<Leg>
    val cycle: Double
    val youStart: Pt
    val youYaw: Double
    /** The ball you use (the one nearest your start), if any. */
    val ballIndex: Int?

    init {
        val you = b.players.firstOrNull()?.let { Pt(it.x, it.z) } ?: Pt(0.0, 0.0)
        youStart = you
        youYaw = b.players.firstOrNull()?.yaw ?: PI
        val balls = b.balls.map { Pt(it[0], it[1]) }
        ballIndex = balls.indices.minByOrNull { dist(balls[it], you) }
        var ball: Pt? = ballIndex?.let { balls[it] }
        var me = you
        var t = intro
        val out = mutableListOf<Leg>()
        for ((i, p) in b.paths.withIndex()) {
            var pts = p.pts.map { Pt(it[0], it[1]) }
            if (pts.size <= 1) continue
            if (p.both == true) pts = pts + pts.dropLast(1).reversed()
            val len = length(pts)
            if (p.ball == true) {
                val dur = max(0.6, min(2.2, len / 7.5))
                out.add(Leg(pts, ball = true, dribble = false, start = t, dur = dur, length = len, index = i))
                ball = pts.last()
                t += dur + gap
            } else {
                // the ball goes with you when it's at your feet where this run starts
                val carry = ball?.let { dist(it, pts[0]) < 1.3 || dist(it, me) < 1.0 } ?: false
                val dur = max(0.8, min(6.0, len / (if (carry) 2.4 else 3.4)))
                out.add(Leg(pts, ball = false, dribble = carry, start = t, dur = dur, length = len, index = i))
                me = pts.last()
                if (carry) ball = pts.last()
                t += dur + gap
            }
        }
        legs = out
        cycle = if (out.isEmpty()) 2.4 else t + hold
    }

    companion object {
        const val intro = 0.7
        const val gap = 0.35
        const val hold = 1.3

        fun dist(a: Pt, b: Pt): Double = hypot(a.x - b.x, a.y - b.y)
        fun length(p: List<Pt>): Double {
            var s = 0.0
            for (i in 1 until p.size) s += dist(p[i - 1], p[i])
            return s
        }

        /** The point `f` (0...1) of the way along a line, and the direction it's heading. */
        fun along(p: List<Pt>, f: Double): Pair<Pt, Pt> {
            val total = length(p)
            var left = max(0.0, min(1.0, f)) * total
            for (i in 1 until p.size) {
                val a = p[i - 1]
                val b = p[i]
                val d = dist(a, b)
                if (left <= d || b == p.last()) {
                    val k = if (d > 0) min(1.0, left / d) else 0.0
                    return Pt(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k) to Pt(b.x - a.x, b.y - a.y)
                }
                left -= d
            }
            return (p.lastOrNull() ?: Pt(0.0, 0.0)) to Pt(0.0, -1.0)
        }

        /** The line up to `f` of the way along. */
        fun partial(p: List<Pt>, f: Double): List<Pt> {
            val total = length(p)
            var left = max(0.0, min(1.0, f)) * total
            val out = mutableListOf(p[0])
            for (i in 1 until p.size) {
                val a = p[i - 1]
                val b = p[i]
                val d = dist(a, b)
                if (left >= d) {
                    out.add(b)
                    left -= d
                } else {
                    val k = if (d > 0) left / d else 0.0
                    out.add(Pt(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k))
                    break
                }
            }
            return out
        }

        fun ease(x: Double): Double = if (x < 0.5) 2 * x * x else 1 - (-2 * x + 2).pow(2) / 2
    }
}

// MARK: - drawing

private fun hex(v: Long, alpha: Float = 1f) = Color(0xFF000000 or v).copy(alpha = alpha)

class BoardPainter(
    private val board: Board,
    private val script: BoardScript,
    private val size: Size,
    private val measurer: TextMeasurer,
) {
    private val u: Float = max(min(size.width, size.height) / 300f, 0.42f)
    private val fitCx: Double
    private val fitCz: Double
    private val fitS: Double

    init {
        // fit everything (min span so a one-ball drill isn't blown up)
        val xs = mutableListOf<Double>()
        val zs = mutableListOf<Double>()
        for (p in board.props) {
            xs.add(p.x); zs.add(p.z)
            if (p.k == "ladder") xs.add(p.x + (p.rungs ?: 4).toDouble() * 0.45)
            if (p.k == "goal") { xs.add(p.x - 3.66); xs.add(p.x + 3.66); zs.add(p.z - 1.2) }
            if (p.k == "wall") { val h = (p.w ?: 4.0) / 2; xs.add(p.x - h); xs.add(p.x + h); zs.add(p.z - 0.4) }
        }
        for (m in board.players) { xs.add(m.x); zs.add(m.z) }
        for (b in board.balls) { xs.add(b[0]); zs.add(b[1]) }
        for (path in board.paths) for (q in path.pts) { xs.add(q[0]); zs.add(q[1]) }
        val minX = xs.minOrNull() ?: 0.0
        val maxX = xs.maxOrNull() ?: 0.0
        val minZ = zs.minOrNull() ?: 0.0
        val maxZ = zs.maxOrNull() ?: 0.0
        val w = max(maxX - minX, 1.3)
        val h = max(maxZ - minZ, 1.3)
        val pad = 26.0 * u + 10
        fitS = min((size.width - 2 * pad) / w, (size.height - 2 * pad) / h)
        fitCx = (minX + maxX) / 2
        fitCz = (minZ + maxZ) / 2
    }

    private fun pt(p: Pt): Offset = pt(p.x, p.y)
    private fun pt(x: Double, z: Double): Offset =
        Offset((size.width / 2 + (x - fitCx) * fitS).toFloat(), (size.height / 2 + (z - fitCz) * fitS).toFloat())

    /** t = seconds into the loop; null = the still diagram (every line drawn, everyone at the start). */
    fun DrawScope.draw(t: Double?) {
        // props
        for (p in board.props) prop(p)

        // lines: still = all of them; live = faint ahead, bright behind
        val numbered = board.paths.size > 1
        val fadeOut = t?.let { max(0.0, min(1.0, (script.cycle - it) / 0.45)) } ?: 1.0
        for (leg in script.legs) {
            val pts = leg.pts.map { pt(it) }
            if (t == null) { line(pts, ball = leg.ball, alpha = 1.0, head = true); continue }
            line(pts, ball = leg.ball, alpha = 0.22, head = false, ghost = true)
            if (t >= leg.start) {
                val f = BoardScript.ease(min(1.0, (t - leg.start) / leg.dur))
                line(BoardScript.partial(leg.pts, f).map { pt(it) }, ball = leg.ball, alpha = 0.95 * fadeOut, head = f >= 1)
            }
        }

        // where you and the ball are now
        var you = script.youStart
        var facing = Pt(sin(script.youYaw), cos(script.youYaw))
        var ball: Pt? = script.ballIndex?.let { Pt(board.balls[it][0], board.balls[it][1]) }
        var rolled = 0.0
        var moving = false
        if (t != null) {
            for (leg in script.legs) {
                if (t < leg.start) break
                val f = BoardScript.ease(min(1.0, (t - leg.start) / leg.dur))
                val (p, dir) = BoardScript.along(leg.pts, f)
                if (leg.ball) {
                    ball = p
                    rolled += leg.length * f
                } else {
                    you = p
                    if (hypot(dir.x, dir.y) > 0.001) facing = dir
                    if (leg.dribble) {
                        val n = max(0.001, hypot(facing.x, facing.y))
                        ball = Pt(p.x + facing.x / n * 0.42, p.y + facing.y / n * 0.42)
                        rolled += leg.length * f
                    }
                }
                if (t < leg.start + leg.dur) moving = true
            }
        }
        // no lines to follow: the ball taps side to side at your feet
        var tap: Double? = null
        val b0 = ball
        if (t != null && script.legs.isEmpty() && b0 != null) {
            val beat = t / 0.55
            val side = if (beat.toInt() % 2 == 0) 1.0 else -1.0
            val k = sin((beat - floor(beat)) * PI)
            ball = Pt(b0.x + side * 0.22 * k, b0.y)
            rolled = beat * 0.5
            tap = beat - floor(beat)
        }

        // other players, then you, then the ball (on top)
        for ((i, m) in board.players.withIndex()) {
            if (i > 0) player(pt(m.x, m.z), Pt(sin(m.yaw), cos(m.yaw)), m.kit, me = false)
        }
        if (board.players.isNotEmpty()) player(pt(you), facing, "you", me = true, bob = if (moving) (t ?: 0.0) else null)
        for ((i, b) in board.balls.withIndex()) if (i != script.ballIndex) drawBall(pt(b[0], b[1]), 0.0)
        val bl = ball
        if (bl != null) {
            if (tap != null && tap < 0.5) ripple(pt(bl), tap / 0.5)
            drawBall(pt(bl), rolled * 2.2)
        }
        // step numbers last, so the player never hides number 1
        if (numbered) {
            for (leg in script.legs) {
                badge("${leg.index + 1}", pt(leg.pts[0]), lit = t?.let { it >= leg.start && it < leg.start + leg.dur } ?: false)
            }
        }
    }

    // MARK: pieces

    private fun coneColor(c: String?): Color = when (c) {
        "red" -> hex(0xE5484D)
        "blue" -> hex(0x2F7BFF)
        "yellow" -> hex(0xF5C542)
        "green" -> hex(0x2BB673)
        else -> hex(0xFF8A1F)
    }

    private fun DrawScope.prop(p: Board.Prop) {
        val c = pt(p.x, p.z)
        when (p.k) {
            "ladder" -> {
                val rungs = p.rungs ?: 4
                val a = pt(p.x, p.z - 0.25)
                val b = pt(p.x + rungs * 0.45, p.z + 0.25)
                val rl = a.x
                val rt = a.y
                val rw = b.x - a.x
                val rh = max(b.y - a.y, 14 * u)
                val yellow = hex(0xF5C542)
                drawRect(Color.Black.copy(alpha = 0.25f), Offset(rl + 1.5f * u, rt + 2 * u), Size(rw, rh), style = Stroke(3 * u))
                for (i in 1 until rungs) {
                    val x = rl + rw * i / rungs
                    drawLine(yellow.copy(alpha = 0.9f), Offset(x, rt), Offset(x, rt + rh), strokeWidth = 2.2f * u)
                }
                drawLine(yellow, Offset(rl, rt), Offset(rl + rw, rt), strokeWidth = 3 * u, cap = StrokeCap.Round)
                drawLine(yellow, Offset(rl, rt + rh), Offset(rl + rw, rt + rh), strokeWidth = 3 * u, cap = StrokeCap.Round)
            }
            "hurdle" -> {
                // the bar lies across the run: yaw 1.57 = along z
                val dx = cos(p.yaw).toFloat()
                val dz = (-sin(p.yaw)).toFloat()
                val half = 10 * u
                val a = Offset(c.x - dx * half, c.y - dz * half)
                val b = Offset(c.x + dx * half, c.y + dz * half)
                drawLine(Color.Black.copy(alpha = 0.25f), a + Offset(2 * u, 3 * u), b + Offset(2 * u, 3 * u), strokeWidth = 5 * u, cap = StrokeCap.Round)
                drawLine(hex(0xFF8A1F), a, b, strokeWidth = 4.5f * u, cap = StrokeCap.Round)
                for (e in listOf(a, b)) drawCircle(Color.White, 3 * u, e)
            }
            "wall" -> {
                // a brick wall seen from above, with its shadow on the grass
                val h = (p.w ?: 4.0) / 2
                val a = pt(p.x - h, p.z - 0.32)
                val b = pt(p.x + h, p.z)
                val rl = a.x
                val rt = a.y
                val rw = b.x - a.x
                val rh = max(b.y - a.y, 9 * u)
                drawRect(Color.Black.copy(alpha = 0.3f), Offset(rl, rt + 4 * u), Size(rw, rh))
                drawRect(Brush.verticalGradient(listOf(hex(0xC9B79C), hex(0xA8957A)), startY = rt, endY = rt + rh), Offset(rl, rt), Size(rw, rh))
                val bricks = Path()
                val rows = 2
                val bw = 12 * u
                for (row in 0 until rows) {
                    val y0 = rt + rh * row / rows
                    val y1 = rt + rh * (row + 1) / rows
                    if (row > 0) { bricks.moveTo(rl, y0); bricks.lineTo(rl + rw, y0) }
                    var x = rl + (if (row % 2 == 0) bw else bw / 2)
                    while (x < rl + rw) { bricks.moveTo(x, y0); bricks.lineTo(x, y1); x += bw }
                }
                drawPath(bricks, Color.Black.copy(alpha = 0.18f), style = Stroke(0.8f * u))
                drawRect(Color.Black.copy(alpha = 0.35f), Offset(rl, rt), Size(rw, rh), style = Stroke(1 * u))
                drawRect(Color.White.copy(alpha = 0.35f), Offset(rl, rt), Size(rw, 1.2f * u), style = Stroke(1 * u))
            }
            "goal" -> {
                val a = pt(p.x - 3.66, p.z)
                val b = pt(p.x + 3.66, p.z - 1.0)
                val nl = a.x
                val nt = b.y
                val nw = b.x - a.x
                val nh = a.y - b.y
                val nr = nl + nw
                val nb = nt + nh
                drawRect(Color.White.copy(alpha = 0.10f), Offset(nl, nt), Size(nw, nh))
                val mesh = Path()
                var x = nl
                while (x < nr) { mesh.moveTo(x, nt); mesh.lineTo(x, nb); x += 5 * u }
                var y = nt
                while (y < nb) { mesh.moveTo(nl, y); mesh.lineTo(nr, y); y += 5 * u }
                drawPath(mesh, Color.White.copy(alpha = 0.18f), style = Stroke(0.6f * u))
                drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, nb), Offset(size.width, nb), strokeWidth = 2 * u)
                val frame = Path()
                frame.moveTo(nl, nb); frame.lineTo(nl, nt); frame.lineTo(nr, nt); frame.lineTo(nr, nb)
                drawPath(frame, Color.White.copy(alpha = 0.55f), style = Stroke(1.5f * u))
                for (px in listOf(nl, nr)) drawCircle(Color.White, 3.5f * u, Offset(px, nb))
                drawLine(Color.White, Offset(nl, nb), Offset(nr, nb), strokeWidth = 3 * u)
            }
            else -> {   // a disc cone seen from above
                val r = 7.5f * u
                val col = coneColor(p.c)
                drawCircle(Color.Black.copy(alpha = 0.28f), r, Offset(c.x + 1.5f * u, c.y + 2.5f * u))
                drawCircle(col, r, c)
                drawCircle(Color.White.copy(alpha = 0.22f), r * 0.58f, c)
                drawCircle(Color.Black.copy(alpha = 0.35f), r * 0.26f, c)
                val sr = r * 0.8f
                drawArc(
                    Color.White.copy(alpha = 0.55f), 200f, 60f, false, Offset(c.x - sr, c.y - sr), Size(2 * sr, 2 * sr),
                    style = Stroke(1.4f * u, cap = StrokeCap.Round),
                )
            }
        }
    }

    /** A line: dashed blue = you run, solid white = the ball travels. `ghost` = the faint guide ahead of you. */
    private fun DrawScope.line(pts: List<Offset>, ball: Boolean, alpha: Double, head: Boolean, ghost: Boolean = false) {
        if (pts.size <= 1 || alpha <= 0.01) return
        val p = Path()
        p.moveTo(pts[0].x, pts[0].y)
        for (q in pts.drop(1)) p.lineTo(q.x, q.y)
        val color = if (ghost) Color.White else if (ball) Color.White else C.brandHi
        val width = (if (ghost) 2f else if (ball) 3.4f else 3.2f) * u
        val dash: PathEffect? = if (ball) null else PathEffect.dashPathEffect(floatArrayOf(7 * u, 6 * u))
        if (!ghost) {
            drawPath(
                p, (if (ball) Color.White else C.brand).copy(alpha = (0.28 * alpha).toFloat()),
                style = Stroke(width + 5 * u, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash),
            )
        }
        drawPath(p, color.copy(alpha = alpha.toFloat()), style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash))
        if (head) arrowHead(pts[pts.size - 2], pts.last(), color.copy(alpha = alpha.toFloat()))
    }

    private fun DrawScope.arrowHead(a: Offset, b: Offset, color: Color) {
        val ang = atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())
        val l = 11 * u
        val w = 0.5
        val h = Path()
        h.moveTo(b.x, b.y)
        h.lineTo(b.x - l * cos(ang - w).toFloat(), b.y - l * sin(ang - w).toFloat())
        h.lineTo(b.x - l * cos(ang + w).toFloat(), b.y - l * sin(ang + w).toFloat())
        h.close()
        drawPath(h, color)
    }

    private fun DrawScope.label(s: String, at: Offset, sizePx: Float, color: Color) {
        val layout = measurer.measure(s, TextStyle(fontSize = sizePx.toSp(), fontWeight = FontWeight.Black, color = color))
        drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
    }

    private fun DrawScope.badge(s: String, c: Offset, lit: Boolean) {
        val r = (if (lit) 9.5f else 8f) * u
        val at = Offset(c.x - 19 * u, c.y - 17 * u)
        drawCircle(if (lit) C.brand else Color.Black.copy(alpha = 0.55f), r, at)
        drawCircle(Color.White.copy(alpha = if (lit) 0.9f else 0.5f), r, at, style = Stroke(1.2f * u))
        label(s, at, 10 * u, Color.White)
    }

    /** A player from above: shadow, shoulders in the kit colour, head, and a chevron where they face. */
    private fun DrawScope.player(c: Offset, facing: Pt, kit: String, me: Boolean, bob: Double? = null) {
        val r = 11.5f * u * (1 + (bob?.let { 0.04 * sin(it * 14) } ?: 0.0)).toFloat()
        val n = max(0.001, hypot(facing.x, facing.y))
        val fx = (facing.x / n).toFloat()
        val fy = (facing.y / n).toFloat()
        val fill = if (me) C.brand else if (kit == "keeper") hex(0xFF9F43) else hex(0x5A6172)
        drawCircle(Color.Black.copy(alpha = 0.3f), r, Offset(c.x + 2 * u, c.y + 3 * u))
        // facing chevron
        val nose = Path()
        nose.moveTo(c.x + fx * r * 1.62f, c.y + fy * r * 1.62f)
        nose.lineTo(c.x + fx * r * 0.85f - fy * r * 0.55f, c.y + fy * r * 0.85f + fx * r * 0.55f)
        nose.lineTo(c.x + fx * r * 0.85f + fy * r * 0.55f, c.y + fy * r * 0.85f - fx * r * 0.55f)
        nose.close()
        drawPath(nose, if (me) Color.White else fill)
        drawCircle(Brush.linearGradient(listOf(fill, fill.copy(alpha = 0.78f)), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), r, c)
        drawCircle(if (me) Color.White else Color.Black.copy(alpha = 0.45f), r, c, style = Stroke((if (me) 2.2f else 1.5f) * u))
        drawCircle(hex(0x1B1E26), r * 0.42f, c)
        if (me) {
            val at = Offset(c.x, c.y + r + 9 * u)
            val w = 26 * u
            val h = 12 * u
            drawRoundRect(Color.Black.copy(alpha = 0.55f), Offset(at.x - w / 2, at.y - h / 2), Size(w, h), CornerRadius(h / 2))
            label("YOU", at, 7.5f * u, Color.White)
        }
    }

    /** A ball from above, spinning as it rolls. */
    private fun DrawScope.drawBall(c: Offset, spin: Double) {
        val r = 5.8f * u
        drawCircle(Color.Black.copy(alpha = 0.32f), r, Offset(c.x + 1.5f * u, c.y + 2.5f * u))
        drawCircle(Brush.radialGradient(listOf(Color.White, hex(0xD9DDE5)), Offset(c.x - r * 0.35f, c.y - r * 0.35f), r * 1.4f), r, c)
        fun pentagon(at: Offset, s: Float, rot: Double): Path {
            val p = Path()
            for (i in 0 until 5) {
                val a = rot + i * 2 * PI / 5 - PI / 2
                val x = at.x + cos(a).toFloat() * s
                val y = at.y + sin(a).toFloat() * s
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            return p
        }
        val clip = Path().apply { addOval(Rect(Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))) }
        val dark = hex(0x15171C)
        clipPath(clip) {
            drawPath(pentagon(c, r * 0.36f, spin), dark)
            for (i in 0 until 5) {
                val a = spin + i * 2 * PI / 5 - PI / 2
                drawPath(pentagon(Offset(c.x + cos(a).toFloat() * r * 0.95f, c.y + sin(a).toFloat() * r * 0.95f), r * 0.3f, spin + PI / 5), dark)
            }
        }
        drawCircle(Color.Black.copy(alpha = 0.55f), r, c, style = Stroke(0.8f * u))
    }

    private fun DrawScope.ripple(c: Offset, k: Double) {
        val r = (7 + 12 * k).toFloat() * u
        drawCircle(Color.White.copy(alpha = (0.5 * (1 - k)).toFloat()), r, c, style = Stroke(1.5f * u))
    }

    companion object {
        // MARK: pitch

        /** Mown grass in diagonal stripes, darker at the edges, with a faint chalk box. */
        fun grass(ds: DrawScope) = with(ds) {
            val w = size.width
            val h = size.height
            drawRect(Brush.verticalGradient(listOf(hex(0x2F9A4D), hex(0x23793B)), startY = 0f, endY = h))
            val diag = hypot(w, h)
            val band = max(18f, diag / 11)
            rotate(-28f, Offset(w / 2, h / 2)) {
                var x = -diag
                var i = 0
                while (x < diag) {
                    if (i % 2 == 0) drawRect(Color.White.copy(alpha = 0.05f), Offset(w / 2 + x, h / 2 - diag), Size(band, 2 * diag))
                    x += band
                    i += 1
                }
            }
            // grain
            val u = max(min(w, h) / 300f, 0.42f)
            for (k in 0 until 90) {
                val px = (sin(k * 12.9898) * 43758.5453) % 1.0
                val py = (sin(k * 78.233) * 12543.123) % 1.0
                drawOval(Color.Black.copy(alpha = 0.12f), Offset((abs(px) * w).toFloat(), (abs(py) * h).toFloat()), Size(1.6f * u, 1.6f * u))
            }
            drawRoundRect(
                Color.White.copy(alpha = 0.10f), Offset(10 * u, 10 * u), Size(w - 20 * u, h - 20 * u), CornerRadius(6 * u),
                style = Stroke(1.5f * u),
            )
            val endR = diag * 0.62f
            val startFrac = (min(w, h) * 0.35f / endR).coerceIn(0f, 1f)
            drawRect(
                Brush.radialGradient(
                    colorStops = arrayOf(0f to Color.Transparent, startFrac to Color.Transparent, 1f to Color.Black.copy(alpha = 0.32f)),
                    center = Offset(w / 2, h / 2), radius = endR,
                ),
            )
        }

        // MARK: side view (copenhagen plank): forearm down, body straight, partner holds the top leg, hips go up and down

        fun side(ds: DrawScope) = with(ds) {
            val u = min(size.width, size.height) / 300f
            val w = size.width
            val h = size.height
            val ground = h * 0.78f
            fun p(x: Float, y: Float) = Offset(w / 2 + x * u, ground - y * u)
            drawLine(Color.White.copy(alpha = 0.55f), Offset(0f, ground), Offset(w, ground), strokeWidth = 2 * u)
            val limb = Stroke(9 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val mate = hex(0x5A6172)
            val elbow = p(-120f, 0f)
            val shoulder = p(-112f, 34f)
            val hip = p(-20f, 52f)
            val ankle = p(80f, 72f)
            val body = Path()
            body.moveTo(elbow.x, elbow.y); body.lineTo(shoulder.x, shoulder.y); body.lineTo(hip.x, hip.y); body.lineTo(ankle.x, ankle.y)
            drawPath(body, C.brandHi, style = limb)
            val hand = Path()
            hand.moveTo(elbow.x, elbow.y); hand.lineTo(p(-82f, 0f).x, p(-82f, 0f).y)
            drawPath(hand, C.brandHi, style = limb)
            val face = p(-128f, 54f)
            val hr = 12 * u
            drawCircle(C.brandHi, hr, face)
            val pf = p(112f, 0f)
            val ph = p(112f, 70f)
            val ps = p(112f, 128f)
            val m = Path()
            m.moveTo(pf.x, pf.y); m.lineTo(ph.x, ph.y); m.lineTo(ps.x, ps.y)
            drawPath(m, mate, style = limb)
            val arm = Path()
            val a0 = p(112f, 116f)
            val a1 = p(86f, 76f)
            arm.moveTo(a0.x, a0.y); arm.lineTo(a1.x, a1.y)
            drawPath(arm, mate, style = limb)
            drawCircle(mate, hr, p(112f, 148f))
            val top = p(-20f, 108f)
            val bottom = p(-20f, 66f)
            drawLine(Color.White, bottom, top, strokeWidth = 3.5f * u, cap = StrokeCap.Round)
            for ((from, to) in listOf(bottom to top, top to bottom)) {
                val ang = atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble())
                val l = 11 * u
                val wd = 0.5
                val head = Path()
                head.moveTo(to.x, to.y)
                head.lineTo(to.x - l * cos(ang - wd).toFloat(), to.y - l * sin(ang - wd).toFloat())
                head.lineTo(to.x - l * cos(ang + wd).toFloat(), to.y - l * sin(ang + wd).toFloat())
                head.close()
                drawPath(head, Color.White)
            }
        }
    }
}
