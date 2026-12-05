package com.skillerai.soccerlab.screens

// AreaIcon from Screens/SessionsTab.swift (the rest of that file is dormant). A category's icon: a glossy blue tile
// with a lit top edge (dim = a quiet charcoal tile with a blue symbol). Also the SF Symbol -> Material icon table
// the Training screens share (skills, areas, tips).
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.labIcon

/** The Material icon for an SF Symbol name used by the Training screens (falls back to the shared table). */
fun trainingIcon(sf: String): ImageVector = when (sf) {
    "soccerball", "soccerball.inverse", "figure.soccer" -> Icons.Filled.SportsSoccer
    "target" -> Icons.Filled.GpsFixed
    "arrow.left.arrow.right" -> Icons.Filled.SwapHoriz
    "arrow.turn.right.up" -> Icons.Filled.TurnSlightRight
    "shoeprints.fill" -> Icons.Filled.DirectionsWalk
    "shield.fill" -> Icons.Filled.Shield
    "arrow.up.circle.fill" -> Icons.Filled.ArrowUpward
    "hand.raised.fill" -> Icons.Filled.PanTool
    "bolt.fill" -> Icons.Filled.Bolt
    "bolt.heart.fill", "heart.fill" -> Icons.Filled.Favorite
    "figure.run" -> Icons.Filled.DirectionsRun
    "figure.walk" -> Icons.Filled.DirectionsWalk
    "figure.jumprope" -> Icons.Filled.Loop
    "figure.core.training" -> Icons.Filled.AccessibilityNew
    "figure.flexibility", "figure.cooldown" -> Icons.Filled.SelfImprovement
    "dumbbell.fill" -> Icons.Filled.FitnessCenter
    "sportscourt.fill" -> Icons.Filled.Groups
    "flag.fill", "flag.checkered" -> Icons.Filled.Flag
    "flame.fill" -> Icons.Filled.LocalFireDepartment
    "star.fill" -> Icons.Filled.Star
    "timer" -> Icons.Filled.Timer
    "brain.head.profile" -> Icons.Filled.Psychology
    "eye.fill" -> Icons.Filled.Visibility
    "trophy.fill" -> Icons.Filled.EmojiEvents
    "checkmark" -> Icons.Filled.Check
    "checkmark.circle.fill" -> Icons.Filled.CheckCircle
    "checkmark.seal.fill" -> Icons.Filled.Verified
    "xmark" -> Icons.Filled.Close
    "moon.zzz.fill" -> Icons.Filled.Bedtime
    "speaker.wave.2.fill" -> Icons.Filled.VolumeUp
    "square.grid.2x2.fill" -> Icons.Filled.GridView
    "sparkles" -> Icons.Filled.AutoAwesome
    "calendar" -> Icons.Filled.DateRange
    "location.fill" -> Icons.Filled.LocationOn
    "lightbulb.fill" -> Icons.Filled.Lightbulb
    "clock.fill", "clock" -> Icons.Filled.Schedule
    "cone.fill" -> Icons.Filled.ChangeHistory
    "square.fill" -> Icons.Filled.CropSquare
    "bag.fill" -> Icons.Filled.ShoppingBag
    "cloud.rain.fill" -> Icons.Filled.Cloud
    "hand.thumbsup.fill" -> Icons.Filled.ThumbUp
    "sportscourt" -> Icons.Filled.SportsScore
    else -> labIcon(sf)
}

/** A category's icon tile (Swift `AreaIcon(area:size:dim:)`). */
@Composable
fun AreaIcon(area: TrainingArea, size: Dp = 46.dp, dim: Boolean = false) {
    val shape = RoundedCornerShape(size * 0.32f)
    val face = if (dim) Brush.verticalGradient(listOf(C.char700, C.char800))
    else Brush.verticalGradient(listOf(C.brandHi, C.brand, C.brandMid))
    val glow = C.brand.copy(alpha = 0.35f)
    Box(
        Modifier
            .size(size)
            .then(if (dim) Modifier else Modifier.shadow(size * 0.18f, shape, ambientColor = glow, spotColor = glow))
            .clip(shape)
            .background(face),
        contentAlignment = Alignment.Center,
    ) {
        if (!dim) {
            // the lit top edge
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(size * 0.06f)
                    .fillMaxWidth()
                    .height(size * 0.55f)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0f)))),
            )
        }
        Icon(trainingIcon(area.icon), null, tint = if (dim) C.brand else Color.White, modifier = Modifier.size(size * 0.5f))
    }
}
