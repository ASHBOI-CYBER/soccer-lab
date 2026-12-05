package com.skillerai.soccerlab.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.skillerai.soccerlab.core.AICall
import com.skillerai.soccerlab.core.AIUsage
import com.skillerai.soccerlab.core.PhotoPrep
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.roundedInt
import com.skillerai.soccerlab.ui.AIGate
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.LabKicker
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.NumberFormat

// FOOD PHOTO SCAN (2026-11-15). Take or pick a photo of a meal; the photo (made small) goes to
// supabase/functions/food-scan (Claude), which names each food with a portion and its calories, protein, carbs and fat.
// The player checks the list - untick what's wrong, change portions - and only then is anything logged.
// Needs sign-in and the AI yes (ui/AIGate.kt); a daily allowance. The photo isn't kept anywhere.

/** What the food-scan function returns (Swift: Screens/AIVision.swift). */
@Serializable
data class FoodScanItem(
    val name: String,
    val portion: String,
    val grams: Double = 0.0,
    val kcal: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
)

@Serializable
data class FoodScanResult(
    val is_food: Boolean,
    val message: String = "",
    val items: List<FoodScanItem> = emptyList(),
)

private fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null) { onClick() }
}

private enum class ScanStage { pick, scanning, review }

private fun xText(v: Double): String = NumberFormat.getInstance(Lang.locale).apply { maximumFractionDigits = 1 }.format(v)

private fun portionText(x: Double, portion: String): String = if (x == 1.0) portion else "${xText(x)}× $portion"

