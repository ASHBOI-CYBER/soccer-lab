package com.skillerai.soccerlab.onboarding

// The onboarding flow, native: one screen per step, answers save as you go (AppStore.answers).
// v3 (2026-11-08): only name, position, gender, strong foot, what do you want most, where did you find us,
// notifications, account, an optional profile-photo popup, then the app. The old long flow is gone. The "team" step is
// off (TEAMS_ON is false). On Android the account step uses SignInButtons (Google + Apple) and the first page is the
// language. Port of Onboarding/OnboardingFlow.swift.
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.SolidColor
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.Analytics
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.Purchases
import com.skillerai.soccerlab.core.Reminders
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.Answers
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Backup
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.ui.AppBackground
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.CodeEntry
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.Dock
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.SignInButtons
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.press
import com.skillerai.soccerlab.core.Account as Acct
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

enum class OBStep(val raw: String) {
    language("language"), welcome("welcome"), agree("agree"), nameStep("name"), position("position"), gender("gender"),
    foot("foot"), body("body"), level("level"), routine("routine"), goal("goal"), fuel("fuel"), wants("wants"),
    source("source"), team("team"), notify("notify"), account("account"), build("build"), ready("ready");

    /** Name shown in Settings, Test onboarding. */
    val label: String
        get() = when (this) {
            language -> "Language"
            foot -> "Strong foot"
            body -> "Age, height, weight"
            level -> "Experience"
            routine -> "Training routine"
            goal -> "Main goal"
            fuel -> "Food goal"
            wants -> "What you want most"
            source -> "Where did you find us"
            team -> "Join a team"
            notify -> "Reminders"
            agree -> "Before you start"
            build -> "Building your plan"
            ready -> "Your plan is ready"
            else -> raw.replaceFirstChar { it.uppercase() }
        }

    companion object {
        /** The steps in order; "Join a team" only while teams are on (TEAMS_ON is false). */
        val allCases: List<OBStep> = listOf(language, welcome, agree, nameStep, position, gender, foot, body, level, routine, goal, fuel, wants, source, notify, account, build, ready)
    }
}

/**
 * The flow. `onFinish` runs after the last page (answers saved, `onboarded` set). TEST MODE (Settings, Test onboarding):
 * `exitTest` set = the flow runs over the app, a BACK TO APP pill sits on top, and finishing just closes it.
 */
