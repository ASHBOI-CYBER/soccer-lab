package com.skillerai.soccerlab.screens

// PROFILE tab (2026-10-24, was the Card tab). Top to bottom: photo + name + position, the four numbers (streak, minutes,
// km, film reviews), the skill map, the level bar (tap: every level), career, achievements and the training chart.
// The gear button pushes Settings (CardViews.kt). TEAMS are off, so the team chip / team picker / GiftCard of the Swift
// file are not ported.
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.air
import com.skillerai.soccerlab.data.appleToMillis
import com.skillerai.soccerlab.data.dateOf
import com.skillerai.soccerlab.data.level
import com.skillerai.soccerlab.data.startMillis
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LevelBar
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.PagePadding
import com.skillerai.soccerlab.ui.Pages
import com.skillerai.soccerlab.ui.RoundButton
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.TabHeader
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.labSkillColor
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ProfileTab() {
    val pages = remember { Pages() }
    pages.Host { ProfileRoot(pages) }
}

@Composable
private fun ProfileRoot(pages: Pages) {
    val store = AppStore.shared
    var showBadges by remember { mutableStateOf(false) }
    var showYear by remember { mutableStateOf(false) }
    var showStreak by remember { mutableStateOf(false) }

    // a session picked on the graph opens as its own page (Profile's stack)
    val logged = AppNav.log
    LaunchedEffect(logged) {
        if (logged != null) {
            AppNav.log = null
            pages.push { LoggedDetail(logged) }
        }
    }

    Page {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PagePadding),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            TabHeader("Profile") {
                RoundButton(Icons.Filled.Settings, "Settings", size = 46.dp) { pages.push { SettingsView() } }
            }
            Identity()
            Numbers(openStreak = { showStreak = true }, openYear = { showYear = true })
            SkillMapCard()
            // the big flame is gone (2026-11-13): the streak is the first tile above
            // v3 (2026-11-08, user): no rank card; tap the level bar to see every level
            Box(Modifier.press { showBadges = true }) { LevelBar(store.level, showsMore = true) }
            Box(Modifier.plainTap { showYear = true }.semantics { contentDescription = tr("Opens your year") }) { CareerCard() }
            AchievementsCard()
            TrainingChart(onOpenSession = { c -> pages.push { LoggedDetail(c) } })
        }
    }
    if (showBadges) LevelsSheet { showBadges = false }
    if (showYear) YearSheet { showYear = false }
    if (showStreak) StreakSheet { showStreak = false }
}

/** Four numbers at a glance (2026-11-13): streak, this week's minutes, this week's running, film reviews. */
@Composable
private fun Numbers(openStreak: () -> Unit, openYear: () -> Unit) {
    val store = AppStore.shared
    val lab = Lab.shared
    val weekStart = dateOf("Mon").startMillis()
    val km = lab.runs.filter { it.date.appleToMillis() >= weekStart }.sumOf { it.km }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberTile("${store.air.days}", "Day streak", "flame.fill", C.gold, Modifier.weight(1f), openStreak)
            NumberTile("${store.minutesThisWeek}", "Min this week", "clock.fill", C.brandHi, Modifier.weight(1f), openYear)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberTile(String.format(Locale.ROOT, "%.1f", km), "Km this week", "figure.run", labSkillColor("Runs"), Modifier.weight(1f)) { AppNav.tab = AppTab.training }
            NumberTile("${lab.reviews.size}", "Film reviews", "video.fill", labSkillColor("Defending"), Modifier.weight(1f)) { AppNav.tab = AppTab.film }
        }
    }
}

/** Every tile opens what it counts (2026-11-20): the streak page, the year, the Training tab, the Film tab. */
@Composable
private fun NumberTile(value: String, label: String, icon: String, tint: Color, modifier: Modifier, open: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.clip(shape)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.10f), C.char800)))
            .border(1.dp, C.line, shape)
            .plainTap { Haptics.play(Haptic.stud); open() }
            .semantics { contentDescription = tr(label) + ": " + value }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(profileIcon(icon), null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            T(value, F.system(21f, W.bold), C.creme, maxLines = 1, verbatim = true)
            T(label, F.round(12f, W.semibold), C.muted, maxLines = 1)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(14.dp))
    }
}

