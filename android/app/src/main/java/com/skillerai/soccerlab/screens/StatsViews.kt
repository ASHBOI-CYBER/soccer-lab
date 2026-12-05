package com.skillerai.soccerlab.screens

// STATS views (Screens/StatsViews.swift): the LIVE parts the Home and Profile tabs use. StatsTab and FireHero are
// dormant on iOS (no tab shows them) and are not ported. Bars and crests are drawn with Canvas (Swift Charts and
// TimelineView on iOS).
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AirStreak
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Completion
import com.skillerai.soccerlab.data.DAYS
import com.skillerai.soccerlab.data.Level
import com.skillerai.soccerlab.data.LevelBadge
import com.skillerai.soccerlab.data.Rarity
import com.skillerai.soccerlab.data.addDays
import com.skillerai.soccerlab.data.appleToDate
import com.skillerai.soccerlab.data.appleToDateTime
import com.skillerai.soccerlab.data.dateKey
import com.skillerai.soccerlab.data.level
import com.skillerai.soccerlab.data.minText
import com.skillerai.soccerlab.data.roundedInt
import com.skillerai.soccerlab.data.totalTrained
import com.skillerai.soccerlab.data.weekStats
import com.skillerai.soccerlab.ui.BallGlyph
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.RoundButton
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.AppBackground
import com.skillerai.soccerlab.ui.gameCard
import com.skillerai.soccerlab.ui.press
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Small shared helpers of the stats screens (kept in one object so they never clash with other files' names). */
object StatsKit {
    fun kern(s: TextStyle, k: Float): TextStyle = s.copy(letterSpacing = k.sp)
    /** Swift `.monospacedDigit()`. */
    fun digits(s: TextStyle): TextStyle = s.copy(fontFeatureSettings = "tnum")
    /** Swift `F.round(size, .heavy)`. */
    fun heavy(size: Float): TextStyle = F.system(size, W.heavy)

    /** Swift `n.formatted()`: 1,234. */
    fun int(n: Int): String = runCatching { NumberFormat.getIntegerInstance(Lang.locale).format(n) }.getOrDefault("$n")

    /** Swift `date.formatted(.dateTime...)`: an Android date skeleton such as "EEEMMMd" in the app's language. */
    fun date(skeleton: String, d: TemporalAccessor): String = runCatching {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Lang.locale, skeleton), Lang.locale).format(d)
    }.getOrDefault("")

    /** The short weekday letters of the app's language, Monday first ("M T W T F S S"). */
    fun weekInitials(): List<String> = DayOfWeek.values().map {
        it.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, Lang.locale)
    }

    /** Swift `Color(red:green:blue:)` blend for the chart bars: short days light blue, long days deep blue. */
    fun shade(f: Double): Color {
        val t = min(1.0, max(0.0, f)).toFloat()
        val lo = floatArrayOf(0.66f, 0.82f, 1.00f)   // #A8D1FF
        val hi = floatArrayOf(0.04f, 0.25f, 0.64f)   // #0A40A3
        return Color(lo[0] + (hi[0] - lo[0]) * t, lo[1] + (hi[1] - lo[1]) * t, lo[2] + (hi[2] - lo[2]) * t)
    }

    /** A quadratic curve from `from` through `ctrl` to `to`, as a cubic (so it needs no newer Path API). */
    fun Path.quad(from: Offset, ctrl: Offset, to: Offset) {
        cubicTo(
            from.x + 2f / 3f * (ctrl.x - from.x), from.y + 2f / 3f * (ctrl.y - from.y),
            to.x + 2f / 3f * (ctrl.x - to.x), to.y + 2f / 3f * (ctrl.y - to.y),
            to.x, to.y,
        )
    }
}

/** Training-minute colour of a bar or square (Swift `TrainingChart.shade`). */
fun trainingShade(f: Double): Color = StatsKit.shade(f)

/** A full-height sheet page that scrolls: black, or the app background with its blue glow. */
@Composable
internal fun StatsSheetPage(plain: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
        if (plain) Box(Modifier.matchParentSize().background(C.char900)) else AppBackground(Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), content = content)
    }
}

// MARK: - what the info button on the streak opens

/** What the info button on the streak opens. */
@Composable
fun StreakInfo(best: Int) {
    @Composable
    fun row(icon: ImageVector, text: String) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = C.gold, modifier = Modifier.width(20.dp).size(15.dp))
            T(text, F.round(15f, W.semibold), C.creme, verbatim = true)
        }
    }
    Column(Modifier.width(300.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Disp("YOUR STREAK", 22f)
        row(Icons.Filled.LocalFireDepartment, tr("Train 10 minutes to light your fire."))
        row(Icons.Filled.CalendarMonth, tr("Train 10 minutes at least once every 3 days to keep it burning."))
        row(Icons.Filled.Schedule, tr("Miss 3 days and the streak starts again."))
        row(Icons.Filled.EmojiEvents, trf("Best streak: %d days.", best))
    }
}

// MARK: - level = badge (the bar itself is UI/LevelBar.swift)