@Composable
fun FoodScanSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lab = Lab.shared

    var stage by remember { mutableStateOf(ScanStage.pick) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var scan by remember { mutableStateOf<FoodScanResult?>(null) }
    /** Per food (by index): logged or not, and how many portions. */
    val keep = remember { mutableStateMapOf<Int, Boolean>() }
    val amount = remember { mutableStateMapOf<Int, Double>() }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    fun use(img: Bitmap) {
        photo = img
        error = null
        val jpg = PhotoPrep.jpeg(img)
        if (jpg == null) {
            error = "That photo couldn't be read. Try another one."
            return
        }
        stage = ScanStage.scanning
        scope.launch {
            try {
                val body = buildJsonObject {
                    put("photo", PhotoPrep.base64(jpg))
                    val n = note.trim()
                    if (n.isNotEmpty()) put("note", n.take(200))
                }
                val reply = AICall.post("food-scan", body, "food")
                scan = Prefs.json.decodeFromJsonElement(FoodScanResult.serializer(), (reply as JsonObject)["scan"]!!)
                keep.clear()
                amount.clear()
                Haptics.play(Haptic.pop)
                stage = ScanStage.review
            } catch (e: CancellationException) {
                throw e
            } catch (e: AICall.Failure) {
                error = e.msg
                stage = ScanStage.pick
            } catch (e: Exception) {
                error = "Something went wrong. Try again."
                stage = ScanStage.pick
            }
        }
    }

    fun useUri(uri: Uri) {
        scope.launch {
            val bmp = PhotoPrep.load(context, uri)
            if (bmp != null) use(bmp) else error = "That photo couldn't be opened. Try another one."
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) useUri(uri)
    }
    fun launchCamera() {
        val uri = PhotoPrep.newCameraUri(context)
        cameraUri = uri
        takePicture.launch(uri)
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else error = "Camera access is off. Allow it in the phone's settings, or choose a photo instead."
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) useUri(uri) }

    fun reset() {
        photo = null
        scan = null
        error = null
        stage = ScanStage.pick
    }

    fun log(items: List<FoodScanItem>) {
        for (i in items.indices) {
            if (keep[i] ?: true) {
                val f = items[i]
                val x = amount[i] ?: 1.0
                lab.eatCustom(f.name.take(40), (f.kcal.toDouble() * x).roundedInt(), f.protein * x, f.carbs * x, f.fat * x)
            }
        }
        Haptics.play(Haptic.goal)
        onDismiss()
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Disp("SCAN FOOD", size = 30f)
            Spacer(Modifier.weight(1f))
            T("Close", F.round(16f, W.bold), C.muted, Modifier.tap(onDismiss).padding(4.dp))
        }

        photo?.let { p ->
            Image(
                p.asImageBitmap(), tr("Your meal photo"), contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(18.dp)),
            )
        }

        when (stage) {
            ScanStage.pick -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                T(
                    "Take a photo of your plate. The AI names each food and counts the calories, protein, carbs and fat. You check it before anything is added.",
                    F.round(15f, W.semibold), C.creme2,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabKicker(tr("ANYTHING TO ADD? (OPTIONAL)"))
                    val shape = RoundedCornerShape(14.dp)
                    Box(Modifier.fillMaxWidth().background(C.char950, shape).border(1.dp, C.line, shape).padding(12.dp)) {
                        if (note.isEmpty()) T("I only ate half", F.round(16f, W.semibold), C.muted)
                        BasicTextField(
                            note, { note = it }, singleLine = true, textStyle = F.round(16f, W.semibold).copy(color = C.creme),
                            cursorBrush = SolidColor(C.brand), modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                error?.let { e ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Warning, null, tint = C.gold, modifier = Modifier.size(18.dp))
                        T(e, F.round(14f, W.semibold), C.gold)
                    }
                }
                AIGate(what = "food scans", onNo = onDismiss) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        GameButton("TAKE A PHOTO", large = true, feel = Haptic.kick, icon = Icons.Filled.PhotoCamera) {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launchCamera()
                            else askCamera.launch(Manifest.permission.CAMERA)
                        }
                        Row(
                            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(C.char800)
                                .tap { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, null, tint = C.brandHi, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(8.dp))
                            T("Choose from Photos", F.round(16f, W.bold), C.brandHi)
                        }
                        T(AIUsage.line("food"), F.round(13f, W.semibold), C.muted, verbatim = true)
                    }
                }
            }
            ScanStage.scanning -> Column(
                Modifier.fillMaxWidth().padding(vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CircularProgressIndicator(Modifier.size(36.dp), color = C.brandHi, strokeWidth = 3.dp)
                T("Looking at your meal…", F.round(16f, W.bold), C.creme)
            }
            ScanStage.review -> {
                val items = scan?.items ?: emptyList()
                val chosen = items.indices.filter { keep[it] ?: true }
                val kcal = chosen.sumOf { items[it].kcal.toDouble() * (amount[it] ?: 1.0) }
                val protein = chosen.sumOf { items[it].protein * (amount[it] ?: 1.0) }
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    scan?.let { s ->
                        if (s.message.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                Icon(if (s.is_food) Icons.Filled.AutoAwesome else Icons.Filled.HelpOutline, null, tint = if (s.is_food) C.creme2 else C.gold, modifier = Modifier.size(18.dp))
                                T(s.message, F.round(15f, W.semibold), if (s.is_food) C.creme2 else C.gold)
                            }
                        }
                    }
                    if (items.isEmpty()) {
                        GameButton("TRY ANOTHER PHOTO") { reset() }
                    } else {
                        LabKicker(tr("CHECK IT, THEN ADD"))
                        for (i in items.indices) ScanRow(items[i], keep[i] ?: true, amount[i] ?: 1.0, { keep[i] = !(keep[i] ?: true); Haptics.play(Haptic.stud) }, { amount[i] = it })
                        Row(Modifier.fillMaxWidth()) {
                            T("Total", F.round(15f, W.bold), C.creme2)
                            Spacer(Modifier.weight(1f))
                            T(trf("%d kcal · %d g protein", kcal.roundedInt(), protein.roundedInt()), F.round(15f, W.bold), C.creme, verbatim = true)
                        }
                        GameButton("ADD TO TODAY", large = true, feel = Haptic.goal, enabled = chosen.isNotEmpty()) { log(items) }
                        T("Scan again", F.round(15f, W.bold), C.muted, Modifier.fillMaxWidth().tap { reset() }.padding(vertical = 6.dp), align = TextAlign.Center)
                        T("Numbers are estimates from the photo. Change the portions if they look wrong.", F.round(12f, W.medium), C.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanRow(f: FoodScanItem, on: Boolean, x: Double, onToggle: () -> Unit, onAmount: (Double) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(C.char800, RoundedCornerShape(14.dp)).padding(vertical = 6.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 36.dp, height = 44.dp).tap(onToggle), contentAlignment = Alignment.Center) {
            Icon(
                if (on) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                trf(if (on) "Remove %s" else "Keep %s", f.name), tint = if (on) C.brand else C.char600, modifier = Modifier.size(26.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(f.name, F.round(16f, W.bold), if (on) C.creme else C.muted)
            T(
                trf("%s · %d kcal · %d g protein", portionText(x, f.portion), (f.kcal.toDouble() * x).roundedInt(), (f.protein * x).roundedInt()),
                F.round(13f, W.semibold), C.muted, verbatim = true,
            )
        }
        Box {
            T(
                "×${xText(x)}", F.round(14f, W.bold), C.brandHi,
                Modifier.height(34.dp).clip(RoundedCornerShape(50)).background(C.brand.copy(alpha = 0.14f))
                    .then(if (on) Modifier.tap { menu = true } else Modifier).padding(horizontal = 10.dp, vertical = 7.dp),
                verbatim = true,
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = C.char800) {
                for (v in listOf(0.5, 1.0, 1.5, 2.0, 3.0)) {
                    DropdownMenuItem(
                        text = { T(if (v == 1.0) tr("As shown") else "× ${xText(v)}", F.round(15f, W.semibold), C.creme, verbatim = true) },
                        onClick = { onAmount(v); menu = false },
                    )
                }
            }
        }
    }
}

/** The Fuel tab's scan card: one tap to the camera. */
@Composable
fun FoodScanCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().background(C.char800, shape).border(1.dp, C.brand.copy(alpha = 0.45f), shape).clip(shape).tap(onClick).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).background(Brush.linearGradient(listOf(C.brandHi, C.brand)), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.CenterFocusStrong, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Scan your plate", F.round(17f, W.bold), C.creme, Modifier.weight(1f, fill = false))
                T(
                    "AI", F.round(11f, W.heavy), C.brandInk,
                    Modifier.clip(RoundedCornerShape(50)).background(C.brandHi).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            T(trf("Photo in, calories and protein out. %s.", AIUsage.line("food")), F.round(13f, W.semibold), C.muted, verbatim = true)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = C.muted, modifier = Modifier.size(18.dp))
    }
}