@Composable
fun OnboardingFlow(start: OBStep? = null, exitTest: (() -> Unit)? = null, onFinish: () -> Unit = {}) {
    val store = AppStore.shared
    // Paid but quit before making the account: straight back to the account step, not the whole flow again.
    var step by remember { mutableStateOf(start ?: if (!Purchases.freeForNow && Purchases.hasAccess) OBStep.account else OBStep.language) }
    var forward by remember { mutableStateOf(true) }
    val all = OBStep.allCases

    fun go(s: OBStep) {
        if (exitTest == null) OBTrack.left(step, store.answers)
        forward = true
        step = s
    }
    fun next() = go(all[minOf(all.size - 1, all.indexOf(step) + 1)])
    fun back() {
        forward = false
        step = all[maxOf(0, all.indexOf(step) - 1)]
    }
    fun finish() {
        if (exitTest != null) { exitTest(); return }
        Analytics.capture("onboarding_completed", OBTrack.all(store.answers))
        Lab.shared.setBody(from = store.answers)
        store.onboarded = true
        onFinish()
    }

    BackHandler(enabled = all.indexOf(step) > 0) { back() }

    Box(Modifier.fillMaxSize()) {
        AppBackground()
        if (step == OBStep.welcome) MownPitch()
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            AnimatedContent(
                targetState = step,
                modifier = Modifier.widthIn(max = 600.dp).fillMaxHeight(),
                transitionSpec = {
                    // forward = slide in from the right; BACK = a quick crossfade into the previous page
                    if (forward) (slideInHorizontally(spring(dampingRatio = 0.88f, stiffness = 300f)) { it } + fadeIn()) togetherWith
                        (slideOutHorizontally(spring(dampingRatio = 0.88f, stiffness = 300f)) { -it } + fadeOut())
                    else fadeIn(tween(300)) togetherWith fadeOut(tween(300))
                },
                label = "onboarding",
            ) { s ->
                val ctx = OBContext(s, { next() }, { back() }, { go(it) }, { finish() }, exitTest != null)
                val n = store.answers.firstName
                when (s) {
                    OBStep.language -> LanguageStep(ctx)
                    OBStep.welcome -> Welcome(ctx)
                    OBStep.nameStep -> NameStep(ctx)
                    OBStep.position -> PositionStep(ctx)
                    OBStep.gender -> PickStep(ctx, trf("Tell us about you, %s", n), null, listOf("Male", "Female", "Prefer not to say"), { it.gender }, { a, v -> a.copy(gender = v) })
                    OBStep.foot -> PickStep(ctx, "Which is your strong foot?", null, listOf("Right", "Left", "Both"), { it.foot }, { a, v -> a.copy(foot = v) })
                    OBStep.body -> BodyStep(ctx)
                    OBStep.level -> PickStep(ctx, "What level do you play at?", "So your drills start at the right level.",
                        listOf("Just for fun", "School team", "Club", "Academy", "College", "Semi-pro +"), { it.level }, { a, v -> a.copy(level = v) })
                    OBStep.routine -> PickStep(ctx, "How often do you train?", "Team practice and training on your own both count.",
                        listOf("1-2 days", "3-4 days", "5-6 days", "Every day"), { it.trainDays }, { a, v -> a.copy(trainDays = v) })
                    OBStep.goal -> PickStep(ctx, trf("What's your main goal, %s?", n), null,
                        listOf("Make my team", "Become a starter", "Get scouted", "Improve my skills", "Get fitter and faster", "Play for fun"), { it.goal }, { a, v -> a.copy(goal = v) })
                    OBStep.fuel -> PickStep(ctx, "What do you want from your food?", "We'll set your calories and protein around it.",
                        listOf("Build muscle", "Stay lean and fast", "More energy for games", "Just eat better"), { it.fuelGoal }, { a, v -> a.copy(fuelGoal = v) })
                    OBStep.wants -> WantsStep(ctx)
                    OBStep.source -> PickStep(ctx, "Where did you find us?", null, listOf("TikTok", "Instagram", "YouTube", "A friend", "Play Store", "Other"),
                        { it.source }, { a, v -> a.copy(source = v) }, icon = { SourceLogo(it) })
                    OBStep.team -> {}
                    OBStep.agree -> AgreeStep(ctx)
                    OBStep.notify -> NotifyStep(ctx)
                    OBStep.build -> BuildPlanStep(ctx)
                    OBStep.ready -> PlanReadyStep(ctx)
                    OBStep.account -> AccountStep(ctx)
                }
            }
        }
        if (exitTest != null) {
            Row(
                Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 110.dp)
                    .press(Haptic.unlatch) { exitTest() }
                    .background(C.gold, CircleShape).padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Close, null, tint = C.char950, modifier = Modifier.size(14.dp))
                T("BACK TO APP", F.round(14f, W.bold), C.char950)
            }
        }
    }
}

class OBContext(
    val step: OBStep,
    val next: () -> Unit,
    val back: () -> Unit,
    val go: (OBStep) -> Unit,
    val finish: () -> Unit,
    /** Settings, Test onboarding: pages that skip themselves for a real player (the account page when you're already signed in) stay open. */
    val testing: Boolean = false,
)

// MARK: - shell

@Composable
fun OBShell(
    ctx: OBContext,
    title: String,
    showsBack: Boolean = true,
    sub: String? = null,
    cta: String? = "Continue",
    canNext: Boolean = true,
    onNext: (() -> Unit)? = null,
    scrolls: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val all = OBStep.allCases
    val progress = (all.indexOf(ctx.step).coerceAtLeast(0)).toFloat() / max(1, all.size - 1)
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().then(if (cta == null) Modifier.navigationBarsPadding() else Modifier)) {
        // back, and how far through the questions you are
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (showsBack) SlowBack(ctx.back)
            ProgressBar(progress, Modifier.weight(1f).padding(end = 8.dp).then(if (showsBack) Modifier else Modifier.padding(vertical = 21.dp)))
        }
        val inner: @Composable ColumnScope.() -> Unit = {
            T(title, F.system(26f, W.bold), C.creme, Modifier.padding(top = 18.dp))
            if (sub != null) T(sub, F.round(16f, W.medium), C.muted, Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(22.dp))
            content()
        }
        if (scrolls) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp), content = inner)
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp), content = inner)
        }
        if (cta != null) {
            Dock { GameButton(cta, large = true, enabled = canNext) { (onNext ?: ctx.next)() } }
        }
    }
}

