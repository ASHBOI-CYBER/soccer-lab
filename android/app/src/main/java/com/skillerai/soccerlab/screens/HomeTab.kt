package com.skillerai.soccerlab.screens

// HOME tab. The day at a glance: today's session and how far through it you are, your rank and the global leaderboard,
// this week's training days, shortcuts into each part of the app, today's fuel and what Film has asked you to fix.
// It only reads what the other tabs keep (Lab, AppStore); every card opens the tab that owns it.
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.lower
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.DAYS
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.LabPlan
import com.skillerai.soccerlab.data.air
import com.skillerai.soccerlab.data.dateKey
import com.skillerai.soccerlab.data.dateOf
import com.skillerai.soccerlab.data.todayKey
import com.skillerai.soccerlab.ui.FullScreen
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.LabRing
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.PagePadding
import com.skillerai.soccerlab.ui.Pages
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.gameCard
import com.skillerai.soccerlab.ui.labSkillColor
import com.skillerai.soccerlab.ui.press
import java.time.LocalTime
import kotlin.math.max

@Composable
fun HomeTab() {
    val pages = remember { Pages() }
    pages.Host { HomeRoot() }
}

@Composable
private fun HomeRoot() {
    val store = AppStore.shared
    val lab = Lab.shared
    var running by remember { mutableStateOf(false) }
    var streak by remember { mutableStateOf(false) }

    Page {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = PagePadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            HomeHeader(store) { streak = true }
            HomeCoachCard()
            HomeToday(store, lab)
            HomeRankCard()
            GlobalBoardCard()
            HomeWeek(store, lab)
            HomeShortcuts { running = true }
            HomeFuel(lab)
            if (lab.fixList.isNotEmpty()) HomeFixes(lab.fixList.size)
        }
    }
    if (running) FullScreen(onDismiss = { running = false }) { RunView(onClose = { running = false }) }
    if (streak) StreakSheet { streak = false }
    CoachCover()
}

// MARK: header

private fun greeting(): String {
    val h = LocalTime.now().hour
    return if (h < 12) "Good morning" else if (h < 18) "Good afternoon" else "Good evening"
}

@Composable
private fun HomeHeader(store: AppStore, openStreak: () -> Unit) {
    val days = store.air.days
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = C.creme)) { append("SOCCER ") }
                    withStyle(SpanStyle(color = C.brand)) { append("LAB") }
                },
                style = StatsKit.kern(F.system(22f, W.heavy), 1.5f),
                modifier = Modifier.semantics { contentDescription = tr("Soccer Lab") },
            )
            T(trf("%s, %s", tr(greeting()), store.answers.firstName), F.round(15f, W.semibold), C.muted, verbatim = true)
        }
        Row(
            Modifier.height(40.dp).clip(RoundedCornerShape(50)).background(C.char800).border(1.dp, C.line, RoundedCornerShape(50))
                .plainTap(openStreak).padding(horizontal = 12.dp)
                .semantics { contentDescription = trf("%d day streak. Show streak", days) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.LocalFireDepartment, null, tint = if (days > 0) C.hex(0xFF9F43) else C.muted, modifier = Modifier.size(18.dp))
            T("$days", F.round(15f, W.bold), C.creme, verbatim = true)
        }
        Box(
            Modifier.size(40.dp).background(Brush.verticalGradient(listOf(C.brandHi, C.brand)), CircleShape)
                .plainTap { AppNav.tab = AppTab.profile }.semantics { contentDescription = tr("Profile") },
            contentAlignment = Alignment.Center,
        ) { T(store.answers.firstName.take(1).uppercase(), F.round(16f, W.bold), Color.White, verbatim = true) }
    }
}

// MARK: AI coach

@Composable
private fun HomeCoachCard() {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().press(Haptic.stud) { AppNav.coach = true }
            .background(Brush.linearGradient(listOf(C.brand.copy(alpha = 0.22f), C.char800)), shape)
            .border(1.dp, C.brand.copy(alpha = 0.45f), shape).padding(14.dp)
            .semantics { contentDescription = tr("Ask Socco, your AI football buddy") },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CoachBadge(46.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            T("Ask Socco", F.system(17f, W.bold), C.creme)
            T("Socco knows your position, your sessions and your food.", F.round(13f, W.medium), C.muted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted, modifier = Modifier.size(16.dp))
    }
}