/** Every level's badge in one sheet: earned ones in colour, yours highlighted, the rest still to sew on. */
@Composable
fun BadgeBook(onDismiss: () -> Unit) {
    val store = AppStore.shared
    val lv = store.level.lv
    LaunchedEffect(Unit) {
        if (lv > store.seenLevel) { Haptics.play(Haptic.goal); store.seenLevel = lv } else Haptics.play(Haptic.pop)
    }
    Sheet(onDismiss) {
        StatsSheetPage {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Disp("MY BADGES", 32f)
                T(
                    "Level up to unlock the next rank. Finish a session: +50 XP, plus 10 XP for every minute you trained.",
                    F.round(15f, W.semibold), C.creme2, align = TextAlign.Center,
                )
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    for (rowOf in LevelBadge.all.chunked(4)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (b in rowOf) {
                                val got = b.lv <= lv
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(Modifier.graphicsLayer {
                                        val k = if (b.lv == min(lv, LevelBadge.all.size)) 1.08f else 1f
                                        scaleX = k; scaleY = k
                                    }) { BadgePatch(b, earned = got, size = 70.dp) }
                                    T(
                                        if (got) b.name.uppercase() else trf("LV %d", b.lv),
                                        StatsKit.kern(F.round(11f, W.bold), 0.4f),
                                        if (b.lv == lv) C.brand else if (got) C.creme else C.muted,
                                        align = TextAlign.Center, maxLines = 2, verbatim = true,
                                    )
                                }
                            }
                            repeat(4 - rowOf.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

/** The tier's colour (bronze, silver, gold, diamond). */
val Rarity.tint: Color
    get() = listOf(C.hex(0xE09A5C), C.hex(0xD3D8E0), C.gold, C.hex(0x9FE8FF))[rawValue]

// MARK: - the rank emblem

/**
 * A rank emblem (v2, 2026-12-03): a polished crest in the style of competitive game ranks: a metal rim per tier (bronze,
 * silver, gold, diamond), a dark enamel face, the division as a roman numeral, a small jewel on gold and diamond, a soft
 * glow that grows with the tier and a slow light sweep on diamond (and on a NEW rank). Not earned yet = the same crest
 * in grey with a lock. Reads well from ~24 dp up to ~120 dp.
 */
@Composable
fun BadgePatch(badge: LevelBadge, earned: Boolean, size: Dp = 70.dp, fresh: Boolean = false, modifier: Modifier = Modifier) {
    val metal = if (earned) EmblemMetal.of(badge.rarity) else EmblemMetal.locked
    // diamond (and a NEW rank) moves; everything else is still
    val moving = earned && (badge.rarity == Rarity.legend || fresh)
    val clock = if (moving) rememberInfiniteTransition(label = "patch") else null
    val sweepS = clock?.animateFloat(0f, 3.8f, infiniteRepeatable(tween(3800, easing = LinearEasing)), label = "sweep")
    val pulseS = clock?.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(2856, easing = LinearEasing)), label = "pulse")
    val tagS = clock?.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(1571, easing = LinearEasing)), label = "tag")
    val roman = listOf("I", "II", "III", "IV", "V")[(badge.lv - 1) % 5]
    val desc = if (earned) trf("%s rank badge", badge.name) else trf("%s rank badge, locked", badge.name)
    Box(modifier.size(size).semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val pulse = if (earned && badge.rarity == Rarity.legend) 0.8f + 0.2f * sin(pulseS?.value ?: 0f) else 1f
            drawEmblem(badge, earned, metal, pulse, if (moving) sweepS?.value else null)
        }
        // the division, I to V, in the tier's metal
        val s = size.value
        Box(Modifier.width(size * 0.56f).offset(y = -(size * 0.035f)), contentAlignment = Alignment.Center) {
            Text(
                roman, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true),
                style = TextStyle(
                    brush = Brush.verticalGradient(metal.mark),
                    fontSize = (s * (if (s < 40) 0.34f else 0.29f)).sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
                    textAlign = TextAlign.Center,
                    shadow = if (earned) Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, max(0.5f, s * 0.014f)), 0f) else null,
                ),
            )
        }
        if (!earned && s >= 40) {
            Icon(Icons.Filled.Lock, null, tint = C.muted, modifier = Modifier.size(size * 0.24f).offset(y = size * 0.27f))
        }
        if (fresh) NewTag(size, tagS)
    }
}

@Composable
private fun BoxScope.NewTag(size: Dp, tag: androidx.compose.runtime.State<Float>?) {
    val fs = (size.value * 0.16f).coerceIn(8f, 12f)
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .offset(x = size * 0.12f, y = -(size * 0.04f))
            .graphicsLayer { val k = 1f + 0.05f * sin((tag?.value ?: 0f) * 1f); scaleX = k; scaleY = k }
            .shadow(4.dp, CircleShape, ambientColor = C.brand, spotColor = C.brand)
            .clip(RoundedCornerShape(50))
            .background(C.brand)
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = (fs * 0.5f).dp, vertical = (fs * 0.18f).dp),
    ) {
        Text(tr("NEW"), style = StatsKit.kern(F.system(fs, W.heavy), 0.4f), color = Color.White, maxLines = 1, softWrap = false)
    }
}

/** The crest outline: a peaked top, straight sides, curving to a point. Fits a 0.86 : 1 box centred in the frame. */
internal fun rankShieldPath(w: Float, h: Float, inset: Float = 0f): Path {
    val bw = min(w, h * 0.86f)
    val bx = w / 2 - bw / 2 + inset
    val by = inset * 1.1f
    val bwd = bw - 2 * inset
    val bh = h - 2 * inset * 1.1f
    fun p(x: Float, y: Float) = Offset(bx + bwd * x, by + bh * y)
    val path = Path()
    val a = p(0.5f, 0f)
    path.moveTo(a.x, a.y)
    p(1f, 0.13f).let { path.lineTo(it.x, it.y) }
    p(1f, 0.52f).let { path.lineTo(it.x, it.y) }
    with(StatsKit) { path.quad(p(1f, 0.52f), p(0.98f, 0.84f), p(0.5f, 1f)) }
    with(StatsKit) { path.quad(p(0.5f, 1f), p(0.02f, 0.84f), p(0f, 0.52f)) }
    p(0f, 0.13f).let { path.lineTo(it.x, it.y) }
    path.close()
    return path
}

