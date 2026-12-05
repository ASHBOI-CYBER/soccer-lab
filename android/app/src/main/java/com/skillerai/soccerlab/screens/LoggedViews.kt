package com.skillerai.soccerlab.screens

// LOGGED (2026-10-28): "In settings AND in a third tab called 'logged' on the first sessions page create a list of
// all logged sessions." Every finished session, newest first, by day; tap one = its drills with the real time each.
// 2026-11-08: free sessions (FreeSession.kt) show their area icon + photos/videos.
// Data = `store.completions` (sessions finished before the player have no per-drill detail: they show the total).
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Completion
import com.skillerai.soccerlab.data.Drill
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.appleToDate
import com.skillerai.soccerlab.data.appleToDateTime
import com.skillerai.soccerlab.data.minText
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.LocalPages
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.ScreenTitle
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.gameCard
import com.skillerai.soccerlab.ui.press
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.max
import kotlin.math.min

private class DayGroup(val day: LocalDate, val list: List<Completion>)

/** The list itself (no scroll view): the LOGGED page and Settings > Logged sessions both use it. */
@Composable
fun LoggedSessions(modifier: Modifier = Modifier) {
    val store = AppStore.shared
    val pages = LocalPages.current
    val days = byDay(store.completions)
    if (days.isEmpty()) {
        Column(modifier.fillMaxWidth().gameCard().padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Verified, null, tint = C.brand, modifier = Modifier.size(40.dp))
            Disp("NOTHING LOGGED YET", size = 24f)
            T("Finish a session and it lands here.", F.round(16f), C.muted)
        }
    } else {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            for (g in days) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    T(dayTitle(g.day), F.round(13f, W.bold).copy(letterSpacing = 1.2.sp), C.muted, verbatim = true)
                    for (c in g.list) {
                        Box(Modifier.press(Haptic.stud) { pages.push { LoggedDetail(c) } }) { LoggedRow(c) }
                    }
                }
            }
        }
    }
}

private fun byDay(all: List<Completion>): List<DayGroup> =
    all.groupBy { it.date.appleToDate() }.entries.sortedByDescending { it.key }
        .map { (d, l) -> DayGroup(d, l.sortedByDescending { it.date }) }

private fun dayTitle(d: LocalDate): String {
    val today = LocalDate.now()
    if (d == today) return tr("TODAY")
    if (d == today.minusDays(1)) return tr("YESTERDAY")
    val skeleton = if (d.year == today.year) "EEEdMMM" else "EEEdMMMyyyy"
    return bestDate(skeleton, d).uppercase(Lang.locale)
}

/** The time it really took ("12:40"), or the rounded minutes for older logs. */
private fun took(c: Completion): String {
    if (c.area != null) return minText(c.minutes.toDouble())   // free sessions: the time they set ("47 min", "1 h 30")
    return c.seconds?.let { clockText(it) } ?: trf("%d min", c.minutes)
}

@Composable
fun LoggedRow(c: Completion) {
    val sub = listOfNotNull(
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Lang.locale).format(c.date.appleToDateTime()),
        c.drills?.takeIf { it.isNotEmpty() }?.let { plural("%d drills", it.size) },
        c.media?.let { trf("%d attached", it.size) },
    ).joinToString(" · ")
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(C.brand), contentAlignment = Alignment.Center) {
            Icon(trainingIcon(TrainingArea.of(c.area)?.icon ?: "checkmark"), null, tint = C.brandInk, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            T(c.name.uppercase(), F.display(19f), C.creme, maxLines = 1)
            T(sub, F.round(14f, W.semibold), C.muted, verbatim = true)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            T(took(c), F.system(18f, W.heavy), C.creme, maxLines = 1, verbatim = true)
            T(trf("+%d XP", c.xp), F.round(13f, W.bold), C.gold, verbatim = true)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(18.dp))
    }
}

/** Short days light blue, long days deep blue (0..1 of the busiest day in view). Swift `TrainingChart.shade`. */
private fun shade(f: Double): Color {
    val t = min(1.0, max(0.0, f)).toFloat()
    val lo = floatArrayOf(0.66f, 0.82f, 1.00f)   // #A8D1FF
    val hi = floatArrayOf(0.04f, 0.25f, 0.64f)   // #0A40A3
    return Color(lo[0] + (hi[0] - lo[0]) * t, lo[1] + (hi[1] - lo[1]) * t, lo[2] + (hi[2] - lo[2]) * t)
}

private class Planned(val drill: Drill, val skill: String, val dose: String, val min: Int)

