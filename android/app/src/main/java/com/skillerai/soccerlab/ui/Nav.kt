package com.skillerai.soccerlab.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/*
 * Navigation, shaped like the iOS app's so screens port one for one:
 *
 *   NavigationStack + navigationDestination  ->  a `Pages` stack per tab:  LocalPages.current.push { DrillDetail(d) }
 *   dismiss() / back                          ->  LocalPages.current.pop()   (the system back gesture pops too)
 *   .sheet(isPresented:)                      ->  if (show) Sheet(onDismiss = { show = false }) { ... }
 *   .fullScreenCover(isPresented:)            ->  if (show) FullScreen(onDismiss = { show = false }) { ... }
 *   .confirmationDialog / .alert              ->  material3 AlertDialog (dark colours come from SoccerLabTheme)
 *
 * A pushed page draws its own ScreenTitle(title, onBack = { pages.pop() }) at the top, inside Page { }.
 */
class Pages {
    private class Entry(val id: Long, val content: @Composable () -> Unit)
    private val stack = mutableStateListOf<Entry>()
    private var next = 0L

    val depth get() = stack.size
    fun push(content: @Composable () -> Unit) { stack += Entry(next++, content) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
    fun popToRoot() { stack.clear() }

    @Composable
    fun Host(root: @Composable () -> Unit) {
        CompositionLocalProvider(LocalPages provides this) {
            BackHandler(enabled = stack.isNotEmpty()) { pop() }
            val top = stack.lastOrNull()
            AnimatedContent(
                targetState = top,
                transitionSpec = {
                    val forward = (targetState?.id ?: -1) > (initialState?.id ?: -1)
                    if (forward) slideInHorizontally { it } togetherWith slideOutHorizontally { -it / 4 } + fadeOut()
                    else fadeIn() togetherWith slideOutHorizontally { it }
                },
                label = "pages",
            ) { e -> if (e == null) root() else Box(Modifier.fillMaxSize().background(C.char950)) { e.content() } }
        }
    }
}

val LocalPages = staticCompositionLocalOf { Pages() }

/** A bottom sheet in the app's colours (Swift .sheet). Full height by default. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onDismiss: () -> Unit, skipPartial: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartial)
    val pages = remember { Pages() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = C.char850, contentColor = C.creme,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f)) {
        CompositionLocalProvider(LocalPages provides pages) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding(), content = content)
        }
    }
}

/** A page over everything (Swift .fullScreenCover). The back gesture closes it. */
@Composable
fun FullScreen(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pages = remember { Pages() }
        Box(Modifier.fillMaxSize().background(C.char950)) { pages.Host { content() } }
    }
}
