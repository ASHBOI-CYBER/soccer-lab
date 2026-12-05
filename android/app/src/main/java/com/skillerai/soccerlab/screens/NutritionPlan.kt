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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.core.AICall
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.lower
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.appleNow
import com.skillerai.soccerlab.ui.AIGate
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

// AI NUTRITION PLAN (2026-11-17; supabase/functions/nutrition-plan). The Fuel tab's targets come from the player's own
// numbers (FuelTargets in data/LabData.kt); this card asks the AI to turn them into a personal plan: why these targets,
// a training day of meals that adds up to them, match-day timing and habits. Made when the player asks, kept on the
// phone, and offered again when their numbers change. Needs sign-in and the AI yes (ui/AIGate.kt).

private val GREEN = C.hex(0x2BB673)

private fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null) { onClick() }
}

@Serializable
data class AIPlan(
    val summary: String,
    val meals: List<Meal>,
    val matchday: List<String>,
    val habits: List<String>,
    /** Apple seconds. */
    val made: Double = appleNow(),
    /** The targets it was made for: when they change, the card offers a new plan. */
    val kcal: Int = 0,
) {
    @Serializable
    data class Meal(
        @SerialName("when") val whenText: String,
        val name: String,
        val foods: List<String>,
        val kcal: Int,
        val protein: Int,
    )

    /** The server's shape (no `made` / `kcal`). */
    @Serializable
    data class Wire(val summary: String, val meals: List<Meal>, val matchday: List<String>, val habits: List<String>) {
        val plan: AIPlan get() = AIPlan(summary = summary, meals = meals, matchday = matchday, habits = habits)
    }
}

object NutritionPlanStore {
    private const val KEY = "ai.plan.v1"

    var plan by mutableStateOf<AIPlan?>(Prefs.load(KEY, AIPlan.serializer()))
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)

    suspend fun make(store: AppStore) {
        busy = true
        error = null
        try {
            val body = buildJsonObject { put("context", context(store)) }
            val reply = AICall.post("nutrition-plan", body, "plan")
            val wire = Prefs.json.decodeFromJsonElement(AIPlan.Wire.serializer(), (reply as JsonObject)["plan"]!!)
            val p = wire.plan.copy(kcal = Lab.shared.targets.kcal)
            plan = p
            Prefs.save(KEY, AIPlan.serializer(), p)
            Haptics.play(Haptic.goal)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AICall.Failure) {
            error = e.msg
        } catch (e: Exception) {
            error = tr("Something went wrong. Try again.")
        } finally {
            busy = false
        }
    }

    /** What the AI gets: the player's numbers and targets, and what they usually eat (for the kind of food). No name. */
    fun context(store: AppStore): String {
        val a = store.answers
        val lab = Lab.shared
        val b = lab.body
        val t = lab.targets
        val l = mutableListOf<String>()
        l.add("Age ${b.age}, ${a.gender ?: "gender not said"}, ${b.heightCm.toInt()} cm, ${b.weightKg.toInt()} kg")
        l.add("Position: ${a.positionName}. Level: ${a.level ?: "not said"}. Trains ${b.trainingDays} days a week.")
        l.add("Main goal: ${a.goal ?: "not said"}. Food goal: ${b.goal ?: a.fuelGoal ?: "Just eat better"}.")
        l.add("Daily targets (keep these): ${t.kcal} kcal, ${t.protein} g protein, ${t.carbs} g carbs, ${t.fat} g fat, ${t.water} glasses of water.")
        val eaten = lab.fuel.values.flatMap { it.entries }.map { it.name }
        val seen = HashSet<String>()
        val recent = mutableListOf<String>()
        for (n in eaten.reversed()) {
            if (seen.add(n.lowercase())) {
                recent.add(n)
                if (recent.size == 15) break
            }
        }
        if (recent.isNotEmpty()) l.add("Foods they log (cuisine hints): " + recent.joinToString(", "))
        val region = Locale.getDefault().country
        if (region.isNotEmpty()) l.add("Country: $region")
        return l.joinToString("\n")
    }
}

/** The Fuel tab card: make the plan, or open it. */
@Composable
fun NutritionPlanCard() {
    val lab = Lab.shared
    val plan = NutritionPlanStore.plan
    var open by remember { mutableStateOf(false) }
    val stale = plan?.let { it.kcal != lab.targets.kcal } ?: false
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().background(C.char800, shape).border(1.dp, GREEN.copy(alpha = 0.45f), shape).clip(shape).tap { open = true }.padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).background(Brush.linearGradient(listOf(GREEN, C.hex(0x1E8F5A))), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Restaurant, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Your AI nutrition plan", F.round(17f, W.bold), C.creme, Modifier.weight(1f, fill = false))
                T(
                    "AI", F.round(11f, W.heavy), C.brandInk,
                    Modifier.clip(RoundedCornerShape(50)).background(C.brandHi).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            T(
                if (plan == null) trf("Meals and timing built around your %d kcal.", lab.targets.kcal)
                else if (stale) tr("Your numbers changed. Tap to update your plan.")
                else trf("%d meals for a training day, match-day timing and habits.", plan.meals.size),
                F.round(13f, W.semibold), if (stale) C.gold else C.muted, verbatim = true,
            )
        }
        Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(18.dp))
    }
    if (open) Sheet(onDismiss = { open = false }) { NutritionPlanSheet(onDismiss = { open = false }) }
}

