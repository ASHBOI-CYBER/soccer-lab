package com.skillerai.soccerlab.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.skillerai.soccerlab.core.Prefs

/** Every control has its own feel, named after something on the pitch (the iOS app's UI/Haptics.swift). */
@Suppress("EnumEntryName")
enum class Haptic { press, release, kick, latch, unlatch, stud, wall, pop, goal, post, roar, heartbeat, land }

object Haptics {
    private enum class Impact(val amp: Int, val ms: Long) { selection(70, 8), light(90, 10), soft(110, 14), medium(160, 14), rigid(200, 10), heavy(255, 18) }
    private class Pulse(val at: Long, val style: Impact, val dur: Long? = null)

    private val patterns = mapOf(
        Haptic.press to listOf(Pulse(0, Impact.light)),
        Haptic.release to listOf(Pulse(0, Impact.rigid)),
        Haptic.kick to listOf(Pulse(0, Impact.heavy), Pulse(55, Impact.soft)),
        Haptic.latch to listOf(Pulse(0, Impact.rigid), Pulse(75, Impact.soft)),
        Haptic.unlatch to listOf(Pulse(0, Impact.soft)),
        Haptic.stud to listOf(Pulse(0, Impact.selection)),
        Haptic.wall to listOf(Pulse(0, Impact.rigid), Pulse(45, Impact.rigid)),
        Haptic.pop to listOf(Pulse(0, Impact.soft), Pulse(38, Impact.light)),
        Haptic.goal to listOf(Pulse(0, Impact.light), Pulse(70, Impact.medium), Pulse(140, Impact.heavy), Pulse(230, Impact.soft, 140)),
        Haptic.post to listOf(Pulse(0, Impact.heavy), Pulse(85, Impact.rigid), Pulse(150, Impact.light), Pulse(205, Impact.selection)),
        Haptic.roar to listOf(Pulse(0, Impact.soft, 190), Pulse(50, Impact.light), Pulse(95, Impact.light), Pulse(135, Impact.medium),
            Pulse(170, Impact.medium), Pulse(200, Impact.heavy), Pulse(330, Impact.heavy)),
        Haptic.heartbeat to listOf(Pulse(0, Impact.medium), Pulse(150, Impact.light)),
        Haptic.land to listOf(Pulse(0, Impact.soft)),
    )

    private var vibrator: Vibrator? = null

    fun start(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    var enabled: Boolean
        get() = Prefs.bool("sm.haptics", true)
        set(v) = Prefs.set("sm.haptics", v)

    fun play(h: Haptic) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        val pulses = patterns[h] ?: return
        // one waveform: silence up to each pulse, then the pulse at its strength
        val timings = mutableListOf<Long>()
        val amps = mutableListOf<Int>()
        var t = 0L
        for (p in pulses.sortedBy { it.at }) {
            if (p.at > t) { timings += p.at - t; amps += 0; t = p.at }
            val d = p.dur ?: p.style.ms
            timings += d; amps += p.style.amp; t += d
        }
        runCatching {
            if (v.hasAmplitudeControl()) v.vibrate(VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), -1))
            else v.vibrate(VibrationEffect.createWaveform(timings.toLongArray(), -1))
        }
    }
}
