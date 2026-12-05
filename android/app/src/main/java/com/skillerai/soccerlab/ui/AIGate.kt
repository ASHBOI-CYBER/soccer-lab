package com.skillerai.soccerlab.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skillerai.soccerlab.core.AIConsent
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.Legal
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf

/** The one-time yes, before anything goes to the AI company (Swift: AIConsentCard). */
@Composable
fun AIConsentCard(onNo: () -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().background(C.char800, shape).border(1.dp, C.line, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        T("Before you start", F.system(17f, W.bold), C.creme)
        T(AIConsent.text, F.round(14f, W.medium), C.creme2)
        T("How your data is used", F.round(14f, W.semibold), C.brandHi, Modifier.press { Legal.openPrivacy(context) })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GameButton("Not now", Modifier.weight(1f), tint = Tint.charcoal, onClick = onNo)
            GameButton("I agree", Modifier.weight(1f), tint = Tint.brand, feel = Haptic.latch) { AIConsent.set(true) }
        }
    }
}

/**
 * Signed in, then the one-time yes, then `content` (Swift: AIGate).
 * `what`: "AI film reviews", "food scans", "nutrition plans". `afterSignIn` as in SignInButtons (the backup).
 */
@Composable
fun AIGate(
    what: String,
    onNo: () -> Unit,
    afterSignIn: suspend () -> Unit = {},
    onNames: (given: String, family: String) -> Unit = { _, _ -> },
    content: @Composable () -> Unit,
) {
    if (!Account.signedIn) {
        Column(
            Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(18.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            T(
                trf("Sign in to use %s. It keeps your daily allowance fair.", tr(what)), F.round(15f, W.semibold), C.creme2,
                Modifier.widthIn(max = 600.dp), align = TextAlign.Center, verbatim = true,
            )
            SignInButtons(afterSignIn = afterSignIn, onNames = onNames)
        }
    } else if (!AIConsent.given) {
        AIConsentCard(onNo)
    } else {
        content()
    }
}
