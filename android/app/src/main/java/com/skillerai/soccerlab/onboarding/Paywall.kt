package com.skillerai.soccerlab.onboarding

// The paywall (Onboarding/Paywall.swift). RevenueCat decides which one: design a paywall for the current offering in the
// RevenueCat dashboard and it shows that one (no app update needed); no dashboard paywall -> our own SoccerMaxPaywall.
// Either way, buying flips `Purchases.hasAccess` -> `done`. Google Play wording (no App Store codes on Android).
// The iOS reel (Blender videos), the features sheet and the hand-drawn feature icons are not shown by the live paywall
// and are not ported.
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.ui.revenuecatui.Paywall
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.Analytics
import com.skillerai.soccerlab.core.Legal
import com.skillerai.soccerlab.core.PayID
import com.skillerai.soccerlab.core.Purchases
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.Answers
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Backup
import com.skillerai.soccerlab.data.LabPlan
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.CodeEntry
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.Dock
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.SignInButtons
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.gameCard
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

private fun Context.findActivity(): ComponentActivity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is ComponentActivity) return c; c = c.baseContext }
    return null
}

/** Does this offering have a paywall designed in the RevenueCat dashboard? (Called by reflection: the SDK marks the fields as preview API.) */
private fun hasDashboardPaywall(o: Offering): Boolean = runCatching {
    o.javaClass.methods.any { it.name.startsWith("getPaywall") && it.parameterCount == 0 && it.invoke(o) != null }
}.getOrDefault(false)

/**
 * The paywall everywhere (onboarding + PaywallGate). Buying flips `Purchases.hasAccess` -> `done` runs once.
 */
@Composable
fun PaywallView(done: () -> Unit) {
    val scope = rememberCoroutineScope()
    var finished by remember { mutableStateOf(false) }
    fun finish() {
        if (finished) return
        finished = true
        scope.launch { Purchases.refresh() }
        done()
    }
    LaunchedEffect(Unit) { if (Purchases.offering == null) Purchases.load() }
    val o = Purchases.offering
    if (o != null && hasDashboardPaywall(o)) {
        LaunchedEffect(o) { Analytics.capture("paywall_viewed", mapOf("paywall" to "revenuecat", "offering" to o.identifier)) }
        LaunchedEffect(Purchases.hasAccess) { if (Purchases.hasAccess) finish() }
        Paywall(PaywallOptions.Builder {}.setOffering(o).build())
    } else {
        SoccerMaxPaywall { finish() }
    }
}

/** Our own paywall: used when the RevenueCat offering has no dashboard paywall. */
@Composable
fun SoccerMaxPaywall(done: () -> Unit) {
    val store = AppStore.shared
    val a = store.answers
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pick by remember { mutableStateOf(PayID.yearly) }
    /** HAVE A CODE?: a creator's 6 digits. */
    var joining by remember { mutableStateOf(false) }
    /** `done` runs once: buying here or on another page (which flips hasAccess) both land on it. */
    var finished by remember { mutableStateOf(false) }
    fun finish() {
        if (finished) return
        finished = true
        done()
    }
    val trial = pick == PayID.yearly && Purchases.trialOffered

    LaunchedEffect(Unit) {
        Analytics.capture("paywall_viewed")
        if (Account.pendingCode != null) joining = true
        launch { delay(300); Haptics.play(Haptic.land) }
        Purchases.load()
    }
    LaunchedEffect(Purchases.hasAccess) { if (Purchases.hasAccess) finish() }

    Column(Modifier.fillMaxSize()) {
        // v2 (SOCCER LAB, 2026-11-14): black and blue like the rest of the app, and only what the app really has
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Headline(a)
            Outcomes(a)
            Growth(a)
            Rating()
            Plans(pick) { pick = it }
            if (trial) TrialSteps(Purchases.price(PayID.yearly), Purchases.trialDays)
            Trust()
        }
        Dock {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                GameButton(if (Purchases.busy) tr("One sec…") else cta(pick, trial), large = true, enabled = !Purchases.busy, feel = Haptic.kick) {
                    val act = context.findActivity() ?: return@GameButton
                    scope.launch { if (Purchases.buy(act, pick)) finish() }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("Privacy Policy", F.round(14f, W.semibold), C.creme2, Modifier.press(Haptic.release) { Legal.openPrivacy(context) }, maxLines = 1)
                    T("·", F.round(14f, W.semibold), C.muted, verbatim = true)
                    T("Terms of Service", F.round(14f, W.semibold), C.creme2, Modifier.press(Haptic.release) { Legal.openTerms(context) }, maxLines = 1)
                    T("·", F.round(14f, W.semibold), C.muted, verbatim = true)
                    T("Restore", F.round(14f, W.semibold), C.creme2, Modifier.press(Haptic.release) {
                        scope.launch { Purchases.restore(); if (Purchases.hasAccess) finish() }
                    }, maxLines = 1)
                }
                // a creator's 6 digits, as a button you can see (2026-11-18)
                val name = Account.creatorName
                val pending = Account.pendingCode
                if (name != null) CodeChip(Icons.Filled.CheckCircle, trf("Supporting %s", name), true) { joining = true }
                else if (pending != null) CodeChip(Icons.Filled.ConfirmationNumber, trf("Use code %s", pending), true) { joining = true }
                else CodeChip(Icons.Filled.ConfirmationNumber, tr("Creator code"), false) { joining = true }
                T(fine(pick, trial), F.round(12f), C.muted, Modifier.fillMaxWidth(), align = TextAlign.Center)
            }
        }
    }

    Purchases.error?.let { msg ->
        AlertDialog(
            onDismissRequest = { Purchases.error = null },
            title = { Text(tr("Purchase")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { Purchases.error = null }) { Text(tr("OK")) } },
            containerColor = C.char800, titleContentColor = C.creme, textContentColor = C.creme2,
        )
    }
    if (joining) JoinCodeSheet(onDismiss = { joining = false }, done = { finish() })
}

