package com.skillerai.soccerlab.screens

// PROFILE extras (SOCCER LAB, 2026-11-13): the skill map, career totals, and achievements. Everything is worked out
// from what is on the phone: the training log, runs, film reviews and the food log. Nothing here is compared with other
// players.
// 2026-12-03: the skill map is SKILL MAP v2 (ui/SpiderGraph.kt `SkillMap`): seven attributes that start low for
// everyone and grow only from real training (sets, sessions, runs, film), with a 4-weeks-ago outline to show progress.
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.lower
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Drill
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.Recommend
import com.skillerai.soccerlab.data.air
import com.skillerai.soccerlab.data.roundedInt
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LabBar
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.LabPanel
import com.skillerai.soccerlab.ui.LocalPages
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.ScreenTitle
import com.skillerai.soccerlab.ui.SkillAttr
import com.skillerai.soccerlab.ui.SkillMap
import com.skillerai.soccerlab.ui.SkillSnapshot
import com.skillerai.soccerlab.ui.SkillSource
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.labSkillColor
import com.skillerai.soccerlab.ui.skillMap
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The Material icon for the SF Symbol names the Profile and Settings screens use. */
internal fun profileIcon(sf: String): ImageVector = when (sf) {
    "target" -> Icons.Filled.GpsFixed
    "arrow.left.arrow.right" -> Icons.Filled.SwapHoriz
    "figure.soccer", "soccerball" -> Icons.Filled.SportsSoccer
    "bolt.fill" -> Icons.Filled.Bolt
    "shield.fill" -> Icons.Filled.Shield
    "dumbbell.fill" -> Icons.Filled.FitnessCenter
    "checkmark.circle.fill" -> Icons.Filled.CheckCircle
    "stopwatch.fill" -> Icons.Filled.Timer
    "figure.run" -> Icons.Filled.DirectionsRun
    "video.fill" -> Icons.Filled.Videocam
    "wrench.and.screwdriver.fill" -> Icons.Filled.Build
    "plus.circle.fill" -> Icons.Filled.AddCircle
    "calendar" -> Icons.Filled.CalendarMonth
    "clock.fill" -> Icons.Filled.Schedule
    "flame.fill" -> Icons.Filled.LocalFireDepartment
    "hourglass" -> Icons.Filled.HourglassBottom
    "checkmark.seal.fill" -> Icons.Filled.Verified
    "map.fill" -> Icons.Filled.Map
    "fork.knife" -> Icons.Filled.Restaurant
    "arrow.up.right" -> Icons.Filled.CallMade
    "trophy.fill" -> Icons.Filled.EmojiEvents
    "chart.line.uptrend.xyaxis" -> Icons.Filled.TrendingUp
    "hexagon.fill" -> Icons.Filled.Insights
    "camera.fill" -> Icons.Filled.PhotoCamera
    "person.fill" -> Icons.Filled.Person
    "mappin.and.ellipse" -> Icons.Filled.Place
    "figure.stand" -> Icons.Filled.Person
    "shoeprints.fill" -> Icons.Filled.DirectionsWalk
    "bell.fill" -> Icons.Filled.Notifications
    "iphone.radiowaves.left.and.right" -> Icons.Filled.Vibration
    "person.2.wave.2.fill" -> Icons.Filled.Groups
    "star.fill" -> Icons.Filled.Star
    "envelope.fill" -> Icons.Filled.Email
    "creditcard.fill" -> Icons.Filled.CreditCard
    "arrow.clockwise" -> Icons.Filled.Refresh
    "hand.raised.fill" -> Icons.Filled.PanTool
    "doc.text.fill" -> Icons.Filled.Description
    "trash.fill" -> Icons.Filled.Delete
    "globe" -> Icons.Filled.Language
    else -> Icons.Filled.SportsSoccer
}

private fun f1(v: Double): String = String.format(Locale.ROOT, "%.1f", v)

// MARK: - skill map


