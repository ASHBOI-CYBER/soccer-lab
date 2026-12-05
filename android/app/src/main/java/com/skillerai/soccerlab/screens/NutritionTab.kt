package com.skillerai.soccerlab.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.plural
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.DAYS
import com.skillerai.soccerlab.data.FoodItem
import com.skillerai.soccerlab.data.Foods
import com.skillerai.soccerlab.data.FuelBody
import com.skillerai.soccerlab.data.FuelDay
import com.skillerai.soccerlab.data.FuelTargets
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.LabPlan
import com.skillerai.soccerlab.data.dateKey
import com.skillerai.soccerlab.data.dateOf
import com.skillerai.soccerlab.data.roundedInt
import com.skillerai.soccerlab.data.todayKey
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LabBar
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.LabPanel
import com.skillerai.soccerlab.ui.LabRing
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.Pages
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.TabHeader
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.labIcon
import com.skillerai.soccerlab.ui.labSkillColor
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// NUTRITION tab (SOCCER LAB, 2026-11-12). A fuel log: daily targets from the player's own numbers
// (FuelTargets in data/LabData.kt), quick-add from ~270 common foods (search, recent first), your own entries, water,
// and (2026-11-15) an AI photo scan of a meal (FoodScan.kt). The log stays on the phone. It is about eating
// enough to train and recover: there is no weight-loss mode.

private fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null) { onClick() }
}

/** "Monday" in the app's language, from the plan's day key ("Mon"). */
private fun weekdayName(day: String): String {
    val i = DAYS.indexOf(day)
    if (i < 0) return day
    val name = DayOfWeek.of(i + 1).getDisplayName(TextStyle.FULL_STANDALONE, Lang.locale)
    return name.replaceFirstChar { it.titlecase(Lang.locale) }
}

private fun fuelIcon(sf: String): ImageVector = when (sf) {
    "bolt.fill" -> Icons.Filled.Bolt
    "sunrise.fill" -> Icons.Filled.WbTwilight
    "timer" -> Icons.Filled.Timer
    "arrow.triangle.2.circlepath" -> Icons.Filled.Autorenew
    "clock.fill" -> Icons.Filled.Schedule
    "leaf.fill" -> Icons.Filled.Eco
    "fork.knife" -> Icons.Filled.Restaurant
    "moon.fill" -> Icons.Filled.DarkMode
    "bed.double.fill" -> Icons.Filled.Bed
    "dumbbell.fill" -> Icons.Filled.FitnessCenter
    "pause.circle.fill" -> Icons.Filled.PauseCircle
    "moon.stars.fill" -> Icons.Filled.NightsStay
    "drop.fill" -> Icons.Filled.WaterDrop
    "calendar" -> Icons.Filled.CalendarMonth
    "figure.soccer", "soccerball" -> Icons.Filled.SportsSoccer
    "checkmark.seal.fill" -> Icons.Filled.Verified
    else -> labIcon(sf)
}

/** A text box in the app's style (Swift: TextField + padding(12) + char950 rounded background). */
@Composable
private fun InputBox(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.fillMaxWidth().background(C.char950, shape).border(1.dp, C.line, shape).padding(12.dp)) {
        if (value.isEmpty()) T(hint, F.round(16f, W.semibold), C.muted)
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = F.round(16f, W.semibold).copy(color = C.creme), cursorBrush = SolidColor(C.brand),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard), modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A small charcoal capsule button (Swift: .game(.charcoal, height:, font:)). */
@Composable
private fun SmallGame(text: String, icon: ImageVector?, height: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(height.dp).clip(RoundedCornerShape(50)).background(C.char700).border(1.dp, C.line, RoundedCornerShape(50))
            .press(Haptic.release, onClick).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = C.creme, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        T(text, F.system(15f, W.semibold), C.creme, maxLines = 1)
    }
}

@Composable
fun NutritionTab() {
    val pages = remember { Pages() }
    pages.Host { NutritionRoot() }
}

