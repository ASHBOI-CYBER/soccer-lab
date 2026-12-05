package com.skillerai.soccerlab.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.MainActivity
import com.skillerai.soccerlab.core.Account
import kotlinx.coroutines.launch

private fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/**
 * One tap makes the account (Swift: the `AppleSignIn` view): "Continue with Google" (Credential Manager) and
 * "Continue with Apple" (browser). Errors show under the buttons.
 *  - onStart: a sign-in sheet is opening (the account page's ball animates in between).
 *  - onCancel: it was closed without signing in.
 *  - onDone: signed in (Onboarding: the account page then goes into the app).
 *  - onNames: Google's given / family name, to fill the player's name when it is empty.
 *  - afterSignIn: runs after RevenueCat / PostHog know the account and before onDone: the caller pulls the backup,
 *    calls Account.refresh(profile) and pushes the backup (Swift: Backup.pull, Team.refresh, Backup.push).
 */
@Composable
fun SignInButtons(
    modifier: Modifier = Modifier,
    onStart: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    onDone: (() -> Unit)? = null,
    onNames: (given: String, family: String) -> Unit = { _, _ -> },
    afterSignIn: suspend () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var waitingApple by remember { mutableStateOf(false) }

    // Apple comes back through MainActivity (soccerlab://login): the account exists then
    LaunchedEffect(Account.signedIn) {
        if (waitingApple && Account.signedIn) {
            waitingApple = false
            afterSignIn()
            busy = false
            onDone?.invoke()
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ProviderButton("Continue with Google", Color.White, Color.Black, !busy, mark = { GoogleMark() }) {
            val act = context.activity() ?: MainActivity.current ?: return@ProviderButton
            busy = true
            onStart?.invoke()
            scope.launch {
                val ok = Account.signInWithGoogle(act, onNames)
                if (ok) { afterSignIn(); onDone?.invoke() } else onCancel?.invoke()
                busy = false
            }
        }
        ProviderButton("Continue with Apple", Color.Black, Color.White, !busy, mark = { AppleMark() }) {
            busy = true
            waitingApple = true
            onStart?.invoke()
            Account.signInWithApple(context)
        }
        Account.error?.let {
            T(it, F.round(13f, W.semibold), C.gold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ProviderButton(text: String, face: Color, label: Color, enabled: Boolean, mark: @Composable () -> Unit, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.fillMaxWidth().height(58.dp).clip(shape).background(face).border(1.dp, C.line, shape)
            .press(Haptic.release) { if (enabled) onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark()
        Spacer(Modifier.size(10.dp))
        T(text, F.system(17f, W.semibold), if (enabled) label else C.muted, maxLines = 1)
    }
}

/** The Google "G" (a round white badge with a blue G; drawn with text so no image file is needed). */
@Composable
private fun GoogleMark() {
    Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White).border(1.dp, Color(0xFFDADCE0), CircleShape), contentAlignment = Alignment.Center) {
        T("G", F.system(15f, W.heavy), Color(0xFF4285F4), verbatim = true)
    }
}

@Composable
private fun AppleMark() {
    Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        T("A", F.system(14f, W.heavy), Color.Black, verbatim = true)
    }
}