private fun DrawScope.drawEmblem(badge: LevelBadge, earned: Boolean, m: EmblemMetal, pulse: Float, sweep: Float?) {
    val s = size.minDimension
    val rim = max(1.6.dp.toPx(), s * 0.075f)
    val outer = rankShieldPath(size.width, size.height)
    val inner = rankShieldPath(size.width, size.height, rim)
    // the tier's glow behind the rim
    if (m.glowAmount > 0f) {
        for (i in 4 downTo 1) {
            drawPath(outer, m.glow.copy(alpha = (m.glowAmount * pulse * 0.10f).coerceIn(0f, 1f)),
                style = Stroke(width = s * 0.13f * 2f * i / 4f, join = StrokeJoin.Round))
        }
    }
    // the metal rim
    drawPath(outer, Brush.linearGradient(m.rim, start = Offset(0f, 0f), end = Offset(size.width, size.height)))
    // the enamel face, set into the rim
    drawPath(inner, Brush.verticalGradient(m.face, startY = 0f, endY = size.height))
    drawPath(inner, Color.Black.copy(alpha = 0.4f), style = Stroke(max(0.6f, s * 0.014f)))
    // facet: the right half sits in shade, like a cut stone
    clipPath(outer) {
        drawRect(Color.Black.copy(alpha = if (earned) 0.16f else 0.10f), Offset(size.width / 2, 0f), Size(size.width / 2, size.height))
    }
    // light from above
    drawPath(inner, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (earned) 0.16f else 0.05f), Color.Transparent), startY = 0f, endY = size.height / 2))
    if (earned && badge.rarity.rawValue >= Rarity.epic.rawValue && s >= 30.dp.toPx()) {
        // gold and diamond wear a small cut jewel at the top of the crest
        val d = s * 0.085f
        val c = Offset(size.width / 2, size.height / 2 - s * 0.31f)
        rotate(45f, c) {
            drawRect(Brush.linearGradient(m.mark, start = c - Offset(d / 2, d / 2), end = c + Offset(d / 2, d / 2)), c - Offset(d / 2, d / 2), Size(d, d))
            drawRect(Color.Black.copy(alpha = 0.35f), c - Offset(d / 2, d / 2), Size(d, d), style = Stroke(max(0.5f, s * 0.008f)))
        }
    }
    // a soft band of light that crosses the crest now and then
    if (sweep != null) {
        val ph = sweep / 1.4f
        if (ph <= 1f) {
            val bandW = s * 0.34f
            val x = size.width / 2 + (-s + 2 * s * min(ph, 1f)) - bandW / 2
            clipPath(outer) {
                rotate(24f, Offset(size.width / 2, size.height / 2)) {
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent), startX = x, endX = x + bandW),
                        Offset(x, size.height / 2 - s * 0.8f), Size(bandW, s * 1.6f), blendMode = BlendMode.Plus,
                    )
                }
            }
        }
    }
    // a fine bright edge so the crest reads crisply on black
    drawPath(
        outer,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = if (earned) 0.6f else 0.14f), Color.White.copy(alpha = if (earned) 0.08f else 0.03f)), startY = 0f, endY = size.height),
        style = Stroke(max(0.75f, s * 0.012f), join = StrokeJoin.Round),
    )
}

/** Each tier's metal: rim (light, dark, light, corner to corner), enamel face (top to bottom), numeral, glow. */
internal class EmblemMetal(
    val rim: List<Color>,
    val face: List<Color>,
    val mark: List<Color>,
    val glow: Color,
    val glowAmount: Float,
) {
    companion object {
        fun of(r: Rarity): EmblemMetal = when (r) {
            Rarity.common -> EmblemMetal(   // bronze
                listOf(C.hex(0xF6CDA4), C.hex(0xD08D55), C.hex(0x8C5329), C.hex(0xC07E48)),
                listOf(C.hex(0x6A3D22), C.hex(0x2B170B)),
                listOf(C.hex(0xFFE6CC), C.hex(0xE0A06A)),
                C.hex(0xE09A5C), 0f,
            )
            Rarity.rare -> EmblemMetal(     // silver
                listOf(C.hex(0xFFFFFF), C.hex(0xC9D0DA), C.hex(0x737D8A), C.hex(0xB3BBC6)),
                listOf(C.hex(0x434B59), C.hex(0x181C24)),
                listOf(C.hex(0xFFFFFF), C.hex(0xB8C1CD)),
                C.hex(0xD3D8E0), 0.18f,
            )
            Rarity.epic -> EmblemMetal(     // gold
                listOf(C.goldHi, C.gold, C.hex(0xA86E06), C.goldMid),
                listOf(C.hex(0x664407), C.hex(0x2A1B02)),
                listOf(C.hex(0xFFF3C4), C.gold),
                C.gold, 0.45f,
            )
            Rarity.legend -> EmblemMetal(   // diamond
                listOf(C.hex(0xEFFCFF), C.hex(0x9FE8FF), C.hex(0x3E9CC9), C.hex(0x8FDDF7)),
                listOf(C.hex(0x1F5574), C.hex(0x0A1C2B)),
                listOf(C.hex(0xFFFFFF), C.hex(0xBFF2FF)),
                C.hex(0x7FD6F5), 0.6f,
            )
        }

        /** Not earned yet: the crest in plain grey. */
        val locked = EmblemMetal(
            listOf(C.hex(0x3A3F4B), C.char600, C.hex(0x1A1D25), C.char600),
            listOf(C.char800, C.char850),
            listOf(C.muted.copy(alpha = 0.75f), C.muted.copy(alpha = 0.5f)),
            Color.Transparent, 0f,
        )
    }
}

/** The crest as a plain outline (Swift `RankShield`), for other screens that need to clip or draw the shape. */
internal object RankShield {
    fun path(w: Float, h: Float, inset: Float = 0f): Path = rankShieldPath(w, h, inset)
}