@Composable
private fun NutritionRoot() {
    val store = AppStore.shared
    val lab = Lab.shared
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    var adding by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var editingBody by remember { mutableStateOf(false) }
    /** The day being looked at ("Mon"..."Sun" of this week); today when the tab opens. */
    var day by remember { mutableStateOf(todayKey()) }
    /** The meal-plan moment opened under the cards (null = closed). */
    var openPlans by remember { mutableStateOf<String?>(null) }
    var plansY by remember { mutableStateOf(0f) }

    val key = dateKey(dateOf(day))
    val isToday = day == todayKey()
    val d = lab.fuel[key] ?: FuelDay()
    val goal = lab.targets

    Page {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TabHeader("Nutrition") {
                        Row(
                            Modifier.height(40.dp).clip(RoundedCornerShape(50)).background(C.brand.copy(alpha = 0.14f))
                                .border(1.dp, C.brand.copy(alpha = 0.5f), RoundedCornerShape(50)).tap { editingBody = true }.padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Tune, null, tint = C.brandHi, modifier = Modifier.size(16.dp))
                            T(if (lab.body.isSet) "Edit goals" else "Set goals", F.round(14f, W.bold), C.brandHi, maxLines = 1)
                        }
                    }
                    T("Eat enough to train hard and recover well.", F.round(14f, W.medium), C.muted, Modifier.padding(horizontal = 4.dp))
                }
                WeekPills(day, { day = it }, lab)
                // the player's own match (Training tab, Answers.matchDay): what to eat around it
                val k = LabPlan.kind(day, store.answers)
                if (k == LabPlan.DayKind.match || k == LabPlan.DayKind.sharpen) {
                    MatchFuel(matchDay = k == LabPlan.DayKind.match) { c ->
                        openPlans = c
                        scope.launch { scroll.animateScrollTo(plansY.toInt()) }
                    }
                }
                if (!lab.body.isSet) Personalise { editingBody = true }
                Calories(d, goal)
                Macros(d, goal)
                Meals(d, day, isToday, lab, onScan = { scanning = true }, onPlans = { openPlans = MealPlan.categories[0] })
                Box(Modifier.onGloballyPositioned { plansY = it.positionInParent().y }) {
                    MealPlans(openPlans, { openPlans = it }, isToday, lab)
                }
                Water(d, goal, isToday, lab)
                NutritionPlanCard()
                T(
                    "A general guide for active players, not medical advice. If you have a health condition, follow your doctor.",
                    F.round(12f, W.medium), C.muted,
                )
            }
            // the add-food button floats bottom right (2026-11-17, simple layout)
            if (isToday) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 96.dp).size(62.dp)
                        .shadow(14.dp, CircleShape, ambientColor = C.brand, spotColor = C.brand)
                        .clip(CircleShape).background(Brush.verticalGradient(listOf(C.brandHi, C.brand)))
                        .press(Haptic.pop) { adding = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Add, tr("Add food"), tint = Color.White, modifier = Modifier.size(30.dp)) }
            }
        }
    }
    if (adding) Sheet(onDismiss = { adding = false }) { FoodSheet(onDismiss = { adding = false }) }
    if (scanning) Sheet(onDismiss = { scanning = false }) { FoodScanSheet(onDismiss = { scanning = false }) }
    if (editingBody) Sheet(onDismiss = { editingBody = false }) { FuelBodySheet(onDismiss = { editingBody = false }) }
}

/**
 * Match day (and the day before): what to eat around the player's own match, plain and practical, with links to
 * the Pre-match and Recovery meal plans below (2026-12-03).
 */
@Composable
private fun MatchFuel(matchDay: Boolean, open: (String) -> Unit) {
    val before: List<Pair<String, String>> = if (matchDay) listOf(
        "fork.knife" to "3 to 4 hours before: a big carb meal with some lean protein, like pasta, rice or potatoes with chicken or fish",
        "timer" to "1 hour before: a small carb snack, like a banana",
        "drop.fill" to "Water through the day, then small sips in the last hour",
    ) else listOf(
        "fork.knife" to "Dinner tonight: plenty of carbs, like pasta, rice or potatoes, with some protein",
        "drop.fill" to "Drink water all day, 6 to 8 glasses",
        "checkmark.seal.fill" to "Eat foods you know. Nothing new before a match",
        "bed.double.fill" to "Get to bed early",
    )
    val after: List<Pair<String, String>> = listOf(
        "clock.fill" to "Within 30 to 60 minutes: protein and carbs, like chocolate milk and a banana",
        "fork.knife" to "Then a proper meal, like chicken and rice with vegetables",
        "drop.fill" to "Keep drinking water for the next few hours",
    )
    val tint = MealPlan.tint("Pre-match")
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(C.gold.copy(alpha = 0.12f), C.char800), Offset.Zero, Offset(900f, 900f)), shape)
            .border(1.dp, C.gold.copy(alpha = 0.4f), shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(C.gold.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.SportsSoccer, null, tint = C.gold, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T(if (matchDay) "Match day fuel" else "Match tomorrow", F.system(20f, W.bold), C.creme)
                T(
                    if (matchDay) "What to eat before and after your match." else "Fill up today so your legs are ready.",
                    F.round(13f, W.medium), C.muted,
                )
            }
        }
        FuelList(if (matchDay) "BEFORE THE MATCH" else "TODAY", before, tint)
        if (matchDay) FuelList("AFTER THE MATCH", after, MealPlan.tint("Recovery"))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallGame("Pre-match meals", Icons.Filled.Bolt, 44) { open("Pre-match") }
            if (matchDay) SmallGame("Recovery meals", Icons.Filled.Autorenew, 44) { open("Recovery") }
        }
    }
}