@Composable
fun SkillMapCard() {
    val store = AppStore.shared
    val pages = LocalPages.current
    var mode by remember { mutableStateOf("Radar") }
    val now = store.skillMap()
    val then = store.skillMap(daysAgo = 28)
    val thenName = if (then.trained) "4 weeks ago" else "Start"
    val nowR = now.ratings
    val thenR = then.ratings
    LabPanel(padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // header
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(profileIcon("hexagon.fill"), null, tint = C.brand, modifier = Modifier.size(15.dp))
                T("SKILL MAP", F.round(12f, W.bold).copy(letterSpacing = 1.6.sp), C.brandHi)
                Spacer(Modifier.weight(1f))
                Row(Modifier.clip(CircleShape).background(C.char700).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (m in listOf("Radar", "Ratings")) {
                        Box(
                            Modifier.height(30.dp).clip(CircleShape).background(if (mode == m) C.brand else Color.Transparent)
                                .plainTap { mode = m; Haptics.play(Haptic.stud) }.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            T(m.uppercase(), F.round(11f, W.bold).copy(letterSpacing = 1.sp), if (mode == m) Color.White else C.muted, maxLines = 1)
                        }
                    }
                }
            }
            if (!now.trained) Starter()
            if (mode == "Radar") {
                SkillRadar(
                    keys = SkillMap.keys, labels = SkillMap.all.associate { it.key to it.short },
                    now = nowR, then = if (now.trained) thenR else null, dim = !now.trained,
                    modifier = Modifier.height(290.dp).fillMaxWidth(),
                )
                if (now.trained) Legend(thenName)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (a in SkillMap.all) {
                        RatingRow(a, now = nowR[a.key] ?: 0, then = thenR[a.key] ?: 0, base = now.base[a.key] ?: 0, trained = now.trained) {
                            pages.push { SkillDetail(a.key) }
                        }
                    }
                }
            }
            Footer(now, then)
        }
    }
}

/** Before any training: a friendly line instead of big numbers. */
@Composable
private fun Starter() {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(C.brand.copy(alpha = 0.08f)).border(1.dp, C.brand.copy(alpha = 0.35f), shape).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(C.brand.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(profileIcon("figure.soccer"), null, tint = C.brandHi, modifier = Modifier.size(19.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            T("Train to build your map", F.round(16f, W.bold), C.creme)
            T("Everyone starts here. Tick drill sets, finish sessions and record runs. Each skill grows from the training you really do.", F.round(13f, W.medium), C.muted)
        }
    }
}

@Composable
private fun Legend(thenName: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val dash = C.creme2.copy(alpha = 0.7f)
            Canvas(Modifier.width(22.dp).height(2.dp)) {
                drawLine(dash, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            }
            T(thenName.uppercase(), F.round(11f, W.bold).copy(letterSpacing = 1.sp), C.muted, maxLines = 1)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.width(22.dp).height(3.dp).clip(CircleShape).background(C.brand))
            T("NOW", F.round(11f, W.bold).copy(letterSpacing = 1.sp), C.creme2)
        }
        Spacer(Modifier.weight(1f))
        T("Tap a skill", F.round(11f, W.semibold), C.muted, maxLines = 1)
    }
}

@Composable
private fun RatingRow(a: SkillAttr, now: Int, then: Int, base: Int, trained: Boolean, open: () -> Unit) {
    val tint = labSkillColor(a.tint)
    val gain = if (trained) now - then else 0
    val spoken = tr(a.name) + ": " + now + (if (gain > 0) trf(", up %d in 4 weeks", gain) else "")
    Column(
        Modifier.fillMaxWidth().plainTap(open).semantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(profileIcon(a.icon), null, tint = tint, modifier = Modifier.width(18.dp).size(14.dp))
            T(a.name, F.round(15f, W.semibold), C.creme, maxLines = 1)
            Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(12.dp))
            Spacer(Modifier.weight(1f))
            if (gain > 0) T("+$gain", F.round(12f, W.bold), labSkillColor("Stretching"), verbatim = true)
            T("$now", F.system(17f, W.bold), if (trained) C.creme else C.creme2, verbatim = true)
        }
        SkillBar(then = if (trained) then else now, now = now, color = tint)
        if (now <= base) T(a.hint, F.round(12f, W.medium), C.muted)
    }
}