/** One-answer question. */
@Composable
fun PickStep(
    ctx: OBContext,
    title: String,
    sub: String? = null,
    options: List<String>,
    get: (Answers) -> String?,
    set: (Answers, String) -> Answers,
    icon: (@Composable (String) -> Unit)? = null,
) {
    val store = AppStore.shared
    OBShell(ctx, title, sub = sub, canNext = get(store.answers) != null) {
        Options(options, get(store.answers), icon = icon) { store.answers = set(store.answers, it) }
    }
}

// MARK: - act 1

/**
 * The first page: the player picks the app's language before anything else, so the questions and the paywall after
 * them are in it. The phone's language is ticked to start with; a tap switches the whole app at once (this page too)
 * and it stays that way on every launch (Lang.use).
 */
@Composable
fun LanguageStep(ctx: OBContext) {
    val flags = mapOf("Deutsch" to "🇩🇪", "Nederlands" to "🇳🇱", "Português" to "🇧🇷", "Español" to "🇪🇸", "Français" to "🇫🇷", "Italiano" to "🇮🇹")
    OBShell(ctx, "Choose your language", showsBack = false, sub = "You can change it any time in your phone's Settings.") {
        Options(Lang.all.map { it.second }, Lang.all.firstOrNull { it.first == Lang.code }?.second, verbatim = true,
            icon = { name -> Text(flags[name] ?: "🇬🇧", fontSize = 26.sp) }) { name ->
            val c = Lang.all.firstOrNull { it.second == name }?.first ?: return@Options
            Lang.use(c)
            Purchases.language(c)
        }
    }
}

/** The welcome page's mown pitch. Also drawn edge to edge behind the onboarding column on wide screens. */
@Composable
fun MownPitch() {
    Canvas(Modifier.fillMaxSize()) {
        val h = size.height / 14
        for (i in 0 until 14) {
            drawRect(if (i % 2 == 0) C.hex(0x1668E8) else C.hex(0x125CD4), Offset(0f, i * h), Size(size.width, h + 1f))
        }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), startY = size.height / 2, endY = size.height))
    }
}

@Composable
fun Welcome(ctx: OBContext) {
    var entering by remember { mutableStateOf(false) }
    var signingIn by remember { mutableStateOf(false) }
    val pending = Account.pendingCode
    Box(Modifier.fillMaxSize()) {
        AppBackground()
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(260.dp)) {
                        drawCircle(Brush.radialGradient(listOf(C.brand.copy(alpha = 0.28f), Color.Transparent)), radius = size.width / 2)
                    }
                    IconBall(150.dp)
                }
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = C.creme)) { append("SOCCER ") }
                        withStyle(SpanStyle(color = C.brand)) { append("LAB") }
                    },
                    style = F.system(34f, W.heavy).copy(letterSpacing = 2.sp), modifier = Modifier.padding(top = 18.dp),
                )
                T("Your training, built around how you play.", F.round(17f, W.medium), C.creme2, Modifier.padding(top = 8.dp, start = 28.dp, end = 28.dp), align = TextAlign.Center)
                Column(Modifier.padding(top = 30.dp).padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    WelcomeRow(Icons.Filled.SportsSoccer, "A session every day, made for your position")
                    WelcomeRow(Icons.Filled.Videocam, "Review your clips and get the drills that fix them")
                    WelcomeRow(Icons.Filled.Restaurant, "Nutrition targets and a simple food log")
                }
            }
            Dock(fade = Color.Transparent) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    GameButton("Get started", large = true) { ctx.go(OBStep.agree) }
                    // an invite link's code (or one typed here) waits for the end of onboarding
                    GameButton(
                        pending?.let { trf("Code %s", it) } ?: tr("I have a code"),
                        tint = if (pending == null) Tint.charcoal else Tint.brand,
                        icon = if (pending == null) Icons.Filled.ConfirmationNumber else Icons.Filled.CheckCircle,
                    ) { entering = true }
                    T("I already have an account", F.round(15f, W.semibold), C.muted,
                        Modifier.heightIn(min = 44.dp).wrapContentHeight(Alignment.CenterVertically).press(Haptic.release) { signingIn = true })
                }
            }
        }
    }
    if (entering) InviteCodeSheet(done = { ctx.go(OBStep.nameStep) }, onDismiss = { entering = false })
    if (signingIn) SignBackInSheet(back = { signingIn = false; ctx.finish() }, none = { signingIn = false; ctx.go(OBStep.nameStep) }, onDismiss = { signingIn = false })
}