// MARK: today's session

@Composable
private fun HomeToday(store: AppStore, lab: Lab) {
    val a = store.answers
    val list = LabPlan.planned(a)
    val done = list.count { lab.isDone(it.id) }
    val minutes = list.sumOf { it.min }
    val finished = list.isNotEmpty() && done == list.size
    // what today is around the player's own match (LabPlan.kind)
    val kind = LabPlan.kind(todayKey(), a)
    val match = kind == LabPlan.DayKind.match
    val light = kind == LabPlan.DayKind.sharpen
    // a recovery day (a rest day, or the day after a match) until they train anyway; the home stretches don't count
    val easy = LabPlan.recovery().map { it.id }.toSet()
    val trainedAnyway = list.any { lab.isDone(it.id) && it.id !in easy }
    val rest = !trainedAnyway && (kind == LabPlan.DayKind.rest || kind == LabPlan.DayKind.afterMatch)
    val afterMatch = rest && kind == LabPlan.DayKind.afterMatch
    val line = when {
        match -> if (finished) tr("Warm-up and cool-down done. Rest up and drink plenty of water.") else tr("Warm up well, eat 3 to 4 hours before kick-off and drink water. Good luck!")
        afterMatch -> tr("You played yesterday. Today: easy stretches at home, water and sleep.")
        rest -> trf("You train %d days a week, so today is for rest: easy stretches at home, water and sleep.", a.trainingDaysPerWeek)
        finished -> if (light) tr("Done. Rest tonight and get ready for tomorrow's match.") else trf("All %d drills done. Recover well and come back tomorrow.", list.size)
        light -> trf("Match tomorrow. %d light drills, about %d minutes. Save your legs.", list.size, minutes)
        else -> trf("%d drills built for your position (%s), about %d minutes.", list.size, lower(a.positionName), minutes)
    }
    val action = if (match) "See match-day plan" else if (rest) "See recovery plan" else if (finished) "See this week's plan" else if (done == 0) "Start training" else "Keep going"
    val badge = if (match) (if (finished) "DONE" else "MATCH") else if (rest) "REST" else if (finished) "DONE" else trf("%d OF %d", done, list.size)
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth()
            .shadow(18.dp, shape, ambientColor = C.brand.copy(alpha = 0.4f), spotColor = C.brand.copy(alpha = 0.4f))
            .clip(shape).background(Brush.linearGradient(listOf(C.brand, C.brandMid, C.brandLip)))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T(if (match) "MATCH DAY" else "TODAY'S SESSION", StatsKit.kern(F.round(12f, W.bold), 1.6f), Color.White.copy(alpha = 0.85f))
            Spacer(Modifier.weight(1f))
            Box(Modifier.height(24.dp).background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(50)).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                T(badge, StatsKit.kern(F.round(11f, W.bold), 1f), Color.White, verbatim = true)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            T(if (match) "Match day" else if (rest) "Recovery day" else LabPlan.dayTitle(a), F.system(22f, W.bold), Color.White)
            T(line, F.round(14f, W.medium), Color.White.copy(alpha = 0.85f), verbatim = true)
        }
        val f = if (list.isEmpty()) 0f else done.toFloat() / list.size
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f))) {
            if (f > 0f) Box(Modifier.fillMaxWidth(max(f, 0.03f)).height(6.dp).clip(CircleShape).background(Color.White))
        }
        Row(
            Modifier.fillMaxWidth().press(Haptic.kick) { AppNav.tab = AppTab.training }.height(46.dp).clip(RoundedCornerShape(50)).background(Color.White),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            T(action, F.round(15f, W.semibold), C.brandLip)
            Spacer(Modifier.size(6.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.brandLip, modifier = Modifier.size(16.dp))
        }
    }
}

// MARK: this week