@Composable
private fun FuelList(title: String, rows: List<Pair<String, String>>, tint: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr(title), color = C.muted, style = F.round(12f, W.bold).copy(letterSpacing = 1.2.sp))
        for (r in rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.width(22.dp), contentAlignment = Alignment.TopCenter) {
                    Icon(fuelIcon(r.first), null, tint = tint, modifier = Modifier.size(16.dp))
                }
                T(r.second, F.round(14f, W.semibold), C.creme2)
            }
        }
    }
}

/** Players from before onboarding asked for height and weight (2026-11-17) still see the general 2,400 kcal. */
@Composable
private fun Personalise(onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().background(C.gold.copy(alpha = 0.10f), shape).border(1.dp, C.gold.copy(alpha = 0.4f), shape).clip(shape)
            .tap(onClick).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.HowToReg, null, tint = C.gold, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T("Make these targets yours", F.round(16f, W.bold), C.creme)
            T("Add your age, height, weight and goal. Right now you see a general day for an active player.", F.round(13f, W.semibold), C.muted)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(18.dp))
    }
}

// MARK: week

@Composable
private fun WeekPills(day: String, onPick: (String) -> Unit, lab: Lab) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (dd in DAYS) {
            val whenDate: LocalDate = dateOf(dd)
            val picked = dd == day
            val today = dd == todayKey()
            val logged = lab.fuel[dateKey(whenDate)]?.entries?.isNotEmpty() == true
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.weight(1f)
                    .then(if (picked) Modifier.shadow(12.dp, shape, ambientColor = C.brand.copy(alpha = 0.65f), spotColor = C.brand.copy(alpha = 0.65f)) else Modifier)
                    .clip(shape)
                    .background(if (picked) Brush.verticalGradient(listOf(C.brandHi, C.brand)) else SolidColor(C.char800))
                    .then(if (picked) Modifier else Modifier.border(1.dp, C.line, shape))
                    .tap { onPick(dd); Haptics.play(Haptic.stud) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                T(dd.take(1), F.round(12f, W.bold), if (picked) Color.White else C.muted, verbatim = true)
                T(
                    "${whenDate.dayOfMonth}", F.round(18f, W.bold),
                    if (picked) Color.White else if (whenDate.isAfter(LocalDate.now())) C.muted else C.creme, verbatim = true,
                )
                Box(
                    Modifier.size(5.dp).background(
                        if (logged) (if (picked) Color.White else C.brand) else (if (today) C.brandHi.copy(alpha = 0.6f) else Color.Transparent),
                        CircleShape,
                    ),
                )
            }
        }
    }
}

// MARK: calories

@Composable
private fun Calories(d: FuelDay, goal: FuelTargets) {
    val left = goal.kcal - d.kcal
    val pct = if (goal.kcal > 0) (d.kcal.toDouble() / goal.kcal.toDouble() * 100).roundedInt() else 0
    LabPanel(padding = 18.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T("${abs(left)}", F.system(40f, W.bold), C.creme, maxLines = 1, verbatim = true)
                T(if (left >= 0) "Calories left" else "Calories over", F.round(16f, W.semibold), C.creme2)
                Spacer(Modifier.height(0.dp))
                LabBar(d.kcal.toDouble(), goal.kcal.toDouble(), Modifier.padding(top = 6.dp))
                Row(Modifier.fillMaxWidth()) {
                    T(trf("%d eaten", d.kcal), F.round(13f, W.semibold), C.muted, verbatim = true)
                    Spacer(Modifier.weight(1f))
                    T(trf("%d kcal goal", goal.kcal), F.round(13f, W.semibold), C.muted, verbatim = true)
                }
            }
            LabRing(d.kcal.toDouble(), goal.kcal.toDouble(), Modifier.size(92.dp), width = 11.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(Icons.Filled.LocalFireDepartment, null, tint = C.brandHi, modifier = Modifier.size(22.dp))
                    T("$pct%", F.round(14f, W.bold), C.creme, verbatim = true)
                }
            }
        }
    }
}

// MARK: macros

@Composable
private fun Macros(d: FuelDay, goal: FuelTargets) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Macro("Protein", d.protein, goal.protein, Icons.Filled.FitnessCenter, labSkillColor("Stretching"), Modifier.weight(1f))
        Macro("Carbs", d.carbs, goal.carbs, Icons.Filled.Bolt, C.gold, Modifier.weight(1f))
        Macro("Fat", d.fat, goal.fat, Icons.Filled.WaterDrop, labSkillColor("Defending"), Modifier.weight(1f))
    }
}