// MARK: - this week (VS. LAST WEEK just swaps the bars to last week; "+X MIN" shows only when you're ahead)

/** 2026-11-08 (user): no border, training minutes only (film dropped). */
@Composable
fun WeekMinutes() {
    val store = AppStore.shared
    var last by remember { mutableStateOf(false) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(last) {
        grow.snapTo(0f)
        grow.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow))
    }
    val now = store.weekStats(0)
    val prev = store.weekStats(1)
    val days = if (last) prev else now
    val train = days.sumOf { it.train }
    val top = max(30.0, days.maxOfOrNull { it.train } ?: 0.0)
    val today = dateKey(LocalDate.now())
    // ahead = this week so far vs last week's same days (Mon to today)
    val upTo = now.indexOfFirst { dateKey(it.date) == today }.let { if (it < 0) 6 else it }
    fun soFar(w: List<com.skillerai.soccerlab.data.DayMinutes>) = (0..upTo).sumOf { w[it].train }
    val gap = (soFar(now) - soFar(prev)).roundedInt()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Disp(if (last) "LAST WEEK" else "THIS WEEK", 24f)
            if (!last && gap > 0) {
                Box(Modifier.height(24.dp).clip(RoundedCornerShape(50)).background(C.brand).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    T(trf("+%d MIN", gap), F.display(13f), C.brandInk, maxLines = 1, verbatim = true)
                }
            }
            Spacer(Modifier.weight(1f))
            StatsGoldChip(tr("VS. LAST WEEK"), last) {
                last = !last
                Haptics.play(if (last) Haptic.latch else Haptic.unlatch)
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            T(minText(train).uppercase(), F.display(17f), C.creme, verbatim = true)
            T("TRAINING", StatsKit.kern(F.round(12f, W.bold), 1f), C.muted)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (d in days) {
                val isToday = dateKey(d.date) == today
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    T(if (d.train > 0) "${d.train.roundedInt()}" else " ", F.display(13f), C.creme2, verbatim = true)
                    val frac = (d.train / top * grow.value).toFloat()
                    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)).background(C.char950.copy(alpha = 0.6f)))
                        if (d.train > 0) {
                            Box(
                                Modifier.fillMaxWidth().height((150f * frac).dp).clip(RoundedCornerShape(9.dp))
                                    .background(Brush.verticalGradient(listOf(C.brandHi, C.brand, C.brandMid))),
                            )
                        }
                        if (d.train >= AirStreak.keep) {
                            Icon(Icons.Filled.LocalFireDepartment, null, tint = C.brandInk, modifier = Modifier.padding(bottom = 5.dp).size(10.dp))
                        }
                        if (isToday) {
                            BallGlyph(18.dp, Modifier.align(Alignment.TopCenter).offset(y = (-9f + 150f * (1f - min(1f, frac))).dp))
                        }
                    }
                    T(
                        StatsKit.date("EEEEE", d.date), F.round(13f, W.bold), if (isToday) C.brand else C.muted,
                        verbatim = true,
                    )
                }
            }
        }
    }
}

/** The gold toggle chip of the week chart: a capsule with a solid lip under it. */
@Composable
private fun StatsGoldChip(text: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(Modifier.padding(bottom = 3.dp).press(Haptic.release, onClick)) {
        Box(Modifier.matchParentSize().offset(y = 3.dp).background(if (on) C.goldLip else C.charInk, shape))
        Box(
            Modifier.height(34.dp)
                .background(if (on) Brush.verticalGradient(listOf(C.goldHi, C.gold)) else Brush.verticalGradient(listOf(C.char800, C.char800)), shape)
                .border(2.dp, if (on) C.goldInk else C.charInk, shape)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { T(text, F.display(13f), if (on) C.goldInk else C.creme2, maxLines = 1, verbatim = true) }
    }
}

// MARK: - all time

/** 2026-11-08 (user): only sessions, streak and training time; no borders. */
@Composable
fun Totals(best: Int) {
    val store = AppStore.shared
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Disp("ALL TIME", 24f)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatsBig("${store.completions.size}", "SESSIONS", C.creme)
            StatsBig("$best d", "BEST STREAK", C.creme)
            StatsBig(minText(store.totalTrained), "TRAINED", C.brand)
        }
    }
}

@Composable
private fun RowScope.StatsBig(value: String, label: String, color: Color) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Disp(value.uppercase(), 28f, color)
        T(label, StatsKit.kern(F.round(12f, W.bold), 1.2f), C.muted)
    }
}

// MARK: - the year in squares

@Composable
fun YearSheet(onDismiss: () -> Unit) {
    val store = AppStore.shared
    val thisYear = LocalDate.now().year
    var year by remember { mutableStateOf(thisYear) }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val today = LocalDate.now()
    Sheet(onDismiss) {
        StatsSheetPage {
            val keys = store.trained.keys.filter { it.startsWith("$year") }
            val mins = keys.sumOf { store.trained[it] ?: 0.0 }
            val kept = keys.count { (store.trained[it] ?: 0.0) >= AirStreak.keep }
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", size = 38.dp) { year -= 1; picked = null }
                    Spacer(Modifier.weight(1f))
                    Disp(year.toString(), 38f)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.alpha(if (year >= thisYear) 0.4f else 1f)) {
                        RoundButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", size = 38.dp) { if (year < thisYear) { year += 1; picked = null } }
                    }
                }
                val p = picked
                val line = if (p != null) {
                    val k = dateKey(p)
                    trf(
                        "%s · %s training · %s film", StatsKit.date("EEEEMMMd", p),
                        minText(store.trained[k] ?: 0.0), minText(store.film[k] ?: 0.0),
                    )
                } else trf("%s trained · %d days pumped", minText(mins), kept)
                T(line, F.round(16f, W.bold), C.creme2, Modifier.fillMaxWidth(), align = TextAlign.Center, verbatim = true)
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    for (months in (1..12).chunked(3)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            for (m in months) Box(Modifier.weight(1f)) { StatsYearMonth(year, m, today, picked) { picked = it; Haptics.play(Haptic.stud) } }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
                    StatsKey(C.char800, "None")
                    StatsKey(C.brand.copy(alpha = 0.35f), "Some")
                    StatsKey(C.brand, "10+ min")
                    StatsKey(C.gold, "Film")
                }
            }
        }
    }
}

