package com.skillerai.soccerlab.onboarding

// The last steps of onboarding (2026-11-21): AGREE right after Welcome, BUILD after the account (a short "we're building
// your plan" sequence; a presentation of work the app really does), READY ("your plan is ready", then the paywall).
// Nothing here claims reviews, user counts or results the app doesn't have. (Screens/PlanReveal.swift)
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.Legal
import com.skillerai.soccerlab.core.lower
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.LabPlan
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.appleNow
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.random.Random

// MARK: - agree

@Composable
fun AgreeStep(ctx: OBContext) {
    val store = AppStore.shared
    val context = LocalContext.current
    var age by remember { mutableStateOf(false) }
    var safety by remember { mutableStateOf(false) }
    var terms by remember { mutableStateOf(false) }

    OBShell(
        ctx, title = "Before you start", sub = "Please read and tick each one.",
        cta = "I agree", canNext = age && safety && terms,
        onNext = {
            store.answers = store.answers.copy(agreedAt = appleNow())
            ctx.next()
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Tick(age, "I'm 13 or older, or I use Soccer Lab with a parent or guardian's permission.") { age = !age }
            Tick(safety, "I train at my own risk. I'll warm up, train in a safe space, and stop if anything hurts.") { safety = !safety }
            Tick(terms, "I understand AI answers can be wrong and aren't medical or dietary advice, and I agree to the Terms of Use and Privacy Policy.") { terms = !terms }
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                T("Terms of Use", F.round(15f, W.bold), C.brandHi, Modifier.press(Haptic.release) { Legal.openTerms(context) })
                T("Privacy Policy", F.round(15f, W.bold), C.brandHi, Modifier.press(Haptic.release) { Legal.openPrivacy(context) })
            }
        }
    }
}

@Composable
private fun Tick(on: Boolean, text: String, toggle: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(C.char800)
            .border(1.dp, if (on) C.brand.copy(alpha = 0.6f) else C.line, shape)
            .clickable(remember { MutableInteractionSource() }, indication = null) { toggle(); Haptics.play(if (!on) Haptic.pop else Haptic.unlatch) }
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, null, tint = if (on) C.brand else C.muted, modifier = Modifier.size(26.dp))
        T(text, F.round(16f, W.medium), C.creme, Modifier.weight(1f))
    }
}


// MARK: - build

@Composable
fun BuildPlanStep(ctx: OBContext) {
    val store = AppStore.shared
    val a = store.answers
    var progress by remember { mutableStateOf(0f) }
    var done by remember { mutableStateOf(false) }
    val shown by animateFloatAsState(progress, tween(450), label = "build")
    val steps = listOf(
        tr("Reading your answers"), trf("Looking at your position: %s", lower(a.positionName)), tr("Picking your focus skills"),
        tr("Building your drill list"), tr("Planning your training week"), tr("Setting the difficulty"), tr("Locking in your plan"),
    )
    val reached = (progress * steps.size).toInt()

    LaunchedEffect(Unit) {
        // about seven seconds, a little uneven so it reads as work being done
        for (p in listOf(0.08f, 0.17f, 0.29f, 0.41f, 0.52f, 0.63f, 0.71f, 0.80f, 0.88f, 0.94f, 1.0f)) {
            delay(Random.nextLong(480, 821))
            progress = p
            Haptics.play(Haptic.stud)
        }
        done = true
        Haptics.play(Haptic.goal)
        delay(900)
        ctx.next()
    }

    Column(
        Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val sw = 10.dp.toPx()
                val inset = sw / 2
                val box = Size(size.width - sw, size.height - sw)
                drawArc(C.char800, 0f, 360f, false, Offset(inset, inset), box, style = Stroke(sw))
                drawArc(
                    Brush.verticalGradient(listOf(C.brandHi, C.brand)), -90f, 360f * shown.coerceIn(0f, 1f), false,
                    Offset(inset, inset), box, style = Stroke(sw, cap = StrokeCap.Round),
                )
            }
            if (done) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(Icons.Filled.Check, null, tint = C.brandHi, modifier = Modifier.size(44.dp))
                    T("READY", F.round(12f, W.heavy).copy(letterSpacing = 1.4.sp), C.brandHi)
                }
            } else {
                T("${(shown * 100).toInt()}%", F.system(44f, W.heavy).copy(fontFamily = FontFamily.Default), C.creme, verbatim = true)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = C.brandHi)) { append("${a.firstName}, ") }
                    withStyle(SpanStyle(color = C.creme)) { append(tr("we're building your plan")) }
                },
                style = F.system(24f, W.bold), textAlign = TextAlign.Center,
            )
            T(if (done) "All set." else steps[minOf(reached, steps.size - 1)] + "…", F.round(15f, W.semibold), C.brandHi, verbatim = false)
        }
        Column(Modifier.padding(horizontal = 30.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (i in steps.indices) {
                val state = if (i < reached || done) 2 else if (i == reached) 1 else 0
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(22.dp).background(if (state == 2) C.brand else C.char800, CircleShape), contentAlignment = Alignment.Center) {
                        if (state == 2) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(11.dp))
                        if (state == 1) CircularProgressIndicator(Modifier.size(12.dp), color = C.brandHi, strokeWidth = 1.5.dp)
                    }
                    T(steps[i], F.round(15f, W.semibold), if (state == 0) C.char600 else C.creme, Modifier.weight(1f), verbatim = true)
                }
            }
        }
    }
}

