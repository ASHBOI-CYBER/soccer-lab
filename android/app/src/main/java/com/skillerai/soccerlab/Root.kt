package com.skillerai.soccerlab

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.Purchases
import com.skillerai.soccerlab.core.Reminders
import com.skillerai.soccerlab.core.refreshFromPlan
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Backup
import com.skillerai.soccerlab.onboarding.OnboardingFlow
import com.skillerai.soccerlab.onboarding.PaywallGate
import com.skillerai.soccerlab.onboarding.PhotoNudge
import com.skillerai.soccerlab.screens.AppNav
import com.skillerai.soccerlab.screens.AppTab
import com.skillerai.soccerlab.screens.FilmTab
import com.skillerai.soccerlab.screens.FreeStartHost
import com.skillerai.soccerlab.screens.HomeTab
import com.skillerai.soccerlab.screens.NutritionTab
import com.skillerai.soccerlab.screens.ProfileTab
import com.skillerai.soccerlab.screens.SplashView
import com.skillerai.soccerlab.screens.TrainingTab
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import kotlinx.coroutines.launch

/** Shown once per launch, over whatever screen opens (Swift `showSplash`). */
private var splashShown = false

/**
 * The root, as SoccerMaxApp.body on iOS: onboarding until it's done, then the paywall until there's access, then
 * the tabs. Also the launch work: bring a returning player's backup back, refresh the account and the reminders,
 * and push the backup when the app goes to the background.
 */
@Composable
fun Root() {
    val store = AppStore.shared
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var splash by rememberSaveable { mutableStateOf(!splashShown) }

    LaunchedEffect(Unit) {
        // reinstalled and still signed in: bring the player back
        if (!store.onboarded && Account.signedIn && runCatching { Backup.pull() }.getOrDefault(false)) store.onboarded = true
        if (store.onboarded) runCatching { Account.refresh(Backup.profile()) }
        runCatching { Reminders.refreshFromPlan(context) }
    }

    // the backup goes up only when the app leaves the screen (Data/Backup: cheap on purpose)
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP) {
                scope.launch {
                    runCatching { Backup.push() }
                    runCatching { Reminders.refreshFromPlan(context) }
                }
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val screen = when {
        store.onboarded && Purchases.hasAccess -> 2
        store.onboarded -> 1
        else -> 0
    }
    Box(Modifier.fillMaxSize()) {
        Crossfade(targetState = screen, animationSpec = tween(350), label = "root") { s ->
            when (s) {
                2 -> MainTabs()
                1 -> PaywallGate()
                else -> OnboardingFlow()
            }
        }
        AnimatedVisibility(visible = splash, exit = fadeOut(tween(300))) {
            SplashView { splash = false; splashShown = true }
        }
    }
}

private class TabItem(val tab: AppTab, val label: String, val icon: ImageVector)

/** Swift MainTabs: Home · Training · Film · Nutrition · Profile, each tab keeping its own pages. */
@Composable
fun MainTabs() {
    var tab by rememberSaveable { mutableStateOf(AppTab.home) }
    // the Training tab's links to the Coach and to Nutrition
    LaunchedEffect(Unit) {
        com.skillerai.soccerlab.screens.TrainingLinks.openCoach = { AppNav.tab = AppTab.home; AppNav.coach = true }
        com.skillerai.soccerlab.screens.TrainingLinks.openNutrition = { AppNav.tab = AppTab.nutrition }
    }
    // other screens switch tabs through AppNav.tab
    LaunchedEffect(AppNav.tab) {
        AppNav.tab?.let { tab = it; AppNav.tab = null }
    }
    val items = listOf(
        TabItem(AppTab.home, "Home", Icons.Filled.Home),
        TabItem(AppTab.training, "Training", Icons.Filled.SportsSoccer),
        TabItem(AppTab.film, "Film", Icons.Filled.SmartDisplay),
        TabItem(AppTab.nutrition, "Nutrition", Icons.Filled.Restaurant),
        TabItem(AppTab.profile, "Profile", Icons.Filled.AccountCircle),
    )
    Scaffold(
        containerColor = C.char900,
        bottomBar = {
            NavigationBar(containerColor = C.char950.copy(alpha = 0.95f)) {
                items.forEach { it ->
                    NavigationBarItem(
                        selected = tab == it.tab,
                        onClick = { if (tab != it.tab) { tab = it.tab; Haptics.play(Haptic.stud) } },
                        icon = { Icon(it.icon, contentDescription = null) },
                        label = { Text(tr(it.label), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = C.brand, selectedTextColor = C.brand,
                            unselectedIconColor = C.muted, unselectedTextColor = C.muted,
                            indicatorColor = C.brand.copy(alpha = 0.14f),
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            // each tab keeps its own state while another is showing
            items.forEach { it ->
                if (tab == it.tab) {
                    when (it.tab) {
                        AppTab.home -> HomeTab()
                        AppTab.training -> TrainingTab()
                        AppTab.film -> FilmTab()
                        AppTab.nutrition -> NutritionTab()
                        AppTab.profile -> ProfileTab()
                    }
                }
            }
        }
    }
    // ADD A PHOTO popup, and an area session over everything (FreeSession)
    PhotoNudge()
    FreeStartHost()
}