/** One line of what the app does, on the welcome screen. */
@Composable
private fun WelcomeRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).background(C.brand.copy(alpha = 0.18f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = C.brandHi, modifier = Modifier.size(18.dp))
        }
        T(text, F.round(15f, W.semibold), C.creme, Modifier.weight(1f))
    }
}

/**
 * Welcome, I HAVE AN ACCOUNT: sign in, and the saved player comes back from the cloud backup (Data/Backup): sessions,
 * set log, streak days, stats, photo. No saved player: build one.
 */
@Composable
fun SignBackInSheet(back: () -> Unit, none: () -> Unit, onDismiss: () -> Unit) {
    val found = Backup.found
    LaunchedEffect(found) { if (found == true) back() }
    LaunchedEffect(Unit) {
        // already signed in on this phone: look now
        if (Account.signedIn && Backup.found == null && Backup.pull()) back()
    }
    Sheet(onDismiss, skipPartial = false) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Disp("WELCOME BACK", 34f, modifier = Modifier.padding(top = 8.dp))
            if (found == false) {
                T("No saved player on that account yet. Set one up now.", F.round(16f, W.semibold), C.muted, align = TextAlign.Center)
                GameButton("BUILD MY PLAYER", large = true) { none() }
            } else if (Account.signedIn && found == null) {
                CircularProgressIndicator(Modifier.padding(vertical = 18.dp).size(28.dp), color = C.brand)
                T("Bringing your player back…", F.round(15f, W.semibold), C.muted)
            } else {
                T("Sign in with the same account. Your sessions, streak and stats come right back.", F.round(16f, W.semibold), C.muted, align = TextAlign.Center)
                SignInButtons(afterSignIn = { Backup.pull() })
            }
        }
    }
}

/**
 * First screen, "I HAVE A CODE": paste (or type) the 6-digit code from a creator's link, then build your player. The code
 * waits (Account.pendingCode) and is tied to you after the account.
 */
@Composable
fun InviteCodeSheet(done: () -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf(Account.pendingCode ?: "") }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    Sheet(onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Disp("HAVE A CODE?", 32f, modifier = Modifier.padding(top = 10.dp))
            T("Got a 6-digit code from a creator? Enter it and they get credit when you subscribe. Your price stays the same.",
                F.round(15f, W.semibold), C.creme2, align = TextAlign.Center)
            CodeEntry(code, { code = Account.clean(it) })
            GameButton("Paste", block = false, tint = Tint.charcoal) {
                val digits = (clipboard.getText()?.text ?: "").filter { it.isDigit() }
                if (digits.length >= 6) { code = digits.take(6); Haptics.play(Haptic.latch) }
            }
            Spacer(Modifier.height(24.dp))
            GameButton("CONTINUE", large = true, enabled = code.length == 6) {
                Account.putPending(code)
                Haptics.play(Haptic.goal)
                onDismiss()
                scope.launch { delay(350); done() }
            }
        }
    }
}

@Composable
fun NameStep(ctx: OBContext) {
    val store = AppStore.shared
    val focus = LocalFocusManager.current
    OBShell(ctx, "What's your name?", sub = "So your plan feels like yours.", canNext = store.answers.first.trim().isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Last name back (user, 2026-11-08) but OPTIONAL: only the first name unlocks CONTINUE (notes/38).
            NameField("First name", store.answers.first, 14, ImeAction.Next, { focus.moveFocus(FocusDirection.Down) }) { store.answers = store.answers.copy(first = it) }
            NameField("Last name (optional)", store.answers.last, 18, ImeAction.Done, { focus.clearFocus() }) { store.answers = store.answers.copy(last = it) }
        }
    }
}

@Composable
private fun NameField(placeholder: String, text: String, max: Int, ime: ImeAction, onImeAction: () -> Unit, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    BasicTextField(
        value = text,
        onValueChange = { v ->
            val t = v.take(max)
            if (t != text) Haptics.play(Haptic.stud)
            onChange(t)
        },
        singleLine = true,
        textStyle = F.display(24f).copy(color = C.creme),
        cursorBrush = SolidColor(C.brand),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ime),
        keyboardActions = KeyboardActions(onNext = { onImeAction() }, onDone = { onImeAction() }),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().height(60.dp).background(C.char950, shape).border(1.dp, C.line, shape).padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.isEmpty()) T(placeholder, F.display(24f), C.char600)
                inner()
            }
        },
    )
}