@Composable
private fun StatsYearMonth(year: Int, m: Int, today: LocalDate, picked: LocalDate?, onPick: (LocalDate) -> Unit) {
    val store = AppStore.shared
    val first = LocalDate.of(year, m, 1)
    val count = first.lengthOfMonth()
    val lead = first.dayOfWeek.value - 1   // Mon = 0
    val cells = (0 until lead).map<Int, LocalDate?> { null } + (1..count).map<Int, LocalDate?> { LocalDate.of(year, m, it) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        T(StatsKit.date("MMM", first).uppercase(Lang.locale), StatsKit.kern(F.round(12f, W.bold), 1f), C.muted, verbatim = true)
        Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
            for (week in cells.chunked(7)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                    for (d in week) {
                        if (d == null) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val k = dateKey(d)
                            val t = store.trained[k] ?: 0.0
                            val f = store.film[k] ?: 0.0
                            val fill = when {
                                d.isAfter(today) -> C.char850
                                t >= AirStreak.keep -> C.brand
                                t > 0 -> C.brand.copy(alpha = 0.35f)
                                f > 0 -> C.gold.copy(alpha = 0.8f)
                                else -> C.char700
                            }
                            val edge = if (d == today) C.creme else if (picked == d) C.gold else Color.Transparent
                            val shape = RoundedCornerShape(2.dp)
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).background(fill, shape).border(1.5.dp, edge, shape)
                                    .plainTap { if (!d.isAfter(today)) onPick(d) },
                            ) {
                                if (t > 0 && f > 0) Box(Modifier.align(Alignment.TopEnd).padding(1.dp).size(3.dp).background(C.gold, CircleShape))
                            }
                        }
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f).aspectRatio(1f)) }
                }
            }
        }
    }
}

@Composable
private fun StatsKey(c: Color, s: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(11.dp).background(c, RoundedCornerShape(2.dp)))
        T(s, F.round(12f, W.bold), C.muted)
    }
}

// MARK: - Profile stats v3 (2026-11-08, user): range dropdown graph, all levels, one all-time stat, month calendar

/** A frosted capsule (Swift: Liquid Glass / ultraThinMaterial). */
fun Modifier.glassCapsule(): Modifier = this
    .clip(RoundedCornerShape(50))
    .background(Color.White.copy(alpha = 0.10f))
    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))

/** The dropdown's label: one glass button, the choice + a chevron. */
@Composable
fun GlassMenuLabel(text: String) {
    Row(
        Modifier.height(40.dp).glassCapsule().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        T(text, F.display(18f), C.creme, maxLines = 1)
        Icon(Icons.Filled.KeyboardArrowDown, null, tint = C.creme2, modifier = Modifier.size(16.dp))
    }
}

enum class ChartRange(val raw: String) {
    thisWeek("THIS WEEK"), lastWeek("LAST WEEK"), thisMonth("THIS MONTH"), lastMonth("LAST MONTH");

    val isMonth: Boolean get() = this == thisMonth || this == lastMonth
    /** "This week", in the app's language. */
    val title: String
        get() = when (this) {
            thisWeek -> tr("This week")
            lastWeek -> tr("Last week")
            thisMonth -> tr("This month")
            lastMonth -> tr("Last month")
        }
    /** "Nothing logged this week", as one sentence so it can be translated. */
    val nothingLogged: String
        get() = when (this) {
            thisWeek -> tr("Nothing logged this week")
            lastWeek -> tr("Nothing logged last week")
            thisMonth -> tr("Nothing logged this month")
            lastMonth -> tr("Nothing logged last month")
        }
}

private class StatsChartDay(val date: LocalDate, val train: Double)

private fun statsChartDays(store: AppStore, r: ChartRange): List<StatsChartDay> = when (r) {
    ChartRange.thisWeek -> store.weekStats(0).map { StatsChartDay(it.date, it.train) }
    ChartRange.lastWeek -> store.weekStats(1).map { StatsChartDay(it.date, it.train) }
    ChartRange.thisMonth, ChartRange.lastMonth -> {
        val start = LocalDate.now().withDayOfMonth(1)
        val first = if (r == ChartRange.thisMonth) start else start.minusMonths(1)
        (0 until first.lengthOfMonth()).map { i -> val d = addDays(first, i); StatsChartDay(d, store.trained[dateKey(d)] ?: 0.0) }
    }
}

/**
 * Training minutes only, for the picked time frame. No card border.
 * v2 (2026-11-08, user): press-and-drag across the bars (a haptic tick per bar) to read each day; the picked day lists
 * its sessions, tap one and `onOpenSession` opens it (Profile pushes its logged page). Short days light blue, long days
 * deep blue.
 */
