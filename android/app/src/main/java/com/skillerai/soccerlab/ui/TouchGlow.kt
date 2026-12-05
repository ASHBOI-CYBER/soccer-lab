package com.skillerai.soccerlab.ui

// Team look (2026-10-26, notes/26 "v3"): a soft BLUE GRADIENT that follows your finger. Touch a card and the light
// drifts toward the fingertip and eases back when you let go; the code keypad uses the same light. Used on the
// join-code sheets only (UI/TouchGlow.swift); the rest of the app keeps its flat game cards.
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.tr
import androidx.compose.ui.text.TextStyle

/**
 * The page's blue gradient: soft light that is always there (it breathes slowly) and, when you touch the page, drifts
 * toward your finger in one smooth shift (never a hard follow), then eases back when you let go.
 */
fun Modifier.pageGlow(): Modifier = composed {
    var down by remember { mutableStateOf(false) }
    var pull by remember { mutableStateOf(Offset.Zero) }   // -0.5..0.5 across the page
    val eased by animateOffsetAsState(pull, tween(if (down) 1800 else 3000, easing = FastOutSlowInEasing), label = "pull")
    val breathe by rememberInfiniteTransition(label = "breathe").animateFloat(
        -1f, 1f, infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b",
    )
    this
        .pointerInput(Unit) {
            // watch the finger without taking it from the buttons underneath
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    val p = e.changes.firstOrNull()
                    if (p != null && p.pressed) {
                        down = true
                        pull = Offset(p.position.x / size.width.coerceAtLeast(1) - 0.5f, p.position.y / size.height.coerceAtLeast(1) - 0.5f)
                    } else if (down) {
                        down = false
                        pull = Offset.Zero
                    }
                }
            }
        }
        .drawBehind {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            fun blob(x: Float, y: Float, color: Color, r: Float, k: Float) {
                val cx = x + eased.x * k + breathe * 0.04f
                val cy = y + eased.y * k - breathe * 0.03f
                drawRect(
                    Brush.radialGradient(
                        listOf(color, color.copy(alpha = color.alpha * 0.35f), Color.Transparent),
                        center = Offset(cx * w, cy * h), radius = w * r,
                    ),
                )
            }
            blob(0.15f, 0.06f, C.brand.copy(alpha = 0.30f), 1.0f, 0.6f)
            blob(0.95f, 0.50f, C.brandMid.copy(alpha = 0.20f), 0.9f, 0.5f)
            blob(0.25f, 0.98f, C.brand.copy(alpha = 0.16f), 0.9f, 0.4f)
        }
}

// MARK: - the code entry

/** Six boxes + a numbers keypad (1-9, paste, 0, delete) bound to `code`. No system keyboard. */
@Composable
fun CodeEntry(code: String, onCodeChange: (String) -> Unit, modifier: Modifier = Modifier, keypad: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(remember { MutableInteractionSource() }, indication = null) { open = true }
                .semantics { contentDescription = tr("Code") + " " + code.toList().joinToString(" ") },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (i in 0 until 6) {
                CodeBox(
                    ch = if (i < code.length) code[i].toString() else "",
                    active = open && i == minOf(code.length, 5) && code.length < 6,
                    filled = code.length == 6,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        AnimatedVisibility(
            visible = keypad && open,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
        ) { Keypad(code, onCodeChange) }
    }
}

@Composable
private fun CodeBox(ch: String, active: Boolean, filled: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val edge by animateColorAsState(
        if (active) C.brand else if (ch.isEmpty()) C.charInk else C.brand.copy(alpha = if (filled) 0.9f else 0.55f), label = "edge",
    )
    Box(
        modifier.height(58.dp)
            .then(if (active) Modifier.shadow(8.dp, shape, ambientColor = C.brand.copy(alpha = 0.35f), spotColor = C.brand.copy(alpha = 0.35f)) else Modifier)
            .clip(shape)
            .background(
                if (ch.isEmpty()) Brush.verticalGradient(listOf(C.char950, C.char950))
                else Brush.verticalGradient(listOf(C.brand.copy(alpha = 0.30f), C.brandMid.copy(alpha = 0.10f))),
            )
            .border(if (active) 2.5.dp else 2.dp, edge, shape),
        contentAlignment = Alignment.Center,
    ) {
        T(ch, TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace), C.creme, verbatim = true, maxLines = 1, align = TextAlign.Center)
        if (ch.isEmpty()) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp).width(14.dp).height(3.dp).background(if (active) C.brand else C.char700, CircleShape))
        }
    }
}

