package com.skillerai.soccerlab.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.core.Analytics
import com.skillerai.soccerlab.core.Legal
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.air
import com.skillerai.soccerlab.data.level
import com.skillerai.soccerlab.ui.BallGlyph
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.RoundButton
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.WithDock
import com.skillerai.soccerlab.ui.gameCard
import kotlinx.coroutines.delay

// CANCEL FLOW (2026-10-30): "why" first, then three short pages, then the store's own cancel page:
//   1. WHY   the mascot asks why; one tap on a reason (logged to PostHog `cancel_reason`).
//   2. SAVE  an answer to that reason.
//   3. LOSE  what goes with the plan (streak, sessions, level, drills) -> manage the subscription on Google Play.
// Every page keeps a plain way forward to cancel and the X always closes. No loops, no hidden buttons.
// (No 50% OFF offer: only two plans exist, so canDiscount is false as on iOS.)

private enum class Reason(val raw: String, val icon: ImageVector, val answer: List<String>) {
    price("It costs too much", Icons.Filled.MonetizationOn, listOf("I get it.", "Yearly works out far cheaper than weekly.")),
    time("I don't train enough", Icons.Filled.Schedule, listOf("10 minutes is enough!", "Once every 3 days keeps your fire alive.")),
    missing("It's missing something", Icons.Filled.Extension, listOf("Tell me what to add.", "I read every one of these.")),
    off("Injured or season's over", Icons.Filled.Healing, listOf("Rest up, then come back strong.", "Your streak and stats will be waiting.")),
    other("Something else", Icons.Filled.Sms, listOf("Before you go?", "Your streak and stats will be waiting.")),
}

private fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null) { onClick() }
}

/** The mascot's stand-in: the ball glyph with a speech bubble (the drawn mascot is not ported). */
@Composable
private fun CancelMascot(lines: List<String>, size: Int) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BallGlyph(size = (size / 2).dp)
        Column(
            Modifier.background(C.char700, RoundedCornerShape(18.dp)).border(1.dp, C.line, RoundedCornerShape(18.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (l in lines) T(l, F.round(17f, W.semibold), C.creme, align = TextAlign.Center)
        }
    }
}

@Composable
fun CancelFlow(onDismiss: () -> Unit, plan: String = "") {
    val context = LocalContext.current
    val store = AppStore.shared
    var step by remember { mutableStateOf(0) }
    var reason by remember { mutableStateOf<Reason?>(null) }
    var wish by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { Analytics.capture("cancel_flow_opened", mapOf("plan" to plan)) }
    LaunchedEffect(picked) {
        if (picked) { delay(250); step = 1; picked = false }
    }

    fun sendWish() {
        val w = wish.trim()
        if (w.isEmpty()) return
        Analytics.capture("cancel_wish", mapOf("text" to w.take(500)))
        wish = ""
    }
    fun kept() {
        sendWish()
        Analytics.capture("cancel_saved", mapOf("how" to "kept", "step" to step, "reason" to (reason?.raw ?: "")))
        Haptics.play(Haptic.goal)
        onDismiss()
    }

    Page {
        WithDock(dock = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when (step) {
                    0 -> GameButton("KEEP MY PLAN", large = true, onClick = onDismiss)
                    1 -> {
                        GameButton("KEEP MY PLAN", large = true) { kept() }
                        T("Continue to cancel", F.round(16f, W.bold), C.creme.copy(alpha = 0.75f), Modifier.tap { sendWish(); step = 2 }.padding(vertical = 4.dp))
                    }
                    else -> {
                        GameButton("KEEP MY PLAN", large = true) { kept() }
                        T(
                            "Cancel on Google Play", F.round(16f, W.bold), C.creme.copy(alpha = 0.75f),
                            Modifier.tap {
                                Analytics.capture("cancel_to_apple", mapOf("reason" to (reason?.raw ?: "")))
                                Legal.openManageSubscription(context)
                                onDismiss()
                            }.padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp)) {
                    Spacer(Modifier.weight(1f))
                    RoundButton(Icons.Filled.Close, "Close and keep my plan", size = 40.dp, onClick = onDismiss)
                }
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (step) {
                        0 -> {
                            CancelMascot(listOf(trf("Wait, %s… why are you leaving?", store.answers.firstName)), 150)
                            for (r in Reason.entries) {
                                val on = reason == r
                                val shape = RoundedCornerShape(20.dp)
                                Row(
                                    Modifier.fillMaxWidth().height(62.dp).clip(shape)
                                        .background(if (on) C.brand.copy(alpha = 0.22f) else C.char700, shape)
                                        .border(if (on) 1.5.dp else 1.dp, if (on) C.brand else C.line, shape)
                                        .tap {
                                            reason = r
                                            Haptics.play(Haptic.pop)
                                            Analytics.capture("cancel_reason", mapOf("reason" to r.raw, "plan" to plan))
                                            picked = true
                                        }.padding(horizontal = 18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(r.icon, null, tint = C.brand, modifier = Modifier.size(24.dp))
                                    T(r.raw, F.round(18f, W.semibold), C.creme, Modifier.weight(1f))
                                }
                            }
                        }
                        1 -> {
                            CancelMascot((reason ?: Reason.other).answer.map { tr(it) }, 150)
                            if (reason == Reason.missing) {
                                Box(Modifier.fillMaxWidth().gameCard(padding = 16.dp, radius = 20.dp)) {
                                    if (wish.isEmpty()) T("What should Soccer Lab have?", F.round(17f, W.medium), C.muted)
                                    BasicTextField(
                                        wish, { wish = it }, minLines = 3, maxLines = 5,
                                        textStyle = F.round(17f, W.medium).copy(color = C.creme), cursorBrush = SolidColor(C.brand),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        else -> {
                            val air = store.air
                            CancelMascot(listOf(tr("Here's what you'd lose."), tr("Sure you want to go?")), 130)
                            Column(Modifier.fillMaxWidth().gameCard(padding = 6.dp, radius = 20.dp)) {
                                Loss(Icons.Filled.LocalFireDepartment, if (air.alive) trf("Your %d-day streak", air.days) else tr("Your streak"))
                                HorizontalDivider(color = C.char600)
                                Loss(Icons.Filled.Verified, plural("%d logged sessions", store.completions.size))
                                HorizontalDivider(color = C.char600)
                                Loss(Icons.Filled.Star, trf("Level %d and your stats", store.level.lv))
                                HorizontalDivider(color = C.char600)
                                Loss(Icons.Filled.SmartDisplay, tr("Every drill, Socco and your film reviews"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Loss(icon: ImageVector, text: String) {
    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).background(C.char700, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = C.gold, modifier = Modifier.size(18.dp))
        }
        T(text, F.round(17f, W.semibold), C.creme, Modifier.weight(1f), verbatim = true)
    }
}
