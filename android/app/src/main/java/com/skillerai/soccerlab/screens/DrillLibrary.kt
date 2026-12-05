package com.skillerai.soccerlab.screens

// DRILL LIBRARY (SOCCER LAB, 2026-11-13). Every drill in the app in one place: search, filter by skill, tap a drill
// to open its page. Opens from the Training tab.
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.LocalPages
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.ScreenTitle
import com.skillerai.soccerlab.ui.SearchField
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.press

enum class LabRoute { drills }

@Composable
fun LabDrillLibrary() {
    val pages = LocalPages.current
    val lib = Library.shared
    var query by remember { mutableStateOf("") }
    var skill by remember { mutableStateOf("All") }
    // Skills that have at least one drill, in the library's own order.
    val have = lib.drills.map { it.skill }.toSet()
    val known = lib.categories.filter { have.contains(it) }
    val skills = known + (have - known.toSet()).sorted()
    val pool = if (skill == "All") lib.drills else lib.drills.filter { it.skill == skill }
    val list = lib.search(query, pool)
    val groups = list.groupBy { it.skill }

    Page {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle("Drills", onBack = { pages.pop() })
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    T("Drill library", F.system(28f, W.bold), C.creme)
                    T(trf("%d drills. Tap one to see how to do it.", lib.drills.size), F.round(14f, W.medium), C.muted, verbatim = true)
                }
                SearchField(query, tr("Search drills"), { query = it })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (s in listOf("All") + skills) {
                        val on = s == skill
                        Box(
                            Modifier.height(36.dp).clip(CircleShape).background(if (on) C.brand else C.char800)
                                .then(if (on) Modifier else Modifier.border(1.dp, C.line, CircleShape))
                                .press(Haptic.stud) { skill = s }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) { T(s, F.round(14f, W.semibold), if (on) Color.White else C.creme2, maxLines = 1) }
                    }
                }
                if (list.isEmpty()) {
                    T(
                        if (query.isEmpty()) tr("No drills here yet.") else trf("Nothing found for \"%s\".", query),
                        F.round(15f, W.semibold), C.muted, Modifier.fillMaxWidth().padding(vertical = 30.dp), align = TextAlign.Center, verbatim = true,
                    )
                }
                for (s in skills.filter { groups[it] != null }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            LabKicker(tr(s).uppercase())
                            Box(Modifier.weight(1f))
                            T("${groups[s]?.size ?: 0}", F.round(13f, W.bold), C.muted, verbatim = true)
                        }
                        for (d in groups[s] ?: emptyList()) {
                            LabDrillRow(d, note = "${d.levelName} · ${tr(d.who)} · ${trf("%d min", d.min)}", canTick = false)
                        }
                    }
                }
            }
        }
    }
}