private enum class KeyKind { Digit, Paste, Delete }
private class Key(val kind: KeyKind, val digit: String = "")

@Composable
private fun Keypad(code: String, onCodeChange: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    val rows = listOf(
        listOf(Key(KeyKind.Digit, "1"), Key(KeyKind.Digit, "2"), Key(KeyKind.Digit, "3")),
        listOf(Key(KeyKind.Digit, "4"), Key(KeyKind.Digit, "5"), Key(KeyKind.Digit, "6")),
        listOf(Key(KeyKind.Digit, "7"), Key(KeyKind.Digit, "8"), Key(KeyKind.Digit, "9")),
        listOf(Key(KeyKind.Paste), Key(KeyKind.Digit, "0"), Key(KeyKind.Delete)),
    )
    fun enabled(k: Key) = when (k.kind) {
        KeyKind.Digit -> code.length < 6
        KeyKind.Delete -> code.isNotEmpty()
        KeyKind.Paste -> code.isEmpty() && clipboard.hasText()
    }
    fun press(k: Key) {
        when (k.kind) {
            KeyKind.Digit -> if (code.length < 6) { onCodeChange(code + k.digit); Haptics.play(Haptic.stud) }
            KeyKind.Delete -> if (code.isNotEmpty()) { onCodeChange(code.dropLast(1)); Haptics.play(Haptic.unlatch) }
            KeyKind.Paste -> clipboard.getText()?.text?.let { onCodeChange(Account.clean(it)); Haptics.play(Haptic.latch) }
        }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.char950.copy(alpha = 0.35f)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (row in rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in row) KeyCap(k, enabled(k), Modifier.weight(1f)) { press(k) }
            }
        }
    }
}

/** One key. It sinks a little under your finger and fires on release (if you're still on it). */
@Composable
private fun KeyCap(key: Key, enabled: Boolean, modifier: Modifier = Modifier, tap: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    var down by remember { mutableStateOf(false) }
    val s by androidx.compose.animation.core.animateFloatAsState(if (down) 0.94f else 1f, spring(0.55f, 900f), label = "key")
    val label = when (key.kind) {
        KeyKind.Digit -> key.digit
        KeyKind.Delete -> tr("Delete")
        KeyKind.Paste -> tr("Paste code")
    }
    Box(
        modifier.height(50.dp).scale(s)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(C.char700, C.char800)))
            .then(if (down) Modifier.background(Color.White.copy(alpha = 0.08f)) else Modifier)
            .border(2.dp, C.charInk, shape)
            .alpha(if (enabled) 1f else 0.35f)
            .semantics { contentDescription = label }
            .pointerInput(enabled) {
                detectTapGestures(onPress = {
                    if (enabled) down = true
                    val inside = tryAwaitRelease()
                    down = false
                    if (enabled && inside) tap()
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        when (key.kind) {
            KeyKind.Digit -> T(key.digit, TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold), C.creme, verbatim = true)
            KeyKind.Delete -> Icon(Icons.AutoMirrored.Filled.Backspace, null, tint = C.creme2, modifier = Modifier.size(20.dp))
            KeyKind.Paste -> Icon(Icons.Filled.ContentPaste, null, tint = C.creme2, modifier = Modifier.size(18.dp))
        }
    }
}