@Composable
fun TrainingChart(onOpenSession: (Completion) -> Unit = {}) {
    val store = AppStore.shared
    var range by remember { mutableStateOf(ChartRange.thisWeek) }
    var sel by remember { mutableStateOf<Int?>(null) }
    var menu by remember { mutableStateOf(false) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(range) {
        grow.snapTo(0f)
        grow.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(sel) { if (sel != null) Haptics.play(Haptic.stud) }

    val days = statsChartDays(store, range)
    val total = days.sumOf { it.train }
    val top = max(30.0, days.maxOfOrNull { it.train } ?: 0.0)
    val today = dateKey(LocalDate.now())
    val gap = if (range.isMonth) 3.dp else 10.dp
    val h = 150f
    val picked = sel?.let { days.getOrNull(it) }
    val sub = if (picked != null) StatsKit.date("EEEMMMd", picked.date) + " · " + minText(picked.train)
    else trf("%s in total", minText(total))

    Column(Modifier.fillMaxWidth().gameCard(padding = 16.dp, radius = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // the total, or the day under your finger
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T("Training", F.system(18f, W.bold), C.creme)
                T(sub, F.round(13f, W.semibold), if (picked == null) C.muted else C.brandHi, verbatim = true)
            }
            Spacer(Modifier.weight(1f).padding(start = 8.dp))
            Box {
                Row(
                    Modifier.height(34.dp).clip(RoundedCornerShape(50)).background(C.char700).plainTap { menu = true }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    T(range.title, F.round(14f, W.semibold), C.creme, verbatim = true)
                    Icon(Icons.Filled.KeyboardArrowDown, null, tint = C.muted, modifier = Modifier.size(14.dp))
                }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    for (r in ChartRange.values()) {
                        DropdownMenuItem(
                            text = { Text(r.title, color = C.creme) },
                            onClick = {
                                menu = false
                                if (r != range) { range = r; sel = null; Haptics.play(Haptic.latch) }
                            },
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
                days.forEachIndexed { i, d ->
                    val isToday = dateKey(d.date) == today
                    val on = sel == null || sel == i
                    val r = if (range.isMonth) 3.dp else 9.dp
                    val widen by animateFloatAsState(if (sel == i) 1.08f else 1f, tween(180), label = "widen")
                    val fade by animateFloatAsState(if (on) 1f else 0.32f, tween(180), label = "fade")
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!range.isMonth) {
                            T(
                                if (d.train > 0) "${d.train.roundedInt()}" else " ", F.round(12f, W.semibold),
                                if (sel == i) C.creme else C.creme2, verbatim = true,
                            )
                        }
                        val frac = (d.train / top * grow.value).toFloat()
                        Box(
                            Modifier.fillMaxWidth().height(h.dp)
                                .graphicsLayer { alpha = fade; scaleX = widen; transformOrigin = TransformOrigin(0.5f, 1f) },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (d.train > 0) {
                                Box(
                                    Modifier.fillMaxWidth().height(max(if (range.isMonth) 3f else 6f, h * frac).dp)
                                        .clip(RoundedCornerShape(r)).background(trainingShade(d.train / top))
                                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), endY = 40f)),
                                )
                            }
                            if (!range.isMonth && d.train >= AirStreak.keep) {
                                Icon(Icons.Filled.LocalFireDepartment, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(bottom = 5.dp).size(10.dp))
                            }
                            if (isToday && !range.isMonth && sel == null && total > 0) {
                                BallGlyph(18.dp, Modifier.align(Alignment.TopCenter).offset(y = (-9f + h * (1f - min(1f, frac))).dp))
                            }
                        }
                        // week = the day's letter; month = the date on the 1st and every 7th day after, nothing in between
                        val label = if (!range.isMonth) StatsKit.date("EEEEE", d.date) else {
                            val dn = d.date.dayOfMonth
                            if ((dn - 1) % 7 == 0) "$dn" else " "
                        }
                        Text(
                            label, maxLines = 1, softWrap = false,
                            modifier = Modifier.height(16.dp).wrapContentWidth(unbounded = true).alpha(if (total > 0) 1f else 0f),
                            style = F.round(if (range.isMonth) 10f else 13f, W.bold),
                            color = if (sel == i) C.creme else if (isToday) C.brand else C.muted,
                        )
                    }
                }
            }
            // nothing trained in this time frame (2026-11-08, user)
            if (total == 0.0) {
                Column(
                    Modifier.matchParentSize().padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Filled.SportsSoccer, null, tint = C.muted.copy(alpha = 0.6f), modifier = Modifier.size(26.dp))
                    T(range.nothingLogged, F.round(15f, W.semibold), C.muted, verbatim = true)
                }
            } else {
                // hold, then drag: a quick swipe still scrolls the page; a tap picks a bar or clears it
                Box(
                    Modifier.matchParentSize().pointerInput(days.size) {
                        val n = days.size
                        fun index(x: Float): Int = min(n - 1, max(0, (x / max(1, size.width).toFloat() * n).toInt()))
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val up = withTimeoutOrNull(120L) { waitForUpOrCancellation() }
                            if (up != null) {
                                val i = index(down.position.x)
                                sel = if (sel == i) null else i
                                return@awaitEachGesture
                            }
                            val still = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (still == null || still.isConsumed || !still.pressed) return@awaitEachGesture
                            sel = index(down.position.x)
                            drag(down.id) { change ->
                                change.consume()
                                val i = index(change.position.x)
                                if (sel != i) sel = i
                            }
                        }
                    },
                )
            }
        }
        val pk = picked
        if (sel != null && pk != null) StatsDaySessions(pk.date, pk.train, onOpenSession)
    }
}