@Composable
private fun Macro(name: String, value: Double, goal: Int, icon: ImageVector, tint: Color, modifier: Modifier) {
    val v = value.roundedInt()
    val left = max(0, goal - v)
    val label = tr(name)
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.10f), C.char800)), shape).border(1.dp, C.line, shape)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        T("${left}g", F.system(20f, W.bold), C.creme, verbatim = true)
        T(trf("%s left", label), F.round(12f, W.semibold), C.muted, verbatim = true)
        LabRing(value, goal.toDouble(), Modifier.size(56.dp), color = tint, width = 6.dp) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        }
        T("$v / ${goal}g", F.round(12f, W.semibold), C.muted, verbatim = true)
    }
}

// MARK: water

/** Hydration: one row, in ml (a glass = 250 ml), +250 ml to add. Long-press to remove one. */
@Composable
private fun Water(d: FuelDay, goal: FuelTargets, isToday: Boolean, lab: Lab) {
    val ml = d.water * 250
    val target = max(1, goal.water * 250)
    val pct = min(100, (ml.toDouble() / target.toDouble() * 100).toInt())
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Box {
        Row(
            Modifier.fillMaxWidth().background(C.char800, shape).border(1.dp, C.line, shape).clip(shape)
                .pointerInput(isToday, d.water) { detectTapGestures(onLongPress = { if (isToday && d.water > 0) menu = true }) }
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).background(C.brand.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.WaterDrop, null, tint = C.brandHi, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    T("Hydration", F.round(16f, W.bold), C.creme, maxLines = 1)
                    T("$pct%", F.round(15f, W.bold), C.brandHi, maxLines = 1, verbatim = true)
                    Spacer(Modifier.weight(1f))
                    T(
                        trf("%dml of %sL", ml, String.format(Locale.US, "%.1f", target.toDouble() / 1000)),
                        F.round(12f, W.semibold), C.muted, maxLines = 1, verbatim = true,
                    )
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(C.char700)) {
                    Box(Modifier.fillMaxWidth(pct / 100f).height(6.dp).background(C.brandHi, RoundedCornerShape(50)))
                }
            }
            if (isToday) {
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(50)).background(C.brand.copy(alpha = 0.16f))
                        .border(1.dp, C.brand.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .tap { lab.water(1); Haptics.play(Haptic.pop) }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { T("+ 250ml", F.round(14f, W.bold), C.brandHi, maxLines = 1, verbatim = true) }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = C.char800) {
            DropdownMenuItem(
                text = { T("Remove 250ml", F.round(15f, W.semibold), C.creme) },
                leadingIcon = { Icon(Icons.Filled.Remove, null, tint = C.creme) },
                onClick = { menu = false; lab.water(-1) },
            )
        }
    }
}

// MARK: meals

