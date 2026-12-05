package com.skillerai.soccerlab.screens

// From Screens/PlanViews.swift only the LIVE part: SessionDone. (PlanTab / DayDetail / AddDrills / Templates /
// RunLauncher / PlanRoute are dormant on iOS: no entry point in the five tabs, so they are not ported.)
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Level
import com.skillerai.soccerlab.data.LevelBadge
import com.skillerai.soccerlab.data.air
import com.skillerai.soccerlab.data.appleNow
import com.skillerai.soccerlab.data.level
import com.skillerai.soccerlab.data.xp
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.StreakFire
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.WithDock
import com.skillerai.soccerlab.ui.XPBar
import com.skillerai.soccerlab.ui.gameCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * The payoff (v2 2026-10-30, user: "the session done thing still shows the old panels stitched. Only show the XP
 * gained with a nice animation, current level, and streak"): +XP counts up -> the level bar fills from where it was
 * (a LEVEL UP flips the number) -> the streak fire. NICE closes. Draw it inside a Page (FreeSession does).
 * `demoXP`: pretend this much XP was just earned; nothing is saved.
 */
@Composable
fun SessionDone(close: () -> Unit, demoXP: Int? = null) {
    val store = AppStore.shared
    // XP this session earned (0 when it was under a minute: nothing gets logged then)
    val gain = remember { demoXP ?: store.completions.lastOrNull()?.takeIf { appleNow() - it.date < 600 }?.xp ?: 0 }
    val now = remember { if (demoXP != null) Level(store.xp + demoXP) else store.level }
    val before = remember { if (demoXP != null) store.level else Level(max(0, store.xp - gain)) }
    val streak = store.air

    var shownXP by remember { mutableIntStateOf(0) }
    var lv by remember { mutableIntStateOf(before.lv) }
    val fill = remember { Animatable(before.progress.toFloat()) }
    var levelUp by remember { mutableStateOf(false) }
    var showStreak by remember { mutableStateOf(false) }
    var pop by remember { mutableStateOf(false) }

    val popScale by animateFloatAsState(if (pop) 1f else 0.6f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), label = "pop")
    val xpScale by animateFloatAsState(if (pop) 1f else 0.4f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), label = "xppop")
    val cardScale by animateFloatAsState(if (levelUp) 1.04f else 1f, spring(dampingRatio = 0.5f), label = "cardpop")
    val streakShow by animateFloatAsState(if (showStreak) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "streak")

    // The show: count the XP up, then run the bar from the old XP to the new one (through each level crossed).
    LaunchedEffect(Unit) {
        pop = true
        Haptics.play(Haptic.pop)
        // count up over ~0.9 s in 18 ticks
        launch {
            delay(300)
            for (i in 1..18) {
                delay(50)
                shownXP = gain * i / 18
                if (i % 3 == 0) Haptics.play(Haptic.stud)
            }
        }
        delay(1350)
        if (now.lv > before.lv) {
            // fill to the top, flip the number, start the new level from empty
            fill.animateTo(1f, tween(500, easing = EaseIn))
            delay(50)
            fill.snapTo(0f)
            lv = now.lv
            levelUp = true
            Haptics.play(Haptic.goal)
            delay(150)
        }
        launch { fill.animateTo(now.progress.toFloat(), spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow)) }
        delay(600)
        showStreak = true
        Haptics.play(Haptic.heartbeat)
    }

    WithDock(dock = { GameButton("NICE", tint = Tint.gold, large = true, feel = Haptic.kick, onClick = close) }) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.graphicsLayer { scaleX = popScale; scaleY = popScale; alpha = if (pop) 1f else 0f }) { Disp("SESSION DONE!", size = 40f) }
            T(
                trf("+%d XP", shownXP), F.system(84f, W.heavy).copy(shadow = Shadow(C.gold.copy(alpha = 0.35f), Offset.Zero, 14f)),
                C.gold, Modifier.padding(top = 6.dp).scale(xpScale), verbatim = true, maxLines = 1,
            )

            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 26.dp).scale(cardScale).fillMaxWidth()
                    .gameCard(padding = 0.dp)
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Disp(trf("LEVEL %d", lv), size = 36f)
                    Box(Modifier.weight(1f))
                    T(
                        if (levelUp) "LEVEL UP!" else LevelBadge.of(lv).name.uppercase(),
                        F.round(15f, W.heavy).copy(letterSpacing = 1.sp), if (levelUp) C.gold else C.muted,
                    )
                }
                XPBar(progress = fill.value.toDouble(), height = 22.dp)
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 30.dp).padding(top = 18.dp)
                    .alpha(streakShow).graphicsLayer { translationY = (1f - streakShow) * 24.dp.toPx() },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(96.dp, 110.dp), contentAlignment = Alignment.Center) {
                    StreakFire(heat = max(0.35, streak.air()), size = 120.dp, interactive = false, modifier = Modifier.requiredSize(120.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Disp(trf("%d-DAY", streak.days), size = 36f)
                    T("STREAK", F.round(15f, W.heavy).copy(letterSpacing = 1.2.sp), C.muted)
                }
            }
        }
    }
}