private val SPOTS = listOf(
    Triple("ST", 50f, 13f), Triple("LW", 17f, 21f), Triple("RW", 83f, 21f), Triple("CAM", 50f, 31f), Triple("LM", 13f, 43f),
    Triple("CM", 50f, 46f), Triple("RM", 87f, 43f), Triple("CDM", 50f, 60f), Triple("LWB", 12f, 62f), Triple("RWB", 88f, 62f),
    Triple("LB", 17f, 76f), Triple("CB", 50f, 79f), Triple("RB", 83f, 76f), Triple("GK", 50f, 93f),
)

@Composable
fun PositionStep(ctx: OBContext) {
    val store = AppStore.shared
    OBShell(ctx, trf("Where do you play, %s?", store.answers.firstName)) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                T(store.answers.position, F.system(22f, W.bold), C.brandHi, verbatim = true)
                T(store.answers.positionName, F.round(16f, W.medium), C.creme2, Modifier.weight(1f), verbatim = true)
            }
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(100f / 140f)) {
                val w = maxWidth
                val h = maxHeight
                val shape = RoundedCornerShape(20.dp)
                Canvas(
                    Modifier.fillMaxSize().clip(shape)
                        .background(Brush.verticalGradient(listOf(C.hex(0x0E1420), C.hex(0x070A10))))
                        .border(1.dp, C.line, shape),
                ) { pitchLines(C.brand.copy(alpha = 0.35f)) }
                for ((id, x, y) in SPOTS) {
                    val on = store.answers.position == id
                    Box(
                        Modifier.offset(w * (x / 100f) - 23.dp, h * (y / 100f) - 23.dp).size(46.dp)
                            .press(Haptic.pop) { store.answers = store.answers.copy(position = id) }
                            .then(if (on) Modifier.shadow(10.dp, CircleShape, ambientColor = C.brand.copy(alpha = 0.7f), spotColor = C.brand.copy(alpha = 0.7f)) else Modifier)
                            .background(if (on) C.brand else C.char700, CircleShape)
                            .border(1.dp, if (on) C.brandHi else C.line, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { T(id, F.system(12f, W.semibold), if (on) Color.White else C.creme2, verbatim = true, maxLines = 1) }
                }
            }
        }
    }
}

/** The pitch's lines in a 100 x 140 box scaled to the canvas (Swift: PitchLines). */
private fun DrawScope.pitchLines(color: Color) {
    val sx = size.width / 100f
    val sy = size.height / 140f
    val st = Stroke(1.dp.toPx())
    fun r(x: Float, y: Float, w: Float, h: Float) = Rect(x * sx, y * sy, (x + w) * sx, (y + h) * sy)
    val p = Path().apply {
        addRoundRect(RoundRect(r(4f, 4f, 92f, 132f), CornerRadius(2f * sx, 2f * sy)))
        moveTo(4 * sx, 70 * sy); lineTo(96 * sx, 70 * sy)
        addOval(r(39f, 59f, 22f, 22f))
        addRect(r(24f, 4f, 52f, 19f)); addRect(r(37f, 4f, 26f, 7f))
        addRect(r(24f, 117f, 52f, 19f)); addRect(r(37f, 129f, 26f, 7f))
    }
    drawPath(p, color, style = st)
}

// MARK: - what you want most (social first)

object Wants {
    val all: List<Pair<String, ImageVector>> = listOf(
        "Become a better player" to Icons.Filled.NorthEast,
        "Get fitter and faster" to Icons.Filled.Bolt,
        "Build my confidence" to Icons.Filled.LocalFireDepartment,
        "Make the team" to Icons.Filled.Star,
        "Track my training" to Icons.Filled.BarChart,
    )
    /** The picks that live on the Team tab (off). */
    val socialPicks = setOf("Join my team", "Train with my friends")
    fun social(w: List<String>) = w.any { it in socialPicks }
}

