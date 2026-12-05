package com.skillerai.soccerlab.ui

// The small shared pieces of the Training, Film and Nutrition tabs (Screens/LabData.swift, "shared pieces").
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MobileOff
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Shower
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

/** A dark rounded panel with the app's ink outline. */
@Composable
fun LabPanel(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(C.hex(0x13161D), C.char850)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), C.line)), shape)
            .padding(padding),
        content = content,
    )
}

/** A ring that fills as `value` approaches `goal`, with anything in the middle. */
@Composable
fun LabRing(
    value: Double,
    goal: Double,
    modifier: Modifier = Modifier,
    color: Color = C.brand,
    width: Dp = 10.dp,
    center: @Composable BoxScope.() -> Unit = {},
) {
    val f = if (goal > 0) min(1.0, max(0.0, value / goal)).toFloat() else 0f
    val shown by animateFloatAsState(f, tween(350), label = "labring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = width.toPx()
            val tl = Offset(stroke / 2, stroke / 2)
            val sz = Size(size.width - stroke, size.height - stroke)
            drawArc(color.copy(alpha = 0.16f), 0f, 360f, false, tl, sz, style = Stroke(stroke))
            if (shown > 0f) {
                // a soft glow under the ring, then the ring
                drawArc(color.copy(alpha = 0.22f), -90f, 360f * shown, false, tl, sz, style = Stroke(stroke * 1.7f, cap = StrokeCap.Round))
                drawArc(color, -90f, 360f * shown, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        center()
    }
}

/** One colour per kind of drill, so a list reads at a glance. */
fun labSkillColor(skill: String): Color = when (skill) {
    "Shooting" -> C.hex(0xFF6B5E)
    "Passing", "Awareness" -> C.hex(0x3DD6C6)
    "Dribbling", "First touch" -> C.gold
    "Defending", "Goalkeeping" -> C.hex(0xA78BFA)
    "Runs", "Fitness", "Core" -> C.hex(0xFF9F43)
    "Stretching" -> C.hex(0x7BE495)
    else -> C.brandHi
}

/** A small heading above a section: "TODAY'S SESSION". Pass the words already translated. */
@Composable
fun LabKicker(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.semantics { heading() }, color = C.muted,
        style = F.round(13f, W.bold).copy(letterSpacing = 1.4.sp),
    )
}

/** A filled bar: how far `value` is toward `goal`. */
@Composable
fun LabBar(value: Double, goal: Double, modifier: Modifier = Modifier, color: Color = C.brand) {
    val f = if (goal > 0) min(1.0, max(0.0, value / goal)).toFloat() else 0f
    Box(modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(C.char700)) {
        Box(
            Modifier
                .widthIn(min = if (f > 0f) 8.dp else 0.dp)
                .fillMaxWidth(f)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(color),
        )
    }
}

/** The Material icon for an SF Symbol name used by the data layer (FilmMoment.icon, recovery tips, badges). */
fun labIcon(sf: String): ImageVector = when (sf) {
    "arrow.down.to.line" -> Icons.Filled.ArrowDownward
    "arrow.up.right", "arrow.up.right.circle.fill" -> Icons.Filled.CallMade
    "arrow.up.forward.circle.fill" -> Icons.Filled.NorthEast
    "arrow.up.to.line" -> Icons.Filled.ArrowUpward
    "figure.run", "figure.run.circle.fill" -> Icons.Filled.DirectionsRun
    "figure.walk" -> Icons.Filled.DirectionsWalk
    "timer" -> Icons.Filled.Timer
    "scope" -> Icons.Filled.GpsFixed
    "arrow.triangle.turn.up.right.diamond.fill" -> Icons.Filled.TurnSlightRight
    "shield.lefthalf.filled", "shield.fill" -> Icons.Filled.Shield
    "person.2.wave.2.fill" -> Icons.Filled.Groups
    "arrow.left.arrow.right" -> Icons.Filled.SwapHoriz
    "bolt.horizontal.fill" -> Icons.Filled.FlashOn
    "hand.raised.fill" -> Icons.Filled.PanTool
    "hands.and.sparkles.fill" -> Icons.Filled.TouchApp
    "angle" -> Icons.Filled.TurnSlightRight
    "shoeprints.fill", "shoe.2.fill" -> Icons.Filled.DirectionsWalk
    "wind", "lungs.fill" -> Icons.Filled.Air
    "bed.double.fill" -> Icons.Filled.Bed
    "drop.fill" -> Icons.Filled.WaterDrop
    "fork.knife" -> Icons.Filled.Restaurant
    "shower.fill" -> Icons.Filled.Shower
    "iphone.slash" -> Icons.Filled.MobileOff
    "sun.max.fill" -> Icons.Filled.WbSunny
    "graduationcap.fill" -> Icons.Filled.School
    "eye.fill", "binoculars.fill" -> Icons.Filled.Visibility
    "moon.stars.fill" -> Icons.Filled.NightsStay
    "tshirt.fill" -> Icons.Filled.Checkroom
    "flame.fill" -> Icons.Filled.LocalFireDepartment
    "globe.europe.africa.fill" -> Icons.Filled.Public
    "star.fill" -> Icons.Filled.Star
    "building.columns.fill" -> Icons.Filled.AccountBalance
    "crown.fill" -> Icons.Filled.WorkspacePremium
    "trophy.fill" -> Icons.Filled.EmojiEvents
    else -> Icons.Filled.SportsSoccer
}