@Composable
private fun Meals(d: FuelDay, day: String, isToday: Boolean, lab: Lab, onScan: () -> Unit, onPlans: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(
                if (isToday) tr("Today's Meals") else trf("%s's Meals", weekdayName(day)),
                F.system(20f, W.bold), C.creme, verbatim = true,
            )
            Spacer(Modifier.weight(1f))
            if (isToday && d.entries.isNotEmpty()) {
                Row(Modifier.tap(onScan), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CenterFocusStrong, null, tint = C.brandHi, modifier = Modifier.size(16.dp))
                    T("Scan Food", F.round(13f, W.bold), C.brandHi)
                }
            }
        }
        if (d.entries.isEmpty()) {
            LabPanel(padding = 22.dp) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(60.dp).shadow(14.dp, CircleShape, ambientColor = C.brand, spotColor = C.brand)
                            .background(C.brand.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Restaurant, null, tint = C.brandHi, modifier = Modifier.size(26.dp)) }
                    T(if (isToday) "No meals logged yet" else "Nothing was logged", F.round(17f, W.bold), C.creme)
                    T(
                        if (isToday) "Scan your plate or log a meal plan in one tap." else "Pick today to log food.",
                        F.round(14f, W.medium), C.muted, align = TextAlign.Center,
                    )
                    if (isToday) {
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                Modifier.height(46.dp).clip(RoundedCornerShape(50)).background(C.brand).tap(onScan).padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.CenterFocusStrong, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                T("Scan Food", F.round(15f, W.bold), Color.White, maxLines = 1)
                            }
                            Row(
                                Modifier.height(46.dp).clip(RoundedCornerShape(50)).background(C.char700).border(1.dp, C.line, RoundedCornerShape(50))
                                    .tap(onPlans).padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.ListAlt, null, tint = C.creme, modifier = Modifier.size(18.dp))
                                T("Meal Plans", F.round(15f, W.bold), C.creme, maxLines = 1)
                            }
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (e in d.entries.reversed()) {
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        Modifier.fillMaxWidth().background(C.char800, shape).border(1.dp, C.line, shape)
                            .padding(start = 12.dp, end = if (isToday) 0.dp else 12.dp, top = if (isToday) 2.dp else 10.dp, bottom = if (isToday) 2.dp else 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(38.dp).background(C.brand.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Restaurant, null, tint = C.brandHi, modifier = Modifier.size(18.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            T(e.name, F.round(16f, W.bold), C.creme, maxLines = 1, verbatim = true)
                            T(
                                "P ${e.protein.roundedInt()}g  ·  C ${e.carbs.roundedInt()}g  ·  F ${e.fat.roundedInt()}g",
                                F.round(12f, W.semibold), C.muted, verbatim = true,
                            )
                        }
                        T("${e.kcal}", F.round(16f, W.bold), C.creme, verbatim = true)
                        T("kcal", F.round(12f, W.semibold), C.muted)
                        if (isToday) {
                            Box(Modifier.size(44.dp).tap { lab.remove(e) }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Close, trf("Remove %s", e.name), tint = C.muted, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// MARK: meal plans

/** Meal plans: one card per moment (Pre-match, Recovery...), swiped sideways; a tap opens its plans below. */
@Composable
private fun MealPlans(openPlans: String?, setOpen: (String?) -> Unit, isToday: Boolean, lab: Lab) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            T("Meal Plans", F.system(20f, W.bold), C.creme)
            T("Soccer fuel for every moment. Log any meal in one tap.", F.round(13f, W.medium), C.muted)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in MealPlan.categories) {
                val tint = MealPlan.tint(c)
                val n = MealPlan.all.count { it.category == c }
                val on = openPlans == c
                val shape = RoundedCornerShape(20.dp)
                Column(
                    Modifier.width(168.dp).background(C.char800, shape)
                        .border(if (on) 2.dp else 1.dp, if (on) tint else tint.copy(alpha = 0.3f), shape).clip(shape)
                        .tap { setOpen(if (on) null else c); Haptics.play(Haptic.stud) }.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).background(tint.copy(alpha = 0.16f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Icon(fuelIcon(MealPlan.icon(c)), null, tint = tint, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Icon(if (on) Icons.Filled.KeyboardArrowDown else Icons.Filled.NorthEast, null, tint = C.muted, modifier = Modifier.size(16.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(c, F.round(17f, W.bold), C.creme)
                        T(trf("%d meals · one-tap log", n), F.round(12f, W.semibold), C.muted, verbatim = true)
                    }
                }
            }
        }
        AnimatedVisibility(visible = openPlans != null) {
            val c = openPlans
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (c != null) for (m in MealPlan.all.filter { it.category == c }) PlanRow(m, isToday, lab)
            }
        }
    }
}

@Composable
private fun PlanRow(m: MealPlan, isToday: Boolean, lab: Lab) {
    val tint = MealPlan.tint(m.category)
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.08f), C.char800), Offset.Zero, Offset(900f, 900f)), shape)
            .border(1.dp, C.line, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(42.dp).background(tint.copy(alpha = 0.16f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(fuelIcon(m.icon), null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                T(m.name, F.round(16f, W.semibold), C.creme)
                T(m.timing, F.round(12f, W.semibold), tint)
            }
            if (m.kcal > 0) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    T("${m.kcal}", F.system(16f, W.bold), C.creme, verbatim = true)
                    T("kcal", F.round(11f, W.semibold), C.muted)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (line in m.lines) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 7.dp).size(5.dp).background(tint, CircleShape))
                    T(line, F.round(13f, W.medium), C.creme2)
                }
            }
        }
        if (m.kcal > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                T("P ${m.protein.roundedInt()}g", F.round(12f, W.bold), labSkillColor("Stretching"), verbatim = true)
                T("C ${m.carbs.roundedInt()}g", F.round(12f, W.bold), C.gold, verbatim = true)
                T("F ${m.fat.roundedInt()}g", F.round(12f, W.bold), labSkillColor("Defending"), verbatim = true)
                if (m.water > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WaterDrop, null, tint = C.brandHi, modifier = Modifier.size(13.dp))
                        T("${m.water}", F.round(12f, W.bold), C.brandHi, verbatim = true)
                    }
                }
            }
        }
        if (isToday) {
            SmallGame(
                if (m.kcal > 0) tr("Log this plan") else plural("Log %d glasses of water", m.water),
                Icons.Filled.Add, 42, Modifier.fillMaxWidth(),
            ) {
                lab.eatPlan(m.items, m.water)
                Haptics.play(Haptic.goal)
            }
        }
    }
}