@Composable
fun WantsStep(ctx: OBContext) {
    val store = AppStore.shared
    val picked = store.answers.wants ?: emptyList()
    OBShell(ctx, trf("What do you want most from Soccer Lab, %s?", store.answers.firstName), sub = "Pick all that fit.", canNext = picked.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((w, icon) in Wants.all) {
                val on = w in picked
                val shape = RoundedCornerShape(20.dp)
                Row(
                    Modifier.press(if (on) Haptic.unlatch else Haptic.pop) {
                        store.answers = store.answers.copy(wants = if (on) picked.filter { it != w } else Wants.all.map { it.first }.filter { it == w || it in picked })
                    }
                        .fillMaxWidth().heightIn(min = 66.dp)
                        .obLip(if (on) C.brandLip else C.charInk, 4.dp, 20.dp)
                        .clip(shape)
                        .background(if (on) C.brand.copy(alpha = 0.16f) else C.char800)
                        .border(2.5.dp, if (on) C.brand else C.charInk, shape)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(40.dp).background(if (on) C.brand else C.char700, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    T(w, F.round(18f, W.semibold), C.creme, Modifier.weight(1f))
                    Box(
                        Modifier.size(28.dp).background(if (on) C.brand else C.char950, RoundedCornerShape(8.dp)).border(2.5.dp, if (on) C.brandInk else C.char600, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(13.dp)) }
                }
            }
        }
    }
}

/**
 * Shown instead of the tabs when onboarding is done but there's no access (never paid, sub or team trial ran out).
 * Buying flips Purchases.hasAccess and the app swaps to the tabs on its own.
 */
@Composable
fun PaywallGate() {
    Box(Modifier.fillMaxSize()) {
        AppBackground()
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 600.dp).fillMaxHeight()) { PaywallView(done = {}) }
        }
    }
}

// MARK: - account

/**
 * The last step: CREATE YOUR ACCOUNT. One ball, one title, one button (v5, 2026-11-08). The ball floats while waiting,
 * juggles fast while the account is made, then flies off as "YOU'RE IN!" and the app opens.
 */
@Composable
fun AccountStep(ctx: OBContext) {
    var phase by remember { mutableStateOf(BallPhase.idle) }
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    /** Into the app, once (the button's callback and the signed-in change can both fire). */
    fun signedIn() {
        if (done) return
        done = true
        Haptics.play(Haptic.goal)
        phase = BallPhase.scored
        scope.launch { delay(900); ctx.next() }   // then: building your plan, ready, paywall
    }

    // already signed in: straight on. NOT while testing: you're always signed in then
    LaunchedEffect(Account.signedIn) { if (Account.signedIn && !ctx.testing) signedIn() }

    Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp)) { SlowBack(ctx.back) }
        Spacer(Modifier.weight(1f))
        AccountBall(phase)
        Disp(if (phase == BallPhase.scored) "YOU'RE IN!" else "CREATE YOUR ACCOUNT", 36f, modifier = Modifier.padding(top = 8.dp, start = 20.dp, end = 20.dp))
        T(if (phase == BallPhase.working) "Creating your account…" else "Save your training and your progress.", F.round(16f, W.semibold), C.muted,
            Modifier.padding(top = 8.dp, start = 20.dp, end = 20.dp), align = TextAlign.Center)
        Spacer(Modifier.weight(2f))
        Dock {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SignInButtons(
                    Modifier.alpha(if (phase == BallPhase.scored) 0f else 1f),
                    onStart = { phase = BallPhase.working },
                    onCancel = { phase = BallPhase.idle },
                    onDone = { signedIn() },
                    onNames = { given, family ->
                        val a = AppStore.shared.answers
                        if (a.first.isBlank() && given.isNotBlank()) AppStore.shared.answers = a.copy(first = given.take(14), last = if (a.last.isBlank()) family.take(18) else a.last)
                    },
                    // after sign-in: the saved player comes back, the profile goes up, then this phone's copy (as Swift)
                    afterSignIn = {
                        Backup.pull()
                        Acct.refresh(Backup.profile())
                        Backup.push()
                    },
                )
                if (Account.error == null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Lock, null, tint = C.muted, modifier = Modifier.size(13.dp))
                        T("One tap · No password", F.round(13f, W.semibold), C.muted)
                    }
                }
            }
        }
    }
}

enum class BallPhase { idle, working, scored }

