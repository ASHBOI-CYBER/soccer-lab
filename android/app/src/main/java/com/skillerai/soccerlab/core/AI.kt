package com.skillerai.soccerlab.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose as MlPose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// AI VISION (SoccerMax/Screens/AIVision.swift), the non-UI parts: consent, daily allowance, the server call, the
// photo / clip preparation and the on-phone body reading (ML Kit pose detection, as Apple Vision on iOS).
// The video itself never leaves the phone: only up to 8 small still frames and short text notes are sent.

object AIConsent {
    const val key = "ai.consent.v2"
    const val text = "Coach, AI film reviews and food scans send what they need to Anthropic, the company that makes the Claude AI: your messages, a short summary of your training (position, age, level, goals, sessions, Fix List, food log), still frames from clips you choose to review, and photos of meals you scan. Your name and email are not sent, and none of it is used to train their AI."

    /** One yes covers Coach, film reviews and food scans. Compose state. */
    var given by mutableStateOf(Prefs.bool(key))
        private set

    fun set(yes: Boolean) {
        given = yes
        Prefs.set(key, yes)
    }
}

/** Today's allowance: how many reviews / scans are left, as the server last said. */
object AIUsage {
    /** The daily allowances (supabase/functions/_shared/ai.ts LIMITS). */
    val trial = mapOf("film" to 5, "food" to 10)
    val paid = mapOf("film" to 5, "food" to 10)
    private const val KEY = "ai.left.v1"

    private fun today(): String = LocalDate.now().toString()   // yyyy-MM-dd, like dateKey()

    private var left by mutableStateOf(load())

    private fun load(): Map<String, Int> = runCatching {
        Prefs.string(KEY)?.let { s -> Prefs.json.parseToJsonElement(s).jsonObject.mapValues { it.value.let { v -> (v as JsonPrimitive).intOrNull ?: 0 } } }
    }.getOrNull() ?: emptyMap()

    /** Left today, once the server has said; null before the first use today. */
    fun remaining(kind: String): Int? = left[kind + "|" + today()]

    fun set(kind: String, n: Int) {
        val t = today()
        val next = left.filterKeys { it.endsWith(t) }.toMutableMap()
        next[kind + "|" + t] = n
        left = next
        Prefs.set(KEY, JsonObject(next.mapValues { JsonPrimitive(it.value) }).toString())
    }

    /** "2 left today" / "5 a day" */
    fun line(kind: String): String {
        remaining(kind)?.let { n -> return if (n == 0) tr("None left today") else trf("%d left today", n) }
        return trf("%d a day", trial[kind] ?: 0)
    }
}

/** POST to an AI edge function (supabase/functions/film-review, food-scan, nutrition-plan, coach). */
object AICall {
    class Failure(val msg: String) : Exception(msg)

    /**
     * Returns the parsed JSON reply, or throws Failure with the server's own message (or ours). The reply comes back in
     * the app's language (`lang`). Updates AIUsage when the reply says how many are left.
     */
    suspend fun post(function: String, body: JsonObject, kind: String): JsonElement {
        val code: Int
        val data: JsonElement?
        try {
            val withLang = buildJsonObject {
                for ((k, v) in body) put(k, v)
                put("lang", Lang.englishName)
            }
            val r = Supabase.function(function, withLang)
            code = r.first; data = r.second
        } catch (e: CancellationException) {
            throw e
        } catch (e: SupabaseError) {
            throw Failure(e.message ?: tr("Something went wrong. Try again."))
        } catch (e: Exception) {
            throw Failure(tr("Couldn't connect. Check your internet and try again."))
        }
        val obj = data as? JsonObject
        obj?.get("remaining")?.let { (it as? JsonPrimitive)?.intOrNull }?.let { AIUsage.set(kind, it) }
        val err = obj?.get("error")?.let { (it as? JsonPrimitive)?.contentOrNull }
        if (code !in 200..299) {
            throw Failure(
                err?.let { tr(it) } ?: if (code == 401) tr("Sign in again, then try once more.") else tr("Something went wrong. Try again."),
            )
        }
        return data ?: throw Failure(tr("Something went wrong. Try again."))
    }
}

/** A meal photo, made small before it is sent. */
object PhotoPrep {
    /** The photo made small (longest side `side` px) as JPEG bytes under `limit`, or null. */
    fun jpeg(image: Bitmap, side: Int = 1024, limit: Int = 550_000): ByteArray? {
        if (image.width <= 0 || image.height <= 0) return null
        val scale = min(1f, side.toFloat() / max(image.width, image.height))
        val small = if (scale < 1f) Bitmap.createScaledBitmap(image, max(1, (image.width * scale).roundToInt()), max(1, (image.height * scale).roundToInt()), true) else image
        return compress(small, limit, intArrayOf(70, 55, 40))
    }

    internal fun compress(bmp: Bitmap, limit: Int, qualities: IntArray): ByteArray? {
        for (q in qualities) {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, q, out)
            if (out.size() <= limit) return out.toByteArray()
        }
        return null
    }

    fun base64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    /** A fresh file uri (FileProvider, authority <package>.fileprovider) for the camera's TakePicture() to write to. */
    fun newCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        val f = File.createTempFile("meal", ".jpg", dir)
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
    }

    /** Reads a picked / photographed image (any uri) as a Bitmap, shrunk to at most `side` px on the long side. */
    suspend fun load(context: Context, uri: Uri, side: Int = 2048): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val src = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
            android.graphics.ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                val m = max(info.size.width, info.size.height)
                if (m > side) dec.setTargetSize(info.size.width * side / m, info.size.height * side / m)
                dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }.getOrNull()
    }
}