/**
 * A ready-made plan for one moment of the football week: food from the list (logged together), glasses of water,
 * or both. Hydration plans are water and timing only.
 */
data class MealPlan(
    val id: String,
    val category: String,
    val name: String,
    /** When to eat it ("3 to 4 hours before kick-off"); `when` in Swift. */
    val timing: String,
    val icon: String,
    /** Names from Foods.all. */
    val foods: List<String>,
    /** Glasses of water (250 ml) the plan adds. */
    val water: Int = 0,
    /** Extra guidance shown under the foods (timing, what to avoid). */
    val notes: List<String> = emptyList(),
) {
    val items: List<FoodItem> get() = foods.mapNotNull { n -> Foods.all.firstOrNull { it.name == n } }
    val kcal: Int get() = items.sumOf { it.kcal }
    val protein: Double get() = items.sumOf { it.protein }
    val carbs: Double get() = items.sumOf { it.carbs }
    val fat: Double get() = items.sumOf { it.fat }
    val lines: List<String> get() = items.map { tr(it.name) + ", " + tr(it.serving) } + notes

    companion object {
        val categories = listOf("Pre-match", "Recovery", "Training", "Snacks", "Hydration")
        fun icon(c: String): String = when (c) {
            "Pre-match" -> "bolt.fill"
            "Recovery" -> "arrow.triangle.2.circlepath"
            "Training" -> "figure.soccer"
            "Snacks" -> "leaf.fill"
            else -> "drop.fill"
        }
        fun tint(c: String): Color = when (c) {
            "Pre-match" -> labSkillColor("Runs")
            "Recovery" -> labSkillColor("Stretching")
            "Training" -> C.gold
            "Snacks" -> labSkillColor("Passing")
            else -> C.brandHi
        }

        val all: List<MealPlan> = listOf(
            MealPlan("pre-main", "Pre-match", "Match-day plate", "3 to 4 hours before kick-off", "bolt.fill",
                listOf("Pasta with tomato sauce", "Chicken breast", "Orange juice"), 2,
                listOf("Mostly carbs, some protein, little fat. Nothing new on match day.")),
            MealPlan("pre-light", "Pre-match", "Light and early", "Morning kick-off", "sunrise.fill",
                listOf("Oats", "Banana", "Bread"), 2,
                listOf("Finish eating at least 2 hours before you play.")),
            MealPlan("pre-top", "Pre-match", "Top-up", "60 minutes before", "timer",
                listOf("Banana", "Dates"), 1,
                listOf("Small and quick to digest. Skip it if your stomach feels full.")),

            MealPlan("rec-meal", "Recovery", "Recovery meal", "Within 1 to 2 hours after", "arrow.triangle.2.circlepath",
                listOf("Chicken and rice", "Cooked vegetables", "Chocolate milk"), 2,
                listOf("Carbs refill your legs, protein repairs them.")),
            MealPlan("rec-fast", "Recovery", "Straight after", "In the first 30 minutes", "clock.fill",
                listOf("Chocolate milk", "Banana"), 2,
                listOf("Easy to get down when you're not hungry yet.")),
            MealPlan("rec-veg", "Recovery", "No-meat recovery", "Within 1 to 2 hours after", "leaf.fill",
                listOf("Rice and beans", "Eggs", "Mixed salad"), 2),

            MealPlan("tr-breakfast", "Training", "Training breakfast", "Morning of a session", "sunrise.fill",
                listOf("Oats", "Eggs", "Orange juice"), 1),
            MealPlan("tr-lunch", "Training", "Training-day lunch", "3 hours before training", "fork.knife",
                listOf("Chicken wrap", "Apple", "Greek yogurt"), 2),
            MealPlan("tr-dinner", "Training", "Training-day dinner", "After an evening session", "moon.fill",
                listOf("Salmon", "Potato", "Cooked vegetables"), 2),
            MealPlan("tr-rest", "Training", "Rest-day plate", "No training today", "bed.double.fill",
                listOf("Omelette", "Mixed salad", "Bread"), 1,
                listOf("A little lighter on carbs, the same protein.")),

            MealPlan("sn-energy", "Snacks", "Quick energy", "30 to 60 minutes before", "bolt.fill",
                listOf("Banana", "Granola bar")),
            MealPlan("sn-protein", "Snacks", "Protein snack", "Between meals", "dumbbell.fill",
                listOf("Greek yogurt", "Mixed nuts")),
            MealPlan("sn-half", "Snacks", "Half-time", "At the break", "pause.circle.fill",
                listOf("Orange", "Dates"), 1,
                listOf("Small bites and a few sips. Not a meal.")),
            MealPlan("sn-bed", "Snacks", "Before bed", "After a late game", "moon.stars.fill",
                listOf("Milk", "Peanut butter toast")),

            MealPlan("hy-match", "Hydration", "Match-day water", "From waking up to kick-off", "drop.fill",
                emptyList(), 4,
                listOf("Two glasses with breakfast.", "One glass 2 hours before.", "One glass in the warm-up, in sips.")),
            MealPlan("hy-during", "Hydration", "During the game", "Breaks and half-time", "pause.circle.fill",
                emptyList(), 2,
                listOf("A few mouthfuls at every break.", "On a hot day, add a sports drink at half-time.")),
            MealPlan("hy-after", "Hydration", "After the whistle", "In the 2 hours after", "arrow.triangle.2.circlepath",
                emptyList(), 3,
                listOf("Drink steadily, not all at once.", "Pale yellow urine means you've caught up.")),
            MealPlan("hy-daily", "Hydration", "Everyday habit", "Any day", "calendar",
                emptyList(), 1,
                listOf("A glass when you wake up.", "A glass with every meal.", "Keep a bottle in your bag.")),
        )
    }
}