/** The picked day's sessions; tap one and its page opens (Profile's stack), back returns to the graph. */
@Composable
private fun StatsDaySessions(date: LocalDate, minutes: Double, onOpen: (Completion) -> Unit) {
    val store = AppStore.shared
    val list = store.completions.filter { it.date.appleToDate() == date }.sortedBy { it.date }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (list.isEmpty()) {
            T(
                if (minutes > 0) trf("%s trained · no session logged", minText(minutes)) else tr("Rest day"),
                F.round(14f, W.semibold), C.muted, Modifier.fillMaxWidth().padding(vertical = 6.dp), verbatim = true,
            )
        }
        for (c in list) {
            Row(
                Modifier.fillMaxWidth().press(Haptic.pop) { onOpen(c) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // TODO(port): the icon is TrainingArea.of(c.area)?.icon (FreeSession.swift) once the Training screens are in
                Box(Modifier.size(38.dp).background(trainingShade(c.minutes.toDouble() / 60), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.SportsSoccer, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    T(c.name, F.round(16f, W.bold), C.creme, maxLines = 1, verbatim = true)
                    T(StatsKit.date("jm", c.date.appleToDateTime()), F.round(13f, W.semibold), C.muted, verbatim = true)
                }
                T(minText(c.minutes.toDouble()).uppercase(), F.display(17f), C.creme, maxLines = 1, verbatim = true)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Every rank, grouped by tier (v2, 2026-12-03): your rank on top with the XP to the next one, then Bronze, Silver, Gold
 * and Diamond, five divisions each. Earned ranks in colour with a tick, yours highlighted, the rest locked. Levels go
 * on forever; past Diamond V you keep that rank and the level number keeps climbing.
 */
@Composable
fun LevelsSheet(onDismiss: () -> Unit) {
    val store = AppStore.shared
    val me = store.level
    /** The last rank (Diamond V). */
    val topRank = LevelBadge.all.size
    val mine = min(me.lv, topRank)
    val jump = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) {
        // past the first tier, open on your rank
        if (mine > 5) { kotlinx.coroutines.delay(250); runCatching { jump.bringIntoView() } }
    }

    /** Total XP it takes to reach level l. */
    fun start(l: Int): Int = (1 until max(1, l)).sumOf { Level.need(it) }
    fun nameColor(b: LevelBadge): Color = if (b.rarity == Rarity.common) C.creme else b.rarity.tint

    Sheet(onDismiss) {
        StatsSheetPage {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                T("ALL RANKS", F.display(32f), C.creme, Modifier.fillMaxWidth(), align = TextAlign.Center)

                // your rank
                val left = max(0, me.need - me.into)
                val next = LevelBadge.of(me.lv + 1)
                val toGo = if (me.lv >= topRank) trf("%s XP to level %d", StatsKit.int(left), me.lv + 1)
                else trf("%s XP to %s", StatsKit.int(left), next.name)
                Row(Modifier.fillMaxWidth().gameCard(padding = 16.dp, radius = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BadgePatch(me.badge, earned = true, size = 84.dp, fresh = me.lv > store.seenLevel)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        T("YOUR RANK", StatsKit.kern(StatsKit.heavy(11f), 1.2f), C.muted)
                        T(me.badge.name, StatsKit.heavy(24f), nameColor(me.badge), maxLines = 1, verbatim = true)
                        T(
                            trf("Level %d · %s XP earned", me.lv, StatsKit.int(start(me.lv) + me.into)),
                            StatsKit.digits(F.round(13f, W.semibold)), C.creme2, maxLines = 1, verbatim = true,
                        )
                        Box(Modifier.padding(top = 5.dp)) { StatsXpBar(me.progress, 8.dp) }
                        T(toGo, StatsKit.digits(F.round(12f, W.semibold)), C.muted, maxLines = 1, verbatim = true)
                    }
                }

                for (tier in Rarity.values()) {
                    val first = tier.rawValue * 5 + 1
                    val levels = (first..first + 4).toList()
                    val got = levels.count { it <= me.lv }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp).background(tier.tint, CircleShape))
                            T(tr(tier.title.lowercase().replaceFirstChar { it.uppercase() }), F.round(17f, W.bold), C.creme, verbatim = true)
                            T(trf("Levels %d–%d", first, first + 4), F.round(13f, W.semibold), C.muted, verbatim = true)
                            Spacer(Modifier.weight(1f))
                            T(trf("%d of 5", got), StatsKit.digits(F.round(13f, W.bold)), if (got == 5) tier.tint else C.muted, verbatim = true)
                        }
                        Column(Modifier.fillMaxWidth().gameCard(padding = 0.dp, radius = 18.dp)) {
                            for (l in levels) {
                                val b = LevelBadge.of(l)
                                // past Diamond V you stay on Diamond V
                                val now = l == me.lv || (l == topRank && me.lv > topRank)
                                val done = l < me.lv && !now
                                val sub = when {
                                    now -> trf("Level %d · %s / %s XP", me.lv, StatsKit.int(me.into), StatsKit.int(me.need))
                                    done -> trf("Level %d · earned", l)
                                    else -> trf("Level %d · unlocks at %s XP", l, StatsKit.int(start(l)))
                                }
                                Column(
                                    Modifier.fillMaxWidth().then(if (now) Modifier.bringIntoViewRequester(jump) else Modifier)
                                        .background(if (now) C.brand.copy(alpha = 0.10f) else Color.Transparent)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        BadgePatch(b, earned = done || now, size = 42.dp)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            T(b.name, F.round(17f, W.bold), if (now) nameColor(b) else if (done) C.creme else C.muted, verbatim = true)
                                            T(sub, StatsKit.digits(F.round(13f, W.semibold)), C.muted, maxLines = 1, verbatim = true)
                                        }
                                        if (now) {
                                            Box(Modifier.height(22.dp).clip(RoundedCornerShape(50)).background(C.brand).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                                                T("YOU", StatsKit.kern(StatsKit.heavy(11f), 1f), Color.White)
                                            }
                                        } else if (done) {
                                            Icon(Icons.Filled.CheckCircle, null, tint = C.brand, modifier = Modifier.size(18.dp))
                                        } else {
                                            Icon(Icons.Filled.Lock, null, tint = C.muted.copy(alpha = 0.7f), modifier = Modifier.size(13.dp))
                                        }
                                    }
                                    if (now) Box(Modifier.padding(start = 56.dp)) { StatsXpBar(me.progress, 6.dp) }
                                }
                                if (l != levels.last()) Box(Modifier.fillMaxWidth().padding(start = 70.dp).height(1.dp).background(C.line))
                            }
                        }
                    }
                }

                // how XP works
                Column(Modifier.fillMaxWidth().gameCard(padding = 16.dp, radius = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    T("How to earn XP", F.round(17f, W.bold), C.creme)
                    StatsTip(Icons.Filled.Timer, "Train drills with the timer. Harder drills earn more per minute.")
                    StatsTip(Icons.Filled.CheckCircle, "Finish today's session: +50 XP.")
                    StatsTip(Icons.Filled.Movie, "Review a film: +40 XP.")
                    StatsTip(Icons.Filled.DirectionsRun, "Log runs and food for a little extra.")
                    T("After Diamond V you keep that rank, and your level keeps going up.", F.round(13f, W.semibold), C.muted, Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun StatsTip(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(20.dp), contentAlignment = Alignment.TopCenter) { Icon(icon, null, tint = C.brand, modifier = Modifier.size(14.dp)) }
        T(text, F.round(15f, W.semibold), C.creme2)
    }
}

/** The XP bar (Swift `XPBar`, UI/LevelBar.swift): a capsule track with a blue fill. */
@Composable
internal fun StatsXpBar(progress: Double, height: Dp) {
    val f = min(1f, max(0f, progress.toFloat()))
    Box(Modifier.fillMaxWidth().height(height).clip(CircleShape).background(C.char700)) {
        if (f > 0f) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(f).widthIn(min = height)
                    .clip(CircleShape).background(Brush.horizontalGradient(listOf(C.brandHi, C.brand))),
            )
        }
    }
}