@Composable
private fun Footer(now: SkillSnapshot, then: SkillSnapshot) {
    val g = now.overall - then.overall
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        T("Overall", F.round(13f, W.semibold), C.muted)
        T("${now.overall}", F.system(17f, W.bold), if (now.trained) C.creme else C.creme2, verbatim = true)
        Spacer(Modifier.weight(1f))
        if (!now.trained) {
            T("Your starting level", F.round(12f, W.medium), C.muted)
        } else if (g > 0) {
            T(if (then.trained) trf("+%d in 4 weeks", g) else trf("+%d since you started", g), F.round(12f, W.bold), labSkillColor("Stretching"), verbatim = true)
        } else {
            T("Train this week to grow it", F.round(12f, W.medium), C.muted)
        }
    }
    if (now.trained) T(steady(now), F.round(12f, W.medium), C.muted, verbatim = true)
}

/** "12 days trained in 4 of the last 5 weeks. Steady weeks make every set count more." */
internal fun steady(s: SkillSnapshot): String {
    val days = plural("%d days trained", s.activeDays)
    val weeks = trf("in %d of %d weeks", s.activeWeeks, s.spanWeeks)
    val pct = ((s.consistency - 1) * 100).roundedInt()
    val tail = if (pct > 0) trf("Your steady training makes every set count %d%% more.", pct) else tr("Train every week and each set counts for more.")
    return "$days $weeks. $tail"
}

/** A rating bar on the skill map's 10...90 scale, with a small mark where it stood before. */
@Composable
fun SkillBar(then: Int, now: Int, color: Color = C.brand) {
    Canvas(Modifier.fillMaxWidth().height(10.dp)) {
        val w = size.width
        val h = size.height
        val f1 = skillFrac(now)
        val f0 = skillFrac(then)
        val r = CornerRadius(h / 2, h / 2)
        drawRoundRect(C.char700, Offset.Zero, Size(w, h), r)
        // a soft glow under the fill, then the fill
        val fillW = max(8.dp.toPx(), w * f1)
        drawRoundRect(color.copy(alpha = 0.25f), Offset(-1.dp.toPx(), -1.dp.toPx()), Size(fillW + 2.dp.toPx(), h + 2.dp.toPx()), r)
        drawRoundRect(color, Offset.Zero, Size(fillW, h), r)
        if (then < now) {
            drawRoundRect(C.char900.copy(alpha = 0.85f), Offset(max(0f, w * f0 - 1.dp.toPx()), 0f), Size(2.dp.toPx(), h), CornerRadius(1.dp.toPx()))
        }
    }
}

private fun skillFrac(v: Int): Float = min(1.0, max(0.0, (v.toDouble() - SkillMap.low) / (SkillMap.cap - SkillMap.low))).toFloat()

/**
 * N ratings on a web: a dashed outline for before (4 weeks ago, or the start), a filled shape for now. Each name opens
 * that attribute (SkillDetail) when `link` is on.
 */