@Composable
fun NutritionPlanSheet(onDismiss: () -> Unit) {
    val store = AppStore.shared
    val lab = Lab.shared
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    val plan = NutritionPlanStore.plan
    val busy = NutritionPlanStore.busy
    val error = NutritionPlanStore.error

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Disp("YOUR PLAN", size = 30f)
            Spacer(Modifier.weight(1f))
            T("Done", F.round(16f, W.bold), C.brandHi, Modifier.tap(onDismiss).padding(4.dp))
        }

        PlanTargets(lab)

        if (!lab.body.isSet) {
            T("Add your age, height, weight and food goal first, so the plan is built for you.", F.round(15f, W.semibold), C.creme2)
            GameButton("ADD MY DETAILS") { editing = true }
        } else if (plan != null && plan.kcal == lab.targets.kcal) {
            PlanView(plan)
            T(
                if (busy) "Making…" else "Make a new plan", F.round(15f, W.bold), C.brandHi,
                Modifier.fillMaxWidth().then(if (busy) Modifier else Modifier.tap { scope.launch { NutritionPlanStore.make(store) } }).padding(vertical = 6.dp),
                align = androidx.compose.ui.text.style.TextAlign.Center,
            )
        } else {
            if (plan != null) T("Your numbers changed since your last plan, so here's a fresh one.", F.round(14f, W.semibold), C.gold)
            AIGate(what = "nutrition plans", onNo = onDismiss) {
                GameButton(
                    if (busy) "MAKING YOUR PLAN…" else "MAKE MY PLAN", large = true, feel = Haptic.goal, enabled = !busy,
                ) { scope.launch { NutritionPlanStore.make(store) } }
            }
        }
        if (error != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.Warning, null, tint = C.gold, modifier = Modifier.size(18.dp))
                T(error, F.round(14f, W.semibold), C.gold)
            }
        }
        T("A guide for active players, not medical advice. If you have a health condition, follow your doctor.", F.round(12f, W.medium), C.muted)
    }
    if (editing) Sheet(onDismiss = { editing = false }) { FuelBodySheet(onDismiss = { editing = false }) }
}

@Composable
private fun PlanTargets(lab: Lab) {
    val t = lab.targets
    /** " and your goal: build muscle", in the app's language (goals are stored in English). */
    val goalPart = lab.body.goal?.let { g -> trf(" and your goal: %s", lower(tr(g))) } ?: ""
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LabKicker(tr("YOUR DAILY TARGETS"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("${t.kcal}", "kcal", C.gold, Modifier.weight(1f))
            Chip("${t.protein}g", "protein", GREEN, Modifier.weight(1f))
            Chip("${t.carbs}g", "carbs", C.brandHi, Modifier.weight(1f))
            Chip("${t.fat}g", "fat", C.hex(0xA78BFA), Modifier.weight(1f))
        }
        if (lab.body.isSet) {
            T(
                trf(
                    "From your %d kg, %d cm, age %d, %d training days a week%s.",
                    lab.body.weightKg.toInt(), lab.body.heightCm.toInt(), lab.body.age, lab.body.trainingDays, goalPart,
                ),
                F.round(13f, W.semibold), C.muted, verbatim = true,
            )
        }
    }
}

@Composable
private fun Chip(v: String, label: String, c: Color, modifier: Modifier) {
    Column(
        modifier.background(C.char800, RoundedCornerShape(14.dp)).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        T(v, F.round(18f, W.heavy), c, maxLines = 1, verbatim = true)
        T(label, F.round(11f, W.bold), C.muted)
    }
}

@Composable
private fun PlanView(p: AIPlan) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        T(p.summary, F.round(16f, W.semibold), C.creme2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabKicker(tr("A TRAINING DAY"))
            for (m in p.meals) {
                Column(
                    Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(16.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            T(m.whenText.uppercase(), F.round(11f, W.heavy), C.brandHi)
                            T(m.name, F.round(16f, W.bold), C.creme)
                        }
                        Spacer(Modifier.width(8.dp))
                        T(trf("%d kcal · %dg P", m.kcal, m.protein), F.round(12f, W.bold), C.muted, verbatim = true)
                    }
                    for (f in m.foods) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.padding(top = 7.dp).size(5.dp).background(C.muted, CircleShape))
                            T(f, F.round(14f, W.semibold), C.creme2)
                        }
                    }
                }
            }
        }
        if (p.matchday.isNotEmpty()) Bullets("MATCH DAY", p.matchday, Icons.Filled.Stadium)
        if (p.habits.isNotEmpty()) Bullets("HABITS", p.habits, Icons.Filled.CheckCircle)
    }
}

@Composable
private fun Bullets(title: String, items: List<String>, icon: ImageVector) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LabKicker(tr(title))
        for (t in items) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                Icon(icon, null, tint = C.brand, modifier = Modifier.size(20.dp))
                T(t, F.round(15f, W.semibold), C.creme)
            }
        }
    }
}