internal fun fullName(): String {
    val a = AppStore.shared.answers
    val l = a.last.trim()
    return if (l.isEmpty()) a.firstName else "${a.firstName} $l"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Identity() {
    val store = AppStore.shared
    val a = store.answers
    var editName by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val pick = rememberAvatarPicker()
    Column(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box {
            Box(
                Modifier.combinedClickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onClick = { Haptics.play(Haptic.stud); pick() },
                    onLongClick = { if (store.avatar != null) menu = true },
                ).semantics { contentDescription = if (store.avatar == null) tr("Add a profile photo") else tr("Change your profile photo") },
            ) { Avatar(92.dp) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { T("Remove photo", F.round(16f), Color(0xFFFF453A)) }, onClick = { menu = false; store.setAvatar(null) })
            }
        }
        Row(
            Modifier.plainTap { Haptics.play(Haptic.stud); editName = true }.semantics { contentDescription = fullName() + ". " + tr("Edit name") },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            T(fullName(), F.system(24f, W.bold), C.creme, maxLines = 1, verbatim = true)
            Icon(Icons.Filled.Edit, null, tint = C.muted, modifier = Modifier.size(15.dp))
        }
        T("${tr(a.positionName)} · ${trf("%s foot", tr(a.foot ?: "Right"))}", F.round(15f, W.semibold), C.muted, verbatim = true)
    }
    if (editName) NameDialog(message = tr("Your last name goes on your card.")) { editName = false }
}

/** "Your name": first and last name, saved to the answers. Profile and Settings both open it. */
@Composable
internal fun NameDialog(message: String? = null, onDismiss: () -> Unit) {
    val store = AppStore.shared
    var first by remember { mutableStateOf(store.answers.first) }
    var last by remember { mutableStateOf(store.answers.last) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { T("Your name", F.round(20f, W.bold), C.creme) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (message != null) T(message, F.round(14f), C.muted, verbatim = true)
                OutlinedTextField(
                    first, { first = it }, singleLine = true, label = { Text(tr("First name")) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                OutlinedTextField(
                    last, { last = it }, singleLine = true, label = { Text(tr("Last name")) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            }
        },
        confirmButton = {
            TextButton({
                store.answers = store.answers.copy(first = first.trim(), last = last.trim())
                Haptics.play(Haptic.latch)
                onDismiss()
            }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("Cancel")) } },
        containerColor = C.char800,
    )
}

/** The profile photo, or the player's initials. A camera badge says "tap to change". */
@Composable
fun Avatar(size: Dp = 118.dp) {
    val store = AppStore.shared
    val a = store.answers
    val initials = listOf(a.first, a.last).mapNotNull { it.trim().firstOrNull()?.uppercase() }.joinToString("")
    val img = store.avatar
    Box {
        Box(
            Modifier.size(size)
                .shadow(12.dp, CircleShape, ambientColor = C.brand.copy(alpha = 0.35f), spotColor = C.brand.copy(alpha = 0.35f))
                .clip(CircleShape).background(C.char800)
                .border(1.5.dp, C.brand.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(initials.ifEmpty { "P" }, color = C.creme, style = F.system((size.value * 0.36f), W.semibold))
        }
        Box(
            Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).size(size * 0.28f).clip(CircleShape).background(C.brand)
                .border(2.dp, Color.Black, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.PhotoCamera, null, tint = Color.White, modifier = Modifier.size(size * 0.14f)) }
    }
}

/** Opens the photo picker; the picked picture becomes the profile photo (squared and shrunk by AppStore.setAvatar). */
@Composable
internal fun rememberAvatarPicker(): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val bmp = withContext(Dispatchers.IO) { runCatching { decodePhoto(context, uri) }.getOrNull() }
            if (bmp != null) {
                AppStore.shared.setAvatar(bmp)
                Haptics.play(Haptic.pop)
            }
        }
    }
    return remember(launcher) { { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
}

/** A picked picture, upright, with its short side at most ~1200 px (enough for the 600 px avatar). */
private fun decodePhoto(context: Context, uri: Uri): Bitmap? {
    val limit = 1200
    if (Build.VERSION.SDK_INT >= 28) {
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(src) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = min(info.size.width, info.size.height)
            if (side > limit) {
                val k = limit.toFloat() / side
                dec.setTargetSize((info.size.width * k).roundToInt(), (info.size.height * k).roundToInt())
            }
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= limit) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}