// MARK: - ready

@Composable
fun PlanReadyStep(ctx: OBContext) {
    val a = AppStore.shared.answers
    val focus = planFocus(a.position)
    val target = LocalDate.now().plusDays(28).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Lang.locale))
    OBShell(ctx, title = trf("%s, your plan is ready", a.firstName), sub = null, cta = "See my plan", onNext = { ctx.finish() }) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T("YOUR FIRST 4 WEEKS · UNTIL", F.round(12f, W.heavy).copy(letterSpacing = 1.3.sp), C.muted)
                T(target, F.system(26f, W.heavy), C.brandHi, verbatim = true)
            }
            Column(Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(18.dp))) {
                PlanRow("Position", a.positionName, verbatimValue = true)
                PlanRow("Level", a.level ?: "Your level")
                PlanRow("Main goal", a.goal ?: "Improve my skills")
                PlanRow("Training", trf("%d days a week · recovery on the rest", a.trainingDaysPerWeek), verbatimValue = true)
            }
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier.fillMaxWidth().background(C.char850, shape).border(1.dp, C.line, shape).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                T("WHAT YOUR PLAN TRAINS FIRST", F.round(12f, W.heavy).copy(letterSpacing = 1.3.sp), C.muted)
                for ((i, s) in focus.withIndex()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        T("#${i + 1}", F.round(14f, W.heavy), C.brandHi, Modifier.width(30.dp), verbatim = true)
                        T(s, F.round(16f, W.bold), C.creme, Modifier.weight(1f))
                        Box(Modifier.width(90.dp).height(8.dp).background(C.char700, CircleShape)) {
                            Box(Modifier.width((90 * listOf(0.9f, 0.7f, 0.5f)[i]).dp).height(8.dp).background(C.brand, CircleShape))
                        }
                    }
                }
                T(
                    trf("Picked for your position (%s). Your daily sessions mix these with ball work everyone needs.", lower(a.positionName)),
                    F.round(13f, W.medium), C.muted, verbatim = true,
                )
            }
        }
    }
}

@Composable
private fun PlanRow(k: String, v: String, verbatimValue: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        T(k, F.round(15f, W.semibold), C.muted)
        Spacer(Modifier.width(12.dp))
        T(v, F.round(15f, W.bold), C.creme, Modifier.weight(1f), align = TextAlign.End, verbatim = verbatimValue)
    }
}

/** The three skills a position's plan leans on most (from LabPlan.focus). */
fun planFocus(position: String): List<String> {
    val nice = mapOf("First touch" to "First Touch", "Ball mastery" to "Ball Mastery", "Core" to "Core Strength", "Runs" to "Speed")
    val count = HashMap<String, Int>()
    val order = ArrayList<String>()
    for (id in LabPlan.focus(LabPlan.group(position))) {
        if (!Library.shared.has(id)) continue
        val s = Library.shared.drill(id).skill
        if (count[s] == null) order.add(s)
        count[s] = (count[s] ?: 0) + 1
    }
    val top = order.sortedByDescending { count[it] ?: 0 }.take(3).map { nice[it] ?: it }
    return if (top.size == 3) top else (top + listOf("Ball Mastery", "First Touch", "Speed")).take(3)
}
