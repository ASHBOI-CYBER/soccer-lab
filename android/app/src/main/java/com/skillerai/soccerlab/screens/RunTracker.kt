package com.skillerai.soccerlab.screens

// LIVE RUN (SOCCER LAB, 2026-11-12). GPS tracking for fitness work: distance, time, pace, top speed and the route
// (drawn as a line on a dark panel, no map). Location is used only while the run screen is open, stays on the phone,
// and is never sent to the server. (No background service: the run counts while the screen is on; the phone is kept
// awake while it runs.)
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.skillerai.soccerlab.MainActivity
import com.skillerai.soccerlab.SoccerLabApp
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Lab
import com.skillerai.soccerlab.data.RunLog
import com.skillerai.soccerlab.data.dateKey
import com.skillerai.soccerlab.ui.AppBackground
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.Disp
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.GameButton
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.Page
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.Tint
import com.skillerai.soccerlab.ui.W
import com.skillerai.soccerlab.ui.press
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

object RunFormat {
    fun distance(meters: Double): String = String.format(Locale.ROOT, "%.2f", meters / 1000)
    fun time(seconds: Double): String {
        val s = Math.floor(seconds).toInt()
        return if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
        else String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60)
    }
    fun pace(minPerKm: Double?): String {
        val p = minPerKm
        if (p == null || p.isNaN() || p.isInfinite() || p <= 0 || p >= 60) return "--:--"
        val total = Math.round(p * 60).toInt()
        return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
    }
    fun speed(mps: Double): String = String.format(Locale.ROOT, "%.1f", max(0.0, mps) * 3.6)
}

/** The run being tracked (Swift `RunTracker.shared`): Compose state, so the screen redraws as the numbers change. */
object RunTracker {
    enum class Phase { idle, running, paused }

    var phase by mutableStateOf(Phase.idle)
        private set
    var meters by mutableDoubleStateOf(0.0)
        private set
    var seconds by mutableDoubleStateOf(0.0)
        private set
    var speed by mutableDoubleStateOf(0.0)
        private set
    var topSpeed by mutableDoubleStateOf(0.0)
        private set
    /** (latitude, longitude) points of the route. */
    var route by mutableStateOf<List<Pair<Double, Double>>>(emptyList())
        private set
    /** Location is switched off for the app. */
    var denied by mutableStateOf(false)
        private set
    /** No usable GPS fix yet (indoors, or just started). */
    var searching by mutableStateOf(true)
        private set

    private var last: Location? = null
    private var resumedAt: Long? = null
    private var banked = 0.0
    private var ticker: Job? = null
    private val app: Context get() = SoccerLabApp.instance

    val pace: Double? get() = if (meters >= 50) (seconds / 60) / (meters / 1000) else null

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun start() {
        meters = 0.0; seconds = 0.0; speed = 0.0; topSpeed = 0.0; route = emptyList(); last = null; banked = 0.0
        searching = true
        denied = false
        phase = Phase.idle
        resume()
    }

    fun resume() {
        if (phase == Phase.running) return
        phase = Phase.running
        resumedAt = SystemClock.elapsedRealtime()
        last = null                       // don't count the gap while paused as distance
        startUpdates()
        ticker?.cancel()
        ticker = CoroutineScope(Dispatchers.Main).launch { while (true) { delay(1000); tick() } }
        MainActivity.current?.keepScreenOn(true)
    }

    fun pause() {
        if (phase != Phase.running) return
        tick()
        banked = seconds
        resumedAt = null
        phase = Phase.paused
        speed = 0.0
        stopUpdates()
    }

    /** Ends the run and hands back what was recorded. */
    fun finish(): RunLog {
        if (phase == Phase.running) tick()
        val log = RunLog(meters = meters, seconds = seconds, topSpeed = topSpeed)
        phase = Phase.idle
        resumedAt = null
        stopUpdates()
        return log
    }

