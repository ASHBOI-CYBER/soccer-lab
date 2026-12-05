package com.skillerai.soccerlab.onboarding

// ONBOARDING: age, height and weight (2026-11-17). Three scroll wheels side by side, metric or imperial. Saved in the
// onboarding answers; at the end of onboarding they become the player's fuel targets (Lab.setBody), so nobody gets the
// same 2,400 kcal. Stays on the phone.
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BodyStep(ctx: OBContext) {
    val store = AppStore.shared
    val a = store.answers
    var age by remember { mutableStateOf(a.age?.toIntOrNull()?.coerceIn(8, 60) ?: 16) }
    var cm by remember { mutableStateOf(a.heightCm?.roundToInt()?.coerceIn(120, 215) ?: 170) }
    var kg by remember { mutableStateOf(a.weightKg?.roundToInt()?.coerceIn(25, 150) ?: 60) }
    var metric by remember { mutableStateOf(Locale.getDefault().country !in listOf("US", "LR", "MM")) }

    fun feet(c: Int): String {
        val inches = (c / 2.54).roundToInt()
        return "${inches / 12}′ ${inches % 12}″"
    }

    OBShell(
        ctx, title = "Your age, height and weight",
        sub = "We use these to work out your daily calories and protein. They stay on your phone.",
        onNext = {
            store.answers = store.answers.copy(age = "$age", heightCm = cm.toDouble(), weightKg = kg.toDouble())
            ctx.next()
        },
        scrolls = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.padding(horizontal = 30.dp)) {
                GameSegmented(listOf("cm · kg", "ft · lb"), if (metric) "cm · kg" else "ft · lb", verbatim = true) { metric = it == "cm · kg" }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Wheel("AGE", (8..60).map { "$it" }, age - 8, Modifier.weight(1f)) { age = it + 8 }
                Wheel("HEIGHT", (120..215).map { c -> if (metric) "$c cm" else feet(c) }, cm - 120, Modifier.weight(1f)) { cm = it + 120 }
                Wheel("WEIGHT", (25..150).map { k -> if (metric) "$k kg" else "${(k * 2.20462).roundToInt()} lb" }, kg - 25, Modifier.weight(1f)) { kg = it + 25 }
            }
        }
    }
}

/** A snapping scroll wheel (iOS Picker .wheel): the item in the middle band is the pick. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Wheel(label: String, items: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val itemH = 34.dp
    val state = rememberLazyListState(selected)
    val fling = rememberSnapFlingBehavior(state)
    val current by remember { derivedStateOf { (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > 0 && state.isScrollInProgress) 0 else 0).coerceIn(0, items.size - 1) } }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { moving ->
            if (!moving) onSelect(state.firstVisibleItemIndex.coerceIn(0, items.size - 1))
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex }.collect { Haptics.play(Haptic.stud) }
    }
    Column(
        modifier.background(C.char800.copy(alpha = 0.85f), RoundedCornerShape(18.dp)).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        T(label, F.round(12f, W.heavy).copy(letterSpacing = 1.sp), C.muted, verbatim = true)
        Box(Modifier.fillMaxWidth().height(170.dp)) {
            // the band the pick sits in
            Box(
                Modifier.align(Alignment.Center).fillMaxWidth().height(itemH).padding(horizontal = 6.dp)
                    .background(C.brand.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
            )
            LazyColumn(
                Modifier.fillMaxWidth().height(170.dp),
                state = state,
                flingBehavior = fling,
                contentPadding = PaddingValues(vertical = (170.dp - itemH) / 2),
            ) {
                itemsIndexed(items) { i, text ->
                    Box(Modifier.fillMaxWidth().height(itemH), contentAlignment = Alignment.Center) {
                        T(text, F.round(if (i == current) 19f else 16f, if (i == current) W.bold else W.medium), if (i == current) C.creme else C.muted,
                            verbatim = true, maxLines = 1, align = TextAlign.Center)
                    }
                }
            }
        }
    }
}