private class BallClock {
    var since = 0L
    var angle0 = 0.0
    var phase = BallPhase.idle
    fun spin(p: BallPhase) = when (p) { BallPhase.idle -> 50.0; BallPhase.working -> 520.0; BallPhase.scored -> 900.0 }
    /** Spin speed changes without jumping: the angle carries over between phases. */
    fun update(now: Long, to: BallPhase) {
        if (since == 0L) since = now
        if (to != phase) {
            angle0 += (now - since) / 1e9 * spin(phase)
            since = now
            phase = to
        }
    }
    fun t(now: Long) = (now - since) / 1e9
}

/**
 * The account page's ball: floats and turns slowly (idle), juggles high and spins fast (working), then shoots up and
 * away (scored). A soft shadow on the grass shrinks as it rises; a blue glow sits behind it.
 */
@Composable
fun AccountBall(phase: BallPhase) {
    var frame by remember { mutableLongStateOf(0L) }
    val clock = remember { BallClock() }
    LaunchedEffect(Unit) { while (true) withFrameNanos { frame = it } }
    fun lift(t: Double) = when (clock.phase) {
        BallPhase.idle -> 10 + abs(sin(t * 2.0)) * 26
        BallPhase.working -> 10 + abs(sin(t * 6.0)) * 70
        BallPhase.scored -> 10 + (minOf(1.0, t / 0.8)).pow(2) * 520
    }
    Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            clock.update(frame, phase)
            val lf = lift(clock.t(frame)).toFloat()
            val centre = Offset(size.width / 2, size.height - 90.dp.toPx() - 170.dp.toPx())
            drawCircle(
                Brush.radialGradient(listOf(C.brand.copy(alpha = if (phase == BallPhase.working) 0.4f else 0.25f), Color.Transparent), centre, 170.dp.toPx()),
                radius = 170.dp.toPx(), center = centre,
            )
            val w = 150.dp.toPx() * max(0.3f, 1 - lf / 260f)
            val a = 0.35f * max(0.15f, 1 - lf / 200f)
            drawOval(Color.Black.copy(alpha = a), Offset(size.width / 2 - w / 2, size.height - 16.dp.toPx()), Size(w, 16.dp.toPx()))
        }
        IconBall(
            150.dp,
            Modifier.graphicsLayer {
                clock.update(frame, phase)
                val t = clock.t(frame)
                val lf = lift(t).toFloat()
                translationY = -(lf + 6) * density
                rotationZ = (clock.angle0 + t * clock.spin(clock.phase)).toFloat()
                val sc = if (phase == BallPhase.scored) max(0.3f, (1 - t / 0.8 * 0.6).toFloat()) else 1f
                scaleX = sc; scaleY = sc
                alpha = if (phase == BallPhase.scored) max(0.0, 1 - t / 0.8).toFloat() else 1f
            },
        )
    }
}

// MARK: - photo