    /** The player answered the location permission question. */
    fun permission(granted: Boolean) {
        denied = !granted
        if (granted && phase == Phase.running) startUpdates()
    }

    private fun startUpdates() {
        if (!hasPermission()) return
        val lm = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 3f, listener, Looper.getMainLooper())
        } catch (e: SecurityException) {
            denied = true
        } catch (e: IllegalArgumentException) {
            // no GPS on this phone
        }
    }

    private fun stopUpdates() {
        runCatching { (app.getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(listener) }
        ticker?.cancel()
        ticker = null
        MainActivity.current?.keepScreenOn(false)
    }

    private fun tick() {
        val t = resumedAt ?: return
        seconds = banked + (SystemClock.elapsedRealtime() - t) / 1000.0
    }

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) = take(location)
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private fun take(loc: Location) {
        if (phase != Phase.running) return
        // skip poor fixes and stale ones: they add distance that was never run
        val age = (SystemClock.elapsedRealtimeNanos() - loc.elapsedRealtimeNanos) / 1e9
        if (!loc.hasAccuracy() || loc.accuracy > 30f || age >= 10) return
        searching = false
        val prev = last
        val point = loc.latitude to loc.longitude
        if (prev != null) {
            val d = prev.distanceTo(loc).toDouble()
            val dt = (loc.elapsedRealtimeNanos - prev.elapsedRealtimeNanos) / 1e9
            // a jump faster than any person runs is a GPS glitch, not movement
            if (dt > 0 && d / dt < 12) {
                meters += d
                val v = if (loc.hasSpeed()) loc.speed.toDouble() else d / dt
                speed = v
                if (v > topSpeed && v < 12) topSpeed = v
                route = route + point
            }
        } else {
            route = route + point
        }
        last = loc
        if (route.size > 4000) route = route.filterIndexed { i, _ -> i % 2 == 0 }
    }
}

// MARK: - the run screen

@Composable
fun RunView(onClose: () -> Unit) {
    val run = RunTracker
    val store = AppStore.shared
    val context = LocalContext.current
    var done by remember { mutableStateOf<RunLog?>(null) }
    var confirmEnd by remember { mutableStateOf(false) }

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> RunTracker.permission(ok) }
    LaunchedEffect(Unit) {
        if (run.phase == RunTracker.Phase.idle && done == null) run.start()
        if (!RunTracker.hasPermission()) ask.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    BackHandler(enabled = done == null) { confirmEnd = true }

    fun end() {
        val log = run.finish()
        // a run under 20 seconds is a mis-tap: nothing is saved
        if (log.seconds >= 20) {
            Lab.shared.add(log)
            val k = dateKey()
            store.trained = store.trained + (k to ((store.trained[k] ?: 0.0) + log.seconds / 60))
            Haptics.play(Haptic.goal)
            done = log
        } else {
            onClose()
        }
    }

    Page {
        val d = done
        if (d != null) Summary(d, onClose) else Live(run, onFinish = { confirmEnd = true }, openSettings = {
            val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            runCatching { context.startActivity(i) }
        })
    }
    if (confirmEnd) {
        LabChoiceDialog("End this run?", null, listOf(LabChoice("End and save") { end() }), cancel = "Keep going") { confirmEnd = false }
    }
}