@Composable
fun SkillRadar(
    keys: List<String>,
    labels: Map<String, String>,
    now: Map<String, Int>,
    then: Map<String, Int>? = null,
    /** The rating at the centre and at the edge. */
    lo: Double = 10.0,
    hi: Double = 90.0,
    /** Before any training: a fainter shape. */
    dim: Boolean = false,
    link: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val pages = LocalPages.current
    val n = keys.size
    /** `lo` is the centre and `hi` the edge, with a little kept so a low rating still shows. */
    fun level(v: Int): Double = 0.08 + 0.92 * min(1.0, max(0.0, (v.toDouble() - lo) / max(1.0, hi - lo)))
    fun point(c: Offset, r: Float, i: Int, f: Double): Offset {
        val a = -Math.PI / 2 + 2 * Math.PI * i.toDouble() / max(1, n).toDouble()
        return Offset(c.x + (cos(a) * r * f).toFloat(), c.y + (sin(a) * r * f).toFloat())
    }
    fun polygon(c: Offset, r: Float, f: List<Double>): Path {
        val p = Path()
        for (i in f.indices) {
            val pt = point(c, r, i, f[i])
            if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
        }
        p.close()
        return p
    }
    fun DrawScope.drawRadar() {
        val c = Offset(size.width / 2, size.height / 2)
        val r = min(size.width, size.height) / 2 - 40.dp.toPx()
        val ones = List(n) { 1.0 }
        for (f in listOf(0.25, 0.5, 0.75, 1.0)) drawPath(polygon(c, r * f.toFloat(), ones), C.line, style = Stroke(1.dp.toPx()))
        for (i in keys.indices) drawLine(C.line, c, point(c, r, i, 1.0), strokeWidth = 1.dp.toPx())
        if (then != null) {
            drawPath(
                polygon(c, r, keys.map { level(then[it] ?: 0) }), C.creme2.copy(alpha = 0.6f),
                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))),
            )
        }
        val shape = polygon(c, r, keys.map { level(now[it] ?: 0) })
        drawPath(shape, C.brand.copy(alpha = if (dim) 0.12f else 0.22f))
        // glow, then the line
        drawPath(shape, C.brand.copy(alpha = if (dim) 0.12f else 0.3f), style = Stroke(7.dp.toPx(), join = StrokeJoin.Round))
        drawPath(shape, if (dim) C.brand.copy(alpha = 0.6f) else C.brand, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
        for (i in keys.indices) drawCircle(C.brandHi, 3.dp.toPx(), point(c, r, i, level(now[keys[i]] ?: 0)))
    }
    Layout(
        content = {
            for (k in keys) {
                val v = now[k] ?: 0
                val up = then?.let { v - (it[k] ?: v) } ?: 0
                val spoken = tr(SkillMap.attr(k).name) + " " + v + (if (up > 0) trf(", up %d", up) else "")
                Column(
                    Modifier.then(if (link) Modifier.plainTap { pages.push { SkillDetail(k) } } else Modifier)
                        .semantics { contentDescription = spoken }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    T(labels[k] ?: k, F.round(10f, W.bold).copy(letterSpacing = 1.sp), C.muted, maxLines = 1)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        T("$v", F.system(15f, W.bold), if (dim) C.creme2 else C.creme, verbatim = true)
                        if (up > 0) T("+$up", F.round(10f, W.bold), labSkillColor("Stretching"), verbatim = true)
                    }
                }
            }
        },
        modifier = modifier.drawBehind { drawRadar() },
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val c = Offset(w / 2f, h / 2f)
        val r = min(w, h) / 2f - 40.dp.toPx()
        val placeables = measurables.map { it.measure(Constraints()) }
        layout(w, h) {
            placeables.forEachIndexed { i, p ->
                val pt = point(c, r + 22.dp.toPx(), i, 1.0)
                p.place((pt.x - p.width / 2f).roundToInt(), (pt.y - p.height / 2f).roundToInt())
            }
        }
    }
}

/** One attribute: the rating, the last 8 weeks, what built it, and how to grow it. */
@Composable
fun SkillDetail(key: String) {
    val store = AppStore.shared
    val pages = LocalPages.current
    val a = SkillMap.attr(key)
    val tint = labSkillColor(a.tint)
    val now = store.skillMap()
    val then = store.skillMap(daysAgo = 28)
    val v = now.rating(a.key)
    val history = (0 until 8).map { i -> store.skillMap(daysAgo = 7 * (7 - i)).rating(a.key) }
    Page {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle(tr(a.name).uppercase(Locale.ROOT), onBack = { pages.pop() })
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Hero(a, tint, v, now.base[a.key] ?: v, v - then.rating(a.key), then.trained, now.trained)
                if (now.trained) HistoryPanel(history, tint)
                FedPanel(a, now, tint)
                GrowPanel(a, now, v, tint)
            }
        }
    }
}

@Composable
private fun Hero(a: SkillAttr, tint: Color, v: Int, base: Int, recent: Int, since: Boolean, trained: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(profileIcon(a.icon), null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Disp("$v", size = 72f, color = if (trained) C.brand else C.creme2)
        if (trained) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (since) SkillPill(if (recent > 0) trf("+%d in 4 weeks", recent) else tr("Same as 4 weeks ago"), recent > 0)
                SkillPill(trf("+%d since you started", v - base), v > base)
            }
        } else {
            T("Your starting level. Train to build it.", F.round(15f, W.semibold), C.muted, align = TextAlign.Center)
        }
    }
}

@Composable
private fun SkillPill(t: String, on: Boolean) {
    Box(Modifier.height(30.dp).clip(CircleShape).background(if (on) C.brand else C.char700).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        T(t, F.round(13f, W.bold), if (on) C.brandInk else C.creme2, maxLines = 1, verbatim = true)
    }
}

