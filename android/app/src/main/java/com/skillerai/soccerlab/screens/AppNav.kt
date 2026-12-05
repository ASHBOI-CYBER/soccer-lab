package com.skillerai.soccerlab.screens

// The app's tabs and the little state other screens use to switch them (Swift: `enum AppTab` and `Nav.shared`, App.swift).
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import com.skillerai.soccerlab.data.Completion
import com.skillerai.soccerlab.ui.FullScreen

enum class AppTab { home, training, film, nutrition, profile }

/**
 * Swift `Nav.shared`. MainTabs watches `tab`: when it is set it shows that tab and clears it again (as the
 * `.onChange(of: nav.tab)` in the Swift MainTabs does). `coach` shows the Coach chat over everything: HomeTab draws it
 * itself through CoachCover(), so MainTabs must not draw a second one.
 */
object AppNav {
    var tab by mutableStateOf<AppTab?>(null)
    /** The Coach chat is showing (Screens/Coach.swift). */
    var coach by mutableStateOf(false)
    /** A logged session picked on Profile's graph: opens in its own page. */
    var log by mutableStateOf<Completion?>(null)
}

/** The Coach chat over everything while `AppNav.coach` is true (Swift: `.fullScreenCover(isPresented: nav.coach)`). */
@Composable
fun CoachCover() {
    if (AppNav.coach) FullScreen(onDismiss = { AppNav.coach = false }) { CoachView(onClose = { AppNav.coach = false }) }
}

/** A tap with no press effect (Swift `.buttonStyle(.plain)`). */
internal fun Modifier.plainTap(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    clickable(interactionSource = src, indication = null) { onClick() }
}