// MARK: - pieces
// v3 (2026-11-17): personal headline, outcomes for their position, a 5-week progress picture, savings, trust row.

@Composable
private fun Headline(a: Answers) {
    val name = a.firstName.trim()
    val eyebrow = (listOf(a.positionName) + (a.level?.let { listOf(tr(it)) } ?: emptyList())).joinToString(" · ").uppercase()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Bolt, null, tint = C.brandHi, modifier = Modifier.size(14.dp))
            T(eyebrow, F.round(13f, W.heavy).copy(letterSpacing = 2.sp), C.brandHi, maxLines = 1, verbatim = true)
        }
        Text(
            buildAnnotatedString {
                if (name.isEmpty() || name == "Player") {
                    withStyle(SpanStyle(color = C.creme)) { append(tr("Let's build your game.")) }
                } else {
                    withStyle(SpanStyle(color = C.brand)) { append("$name, ") }
                    withStyle(SpanStyle(color = C.creme)) { append(tr("let's build your game.")) }
                }
            },
            style = F.system(27f, W.heavy), textAlign = TextAlign.Center,
        )
        T("Every skill you want can be trained.", F.round(15f, W.medium), C.muted, align = TextAlign.Center)
    }
}

/** Four outcomes, worded for their position. */
@Composable
private fun Outcomes(a: Answers) {
    val role = when (LabPlan.group(a.position)) {
        "Goalkeeper" -> "keeper"
        "Defender" -> "defender"
        "Midfielder" -> "midfielder"
        else -> if (a.position == "LW" || a.position == "RW") "winger" else "attacker"
    }
    val rows: List<Triple<ImageVector, Color, String>> = listOf(
        Triple(Icons.Filled.LocalFireDepartment, C.hex(0xFF9F43), tr("Walk into every match ready")),
        Triple(Icons.Filled.Shield, C.brandHi, trf("Become the %s your team relies on", tr(role))),
        Triple(Icons.Filled.Bolt, C.hex(0xF5C542), tr("Turn practice into more game time")),
        Triple(Icons.Filled.EmojiEvents, C.gold, tr("Stand out every time you play")),
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((icon, tint, text) in rows) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
                T(text, F.round(16f, W.semibold), C.creme, Modifier.weight(1f), verbatim = true)
            }
        }
    }
}

/** A picture of training steadily with a plan vs on your own. An illustration, and it says so. */
@Composable
private fun Growth(a: Answers) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().background(C.char800, shape).border(1.dp, C.line, shape).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = C.muted)) { append(tr("YOUR PATH · ")) }
                withStyle(SpanStyle(color = C.brandHi)) { append(tr("NEXT 5 WEEKS")) }
            },
            style = F.round(12f, W.heavy).copy(letterSpacing = 2.sp),
        )
        Canvas(Modifier.fillMaxWidth().height(62.dp)) {
            val with = Path()
            val without = Path()
            for (i in 0..40) {
                val x = i / 40f
                val up = 0.88f - 0.72f * (x + 0.06f * sin(x * 9f) * x)
                val flat = 0.88f - 0.22f * x
                if (i == 0) { with.moveTo(x * size.width, up * size.height); without.moveTo(x * size.width, flat * size.height) }
                else { with.lineTo(x * size.width, up * size.height); without.lineTo(x * size.width, flat * size.height) }
            }
            drawPath(without, C.muted.copy(alpha = 0.7f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))))
            drawPath(with, C.brand, style = Stroke(3.5f.dp.toPx(), cap = StrokeCap.Round))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend("With Soccer Lab", C.creme2)
            Legend("Training alone", C.muted)
            Spacer(Modifier.weight(1f))
            T(trf("%d days/week", a.trainingDaysPerWeek), F.round(12f, W.semibold), C.muted, maxLines = 1, verbatim = true)
        }
        T("An illustration of steady training with a plan, not a promise.", F.round(10f, W.medium), C.char600)
    }
}