@Composable
private fun HistoryPanel(h: List<Int>, tint: Color) {
    val lo = ((h.minOrNull() ?: 0) - 3).toDouble()
    val hi = max((h.maxOrNull() ?: 0).toDouble(), lo + 8)
    LabPanel(padding = 16.dp, modifier = Modifier.semantics { contentDescription = tr("Last 8 weeks: ") + h.joinToString(", ") }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LabKicker(tr("LAST 8 WEEKS"))
            Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                h.forEachIndexed { i, x ->
                    val last = i == h.size - 1
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        T("$x", F.round(11f, W.bold), if (last) C.creme else C.muted, verbatim = true)
                        Box(
                            Modifier.fillMaxWidth().height((14 + 70 * (x - lo) / (hi - lo)).dp).clip(RoundedCornerShape(6.dp))
                                .background(if (last) tint else tint.copy(alpha = 0.35f)),
                        )
                        T(if (last) tr("Now") else "${h.size - 1 - i}w", F.round(10f, W.semibold), C.muted, verbatim = true)
                    }
                }
            }
            T("Weeks ago. Each bar is your rating at the end of that week.", F.round(12f, W.medium), C.muted)
        }
    }
}

@Composable
private fun FedPanel(a: SkillAttr, s: SkillSnapshot, tint: Color) {
    val pages = LocalPages.current
    val fed = s.fed[a.key] ?: emptyMap()
    val sources = SkillSource.all.filter { (fed[it.id] ?: 0.0) >= 0.5 }
    val top = (s.drills[a.key] ?: emptyMap()).entries.sortedByDescending { it.value }.take(3)
    LabPanel(padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LabKicker(tr("WHAT BUILT IT"))
            if (sources.isEmpty()) {
                T(
                    if (s.trained) trf("Nothing for %s yet. Your training so far went into other skills.", lower(tr(a.name)))
                    else tr("Nothing yet. This is where everyone starts."),
                    F.round(14f, W.medium), C.creme2, verbatim = true,
                )
            } else {
                for (src in sources) {
                    DetailLine(src.icon, tr(src.name), detail(src.id, a.key, s), "+${(fed[src.id] ?: 0.0).roundedInt()}", tint)
                }
                DetailLine("calendar", tr("Steady training"), steady(s), null, C.gold)
            }
            if (top.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                T("Top drills", F.round(13f, W.semibold), C.muted)
                for (item in top) {
                    val d = Library.shared.drill(item.key)
                    Box(Modifier.plainTap { pages.push { DrillDetail(d) } }) {
                        DetailLine("soccerball", d.name, plural("%d sets", item.value), null, tint, chevron = true)
                    }
                }
            }
        }
    }
}

private fun detail(src: String, k: String, s: SkillSnapshot): String = when (src) {
    "sets" -> trf("%d sets ticked", s.sets[k] ?: 0)
    "sessions" -> trf("About %d min from your sessions", (s.minutes[k] ?: 0.0).roundedInt())
    "runs" -> trf("%s km run", f1(s.km))
    "film" -> trf("%d reviews", s.reviews)
    "fixes" -> tr("Drills from your film reviews")
    else -> ""
}

@Composable
private fun GrowPanel(a: SkillAttr, s: SkillSnapshot, v: Int, tint: Color) {
    val store = AppStore.shared
    val pages = LocalPages.current
    val picks = suggestions(store, a.key, v, s.drills[a.key] ?: emptyMap())
    LabPanel(padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LabKicker(tr("HOW TO GROW IT"))
            T(a.hint, F.round(15f, W.semibold), C.creme)
            T("Train a little most weeks. Steady weeks count more than one big day, and each point gets harder to earn as you get better.", F.round(13f, W.medium), C.muted)
            if (picks.isNotEmpty()) {
                T("Try these", F.round(13f, W.semibold), C.muted, Modifier.padding(top = 2.dp))
                for (d in picks) {
                    Box(Modifier.plainTap { pages.push { DrillDetail(d) } }) {
                        DetailLine("plus.circle.fill", d.name, "${tr(d.skill)} · ${d.levelName} · " + trf("%d min", d.min), null, tint, chevron = true)
                    }
                }
            }
        }
    }
}

