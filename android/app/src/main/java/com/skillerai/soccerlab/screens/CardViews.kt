package com.skillerai.soccerlab.screens

// Pieces the Profile tab (ProfileViews.kt) pushes: Settings and its plan card. (Swift CardViews.swift also holds the
// old spider-chart card PlayerRadarCard, StatTile/StatBar/StatDetail for the six card stats - only reachable from debug
// routes - and the DEBUG test pickers: none of those are on a live screen, so they are not ported.)
//
// SETTINGS (2026-11-08): a plan card at the top (gold LIFETIME / blue subscription / plain MEMBER), then YOU, TRAINING,
// APP, SPREAD THE WORD, HELP and (signed in) ACCOUNT. A subscription card is a button with an arrow: the "why are you
// leaving?" flow (CancelFlow) before Google Play's own cancel page. Android changes from iOS: Language is a row here
// (iOS sends the player to the iPhone Settings), "Redeem an App Store code" is gone, Billing opens Google Play's
// subscriptions page.
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.Legal
import com.skillerai.soccerlab.core.PayID
import com.skillerai.soccerlab.core.Purchases
import com.skillerai.soccerlab.core.Reminders
import com.skillerai.soccerlab.core.refreshFromPlan
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.ui.BallGlyph
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LocalPages
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.ScreenTitle
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val POSITIONS = listOf("GK", "CB", "LB", "RB", "LWB", "RWB", "CDM", "CM", "CAM", "LM", "RM", "LW", "RW", "ST")
private const val PLAY_PAGE = "https://play.google.com/store/apps/details?id=com.skillerai.soccerlab"
private val DANGER = Color(0xFFFF453A)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsView() {
    val store = AppStore.shared
    val pages = LocalPages.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val a = store.answers

    var haptics by remember { mutableStateOf(Haptics.enabled) }
    var cancelling by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var deleteResult by remember { mutableStateOf<Boolean?>(null) }
    var restoring by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }
    var photoMenu by remember { mutableStateOf(false) }
    var remindersBlocked by remember { mutableStateOf(false) }
    // The toggle flips at once; rolled back if Android says no.
    var remindersOn by remember { mutableStateOf(store.answers.notify == true && !Reminders.denied(context)) }
    val pickPhoto = rememberAvatarPicker()
    val askNotifications = Reminders.rememberAsk { ok ->
        store.answers = store.answers.copy(notify = ok)
        remindersOn = ok
        if (ok) Reminders.refreshFromPlan(context) else remindersBlocked = true
    }

    // the plan you're on
    val owned = Purchases.owned
    val plan = when {
        PayID.lifetime in owned || PayID.lifetimeOff in owned || Account.freeForLife -> PlanKind.lifetime
        PayID.yearly in owned || PayID.yearlyNoTrial in owned || PayID.stay in owned || PayID.yearlyOff in owned -> PlanKind.yearly
        PayID.monthly in owned || PayID.monthlyOff in owned -> PlanKind.monthly
        PayID.weekly in owned -> PlanKind.weekly
        Account.onTrial -> PlanKind.trial
        else -> PlanKind.member
    }
    // When the subscription renews (or ends, if auto-renew is off).
    val entitlement = Purchases.entitlement
    val expires = entitlement?.expirationDate?.time
    val ends: Long? = if (plan == PlanKind.trial) Account.trialUntil else if (entitlement != null && entitlement.isActive) expires else null
    val renews = if (plan == PlanKind.trial) false else if (entitlement != null && entitlement.isActive && expires != null) entitlement.willRenew else true
    LaunchedEffect(Unit) { Purchases.refresh() }

    Page {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle("SETTINGS", onBack = { pages.pop() })
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                PlanCard(plan, ends, renews) { if (renews) cancelling = true else Legal.openManageSubscription(context) }
                Group("YOU") {
                    Box {
                        SettingRow("camera.fill", "Photo", modifier = Modifier.combinedClickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null,
                            onClick = { pickPhoto() }, onLongClick = { if (store.avatar != null) photoMenu = true },
                        )) {
                            Avatar(34.dp); Chevron()
                        }
                        DropdownMenu(expanded = photoMenu, onDismissRequest = { photoMenu = false }) {
                            DropdownMenuItem(text = { T("Remove photo", F.round(16f), DANGER) }, onClick = { photoMenu = false; store.setAvatar(null) })
                        }
                    }
                    Line()
                    SettingRow("person.fill", "Name", modifier = Modifier.press(Haptic.release) { editName = true }) {
                        T(fullName(), F.round(16f, W.medium), C.muted, Modifier.weight(1f, fill = false), maxLines = 1, verbatim = true); Chevron()
                    }
                    Line()
                    PickRow("mappin.and.ellipse", "Position", a.position, POSITIONS,
                        label = { p -> Library.shared.positions[p]?.let { "$p · $it" } ?: p }) { store.answers = store.answers.copy(position = it) }
                    Line()
                    PickRow("figure.stand", "Gender", a.gender, listOf("Male", "Female", "Prefer not to say")) { store.answers = store.answers.copy(gender = it) }
                    Line()
                    PickRow("shoeprints.fill", "Strong foot", a.foot, listOf("Right", "Left", "Both")) { store.answers = store.answers.copy(foot = it) }
                }
                Group("TRAINING") {
                    SettingRow("checkmark.seal.fill", "Logged sessions", modifier = Modifier.press(Haptic.release) { pages.push { LoggedPage() } }) {
                        T("${store.completions.size}", F.round(16f, W.medium), C.muted, verbatim = true); Chevron()
                    }
                    Line()
                    SettingRow("bell.fill", "Training reminders") {
                        Switch(
                            checked = remindersOn,
                            onCheckedChange = { on ->
                                Haptics.play(Haptic.latch)
                                if (on) askNotifications()
                                else {
                                    Reminders.turnOff(context)
                                    store.answers = store.answers.copy(notify = false)
                                    remindersOn = false
                                }
                            },
                            colors = switchColors(),
                        )
                    }
                }
                Group("APP") {
                    SettingRow("iphone.radiowaves.left.and.right", "Haptics") {
                        Switch(checked = haptics, onCheckedChange = { v ->
                            haptics = v
                            Haptics.enabled = v
                            if (v) Haptics.play(Haptic.latch)
                        }, colors = switchColors())
                    }
                    Line()
                    PickRow("globe", "Language", Lang.code, Lang.all.map { it.first }, label = { c -> Lang.all.firstOrNull { it.first == c }?.second ?: c }, verbatimValue = true) {
                        Lang.use(it)
                    }
                }
                Group("SPREAD THE WORD") {
                    SettingRow("person.2.wave.2.fill", "Invite a friend", modifier = Modifier.press(Haptic.release) { shareApp(context) }) { Chevron(out = true) }
                    Line()
                    SettingRow("star.fill", "Rate Soccer Lab", modifier = Modifier.press(Haptic.release) { rateApp(context) }) { Chevron(out = true) }
                }
                Group("HELP") {
                    SettingRow("envelope.fill", "Email support", modifier = Modifier.press(Haptic.release) { Legal.emailSupport(context) }) { Chevron(out = true) }
                    Line()
                    SettingRow("creditcard.fill", "Billing & subscription", modifier = Modifier.press(Haptic.release) { Legal.openManageSubscription(context) }) { Chevron() }
                    Line()
                    SettingRow("arrow.clockwise", "Restore purchases", modifier = Modifier.press(Haptic.release) {
                        if (!restoring) {
                            restoring = true
                            scope.launch { Purchases.restore(); restoring = false }
                        }
                    }) {
                        if (restoring) CircularProgressIndicator(Modifier.size(20.dp), color = C.brandHi, strokeWidth = 2.dp)
                    }
                    Line()
                    SettingRow("hand.raised.fill", "Privacy", modifier = Modifier.press(Haptic.release) { Legal.openPrivacy(context) }) { Chevron(out = true) }
                    Line()
                    SettingRow("doc.text.fill", "Terms", modifier = Modifier.press(Haptic.release) { Legal.openTerms(context) }) { Chevron(out = true) }
                }
                if (Account.signedIn) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Group("ACCOUNT") {
                            SettingRow("trash.fill", "Delete account", danger = true, modifier = Modifier.press(Haptic.release) { if (!deleting) confirmDelete = true }) {
                                if (deleting) CircularProgressIndicator(Modifier.size(20.dp), color = DANGER, strokeWidth = 2.dp)
                            }
                        }
                        T(
                            "Deletes your profile, your leaderboard entry and your backup. Cancel your subscription from your plan at the top.",
                            F.round(13f), C.muted, Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (cancelling) Sheet(onDismiss = { cancelling = false }) {
        CancelFlow(onDismiss = { cancelling = false; scope.launch { Purchases.refresh() } }, plan = plan.name)
    }
    if (editName) NameDialog { editName = false }
    if (remindersBlocked) AlertDialog(
        onDismissRequest = { remindersBlocked = false },
        title = { T("Reminders are off", F.round(20f, W.bold), C.creme) },
        text = { T("Turn on notifications for Soccer Lab in the phone's Settings, then switch this back on.", F.round(15f), C.muted) },
        confirmButton = { TextButton({ remindersBlocked = false; openNotificationSettings(context) }) { Text(tr("Open Settings")) } },
        dismissButton = { TextButton({ remindersBlocked = false }) { Text(tr("Cancel")) } },
        containerColor = C.char800,
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { T("Delete your account?", F.round(20f, W.bold), C.creme) },
        text = { T("This can't be undone. Your profile, leaderboard entry and backup are deleted. Training on this phone stays.", F.round(15f), C.muted) },
        confirmButton = {
            TextButton({
                confirmDelete = false
                deleting = true
                scope.launch { deleteResult = Account.deleteAccount(); deleting = false }
            }) { Text(tr("Delete account"), color = DANGER) }
        },
        dismissButton = { TextButton({ confirmDelete = false }) { Text(tr("Cancel")) } },
        containerColor = C.char800,
    )
    deleteResult?.let { ok ->
        AlertDialog(
            onDismissRequest = { deleteResult = null },
            title = { T(if (ok) "Account deleted" else "Couldn't delete your account", F.round(20f, W.bold), C.creme) },
            text = {
                T(
                    if (ok) "Your account and its data are gone. Don't forget to cancel your subscription in Google Play if you have one."
                    else trf("Check your signal and try again, or email %s and we'll delete it for you.", Legal.supportEmail),
                    F.round(15f), C.muted, verbatim = !ok,
                )
            },
            confirmButton = { TextButton({ deleteResult = null }) { Text(tr("OK")) } },
            containerColor = C.char800,
        )
    }
}