/** The ADD A PHOTO popup (photo picker, AppStore.setAvatar) or Skip. Shown from MainTabs (`PhotoNudge`). */
@Composable
fun PhotoAsk(onClose: () -> Unit) {
    val store = AppStore.shared
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val bmp = runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
            if (bmp != null) {
                store.setAvatar(bmp)
                Haptics.play(Haptic.goal)
                OBTrack.photo(true)
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PhotoAvatar(120.dp, Modifier.padding(top = 12.dp))
        Disp("ADD A PHOTO?", 32f)
        T("So your plan feels like yours.", F.round(16f, W.semibold), C.creme2, align = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        if (store.avatar == null) {
            GameButton("ADD A PHOTO", large = true) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            T("Skip", F.round(17f, W.semibold), C.muted, Modifier.heightIn(min = 40.dp).wrapContentHeight(Alignment.CenterVertically).press(Haptic.release) { OBTrack.photo(false); onClose() })
        } else {
            GameButton("LET'S GO", large = true) { onClose() }
        }
    }
}

@Composable
private fun PhotoAvatar(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val a = AppStore.shared.answers
    val initials = listOf(a.first, a.last).mapNotNull { it.trim().firstOrNull()?.uppercase() }.joinToString("")
    Box(
        modifier.size(size).shadow(12.dp, CircleShape, ambientColor = C.brand.copy(alpha = 0.35f), spotColor = C.brand.copy(alpha = 0.35f))
            .clip(CircleShape).background(C.char800).border(1.5.dp, C.brand.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val img = AppStore.shared.avatar
        if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else T(if (initials.isEmpty()) "P" else initials, F.system(size.value * 0.36f, W.semibold), C.creme, verbatim = true)
    }
}

/**
 * When the ADD A PHOTO popup shows (user, 2026-11-08): once they get into the app, and then if they still have no
 * photo, once every 4 app opens. Counts opens = launches + coming back from the background. Put it in MainTabs.
 */
@Composable
fun PhotoNudge() {
    val store = AppStore.shared
    var asking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun ask() {
        Prefs.set("sm.photo.asked", true)
        Prefs.set("sm.photo.opens", 0)
        // let the tab land first
        scope.launch { delay(1200); asking = true }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (store.avatar != null) return@LifecycleEventEffect
        if (!Prefs.bool("sm.photo.asked")) { ask(); return@LifecycleEventEffect }
        val opens = Prefs.int("sm.photo.opens") + 1
        Prefs.set("sm.photo.opens", opens)
        if (opens >= 4) ask()
    }
    if (asking) Sheet({ asking = false }, skipPartial = false) { PhotoAsk { asking = false } }
}

// MARK: - tracking

/**
 * Onboarding answers to analytics: one `onboarding_step` per page left (drop-off + the answer given), the "Where did
 * you find us?" pick as `found_us`, and every answer on `onboarding_completed`. NEVER the player's name: only the
 * multiple-choice picks.
 */
object OBTrack {
    fun answer(s: OBStep, a: Answers): Any? = when (s) {
        OBStep.position -> a.position
        OBStep.gender -> a.gender
        OBStep.foot -> a.foot
        OBStep.wants -> a.wants?.joinToString(", ")
        OBStep.source -> a.source
        else -> null
    }

    fun left(s: OBStep, a: Answers) {
        val p = mutableMapOf<String, Any?>("step" to s.raw, "step_index" to OBStep.allCases.indexOf(s).coerceAtLeast(0))
        answer(s, a)?.let { p["answer"] = it }
        Analytics.capture("onboarding_step", p)
        if (s == OBStep.source && a.source != null) Analytics.capture("found_us", mapOf("source" to a.source))
    }

    fun all(a: Answers): Map<String, Any?> {
        val p = mutableMapOf<String, Any?>("position" to a.position, "onboarding_version" to 3)
        for ((k, v) in listOf("found_us" to a.source, "foot" to a.foot, "gender" to a.gender)) if (v != null) p[k] = v
        a.wants?.let { p["wants"] = it }
        p["team_code"] = Account.pendingCode != null
        return p
    }

    fun photo(added: Boolean) = Analytics.capture("onboarding_photo", mapOf("added" to added))
}

// MARK: - notifications

/**
 * "Want reminders?" (2026-11-19): the one place onboarding asks for notifications. Yes shows Android's own prompt
 * (Android 13+) and turns reminders on (the app schedules them when it opens); "Not now" moves on, and Settings can
 * turn them on later.
 */
@Composable
fun NotifyStep(ctx: OBContext) {
    val store = AppStore.shared
    var busy by remember { mutableStateOf(false) }
    val ask = Reminders.rememberAsk { ok ->
        if (ok) store.answers = store.answers.copy(notify = true)
        busy = false
        ctx.next()
    }
    OBShell(
        ctx, "Want a nudge on your training days?",
        sub = "Players who get reminders train more often. You can turn them off any time in Settings.",
        cta = if (busy) "One sec…" else "Turn on reminders", canNext = !busy,
        onNext = { busy = true; ask() },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            for ((icon, title, sub) in listOf(
                Triple(Icons.Filled.SportsSoccer, "Your session, on your training days", "Never on a recovery day."),
                Triple(Icons.Filled.LocalFireDepartment, "Before your streak goes out", "One reminder, the evening before."),
                Triple(Icons.Filled.NotificationsActive, "Before a free trial ends", "So a payment never surprises you."),
            )) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(44.dp).background(C.brand.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = C.brandHi, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(title, F.round(17f, W.bold), C.creme)
                        T(sub, F.round(14f, W.medium), C.muted)
                    }
                }
            }
            T("Not now", F.round(16f, W.bold), C.muted,
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 8.dp).wrapContentHeight(Alignment.CenterVertically).press(Haptic.release) {
                    store.answers = store.answers.copy(notify = false)
                    ctx.next()
                },
                align = TextAlign.Center)
        }
    }
}
