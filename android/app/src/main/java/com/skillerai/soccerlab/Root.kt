package com.skillerai.soccerlab

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.Page

/**
 * The root, as SoccerMaxApp.body on iOS: onboarding until it's done, then the paywall until there's access, then
 * the tabs. (Filled in as the screens are ported: OnboardingFlow, PaywallGate, MainTabs.)
 */
@Composable
fun Root() {
    Page { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Disp("SOCCER LAB", 40f) } }
}