// MARK: Android actions

private fun startIntent(context: Context, intent: Intent) {
    try { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) { }
}

private fun shareApp(context: Context) {
    val text = tr("Train with me on Soccer Lab, the AI football training app.") + " " + PLAY_PAGE
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startIntent(context, Intent.createChooser(send, null))
}

private fun rateApp(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.skillerai.soccerlab")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        startIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_PAGE)))
    }
}

private fun openNotificationSettings(context: Context) {
    startIntent(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
}

// MARK: building blocks

@Composable
private fun switchColors() = SwitchDefaults.colors(checkedTrackColor = C.brand, checkedThumbColor = Color.White, uncheckedTrackColor = C.char600, uncheckedThumbColor = Color.White, uncheckedBorderColor = C.char600)

@Composable
private fun Line() {
    Box(Modifier.fillMaxWidth().padding(start = 58.dp).height(1.dp).background(C.creme.copy(alpha = 0.06f)))
}

@Composable
private fun Group(title: String, rows: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T(title, F.round(13f, W.heavy).copy(letterSpacing = 1.6.sp), C.creme2, Modifier.padding(horizontal = 6.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(C.char800, C.char850)))
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) { rows() }
    }
}

/** One settings row: an icon tile, a title, and whatever sits on the right. */
@Composable
private fun SettingRow(icon: String, title: String, danger: Boolean = false, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(
                if (danger) Brush.linearGradient(listOf(DANGER.copy(alpha = 0.15f), DANGER.copy(alpha = 0.15f)))
                else Brush.radialGradient(listOf(C.brand.copy(alpha = 0.38f), C.brand.copy(alpha = 0.10f))),
            ),
            contentAlignment = Alignment.Center,
        ) { Icon(profileIcon(icon), null, tint = if (danger) DANGER else C.brandHi, modifier = Modifier.size(17.dp)) }
        T(title, F.round(17f, W.semibold), if (danger) DANGER else C.creme, Modifier.weight(1f), maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = trailing)
    }
}