/** Drills that train this attribute, that the player can do with their gear and people, near their level. */
private fun suggestions(store: AppStore, k: String, v: Int, done: Map<String, Int>): List<Drill> {
    val a = store.answers
    val fits = Library.shared.drills.filter { (SkillMap.fromCategory[it.skill]?.get(k) ?: 0.0) >= 0.5 && Recommend.canDo(it, a) }
    val fresh = fits.filter { done[it.id] == null }
    val target = min(5.0, max(1.0, 1 + (v.toDouble() - 20) / 15))
    val pool = if (fresh.isEmpty()) fits else fresh
    return pool.sortedBy { abs(it.level.toDouble() - target) }.take(3)
}

@Composable
private fun DetailLine(icon: String, title: String, sub: String, value: String?, tint: Color, chevron: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(profileIcon(icon), null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, F.round(15f, W.semibold), C.creme, maxLines = 1, verbatim = true)
            if (sub.isNotEmpty()) T(sub, F.round(12f, W.medium), C.muted, verbatim = true)
        }
        if (value != null) T(value, F.round(15f, W.bold), labSkillColor("Stretching"), verbatim = true)
        if (chevron) Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(14.dp))
    }
}

// MARK: - career

/** Everything the player has done since they started, counted from the phone's own records. */
class CareerNumbers(store: AppStore) {
    val minutes: Int
    val days: Int
    val sessions: Int
    val sets: Int
    val bestStreak: Int
    val km: Double
    val runs: Int
    val reviews: Int
    val foodDays: Int
    val fixesCleared: Int

    init {
        val lab = Lab.shared
        minutes = store.trained.values.sum().roundedInt()
        days = store.trained.values.count { it >= 1 }
        sessions = store.completions.size
        sets = store.log.values.sumOf { it.values.sum() }
        bestStreak = max(store.air.best, store.air.days)
        km = lab.runs.sumOf { it.km }
        runs = lab.runs.size
        reviews = lab.reviews.size
        foodDays = lab.fuel.values.count { it.entries.isNotEmpty() }
        // a review's drills that are no longer on the Fix List have been worked through
        val onList = lab.fixList.toSet()
        fixesCleared = lab.reviews.flatMap { it.drills }.toSet().minus(onList).size
    }
}

