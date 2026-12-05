package com.skillerai.soccerlab.screens

// STREAK SCREEN (Screens/Streaks.swift). The flame on Home opens it: the current streak and the best one, how long
// until it goes out, today's minutes toward the 10 that count, this week's days lit up, a month calendar and streak
// milestones. The streak rule is AirStreak: 10 minutes of training at least once every 3 days keeps the fire going.
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AirStreak
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.DAYS
import com.skillerai.soccerlab.data.air
import com.skillerai.soccerlab.data.dateKey
import com.skillerai.soccerlab.data.dateOf
import com.skillerai.soccerlab.data.millisToDateTime
import com.skillerai.soccerlab.data.roundedInt
import com.skillerai.soccerlab.data.todayKey
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

private val streakOrange = C.hex(0xFF9F43)
private val streakMilestones = listOf(3, 7, 14, 30, 60, 100, 200, 365)

@Composable
fun StreakSheet(onDismiss: () -> Unit) {
    val store = AppStore.shared
    var month by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    val s = store.air
    fun trained(d: LocalDate) = (store.trained[dateKey(d)] ?: 0.0) >= AirStreak.keep
    val keep = AirStreak.keep.toInt()

    Sheet(onDismiss) {
        StatsSheetPage(plain = true) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Disp("Streak", 32f)
                        T(
                            if (s.alive) "Keep the fire going." else "Start your streak with one drill today.",
                            F.round(15f, W.semibold), C.muted,
                        )
                    }
                    Box(Modifier.size(40.dp).clip(CircleShape).background(C.char800).plainTap(onDismiss), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, tr("Close"), tint = C.creme, modifier = Modifier.size(16.dp))
                    }
                }

                // the big number
                val deadline = run {
                    val d = s.deadline
                    if (!s.alive || d == null) trf("Train %d minutes today to light it.", keep)
                    else if (s.keptToday) trf("Today counts. Safe until %s.", StatsKit.date("EEEE", d.millisToDateTime()))
                    else {
                        val hours = ((d - System.currentTimeMillis()) / 3_600_000L).toInt()
                        if (hours < 24) trf("Goes out in %d hours. Train today!", max(1, hours))
                        else trf("Train before %s to keep it.", StatsKit.date("EEEE", d.millisToDateTime()))
                    }
                }
                val heroShape = RoundedCornerShape(20.dp)
                Row(
                    Modifier.fillMaxWidth().clip(heroShape).background(C.char800)
                        .border(1.dp, if (s.alive) streakOrange.copy(alpha = 0.45f) else C.line, heroShape).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        Modifier.size(76.dp).background(streakOrange.copy(alpha = if (s.alive) 0.16f else 0.05f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.LocalFireDepartment, null,
                            tint = if (s.alive) streakOrange else C.char600, modifier = Modifier.size(44.dp),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = C.creme, fontSize = 44.sp(), fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)) { append("${s.days}") }
                                withStyle(SpanStyle(color = C.muted, fontSize = 18.sp(), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) {
                                    append(if (s.days == 1) tr(" day") else tr(" days"))
                                }
                            },
                        )
                        T(deadline, F.round(14f, W.semibold), if (s.alive) streakOrange else C.muted, verbatim = true)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T("BEST", StatsKit.kern(StatsKit.heavy(11f), 1f), C.muted)
                        T("${max(s.best, s.days)}", StatsKit.digits(StatsKit.heavy(22f)), C.gold, verbatim = true)
                    }
                }

                // today's minutes toward the 10 that count
                val done = min(s.today, AirStreak.keep)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.char800).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        T("Today", F.round(15f, W.bold), C.creme)
                        Spacer(Modifier.weight(1f))
                        T(
                            if (s.keptToday) tr("Done ✓") else trf("%d / %d min", done.roundedInt(), keep),
                            StatsKit.digits(F.round(14f, W.bold)), if (s.keptToday) C.brandHi else C.muted, verbatim = true,
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(C.char700)) {
                        Box(
                            Modifier.fillMaxWidth(min(1f, (done / AirStreak.keep).toFloat())).height(10.dp).clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(C.hex(0xFFD25E), streakOrange))),
                        )
                    }
                }

                // this week, Monday to Sunday
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabKicker(tr("THIS WEEK"))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (d in DAYS) {
                            val date = dateOf(d)
                            val lit = trained(date)
                            val isToday = d == todayKey()
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                T(d.take(1), F.round(12f, W.bold), if (isToday) streakOrange else C.muted, verbatim = true)
                                val shape = RoundedCornerShape(14.dp)
                                Box(
                                    Modifier.fillMaxWidth().height(52.dp)
                                        .background(if (lit) streakOrange.copy(alpha = 0.22f) else C.char800, shape)
                                        .border(if (isToday) 2.dp else 1.dp, if (isToday) streakOrange else C.line, shape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (lit) Icon(Icons.Filled.LocalFireDepartment, null, tint = streakOrange, modifier = Modifier.size(18.dp))
                                    else T(
                                        "${date.dayOfMonth}", F.round(16f, W.bold),
                                        if (date.isAfter(LocalDate.now())) C.char600 else C.creme2, verbatim = true,
                                    )
                                }
                            }
                        }
                    }
                }

                // a month at a glance
                val days = month.lengthOfMonth()
                val lead = month.dayOfWeek.value - 1   // Monday first
                val count = (1..days).count { trained(month.withDayOfMonth(it)) }
                val isThisMonth = month.year == LocalDate.now().year && month.month == LocalDate.now().month
                val cardShape = RoundedCornerShape(18.dp)
                Column(
                    Modifier.fillMaxWidth().clip(cardShape).background(C.char850).border(1.dp, C.line, cardShape).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).plainTap { month = month.minusMonths(1) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Previous month"), tint = C.brandHi)
                        }
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            T(StatsKit.date("MMMMy", month), F.round(16f, W.bold), C.creme, verbatim = true)
                            T(plural("%d days trained", count), F.round(12f, W.semibold), C.muted, verbatim = true)
                        }
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.size(36.dp).alpha(if (isThisMonth) 0.3f else 1f).plainTap { if (!isThisMonth) month = month.plusMonths(1) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Next month"), tint = C.brandHi)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (w in StatsKit.weekInitials()) {
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { T(w, F.round(11f, W.bold), C.muted, verbatim = true) }
                            }
                        }
                        val cells = (0 until lead).map<Int, Int?> { null } + (1..days).map<Int, Int?> { it }
                        for (week in cells.chunked(7)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (n in week) {
                                    if (n == null) Spacer(Modifier.weight(1f).height(34.dp)) else {
                                        val date = month.withDayOfMonth(n)
                                        val lit = trained(date)
                                        val shape = RoundedCornerShape(10.dp)
                                        Box(
                                            Modifier.weight(1f).height(34.dp)
                                                .background(if (lit) streakOrange else C.char800.copy(alpha = 0.6f), shape)
                                                .border(2.dp, if (date == LocalDate.now()) streakOrange else Color.Transparent, shape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            T(
                                                "$n", StatsKit.digits(F.round(13f, W.bold)),
                                                if (lit) Color.White else if (date.isAfter(LocalDate.now())) C.char600 else C.creme2, verbatim = true,
                                            )
                                        }
                                    }
                                }
                                repeat(7 - week.size) { Spacer(Modifier.weight(1f).height(34.dp)) }
                            }
                        }
                    }
                }

                // milestones
                val best = max(s.best, s.days)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabKicker(tr("MILESTONES"))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (rowOf in streakMilestones.chunked(4)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (m in rowOf) {
                                    val got = best >= m
                                    Column(
                                        Modifier.weight(1f).background(if (got) streakOrange.copy(alpha = 0.14f) else C.char800, RoundedCornerShape(14.dp)).padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            if (got) Icons.Filled.LocalFireDepartment else Icons.Filled.Lock, null,
                                            tint = if (got) streakOrange else C.char600, modifier = Modifier.size(18.dp),
                                        )
                                        T("$m", StatsKit.heavy(16f), if (got) C.creme else C.muted, verbatim = true)
                                        T("days", F.round(10f, W.bold), C.muted)
                                    }
                                }
                            }
                        }
                    }
                }
                T(
                    trf("Train at least %d minutes, at least once every %d days, and your streak keeps going. Drills, sessions, runs and free sessions all count.", keep, AirStreak.window),
                    F.round(13f, W.medium), C.muted,
                )
            }
        }
    }
}

private fun Int.sp() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)
