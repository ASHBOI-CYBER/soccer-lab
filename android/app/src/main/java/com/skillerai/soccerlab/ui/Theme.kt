package com.skillerai.soccerlab.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.tr

/*
 * SOCCER LAB look in Compose: the iOS app's UI/Theme.swift, value for value. Black surfaces, one electric blue
 * accent, flat cards with a hairline border, heavy system type. iOS points = dp here (1 pt -> 1 dp, 1 pt font -> 1 sp).
 *
 *   C.brand, C.creme...          colours           (Swift: C.*)
 *   F.round(16, W.semibold)      text styles       (Swift: F.round / F.display)
 *   GameButton("Continue") {}    the main button   (Swift: Button(...).buttonStyle(.game / .gameLarge))
 *   Modifier.press { }           tappable rows     (Swift: .buttonStyle(.press))
 *   Modifier.gameCard()          cards             (Swift: .gameCard())
 *   Dock { }                     bottom action bar (Swift: .dock { })
 *   H("Title"), Disp("Title"), TabHeader("Home"), BallGlyph(), AppBackground(), SearchField(...)
 */

object C {
    val brandHi = Color(0xFF7DB8FF)
    val brand = Color(0xFF1E78FF)
    val brandMid = Color(0xFF0F5FE0)
    val brandLip = Color(0xFF0A3FA3)
    val brandInk = Color(0xFF06225C)

    val char950 = Color(0xFF000000)
    val char900 = Color(0xFF000000)
    val char850 = Color(0xFF08090C)
    val char800 = Color(0xFF0E1015)
    val char700 = Color(0xFF181B23)
    val char600 = Color(0xFF2C303C)
    val charInk = Color(0xFF000000)
    /** The hairline around cards and controls. */
    val line = Color(0xFF20232C)

    val creme = Color(0xFFFFFFFF)
    val creme2 = Color(0xFFC5CAD6)
    val muted = Color(0xFF808797)
    val gold = Color(0xFFFFC531)
    val goldHi = Color(0xFFFFE48A)
    val goldMid = Color(0xFFF4AB12)
    val goldLip = Color(0xFFB87708)
    val goldInk = Color(0xFF6B4300)

    /** Color(hex: 0x123456) in Swift. */
    fun hex(v: Long, alpha: Float = 1f) = Color(0xFF000000 or v).copy(alpha = alpha)
}

/** Font weights as SwiftUI names them (the app only uses medium, semibold and bold). */
object W {
    val medium = FontWeight.Medium
    val semibold = FontWeight.SemiBold
    val bold = FontWeight.Bold
    val heavy = FontWeight.ExtraBold
}

object F {
    /** Headings: the system face, heavy. Same sizes as iOS (size * 0.74). */
    fun display(size: Float) = TextStyle(fontSize = Math.round(size * 0.74f).sp, fontWeight = FontWeight.Bold)
    fun round(size: Float, weight: FontWeight = W.medium) = TextStyle(
        fontSize = size.sp,
        fontWeight = when {
            weight >= FontWeight.Bold -> FontWeight.Bold
            weight == FontWeight.SemiBold -> FontWeight.SemiBold
            else -> FontWeight.Medium
        },
    )
    fun system(size: Float, weight: FontWeight = W.medium) = TextStyle(fontSize = size.sp, fontWeight = weight)
}

val SoccerLabColors = darkColorScheme(
    primary = C.brand, onPrimary = Color.White, secondary = C.gold, background = C.char950, onBackground = C.creme,
    surface = C.char800, onSurface = C.creme, surfaceVariant = C.char700, onSurfaceVariant = C.creme2, outline = C.line,
)

@Composable
fun SoccerLabTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = SoccerLabColors, content = content)

/** Plain text, translated through the catalog (like `Text(string)` in the iOS app). Pass verbatim = true for user text. */
@Composable
fun T(
    text: String,
    style: TextStyle = F.round(16f),
    color: Color = C.creme,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: androidx.compose.ui.text.style.TextAlign? = null,
    verbatim: Boolean = false,
) = Text(
    if (verbatim) text else tr(text), modifier = modifier, style = style, color = color, maxLines = maxLines,
    overflow = TextOverflow.Ellipsis, textAlign = align,
)