@Composable
private fun Legend(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        T(text, F.round(12f, W.semibold), color, maxLines = 1)
    }
}

@Composable
private fun Rating() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(5) { Icon(Icons.Filled.Star, null, tint = C.hex(0xF5B83D), modifier = Modifier.size(17.dp)) }
        }
        T("Built for players who want more", F.round(15f, W.semibold), C.creme2, maxLines = 1)
    }
}

@Composable
private fun Trust() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
        for (t in listOf("Cancel anytime", "No hidden fees", "Instant access")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Check, null, tint = C.creme2, modifier = Modifier.size(12.dp))
                T(t, F.round(12f, W.semibold), C.creme2, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Plans(pick: String, onPick: (String) -> Unit) {
    val badge = if (Purchases.trialOffered) trf("%d DAYS FREE", Purchases.trialDays) else Purchases.yearlySavesPercent?.let { trf("%d%% OFF", it) }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayTile(
            on = pick == PayID.yearly, badge = badge, name = "Yearly",
            perDay = Purchases.perDayValue(PayID.yearly), line = trf("%s/year", Purchases.price(PayID.yearly)),
            billed = Purchases.perWeek(PayID.yearly), was = "vs ${Purchases.weeklyForAYear}/yr", modifier = Modifier.weight(1f),
        ) { onPick(PayID.yearly) }
        DayTile(
            on = pick == PayID.weekly, badge = null, name = "Weekly",
            perDay = Purchases.perDayValue(PayID.weekly), line = trf("%s/week", Purchases.price(PayID.weekly)),
            billed = null, was = null, modifier = Modifier.weight(1f),
        ) { onPick(PayID.weekly) }
        // no LIFETIME tile (2026-11-14): yearly and weekly only. Lifetime code passes still work elsewhere.
    }
}

/** A plan box, per day first (2026-11-17): name and tick, the per-day price big, the per-week line, and for yearly the billed price. */
@Composable
private fun DayTile(
    on: Boolean, badge: String?, name: String, perDay: String, line: String, billed: String?, was: String?,
    modifier: Modifier = Modifier, pick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(modifier.press(Haptic.pop, pick)) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 140.dp)
                .then(if (on) Modifier.shadow(14.dp, shape, ambientColor = C.brand.copy(alpha = 0.45f), spotColor = C.brand.copy(alpha = 0.45f)) else Modifier)
                .clip(shape)
                .background(if (on) Brush.verticalGradient(listOf(C.brand.copy(alpha = 0.22f), C.char800)) else Brush.verticalGradient(listOf(C.char800, C.char800)))
                .border(if (on) 2.5.dp else 1.dp, if (on) C.brand else C.line, shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(name, F.system(20f, W.heavy), C.creme, Modifier.weight(1f), maxLines = 1)
                Icon(if (on) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null, tint = if (on) C.brand else C.muted, modifier = Modifier.size(24.dp))
            }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = if (on) C.brandHi else C.creme)) { append(perDay) }
                    withStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.muted)) { append(" /day") }
                },
                maxLines = 1,
            )
            T(line, F.round(22f, W.heavy), C.creme, maxLines = 1, verbatim = true)
            if (billed != null) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.muted)) { append(billed) }
                        withStyle(SpanStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = C.muted)) { append(if (was != null) "  $was" else "") }
                    },
                    maxLines = 1,
                )
            }
        }
        if (badge != null) {
            Box(Modifier.align(Alignment.TopEnd).offset(x = (-16).dp, y = (-14).dp).background(C.brand, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp)) {
                T(badge, F.round(14f, W.heavy), Color.White, maxLines = 1, verbatim = true)
            }
        }
    }
}

/** The trial, as three stops on a line: today, day 7, anytime. */
@Composable
private fun TrialSteps(price: String, days: Int) {
    val steps = listOf(
        Triple(tr("Today"), tr("Full access, free"), C.brand),
        Triple(trf("Day %d", days), trf("First %s", price), C.gold),
        Triple(tr("Anytime"), tr("Cancel anytime"), C.creme2),
    )
    Box(Modifier.fillMaxWidth().gameCard(padding = 14.dp, radius = 18.dp)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 50.dp).padding(top = 7.dp).height(3.dp).background(C.char600))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            for ((title, sub, tint) in steps) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(16.dp).background(tint, CircleShape).border(1.dp, C.line, CircleShape))
                    T(title, F.display(15f), C.creme, verbatim = true, align = TextAlign.Center)
                    T(sub, F.round(12f, W.semibold), C.muted, verbatim = true, align = TextAlign.Center)
                }
            }
        }
    }
}

