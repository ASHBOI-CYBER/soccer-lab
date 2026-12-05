package com.skillerai.soccerlab.ui

// LEVEL BAR + RANK (2026-10-26 v2). v1 piled chips, stripes, ticks, XP-to-go and the rank into one card; the user:
// "make it more seamless and separate the rank from it to be its own thing? less text around the level bar, just the
// level bar, less text around the rank, just the rank. Isolate these components so they shine."
//   LevelBar = LEVEL X + XP numbers on one line, then one smooth bar. Nothing else.
//   RankCard = the badge you wear + its name (coloured by rarity). Tap -> every badge.
// Used on Stats and Profile (compact). A streak strip for Profile lives here too.
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AirStreak
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Level
import com.skillerai.soccerlab.data.LevelBadge
import com.skillerai.soccerlab.data.Rarity
import kotlinx.coroutines.delay
import java.text.NumberFormat
import kotlin.math.max
import kotlin.math.min

private fun grouped(n: Int): String = NumberFormat.getIntegerInstance(Lang.locale).format(n)

/** Swift `Rarity.tint` (StatsViews): bronze, silver, gold, diamond. */
private val Rarity.crestTint: Color get() = listOf(C.hex(0xE09A5C), C.hex(0xD3D8E0), C.gold, C.hex(0x9FE8FF))[ordinal]

@Composable
fun LevelBar(level: Level, modifier: Modifier = Modifier, compact: Boolean = false, showsMore: Boolean = false) {
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(level.into, level.need) { target = level.progress.toFloat() }
    val fill by animateFloatAsState(target, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow), label = "levelbar")
    // a card again (2026-11-13): on black, a bare bar read as a stray dot
    Column(modifier.fillMaxWidth().gameCard(padding = 16.dp, radius = 18.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            T(trf("Level %d", level.lv), F.system(18f, W.bold), C.creme, verbatim = true)
            Spacer(Modifier.weight(1f))
            T(trf("%s / %s XP", grouped(level.into), grouped(level.need)), F.round(13f, W.semibold), C.muted, verbatim = true)
            if (showsMore) {
                Spacer(Modifier.size(8.dp))
                Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(14.dp))
            }
        }
        XPBar(progress = fill.toDouble(), height = 8.dp)
    }
}

/** A thin progress bar: a grey track and a glowing blue fill. Empty at zero. */
@Composable
fun XPBar(progress: Double, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val f = min(1.0, max(0.0, progress)).toFloat()
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(C.char700)) {
        if (f > 0f) {
            Box(
                Modifier
                    .widthIn(min = height)
                    .fillMaxWidth(f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(C.brandHi, C.brand))),
            )
        }
    }
}

/**
 * The rank crest: a metal rim per tier (bronze, silver, gold, diamond), a dark enamel face and the division as a
 * roman numeral.
 * TODO(port): swap for BadgePatch (Screens/StatsViews.swift, the Profile/Stats screens) when it is ported.
 */
@Composable
internal fun RankCrest(badge: LevelBadge, size: Dp) {
    val tint = badge.rarity.crestTint
    Box(
        Modifier.size(size).shadow(size * 0.12f, CircleShape, ambientColor = tint.copy(alpha = 0.4f), spotColor = tint.copy(alpha = 0.4f))
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0.55f))))
            .padding(size * 0.08f)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(C.hex(0x1A2030), C.hex(0x0B0E15))))
            .border(1.dp, tint.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        T(listOf("I", "II", "III", "IV", "V")[(badge.lv - 1) % 5], F.display(size.value * 0.5f), tint, verbatim = true)
    }
}

/** Your rank, on its own: the badge you wear + its name. Nothing else. */
@Composable
fun RankCard(badge: LevelBadge, modifier: Modifier = Modifier, compact: Boolean = false) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        RankCrest(badge, if (compact) 62.dp else 76.dp)
        Disp(badge.name.uppercase(), size = if (compact) 26f else 30f, color = if (badge.rarity == Rarity.common) C.creme else badge.rarity.crestTint, modifier = Modifier.weight(1f))
    }
}

/** Profile's streak: a small live fire you can poke + the day count. */
@Composable
fun StreakStrip(air: AirStreak, modifier: Modifier = Modifier) {
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(60_000); value = System.currentTimeMillis() } }
    Row(modifier.fillMaxWidth().gameCard(padding = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(width = 92.dp, height = 76.dp), contentAlignment = Alignment.Center) {
            StreakFire(heat = if (air.alive) max(0.75, air.air(now)) else 0.3, size = 108.dp, modifier = Modifier.requiredSize(108.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Disp("${air.days}", size = 46f)
                Disp("DAY STREAK", size = 20f, color = C.creme2)
            }
            T(streakLine(air, now), F.round(14f, W.semibold), if (air.alive) C.creme2 else C.muted, maxLines = 2, verbatim = true)
        }
    }
}

private fun streakLine(air: AirStreak, now: Long): String {
    if (!air.alive) return tr("Train 10 min to grow your fire.")
    if (air.keptToday) return trf("Lit today · best %d days", air.best)
    val h = (((air.deadline ?: now) - now) / 3_600_000L).toInt()
    return if (h < 24) trf("Goes out in %d h — train 10 min", h) else trf("Burns %d more days · best %d", h / 24, air.best)
}

// MARK: - Profile: STREAK · LEVEL · RANK in one row (2026-10-26, user: "put the streak, rank, and level all in one
// horizontal row"). Three matching tiles, same height; each shows one thing big. Tap level or rank -> every badge.

@Composable
fun ProgressRow(air: AirStreak, level: Level, modifier: Modifier = Modifier, onBadges: () -> Unit = {}) {
    val store = AppStore.shared
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(60_000); value = System.currentTimeMillis() } }
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(level.into, level.need) { target = level.progress.toFloat() }
    val fill by animateFloatAsState(target, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow), label = "progressrow")

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // STREAK: the live fire + day count
        ProgressTile(false, onBadges) {
            Box(Modifier.size(92.dp, 66.dp), contentAlignment = Alignment.Center) {
                StreakFire(heat = if (air.alive) max(0.75, air.air(now)) else 0.3, size = 92.dp, modifier = Modifier.requiredSize(92.dp))
            }
            Disp("${air.days}", size = 30f)
            TileCaption("DAY STREAK")
        }
        // LEVEL: the number + a mini bar
        ProgressTile(true, onBadges) {
            TileCaption("LEVEL")
            Disp("${level.lv}", size = 44f)
            XPBar(progress = fill.toDouble(), height = 10.dp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
            T("${grouped(level.into)}/${grouped(level.need)}", F.round(11f, W.bold), C.muted, maxLines = 1, verbatim = true)
        }
        // RANK: the badge + its name
        ProgressTile(true, onBadges) {
            RankCrest(level.badge, 58.dp)
            Disp(
                level.badge.name.uppercase(), size = 15f,
                color = if (level.badge.rarity == Rarity.common) C.creme else level.badge.rarity.crestTint,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun RowScope.ProgressTile(tap: Boolean, onTap: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f)
            .then(if (tap) Modifier.press { onTap() } else Modifier)
            .heightIn(min = 138.dp)
            .gameCard(padding = 0.dp, radius = 20.dp)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        content = content,
    )
}

@Composable
private fun TileCaption(s: String) = T(s, F.round(11f, W.heavy).copy(letterSpacing = 1.sp), C.muted, maxLines = 1)