// ---- headings ------------------------------------------------------------------------------------------------------

@Composable
fun Disp(text: String, size: Float = 28f, color: Color = C.creme, modifier: Modifier = Modifier) =
    T(text, F.display(size), color, modifier)

/** Small section heading. */
@Composable
fun H(text: String, modifier: Modifier = Modifier) =
    T(text, F.round(17f, W.bold), C.creme, modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp))

/** Big tab title with an optional control on the right. */
@Composable
fun TabHeader(title: String, right: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Disp(title, size = 40f)
        Spacer(Modifier.weight(1f))
        right()
    }
}

// ---- background ----------------------------------------------------------------------------------------------------

/** Black, with a faint blue glow above the top of the screen. */
@Composable
fun AppBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(Color.Black)
        val r = 380.dp.toPx()
        drawRect(
            Brush.radialGradient(
                colorStops = arrayOf(0f to C.brand.copy(alpha = 0.26f), 0.5f to C.brand.copy(alpha = 0.05f), 1f to Color.Transparent),
                center = Offset(size.width / 2, -0.12f * size.height), radius = r,
            ),
        )
    }
}

/** A full screen with the app background; content inside the system bars. */
@Composable
fun Page(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize()) {
        AppBackground()
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().widthIn(max = 600.dp).align(Alignment.TopCenter), content = content)
    }
}

// ---- buttons -------------------------------------------------------------------------------------------------------

enum class Tint(val face: Color, val label: Color) {
    brand(C.brand, Color.White), charcoal(C.char700, C.creme), gold(C.gold, Color.Black), creme(C.creme, C.brandMid)
}

/**
 * The main button: a capsule, brand blue with a glow (or charcoal / gold / creme), 52 dp tall, full width. Sinks a
 * little and ticks when pressed. Swift: Button(t) { }.buttonStyle(.game(tint)) / .gameLarge.
 */
@Composable
fun GameButton(
    text: String,
    modifier: Modifier = Modifier,
    tint: Tint = Tint.brand,
    enabled: Boolean = true,
    block: Boolean = true,
    large: Boolean = false,
    icon: ImageVector? = null,
    feel: Haptic? = null,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed) Haptics.play(Haptic.press) }
    val t = if (enabled) tint else Tint.charcoal
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, spring(dampingRatio = 0.7f, stiffness = 900f), label = "press")
    val shape = RoundedCornerShape(50)
    val fill: Brush = if (t == Tint.brand) Brush.verticalGradient(listOf(C.brand, C.brandMid)) else SolidColor(t.face)
    Row(
        modifier
            .scale(scale)
            .then(if (block) Modifier.fillMaxWidth() else Modifier)
            .height(52.dp)
            .then(if (t == Tint.brand) Modifier.shadow(10.dp, shape, ambientColor = C.brand, spotColor = C.brand) else Modifier)
            .clip(shape)
            .background(fill)
            .border(1.dp, if (t == Tint.charcoal) C.line else Color.White.copy(alpha = 0.18f), shape)
            .alpha(if (pressed) 0.82f else 1f)
            .clickable(src, indication = null, enabled = enabled) {
                Haptics.play(feel ?: if (tint == Tint.brand && large) Haptic.kick else Haptic.release)
                onClick()
            }
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (enabled) t.label else C.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
        }
        T(text, F.system(16f, W.semibold), if (enabled) t.label else C.muted, maxLines = 1)
    }
}

/** Round icon button (Swift .gameRound). */
@Composable
fun RoundButton(icon: ImageVector, desc: String, tint: Tint = Tint.charcoal, size: Dp = 44.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(tint.face).border(1.dp, if (tint == Tint.charcoal) C.line else Color.White.copy(alpha = 0.18f), CircleShape)
            .press(Haptic.stud, onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, tr(desc), tint = tint.label, modifier = Modifier.size(size * 0.45f)) }
}

/** Tappable rows and cards: sink a touch and tick. Swift .buttonStyle(.press). */
fun Modifier.press(feel: Haptic = Haptic.release, onClick: () -> Unit): Modifier = this.then(
    Modifier.composedPress(feel, onClick),
)

@Composable
private fun pressState(): Pair<MutableInteractionSource, Boolean> {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    return src to pressed
}