/** Up to 8 still frames from a clip, and the body reading of each. */
object ClipFrames {
    class Result(
        val frames: List<ByteArray>,
        /** Frames where the phone found a person. */
        val withPerson: Int,
        /** One line per frame: when it is and what the body reading found. */
        val notes: List<String>,
        val seconds: Double,
    )
    class Failure(val msg: String) : Exception(msg)

    suspend fun make(context: Context, uri: Uri, count: Int = 8): Result {
        val r = MediaMetadataRetriever()
        try {
            withContext(Dispatchers.IO) { r.setDataSource(context, uri) }
            val ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val secs = ms / 1000.0
            if (secs < 0.5) throw Failure(tr("That clip is too short to review. Use one of at least a second."))
            if (secs > 600) throw Failure(tr("That clip is long. Trim it to the moment you want reviewed (under 10 minutes)."))
            val n = if (secs < 2) 4 else count
            val frames = mutableListOf<ByteArray>()
            val notes = mutableListOf<String>()
            var people = 0
            for (i in 0 until n) {
                val at = secs * (0.04 + 0.92 * i / max(1, n - 1))
                val bmp = withContext(Dispatchers.IO) {
                    r.getFrameAtTime((at * 1_000_000).toLong(), MediaMetadataRetriever.OPTION_CLOSEST)
                } ?: continue
                val small = shrink(bmp, 768)
                val jpg = PhotoPrep.compress(small, 340_000, intArrayOf(65, 50, 35)) ?: continue
                frames += jpg
                val pose = Pose.read(small)
                if (pose.people > 0) people++
                notes += "Frame ${frames.size} at ${String.format(java.util.Locale.US, "%.1f", at)} s: ${pose.note}"
            }
            if (frames.isEmpty()) throw Failure(tr("Couldn't read that clip. Try another one."))
            return Result(frames, people, notes, secs)
        } catch (e: IOException) {
            throw Failure(tr("Couldn't read that clip. Try another one."))
        } catch (e: IllegalArgumentException) {
            throw Failure(tr("Couldn't read that clip. Try another one."))
        } catch (e: RuntimeException) {
            if (e is CancellationException || e is Failure) throw e
            throw Failure(tr("Couldn't read that clip. Try another one."))
        } finally {
            runCatching { r.release() }
        }
    }

    private fun shrink(b: Bitmap, side: Int): Bitmap {
        val m = max(b.width, b.height)
        if (m <= side) return b
        val s = side.toFloat() / m
        return Bitmap.createScaledBitmap(b, max(1, (b.width * s).roundToInt()), max(1, (b.height * s).roundToInt()), true)
    }
}

/**
 * The body pose on one frame (ML Kit, on the phone, free): how many people, and for the person found the knee angles
 * and how far the upper body leans. Hints for the AI, not the verdict. (ML Kit finds one person per image.)
 */
object Pose {
    class Reading(val people: Int, val note: String)

    private val detector by lazy {
        PoseDetection.getClient(PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE).build())
    }

    private suspend fun detect(bmp: Bitmap): MlPose? = suspendCancellableCoroutine { c ->
        detector.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { if (c.isActive) c.resume(it) }
            .addOnFailureListener { if (c.isActive) c.resume(null) }
    }

    suspend fun read(bmp: Bitmap): Reading {
        val pose = try { detect(bmp) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            ?: return Reading(0, "body reading failed")
        // joints the phone is sure of (confidence > 0.3), at least 6 of them
        val pts = HashMap<Int, PointF>()
        for (l in pose.allPoseLandmarks) if (l.inFrameLikelihood > 0.3f) pts[l.landmarkType] = l.position
        if (pts.size < 6) return Reading(0, "no person found")
        val parts = mutableListOf<String>()
        angle(pts[PoseLandmark.LEFT_HIP], pts[PoseLandmark.LEFT_KNEE], pts[PoseLandmark.LEFT_ANKLE])?.let { parts += "left knee $it°" }
        angle(pts[PoseLandmark.RIGHT_HIP], pts[PoseLandmark.RIGHT_KNEE], pts[PoseLandmark.RIGHT_ANKLE])?.let { parts += "right knee $it°" }
        val ls = pts[PoseLandmark.LEFT_SHOULDER]; val rs = pts[PoseLandmark.RIGHT_SHOULDER]
        val lh = pts[PoseLandmark.LEFT_HIP]; val rh = pts[PoseLandmark.RIGHT_HIP]
        if (ls != null && rs != null && lh != null && rh != null) {
            val neck = PointF((ls.x + rs.x) / 2, (ls.y + rs.y) / 2)   // Vision's neck / root
            val root = PointF((lh.x + rh.x) / 2, (lh.y + rh.y) / 2)
            val lean = (atan2(abs(neck.x - root.x), max(1f, abs(neck.y - root.y))) * 180 / Math.PI).roundToInt()
            parts += "upper body $lean° from upright"
        }
        return Reading(1, "1 person" + if (parts.isEmpty()) "" else "; biggest person: " + parts.joinToString(", "))
    }

    /** The angle at b, in whole degrees (180 = straight). */
    fun angle(a: PointF?, b: PointF?, c: PointF?): Int? {
        if (a == null || b == null || c == null) return null
        val x1 = a.x - b.x; val y1 = a.y - b.y; val x2 = c.x - b.x; val y2 = c.y - b.y
        val len = hypot(x1, y1) * hypot(x2, y2)
        if (len <= 0.0001f) return null
        val cos = max(-1f, min(1f, (x1 * x2 + y1 * y2) / len))
        return (acos(cos.toDouble()) * 180 / Math.PI).roundToInt()
    }
}