// MARK: - add food

@Composable
fun FoodSheet(onDismiss: () -> Unit) {
    val lab = Lab.shared
    val recent = lab.recentFoods
    /** "Recent" when the player has logged list foods before, else the first group. */
    var group by remember { mutableStateOf(if (Lab.shared.recentFoods.isEmpty()) Foods.groups[0] else "Recent") }
    var query by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    val addedNow = remember { mutableStateMapOf<String, Int>() }
    var custom by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }

    val kcalValue: Int? = kcal.trim().toIntOrNull()
    val canSave = name.trim().isNotEmpty() && (kcalValue ?: 0) > 0 && (kcalValue ?: 0) <= 5000

    /** What the list shows: search results (every word must match), the recent foods, or one group. */
    val shown: List<FoodItem> = run {
        val words = query.lowercase().split(" ").filter { it.isNotEmpty() }
        if (words.isNotEmpty()) {
            Foods.all.filter { f ->
                // English and the player's language both match ("Apfel" finds Apple).
                val hay = listOf(f.name, f.group, f.serving, tr(f.name), tr(f.group), tr(f.serving)).joinToString(" ").lowercase()
                words.all { hay.contains(it) }
            }
        } else if (group == "Recent") recent
        else Foods.all.filter { it.group == group }
    }

    fun grams(s: String): Double {
        val v = s.trim().replace(",", ".").toDoubleOrNull() ?: 0.0
        return min(500.0, max(0.0, v))
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Disp("ADD FOOD", size = 30f)
            Spacer(Modifier.weight(1f))
            T("Done", F.round(16f, W.bold), C.brandHi, Modifier.tap(onDismiss).padding(4.dp))
        }

        FoodScanCard { scanning = true }

        val searchShape = RoundedCornerShape(14.dp)
        Row(
            Modifier.fillMaxWidth().background(C.char950, searchShape).border(1.dp, C.line, searchShape).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = C.muted, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) T("Search foods: biryani, eggs, banana…", F.round(16f, W.semibold), C.muted, maxLines = 1)
                BasicTextField(
                    query, { query = it }, singleLine = true, textStyle = F.round(16f, W.semibold).copy(color = C.creme),
                    cursorBrush = SolidColor(C.brand), modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) Icon(Icons.Filled.Cancel, tr("Clear search"), tint = C.muted, modifier = Modifier.size(20.dp).tap { query = "" })
        }

        if (query.isEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (g in (if (recent.isEmpty()) emptyList() else listOf("Recent")) + Foods.groups + listOf("My own")) {
                    val on = if (custom) g == "My own" else g == group
                    T(
                        g, F.round(14f, W.bold), if (on) Color.White else C.creme2,
                        Modifier.clip(RoundedCornerShape(50)).background(if (on) C.brand else C.char800)
                            .tap { if (g == "My own") custom = true else { custom = false; group = g } }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        maxLines = 1,
                    )
                }
            }
        }

        if (custom && query.isEmpty()) {
            // own entry
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FoodField("Name", "Grandma's stew", name, { name = it }, numbers = false)
                FoodField("Calories (kcal)", "450", kcal, { kcal = it }, numbers = true)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FoodField("Protein g", "25", protein, { protein = it }, numbers = true, modifier = Modifier.weight(1f))
                    FoodField("Carbs g", "50", carbs, { carbs = it }, numbers = true, modifier = Modifier.weight(1f))
                    FoodField("Fat g", "15", fat, { fat = it }, numbers = true, modifier = Modifier.weight(1f))
                }
                T("Protein, carbs and fat are optional.", F.round(13f, W.semibold), C.muted)
                GameButton("ADD IT", enabled = canSave) {
                    lab.eatCustom(name.trim().take(40), kcalValue ?: 0, grams(protein), grams(carbs), grams(fat))
                    Haptics.play(Haptic.goal)
                    name = ""; kcal = ""; protein = ""; carbs = ""; fat = ""
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shown.isEmpty()) {
                    T(
                        if (query.isEmpty()) "Nothing here yet." else "No food called that. Try another word, scan it, or add it under My own.",
                        F.round(14f, W.semibold), C.muted, Modifier.fillMaxWidth(),
                    )
                }
                for (f in shown) {
                    val n = addedNow[f.name] ?: 0
                    Row(
                        Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(14.dp)).padding(vertical = 8.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            T(f.name, F.round(16f, W.bold), C.creme)
                            T(
                                trf("%s · %d kcal · %d g protein", tr(f.serving), f.kcal, f.protein.toInt()),
                                F.round(13f, W.semibold), C.muted, verbatim = true,
                            )
                        }
                        if (n > 0) T("+$n", F.round(14f, W.bold), C.brandHi, verbatim = true)
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(C.brand).tap {
                                lab.eat(f)
                                addedNow[f.name] = n + 1
                                Haptics.play(Haptic.pop)
                            },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Add, trf("Add %s", f.name), tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
        }
    }
    if (scanning) Sheet(onDismiss = { scanning = false }) { FoodScanSheet(onDismiss = { scanning = false }) }
}