private fun Modifier.composedPress(feel: Haptic, onClick: () -> Unit): Modifier = composed {
    val (src, pressed) = pressState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
    LaunchedEffect(pressed) { if (pressed) Haptics.play(Haptic.press) }
    this.scale(scale).clickable(src, indication = null) { Haptics.play(feel); onClick() }
}

// ---- surfaces ------------------------------------------------------------------------------------------------------

/** Card: dark gradient, hairline border, 22 dp corners, 14 dp padding. Swift .gameCard(). */
fun Modifier.gameCard(padding: Dp = 14.dp, radius: Dp = 22.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(C.hex(0x13161D), C.char850)))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), C.line)), shape)
        .padding(padding)
}

/** Pinned bottom action area above the navigation bar, fading the page under it. Swift .dock { }. */
@Composable
fun Dock(fade: Color = C.char900, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(0f to fade.copy(alpha = 0f), 0.5f to fade.copy(alpha = 0.95f), 1f to fade))
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** A page with a scrolling body and a dock pinned at the bottom. */
@Composable
fun WithDock(dock: (@Composable ColumnScope.() -> Unit)?, content: @Composable BoxScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), content = content)
        if (dock != null) Dock(content = dock)
    }
}

/** The ball glyph used for icons, the toggle knob and the slider thumb. */
@Composable
fun BallGlyph(size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val k = this.size.width / 40f
        fun p(x: Float, y: Float) = Offset(x * k, y * k)
        val dark = C.hex(0x070D1F)
        drawCircle(C.hex(0xF7F5EF), radius = 18.5f * k, center = p(20f, 20f))
        drawCircle(dark, radius = 18.5f * k, center = p(20f, 20f), style = Stroke(2.5f * k))
        val pent = Path().apply {
            moveTo(20f * k, 12.5f * k); lineTo(27f * k, 17.5f * k); lineTo(24.3f * k, 25.7f * k)
            lineTo(15.7f * k, 25.7f * k); lineTo(13f * k, 17.5f * k); close()
        }
        drawPath(pent, dark)
        for ((a, b) in listOf(p(20f, 12.5f) to p(20f, 4f), p(27f, 17.5f) to p(35f, 15f), p(24.3f, 25.7f) to p(29.3f, 32.5f),
            p(15.7f, 25.7f) to p(10.7f, 32.5f), p(13f, 17.5f) to p(5f, 15f))) {
            drawLine(dark, a, b, strokeWidth = 2.2f * k, cap = StrokeCap.Round)
        }
    }
}

/** The search field in the game style. */
@Composable
fun SearchField(text: String, prompt: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().height(50.dp).clip(shape).background(C.char950).border(2.dp, C.charInk, shape).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = C.muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(10.dp))
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) T(prompt, F.round(17f, W.semibold), C.muted)
            BasicTextField(text, onChange, singleLine = true, textStyle = F.round(17f, W.semibold).copy(color = C.creme),
                cursorBrush = SolidColor(C.brand), modifier = Modifier.fillMaxWidth())
        }
        if (text.isNotEmpty()) Icon(Icons.Filled.Cancel, tr("Clear"), tint = C.muted, modifier = Modifier.size(20.dp).press { onChange("") })
    }
}

/**
 * A detail page: back arrow and a small centred title on top, the content below (Swift .screenTitle(t) inside a
 * NavigationStack). The back arrow and the system back gesture both pop the page.
 */
@Composable
fun ScreenTitle(title: String, onBack: () -> Unit, right: @Composable RowScope.() -> Unit = {}) {
    Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp)) {
        Box(Modifier.size(44.dp).align(Alignment.CenterStart).press(Haptic.unlatch, onBack), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = C.creme)
        }
        T(title, F.display(20f), C.creme, Modifier.align(Alignment.Center).padding(horizontal = 56.dp), maxLines = 1)
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = right)
    }
}

/** Standard page padding for tab content (iOS uses 16 pt sides). */
val PagePadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp)

/** Capsule chip. */
@Composable
fun Pill(text: String, color: Color = C.char700, textColor: Color = C.creme, size: TextUnit = 13.sp, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 10.dp, vertical = 5.dp)) {
        T(text, TextStyle(fontSize = size, fontWeight = FontWeight.Bold), textColor, maxLines = 1)
    }
}