@Composable
private fun Chevron(out: Boolean = false) {
    Icon(if (out) profileIcon("arrow.up.right") else Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(15.dp))
}

/** A row that opens a menu of choices. */
@Composable
private fun PickRow(
    icon: String, title: String, value: String?, options: List<String>,
    label: (String) -> String = { it }, verbatimValue: Boolean = false, set: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        SettingRow(icon, title, modifier = Modifier.press(Haptic.release) { open = true }) {
            T(
                if (value == null) tr("Pick") else if (verbatimValue) label(value) else tr(label(value)),
                F.round(16f, W.medium), if (value == null) C.brand else C.muted, Modifier.weight(1f, fill = false), maxLines = 1, verbatim = true,
            )
            Icon(Icons.Filled.UnfoldMore, null, tint = C.muted, modifier = Modifier.size(15.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (o in options) {
                DropdownMenuItem(
                    text = { T(label(o), F.round(16f), C.creme, verbatim = verbatimValue) },
                    trailingIcon = { if (o == value) Icon(Icons.Filled.Check, null, tint = C.brand) },
                    onClick = { open = false; set(o); Haptics.play(Haptic.latch) },
                )
            }
        }
    }
}

// MARK: the plan you're on

enum class PlanKind(val label: String) {
    lifetime("LIFETIME"), yearly("YEARLY"), monthly("MONTHLY"), weekly("WEEKLY"), trial("FREE WEEK"), member("MEMBER");

    val subscription: Boolean get() = this == yearly || this == monthly || this == weekly
}

private fun shortDate(ms: Long): String =
    DateTimeFormatter.ofPattern("MMM d", Lang.locale).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

/**
 * The hero at the top of Settings: gold for Lifetime, blue for a subscription (a button with an arrow: the cancel
 * flow), a plain soft surface for a free week / member. Borderless like the Sessions tab.
 */
@Composable
fun PlanCard(plan: PlanKind, ends: Long?, renews: Boolean, open: () -> Unit) {
    val colored = plan.subscription || plan == PlanKind.lifetime
    val ink = if (plan == PlanKind.lifetime) C.goldInk else C.brandInk
    val d = ends?.let { shortDate(it) }
    val line = when (plan) {
        PlanKind.lifetime ->
            if (Account.freeForLife && PayID.lifetime !in Purchases.owned) tr("Free for life with a code. Yours forever.") else tr("Paid once. Yours forever.")
        PlanKind.yearly, PlanKind.monthly, PlanKind.weekly -> {
            val price = Purchases.price(if (plan == PlanKind.yearly) PayID.yearly else if (plan == PlanKind.weekly) PayID.weekly else PayID.monthly)
            val per = trf(if (plan == PlanKind.yearly) "%s a year" else if (plan == PlanKind.weekly) "%s a week" else "%s a month", price)
            if (d == null) per else if (renews) per + " · " + trf("renews %s", d) else trf("Ends %s · won't renew", d)
        }
        PlanKind.trial -> if (d != null) trf("Free until %s", d) else tr("Free from your team")
        PlanKind.member -> tr("Every drill, every session.")
    }
    val shape = RoundedCornerShape(26.dp)
    val fill = when {
        plan == PlanKind.lifetime -> Brush.linearGradient(listOf(C.goldHi, C.gold, C.goldMid))
        plan.subscription -> Brush.linearGradient(listOf(C.brandHi, C.brand, C.brandMid))
        else -> Brush.verticalGradient(listOf(C.char800, C.char850))
    }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(fill)
            .then(if (plan.subscription) Modifier.press(Haptic.pop, open).semantics { contentDescription = tr("Manage or cancel your plan") } else Modifier)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // the app icon, drawn (no art files on Android)
        Box(
            Modifier.size(70.dp).clip(RoundedCornerShape(17.dp)).background(Brush.verticalGradient(listOf(C.brand, C.brandMid))),
            contentAlignment = Alignment.Center,
        ) { BallGlyph(44.dp) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            T("SOCCER LAB", F.round(13f, W.bold).copy(letterSpacing = 1.4.sp), if (colored) ink.copy(alpha = 0.8f) else C.brand, maxLines = 1)
            Disp(plan.label, size = 36f, color = Color.White)
            T(line, F.round(15f, W.semibold), if (colored) ink else C.muted, maxLines = 1, verbatim = true)
        }
        if (plan.subscription) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.ChevronRight, null, tint = ink, modifier = Modifier.size(22.dp))
            }
        }
    }
}