@Composable
fun LoggedDetail(c: Completion) {
    val store = AppStore.shared
    val pages = LocalPages.current
    var viewing by remember { mutableStateOf<String?>(null) }
    val area = TrainingArea.of(c.area)
    val logged = c.drills ?: emptyList()
    // Sessions logged before drill-by-drill times were kept: the drills of the saved session with that name.
    val planned: List<Planned> = if (logged.isNotEmpty()) emptyList() else store.sessions.firstOrNull { it.name == c.name }?.let { s ->
        s.items.filter { Library.shared.has(it.drill) }.map { it0 ->
            val d = Library.shared.drill(it0.drill)
            val reps = it0.repText?.let { r -> "${it0.sets} × $r" } ?: plural("%d sets", it0.sets)
            Planned(d, d.skill, reps, it0.min)
        }
    } ?: emptyList()

    Page {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle("SESSION", onBack = { pages.pop() })
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                // hero
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val skill0 = logged.firstOrNull()?.let { Library.shared.drill(it.drill).skill } ?: planned.firstOrNull()?.skill
                    Box(Modifier.size(72.dp).clip(CircleShape).background(shade(c.minutes / 60.0)), contentAlignment = Alignment.Center) {
                        Icon(trainingIcon(area?.icon ?: skillIcon(skill0)), null, tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Disp(c.name.uppercase(), size = 30f)
                        T(bestDate("EEEEMMMMdjmm", c.date.appleToDateTime()), F.round(14f, W.semibold), C.muted, verbatim = true)
                    }
                }

                // the numbers
                Row(Modifier.fillMaxWidth()) {
                    Figure(took(c), "TIME", C.creme, Modifier.weight(1f))
                    if (area != null) Figure(area.name, "AREA", C.brand, Modifier.weight(1f))
                    else {
                        val n = max(logged.size, planned.size)
                        Figure("$n", if (n == 1) "DRILL" else "DRILLS", C.creme, Modifier.weight(1f))
                    }
                    Figure("+${c.xp}", "XP", C.gold, Modifier.weight(1f))
                }

                c.parts?.takeIf { it.size > 1 }?.let { parts ->
                    Section("WHAT YOU WORKED ON") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            for (p in parts) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    AreaIcon(TrainingArea(p.area, p.name, p.icon), 44.dp)
                                    T(p.name, F.round(17f, W.bold), C.creme, Modifier.weight(1f))
                                    T(trf("%d min", p.minutes), F.display(20f), C.creme2, verbatim = true)
                                }
                            }
                        }
                    }
                }

                c.media?.takeIf { it.isNotEmpty() }?.let { media ->
                    Section("PHOTOS + VIDEOS") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            media.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    for (n in row) {
                                        Box(Modifier.weight(1f).press(Haptic.stud) { if (SessionMedia.exists(n)) viewing = n }) { MediaTile(n) }
                                    }
                                    if (row.size < 2) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                if (logged.isNotEmpty()) {
                    Section("DRILLS") {
                        logged.forEach { d ->
                            val drill = Library.shared.drill(d.drill)
                            DrillRow2(drill, d.name, d.dose, clockText(d.seconds)) { pages.push { DrillDetail(drill) } }
                        }
                    }
                } else if (planned.isNotEmpty()) {
                    Section("DRILLS") {
                        planned.forEach { p ->
                            DrillRow2(p.drill, p.drill.name, p.dose, trf("%d min", p.min)) { pages.push { DrillDetail(p.drill) } }
                        }
                    }
                } else if (area != null) {
                    Section("WHAT YOU DID") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(C.brand.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                Icon(trainingIcon(area.icon), null, tint = C.brand, modifier = Modifier.size(22.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                T(area.name, F.round(17f, W.bold), C.creme)
                                T(trf("Free session · %s", took(c)), F.round(14f, W.semibold), C.muted, verbatim = true)
                            }
                        }
                    }
                }
            }
        }
    }
    viewing?.let { MediaViewer(name = it, onClose = { viewing = null }) }
}

@Composable
private fun DrillRow2(drill: Drill, title: String, sub: String, right: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().press(Haptic.stud, onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(C.brand.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(trainingIcon(skillIcon(drill.skill)), null, tint = C.brand, modifier = Modifier.size(21.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, F.round(17f, W.bold), C.creme, maxLines = 1)
            T("${tr(drill.skill)} · $sub", F.round(13f, W.semibold), C.muted, maxLines = 1, verbatim = true)
        }
        T(right, F.system(16f, W.heavy), C.creme2, verbatim = true)
        Icon(Icons.Filled.ChevronRight, null, tint = C.muted.copy(alpha = 0.7f), modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T(title, F.round(13f, W.heavy).copy(letterSpacing = 1.6.sp), C.muted)
        content()
    }
}

@Composable
private fun Figure(v: String, k: String, tint: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        T(v, F.system(24f, W.heavy), tint, maxLines = 1)
        T(k, F.round(11f, W.bold).copy(letterSpacing = 1.2.sp), C.muted)
    }
}

/** One SF Symbol per drill skill. */
fun skillIcon(skill: String?): String = when (skill) {
    "Dribbling" -> "figure.soccer"
    "Shooting" -> "target"
    "Ball mastery" -> "soccerball"
    "Passing" -> "arrow.left.arrow.right"
    "Goalkeeping" -> "hand.raised.fill"
    "First touch" -> "soccerball.inverse"
    "Fitness" -> "bolt.heart.fill"
    "Awareness" -> "eye.fill"
    "Defending" -> "shield.fill"
    "Stretching" -> "figure.flexibility"
    "Runs" -> "figure.run"
    "Core" -> "figure.core.training"
    else -> "soccerball"
}

/** Settings > Logged sessions. */
@Composable
fun LoggedPage() {
    val pages = LocalPages.current
    Page {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle("LOGGED SESSIONS", onBack = { pages.pop() })
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                LoggedSessions()
            }
        }
    }
}
