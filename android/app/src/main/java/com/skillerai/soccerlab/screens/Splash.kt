package com.skillerai.soccerlab.screens

// OPENING ANIMATION (2026-11-17). Every cold start: the ball drops in with a blue glow, SOCCER LAB writes itself letter
// by letter, the tagline "Play Like a Pro" rises in, then the whole thing fades into the app (about 2.2 s). Animations
// switched off in the phone's settings = a short plain fade. Shown over the app (Root), so the app loads underneath.
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.onboarding.IconBall
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val WORD = "SOCCER LAB"

@Composable
fun SplashView(onDone: () -> Unit) {
    val context = LocalContext.current
    val reduceMotion = remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    val ball = remember { Animatable(0f) }
    var letters by remember { mutableStateOf(0) }
    var tagline by remember { mutableStateOf(false) }
    var glow by remember { mutableStateOf(false) }
    val leaving = remember { Animatable(0f) }
    val glowAlpha by animateFloatAsState(if (glow) 0.45f else 0f, tween(900, easing = LinearOutSlowInEasing), label = "glow")
    val taglineAlpha by animateFloatAsState(if (tagline) 1f else 0f, tween(450, easing = LinearOutSlowInEasing), label = "tagline")

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            ball.snapTo(1f); letters = WORD.length; tagline = true; glow = true
            delay(900)
            leaving.animateTo(1f, tween(300, easing = LinearOutSlowInEasing))
            onDone()
            return@LaunchedEffect
        }
        // the ball drops in with a spring (response 0.6 s, damping 0.62)
        launch { ball.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 110f)) }
        Haptics.play(Haptic.kick)
        delay(350)
        glow = true
        for (i in 1..WORD.length) {
            letters = i
            delay(55)
        }
        delay(150)
        tagline = true
        delay(1000)
        leaving.animateTo(1f, tween(350, easing = FastOutLinearInEasing))
        onDone()
    }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                alpha = 1f - leaving.value
                val k = 1f + 0.06f * leaving.value
                scaleX = k; scaleY = k
            }
            // nothing underneath can be tapped while the splash is up
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(C.char950)
            drawRect(
                Brush.radialGradient(
                    listOf(C.brand.copy(alpha = glowAlpha), Color.Transparent),
                    center = center, radius = 360.dp.toPx(),
                ),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
            IconBall(
                96.dp,
                Modifier.graphicsLayer {
                    val v = ball.value
                    val k = 0.2f + 0.8f * v
                    scaleX = k; scaleY = k
                    rotationZ = -200f * (1f - v)
                    alpha = v.coerceIn(0f, 1f)
                    translationY = -120.dp.toPx() * (1f - v)
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for ((i, ch) in WORD.withIndex()) {
                    val a by animateFloatAsState(if (i < letters) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 320f), label = "letter$i")
                    T(
                        ch.toString(), F.system(38f, W.heavy).copy(letterSpacing = 2.sp), if (i >= 7) C.brand else C.creme,
                        Modifier.graphicsLayer { alpha = a.coerceIn(0f, 1f); translationY = (1f - a) * 14.dp.toPx() },
                        maxLines = 1, verbatim = true,
                    )
                }
            }
            T(
                "Play Like a Pro", F.system(20f, W.semibold), C.brandHi,
                Modifier.graphicsLayer { alpha = taglineAlpha; translationY = (1f - taglineAlpha) * 12.dp.toPx() },
            )
        }
    }
}