/** A code option under the plans: a small button with an icon ("Creator code"). */
@Composable
private fun CodeChip(icon: ImageVector, text: String, on: Boolean, tap: () -> Unit) {
    Row(
        Modifier.press(Haptic.release, tap).fillMaxWidth().heightIn(min = 44.dp)
            .background(if (on) C.brand.copy(alpha = 0.16f) else C.char800, CircleShape)
            .border(1.dp, if (on) C.brand.copy(alpha = 0.6f) else C.line, CircleShape)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (on) C.brandHi else C.creme2, modifier = Modifier.size(14.dp))
        T(text, F.round(14f, W.bold), if (on) C.brandHi else C.creme2, maxLines = 1, verbatim = true)
    }
}

private fun cta(pick: String, trial: Boolean): String {
    if (!trial && (pick == PayID.yearly || pick == PayID.weekly)) return tr("Start my plan")
    return when (pick) {
        PayID.yearly -> if (trial) (if (Purchases.trialDays == 7) tr("Start my free week") else tr("Start my free trial")) else tr("Continue with yearly")
        PayID.weekly -> tr("Continue with weekly")
        PayID.monthly -> tr("Continue with monthly")
        else -> tr("Buy lifetime")
    }
}

/** The price line Google Play wants right by the button. */
private fun fine(pick: String, trial: Boolean): String = when (pick) {
    PayID.yearly -> if (trial) trf("%d days free, then %s/year. Renews yearly. Cancel anytime.", Purchases.trialDays, Purchases.price(PayID.yearly))
    else trf("Just %s per year (%s/mo) · Auto-renews · Cancel anytime.", Purchases.price(PayID.yearly), Purchases.yearlyMonthly)
    PayID.weekly -> trf("Just %s per week · Auto-renews · Cancel anytime.", Purchases.price(PayID.weekly))
    PayID.monthly -> trf("%s/month. Renews monthly. Cancel anytime.", Purchases.price(PayID.monthly))
    else -> trf("%s once. No subscription.", Purchases.price(PayID.lifetime))
}

// MARK: - HAVE A CODE?

/**
 * HAVE A CODE? from the paywall: a creator's 6 digits (the only code while teams are off). Their name shows once the
 * code is known; then the account is tied to them (it unlocks nothing, the price stays the same).
 */
@Composable
fun JoinCodeSheet(onDismiss: () -> Unit, done: () -> Unit = {}) {
    var code by remember { mutableStateOf(Account.pendingCode ?: "") }
    var preview by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(code, Account.signedIn) {
        preview = null
        if (code.length == 6 && Account.signedIn) preview = Account.creatorPreview(code)
    }

    Sheet(onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Disp("CREATOR CODE", 30f, modifier = Modifier.padding(top = 10.dp))
            T("Got a 6-digit code from a creator? Enter it and they get credit when you subscribe. Your price stays the same.",
                F.round(14f, W.semibold), C.muted, align = TextAlign.Center)
            CodeEntry(code, { code = Account.clean(it); note = null }, keypad = preview == null)
            if (!Account.signedIn) {
                SignInButtons(afterSignIn = {
                    Backup.pull()
                    Account.refresh(Backup.profile())
                })
            }
            preview?.let { name ->
                Row(Modifier.fillMaxWidth().gameCard(padding = 10.dp, radius = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).background(C.brand, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Star, null, tint = C.brandInk, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(trf("%s'S CODE", name.uppercase()), F.round(16f, W.bold), C.creme, maxLines = 1, verbatim = true)
                        T("You're supporting this creator", F.round(13f, W.semibold), C.muted)
                    }
                }
            }
            (note ?: Account.error)?.let { T(it, F.round(14f, W.semibold), C.gold, align = TextAlign.Center, verbatim = true) }
            Spacer(Modifier.height(16.dp))
            GameButton(if (busy) "ONE SEC…" else "USE CODE", large = true, enabled = code.length == 6 && !busy && Account.signedIn, feel = Haptic.kick) {
                busy = true
                note = null
                scope.launch {
                    if (preview == null) {
                        busy = false
                        note = tr("That isn't a creator code. Check the 6 digits and try again.")
                        return@launch
                    }
                    // a creator's code: the account is tied to them, then back to the plans (it unlocks nothing)
                    val ok = Account.claimCreator(code)
                    busy = false
                    if (ok) { Haptics.play(Haptic.goal); onDismiss() }
                }
            }
        }
    }
}