// MARK: - ALL TIME + this month, side by side (2026-11-08, user)

/** Two equal soft tiles, no strokes. */
@Composable
fun StatsPair(best: Int) {
    // spacing v2 (2026-11-08, user): columns sit on the graph's edges, a wide gutter between them
    Row(Modifier.fillMaxWidth().padding(top = 18.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.weight(1f).fillMaxHeight().softTile()) { AllTimeStat(best) }
        Box(Modifier.weight(1f).fillMaxHeight().softTile()) { MonthPreview() }
    }
}

/** The shared tile look: no inset, no fill, no stroke: seamless with the page (2026-11-08). */
fun Modifier.softTile(): Modifier = this

/** ALL TIME: one stat at a time, big and centred, picked from a glass dropdown. */
@Composable
fun AllTimeStat(best: Int) {
    val store = AppStore.shared
    var kind by remember { mutableStateOf(0) }   // 0 sessions, 1 best streak, 2 time
    var menu by remember { mutableStateOf(false) }
    val raw = listOf("SESSIONS", "BEST STREAK", "TIME")
    val names = listOf("Sessions", "Best Streak", "Training time")
    val value = when (kind) {
        0 -> "${store.completions.size}"
        1 -> "$best d"
        else -> minText(store.totalTrained)
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Row(
                Modifier.height(32.dp).glassCapsule().plainTap { menu = true }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                T(raw[kind], F.display(14f), C.creme, maxLines = 1)
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = C.creme2, modifier = Modifier.size(14.dp))
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                names.forEachIndexed { i, n ->
                    DropdownMenuItem(text = { Text(tr(n), color = C.creme) }, onClick = {
                        menu = false
                        if (i != kind) { kind = i; Haptics.play(Haptic.latch) }
                    })
                }
            }
        }
        Spacer(Modifier.height(14.dp))   // number + label sit centred under the button, level with the calendar
        Disp(value.uppercase(), 46f, C.brand)
        T("ALL TIME", StatsKit.kern(StatsKit.heavy(11f), 1.6f), C.muted, Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(14.dp))
    }
}

/** This month's squares, small; tap and the whole year opens. */
@Composable
fun MonthPreview() {
    val store = AppStore.shared
    var open by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val first = today.withDayOfMonth(1)
    val count = first.lengthOfMonth()
    val lead = first.dayOfWeek.value - 1   // Mon = 0
    val cells = (0 until lead).map<Int, LocalDate?> { null } + (0 until count).map<Int, LocalDate?> { addDays(first, it) }
    Column(
        Modifier.fillMaxWidth().press(Haptic.pop) { open = true }
            .semantics { contentDescription = tr("This month's training. Show the whole year") },
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            T(StatsKit.date("MMMM", first).uppercase(Lang.locale), F.display(14f), C.creme, maxLines = 1, verbatim = true)
            Spacer(Modifier.weight(1f).padding(start = 2.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted, modifier = Modifier.size(14.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (week in cells.chunked(7)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (d in week) {
                        if (d == null) Spacer(Modifier.weight(1f).aspectRatio(1f)) else {
                            val t = store.trained[dateKey(d)] ?: 0.0
                            val shape = RoundedCornerShape(4.dp)
                            Box(
                                Modifier.weight(1f).aspectRatio(1f)
                                    .background(
                                        if (d.isAfter(today)) C.char950.copy(alpha = 0.5f) else if (t > 0) trainingShade(t / 60) else C.char700.copy(alpha = 0.7f), shape,
                                    )
                                    .border(1.5.dp, if (d == today) C.creme else Color.Transparent, shape),
                            )
                        }
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f).aspectRatio(1f)) }
                }
            }
        }
    }
    if (open) YearSheet { open = false }
}