@Composable
private fun FoodField(label: String, hint: String, value: String, onChange: (String) -> Unit, numbers: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        T(label, F.round(13f, W.bold), C.creme2)
        InputBox(value, onChange, hint, keyboard = if (numbers) KeyboardType.Decimal else KeyboardType.Text)
    }
}

// MARK: - the numbers the targets come from

@Composable
fun FuelBodySheet(onDismiss: () -> Unit) {
    val lab = Lab.shared
    val store = AppStore.shared
    val b = remember { lab.body }
    var weight by remember { mutableStateOf(if (b.isSet) b.weightKg else 60.0) }
    var height by remember { mutableStateOf(if (b.isSet) b.heightCm else 170.0) }
    var age by remember { mutableStateOf(if (b.isSet) b.age else 16) }
    var days by remember { mutableStateOf(b.trainingDays) }
    var goal by remember { mutableStateOf<String?>(b.goal ?: store.answers.fuelGoal ?: "Just eat better") }
    var menu by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Disp("MY DETAILS", size = 30f, modifier = Modifier.padding(top = 24.dp))
        T("Used only to work out your targets. They stay on this phone.", F.round(14f, W.semibold), C.muted)
        StepperRow("Weight", "${weight.toInt()} kg", { weight = max(30.0, weight - 1) }, { weight = min(150.0, weight + 1) })
        StepperRow("Height", "${height.toInt()} cm", { height = max(120.0, height - 1) }, { height = min(220.0, height + 1) })
        StepperRow("Age", "$age", { age = max(13, age - 1) }, { age = min(60, age + 1) })
        StepperRow("Training days a week", "$days", { days = max(0, days - 1) }, { days = min(7, days + 1) })
        Column(
            Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(16.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            T("Food goal", F.round(14f, W.bold), C.creme2)
            Box {
                Row(Modifier.tap { menu = true }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(goal ?: "", F.round(16f, W.semibold), C.brandHi)
                    Icon(Icons.Filled.ArrowDropDown, null, tint = C.brandHi)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = C.char800) {
                    for (g in listOf("Build muscle", "Stay lean and fast", "More energy for games", "Just eat better")) {
                        DropdownMenuItem(text = { T(g, F.round(15f, W.semibold), C.creme) }, onClick = { goal = g; menu = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        GameButton("SAVE", large = true, feel = Haptic.kick) {
            lab.body = FuelBody(
                weightKg = weight, heightCm = height, age = age, trainingDays = days,
                goal = goal, position = lab.body.position ?: store.answers.position,
            )
            Haptics.play(Haptic.goal)
            onDismiss()
        }
    }
}

@Composable
private fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(label, F.round(14f, W.bold), C.creme2)
            T(value, F.round(20f, W.bold), C.creme, verbatim = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((icon, act) in listOf(Icons.Filled.Remove to onMinus, Icons.Filled.Add to onPlus)) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(C.char700).border(1.dp, C.line, CircleShape).press(Haptic.stud, act),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, tr(if (icon == Icons.Filled.Add) "Increase" else "Decrease"), tint = C.creme, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}