@Composable
private fun Live(run: RunTracker, onFinish: () -> Unit, openSettings: () -> Unit) {
    val paused = run.phase == RunTracker.Phase.paused
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Disp("LIVE RUN", size = 28f)
            Spacer(Modifier.weight(1f))
            T(
                if (paused) "PAUSED" else if (run.searching) "FINDING GPS…" else "TRACKING",
                F.round(13f, W.bold).copy(letterSpacing = 1.2.sp), if (paused) C.gold else if (run.searching) C.muted else C.brandHi,
            )
        }

        RouteMap(run.route, Modifier.fillMaxWidth().height(230.dp))

        if (run.denied) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                T("Location is off for Soccer Lab, so distance can't be measured.", F.round(14f, W.semibold), C.gold, align = TextAlign.Center)
                T("Open Settings", F.round(15f, W.bold), C.brandHi, Modifier.press { openSettings() }.padding(8.dp))
            }
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Disp(RunFormat.distance(run.meters), size = 76f)
            T("KILOMETRES", F.round(13f, W.bold).copy(letterSpacing = 1.4.sp), C.muted)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("TIME", RunFormat.time(run.seconds), Modifier.weight(1f))
            Stat("PACE /KM", RunFormat.pace(run.pace), Modifier.weight(1f))
            Stat("KM/H", RunFormat.speed(run.speed), Modifier.weight(1f))
        }

        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GameButton(if (paused) "RESUME" else "PAUSE", Modifier.weight(1f), tint = Tint.charcoal) {
                if (paused) run.resume() else run.pause()
            }
            GameButton("FINISH", Modifier.weight(1f), onClick = onFinish)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(C.char800).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        T(value, F.round(24f, W.bold), C.creme, maxLines = 1, verbatim = true)
        T(label, F.round(11f, W.bold).copy(letterSpacing = 1.1.sp), C.muted, maxLines = 1)
    }
}

@Composable
private fun Summary(r: RunLog, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Spacer(Modifier.weight(1f))
        Icon(Icons.Filled.Flag, null, tint = C.brand, modifier = Modifier.size(50.dp))
        Disp("RUN SAVED", size = 34f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Disp(RunFormat.distance(r.meters), size = 64f)
            T("KILOMETRES", F.round(13f, W.bold).copy(letterSpacing = 1.4.sp), C.muted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("TIME", RunFormat.time(r.seconds), Modifier.weight(1f))
            Stat("PACE /KM", RunFormat.pace(r.pace), Modifier.weight(1f))
            Stat("TOP KM/H", RunFormat.speed(r.topSpeed), Modifier.weight(1f))
        }
        Spacer(Modifier.weight(1f))
        GameButton("DONE", large = true, feel = Haptic.kick, onClick = onClose)
    }
}

/** The route as a line on a dark panel, scaled to fit (instead of a map). */
@Composable
private fun RouteMap(route: List<Pair<Double, Double>>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Canvas(modifier.clip(shape).background(C.char800).border(1.dp, C.line, shape)) {
        val w = size.width
        val h = size.height
        // a faint grid, like a pitch plan
        val grid = C.line.copy(alpha = 0.6f)
        for (i in 1..3) drawLine(grid, Offset(w * i / 4, 0f), Offset(w * i / 4, h), strokeWidth = 1f)
        for (i in 1..2) drawLine(grid, Offset(0f, h * i / 3), Offset(w, h * i / 3), strokeWidth = 1f)
        if (route.size < 2) return@Canvas
        val meanLat = route.sumOf { it.first } / route.size
        val kx = cos(Math.toRadians(meanLat))
        val xs = route.map { it.second * kx }
        val ys = route.map { it.first }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val span = max(max(maxX - minX, maxY - minY), 1e-5)
        val pad = 26.dp.toPx()
        val k = ((min(w, h) - 2 * pad) / span).toFloat()
        val ox = (w - ((maxX - minX) * k).toFloat()) / 2
        val oy = (h - ((maxY - minY) * k).toFloat()) / 2
        fun pt(i: Int) = Offset(ox + ((xs[i] - minX) * k).toFloat(), oy + ((maxY - ys[i]) * k).toFloat())
        val path = Path().apply {
            moveTo(pt(0).x, pt(0).y)
            for (i in 1 until route.size) lineTo(pt(i).x, pt(i).y)
        }
        drawPath(path, C.brand, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(C.gold, 6.dp.toPx(), pt(0))
        drawCircle(C.brand.copy(alpha = 0.35f), 12.dp.toPx(), pt(route.size - 1))
        drawCircle(Color.White, 6.dp.toPx(), pt(route.size - 1))
    }
}