@Composable
fun CareerCard() {
    val n = CareerNumbers(AppStore.shared)
    LabPanel(padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(profileIcon("chart.line.uptrend.xyaxis"), null, tint = C.brand, modifier = Modifier.size(15.dp))
                T("CAREER", F.round(12f, W.bold).copy(letterSpacing = 1.6.sp), C.brandHi)
                Spacer(Modifier.weight(1f))
                T("ALL TIME", F.round(11f, W.bold).copy(letterSpacing = 1.2.sp), C.muted)
            }
            Row(Modifier.fillMaxWidth()) {
                CareerStat("${n.minutes}", "Minutes", "clock.fill", C.brandHi, Modifier.weight(1f))
                CareerStat("${n.days}", "Days trained", "calendar", labSkillColor("Stretching"), Modifier.weight(1f))
                CareerStat("${n.sets}", "Sets done", "checkmark.circle.fill", C.gold, Modifier.weight(1f))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
            Row(Modifier.fillMaxWidth()) {
                CareerStat(f1(n.km), "Km run", "figure.run", labSkillColor("Runs"), Modifier.weight(1f))
                CareerStat("${n.reviews}", "Film reviews", "video.fill", labSkillColor("Defending"), Modifier.weight(1f))
                CareerStat("${n.bestStreak}", "Best streak", "flame.fill", labSkillColor("Shooting"), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CareerStat(value: String, label: String, icon: String, tint: Color, modifier: Modifier) {
    Column(modifier.semantics { contentDescription = tr(label) + ": " + value }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(profileIcon(icon), null, tint = tint, modifier = Modifier.size(16.dp))
        T(value, F.system(20f, W.bold), C.creme, maxLines = 1, verbatim = true)
        T(label, F.round(11f, W.semibold), C.muted, maxLines = 1)
    }
}

// MARK: - achievements

class Achievement(
    val id: String,
    val name: String,
    val how: String,
    val icon: String,
    val tint: Color,
    /** 0 to 1: how close the player is. */
    val progress: Double,
) {
    val earned: Boolean get() = progress >= 1

    companion object {
        fun all(store: AppStore): List<Achievement> {
            val n = CareerNumbers(store)
            fun p(have: Double, need: Double): Double = min(1.0, max(0.0, have / need))
            return listOf(
                Achievement("first", "First touch", "Train for the first time", "soccerball", C.brandHi, p(n.days.toDouble(), 1.0)),
                Achievement("week", "Full week", "Train on 7 different days", "calendar", labSkillColor("Stretching"), p(n.days.toDouble(), 7.0)),
                Achievement("streak7", "On fire", "Reach a 7 day streak", "flame.fill", labSkillColor("Shooting"), p(n.bestStreak.toDouble(), 7.0)),
                Achievement("hour", "Hour up", "Train for 60 minutes in total", "clock.fill", C.gold, p(n.minutes.toDouble(), 60.0)),
                Achievement("ten", "Ten hours", "Train for 600 minutes in total", "hourglass", C.gold, p(n.minutes.toDouble(), 600.0)),
                Achievement("sets", "Century", "Finish 100 sets", "checkmark.seal.fill", C.brandHi, p(n.sets.toDouble(), 100.0)),
                Achievement("run", "First run", "Record a run with GPS", "figure.run", labSkillColor("Runs"), p(n.runs.toDouble(), 1.0)),
                Achievement("10k", "Ten kilometres", "Run 10 km in total", "map.fill", labSkillColor("Runs"), p(n.km, 10.0)),
                Achievement("film", "Student of the game", "Review your first clip", "video.fill", labSkillColor("Defending"), p(n.reviews.toDouble(), 1.0)),
                Achievement("fix", "Fixed it", "Clear 3 drills from your Fix List", "wrench.and.screwdriver.fill", labSkillColor("Defending"), p(n.fixesCleared.toDouble(), 3.0)),
                Achievement("fuel", "Well fuelled", "Log food on 5 days", "fork.knife", labSkillColor("Passing"), p(n.foodDays.toDouble(), 5.0)),
                Achievement("rating", "Levelled up", "Grow your skill map by 10 points", "arrow.up.right", C.brand, p(store.skillMap().totalGain.toDouble(), 10.0)),
            )
        }
    }
}

@Composable
fun AchievementsCard() {
    val store = AppStore.shared
    var showAll by remember { mutableStateOf(false) }
    val all = Achievement.all(store)
    val earned = all.count { it.earned }
    // earned first, then the closest ones
    val sorted = all.sortedByDescending { if (it.earned) 2.0 else it.progress }
    val shown = if (showAll) sorted else sorted.take(4)
    LabPanel(padding = 16.dp, modifier = Modifier.animateContentSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(profileIcon("trophy.fill"), null, tint = C.gold, modifier = Modifier.size(15.dp))
                T("ACHIEVEMENTS", F.round(12f, W.bold).copy(letterSpacing = 1.6.sp), C.brandHi)
                Spacer(Modifier.weight(1f))
                T(trf("%d OF %d", earned, all.size), F.round(11f, W.bold).copy(letterSpacing = 1.2.sp), C.muted, verbatim = true)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (a in shown) AchievementRow(a)
            }
            Row(
                Modifier.fillMaxWidth().height(44.dp).plainTap { showAll = !showAll },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                T(if (showAll) tr("Show fewer") else trf("Show all %d", all.size), F.round(14f, W.semibold), C.brandHi, verbatim = true)
                Spacer(Modifier.width(6.dp))
                Icon(if (showAll) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = C.brandHi, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun AchievementRow(a: Achievement) {
    val pct = (a.progress * 100).roundedInt()
    val state = if (a.earned) tr("Earned") else trf("%d percent", pct)
    val spoken = tr(a.name) + ". " + tr(a.how) + ". " + state
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val c = if (a.earned) a.tint else C.muted
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(c.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(profileIcon(a.icon), null, tint = c, modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            T(a.name, F.round(15f, W.semibold), if (a.earned) C.creme else C.creme2)
            T(a.how, F.round(12f, W.medium), C.muted)
            if (!a.earned) LabBar(value = a.progress, goal = 1.0, color = a.tint, modifier = Modifier.padding(top = 2.dp))
        }
        if (a.earned) Icon(Icons.Filled.CheckCircle, null, tint = a.tint, modifier = Modifier.size(22.dp))
        else T("$pct%", F.round(12f, W.bold), C.muted, verbatim = true)
    }
}