@Composable
private fun HomeWeek(store: AppStore, lab: Lab) {
    val trained = DAYS.count { (store.trained[dateKey(dateOf(it))] ?: 0.0) >= 1 }
    Column(
        Modifier.fillMaxWidth().plainTap { AppNav.tab = AppTab.training }.gameCard(16.dp)
            .semantics { contentDescription = trf("This week, %d days trained. Opens Training.", trained) },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            T("THIS WEEK", StatsKit.kern(F.round(12f, W.bold), 1.6f), C.muted)
            Spacer(Modifier.weight(1f))
            T(trf("Week %d", lab.week()), F.round(13f, W.semibold), C.muted, verbatim = true)
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            T("$trained", F.system(24f, W.bold), C.creme, verbatim = true)
            T(if (trained == 1) "day trained" else "days trained", F.round(15f, W.semibold), C.muted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in DAYS) {
                val on = (store.trained[dateKey(dateOf(d))] ?: 0.0) >= 1
                val isToday = d == todayKey()
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier.size(22.dp)
                            .then(if (on) Modifier.shadow(6.dp, CircleShape, ambientColor = C.brand, spotColor = C.brand) else Modifier)
                            .background(if (on) C.brand else C.char700, CircleShape)
                            .border(2.dp, if (isToday) C.brandHi else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                    T(d.take(1), F.round(11f, W.bold), if (isToday) C.creme else C.muted, verbatim = true)
                }
            }
        }
    }
}

// MARK: shortcuts

@Composable
private fun HomeShortcuts(run: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeShortcut("Live run", "Track distance and pace", Icons.Filled.DirectionsRun, labSkillColor("Runs"), Modifier.weight(1f), run)
            HomeShortcut("Review a clip", "Find what to work on", Icons.Filled.Videocam, C.brandHi, Modifier.weight(1f)) { AppNav.tab = AppTab.film }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeShortcut("Log food", "Stay on your nutrition target", Icons.Filled.Restaurant, labSkillColor("Stretching"), Modifier.weight(1f)) { AppNav.tab = AppTab.nutrition }
            HomeShortcut("Ask Socco", "Your AI football buddy", Icons.Filled.AutoAwesome, C.hex(0xA78BFA), Modifier.weight(1f)) { AppNav.coach = true }
        }
    }
}

@Composable
private fun HomeShortcut(title: String, sub: String, icon: ImageVector, tint: Color, modifier: Modifier, action: () -> Unit) {
    Column(
        modifier.fillMaxHeight().press(Haptic.stud, action).gameCard(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(40.dp).background(tint.copy(alpha = 0.16f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, F.round(15f, W.semibold), C.creme)
            T(sub, F.round(12f, W.medium), C.muted, maxLines = 1)
        }
    }
}

// MARK: fuel

@Composable
private fun HomeFuel(lab: Lab) {
    val day = lab.fuelToday
    val goal = lab.targets
    val left = max(0, goal.kcal - day.kcal)
    Row(
        Modifier.fillMaxWidth().plainTap { AppNav.tab = AppTab.nutrition }.gameCard(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LabRing(day.kcal.toDouble(), goal.kcal.toDouble(), Modifier.size(54.dp), width = 7.dp) {
            Icon(Icons.Filled.LocalFireDepartment, null, tint = C.brandHi, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            T("TODAY'S NUTRITION", StatsKit.kern(F.round(12f, W.bold), 1.6f), C.muted)
            T(if (left > 0) trf("%d kcal left", left) else tr("Target reached"), F.round(18f, W.bold), C.creme, verbatim = true)
            T(trf("%d of %d glasses of water", day.water, goal.water), F.round(13f, W.medium), C.muted, verbatim = true)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted, modifier = Modifier.size(16.dp))
    }
}

// MARK: fix list

@Composable
private fun HomeFixes(n: Int) {
    Row(
        Modifier.fillMaxWidth().plainTap { AppNav.tab = AppTab.training }.gameCard(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(44.dp).background(C.gold.copy(alpha = 0.16f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Build, null, tint = C.gold, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            T("FROM YOUR FILM", StatsKit.kern(F.round(12f, W.bold), 1.6f), C.muted)
            T(plural("%d drills on your Fix List", n), F.round(17f, W.bold), C.creme, verbatim = true)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted, modifier = Modifier.size(16.dp))
    }
}
