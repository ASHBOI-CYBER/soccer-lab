package com.skillerai.soccerlab.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.skillerai.soccerlab.MainActivity
import com.skillerai.soccerlab.R
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.util.Calendar

// REMINDERS (SoccerMax/Data/Reminders.swift). Local notifications only: nothing is sent from a server.
//   1. TRAINING DAYS  5 PM on each training day for the next two weeks, named after that day's session; on match day
//                     a short note at 9 AM instead; none on a recovery day or the day after a match.
//   2. STREAK         5 hours before the streak goes out, if today hasn't counted yet.
//   3. FREE TRIAL     a day before a free trial turns into the first payment.
// The list is rebuilt every time the app opens or closes (`refresh`). AlarmManager (inexact, allow-while-idle) fires
// ReminderReceiver, which posts the notification; the list is also saved so it comes back after a reboot.

object Reminders {
    enum class Kind { train, sharpen, match, rest, afterMatch }

    /** One day of the plan, from LabPlan (`offset` 0 = today). `title` = LabPlan.dayTitle, `drills` the count. */
    class Day(val offset: Int, val kind: Kind, val title: String, val minutes: Int, val drills: Int)

    @Serializable
    private class Pending(val id: String, val at: Long, val title: String, val body: String)

    private const val CHANNEL = "reminders"
    private const val STORE = "sm.reminders.pending"
    private const val DAYS = 14
    const val ACTION = "com.skillerai.soccerlab.REMINDER"

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Reminders"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** Is posting allowed (Android 13+ permission granted and not switched off in Settings)? */
    fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Android said no earlier: only the system Settings can change it (Swift: denied()). */
    fun denied(context: Context): Boolean = !allowed(context)

    /** Asks for the POST_NOTIFICATIONS permission (Android 13+); `onResult(true)` when notifications are allowed. */
    @Composable
    fun rememberAsk(onResult: (Boolean) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onResult(it) }
        return remember(launcher) {
            {
                val act = MainActivity.current
                if (Build.VERSION.SDK_INT < 33 || act == null ||
                    ContextCompat.checkSelfPermission(act, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                ) onResult(act == null || allowed(act))
                else launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun turnOff(context: Context) {
        cancelAll(context)
        Prefs.remove(STORE)
    }

    /**
     * Rebuilds every pending reminder. Does nothing (and cancels all) unless `enabled` (Answers.notify == true) and
     * notifications are allowed.
     *  - days: the next 14 days of the plan (offset 0..13), built by the caller from LabPlan.
     *  - trainedToday: Lab.done[today] is not empty (today's note is skipped once training has started).
     *  - streakDays / streakAlive / keptToday / streakDeadlineMillis: AirStreak (deadline = when the fire runs out).
     *  - trialEndMillis: when a free trial renews (Purchases.trialEndsAtMillis), or null.
     */
    fun refresh(
        context: Context,
        enabled: Boolean,
        firstName: String,
        days: List<Day>,
        trainedToday: Boolean,
        streakDays: Int,
        streakAlive: Boolean,
        keptToday: Boolean,
        streakDeadlineMillis: Long?,
        trialEndMillis: Long? = Purchases.trialEndsAtMillis,
    ) {
        val app = context.applicationContext
        cancelAll(app)
        Prefs.remove(STORE)
        if (!enabled || !allowed(app)) return
        ensureChannel(app)
        val now = System.currentTimeMillis()
        val out = mutableListOf<Pending>()

        // 1. training days, 5 PM (match day: a short note at 9 AM instead)
        for (d in days) {
            if (d.offset !in 0 until DAYS) continue
            if (d.kind == Kind.match) {
                val at = at(d.offset, 9)
                if (at > now) out += Pending("match-${d.offset}", at, trf("Match day, %s", firstName),
                    tr("Eat 3 to 4 hours before kick-off, drink water, pack your kit and warm up well. Good luck!"))
                continue
            }
            val at = at(d.offset, 17)
            if (at <= now) continue
            if (d.kind == Kind.rest || d.kind == Kind.afterMatch) continue
            if (d.offset == 0 && trainedToday) continue   // they don't need telling
            out += Pending("train-${d.offset}", at, trf("Today: %s", d.title),
                if (d.kind == Kind.sharpen) trf("%s, match tomorrow. A light %d-minute session, %d drills.", firstName, d.minutes, d.drills)
                else trf("%s, your %d-minute session is ready. %d drills.", firstName, d.minutes, d.drills))
        }

        // 2. the streak is about to go out
        if (streakAlive && !keptToday && streakDeadlineMillis != null) {
            val warn = streakDeadlineMillis - 5 * 3600_000L
            if (warn > now) out += Pending("streak-end", warn, trf("Your %d-day streak ends tonight", streakDays),
                tr("10 minutes of training keeps it alive."))
        }

        // 3. the free trial is about to become a paid plan
        if (trialEndMillis != null) {
            val warn = trialEndMillis - 24 * 3600_000L
            if (warn > now) out += Pending("trial-end", warn, tr("Your free trial ends tomorrow"),
                tr("Your Soccer Lab plan starts then. You can manage it in Settings, under Subscriptions."))
        }

        Prefs.save(STORE, ListSerializer(Pending.serializer()), out)
        for (p in out) schedule(app, p)
    }

    /** After a reboot: schedule what is saved and still in the future. */
    internal fun restore(context: Context) {
        val saved = Prefs.load(STORE, ListSerializer(Pending.serializer())) ?: return
        ensureChannel(context)
        val now = System.currentTimeMillis()
        for (p in saved) if (p.at > now) schedule(context, p)
    }

    private fun at(offset: Int, hour: Int): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, offset)
        set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun ids(): List<String> =
        (0 until DAYS).map { "train-$it" } + (0 until DAYS).map { "match-$it" } + listOf("streak-end", "trial-end")

    private fun intent(context: Context, id: String, title: String = "", body: String = ""): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java).setAction(ACTION)
            .putExtra("id", id).putExtra("title", title).putExtra("body", body)
        return PendingIntent.getBroadcast(context, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun schedule(context: Context, p: Pending) {
        val am = context.getSystemService(AlarmManager::class.java)
        runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.at, intent(context, p.id, p.title, p.body)) }
    }

    private fun cancelAll(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        for (id in ids()) runCatching { am.cancel(intent(context, id)) }
    }

    internal fun post(context: Context, id: String, title: String, body: String) {
        if (!allowed(context)) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_ball)
            .setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true).setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id.hashCode(), n) }
    }
}

/** Posts a reminder when its alarm goes off; puts them back after the phone restarts. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) { Reminders.restore(context); return }
        if (intent.action != Reminders.ACTION) return
        Reminders.post(context, intent.getStringExtra("id").orEmpty(), intent.getStringExtra("title").orEmpty(), intent.getStringExtra("body").orEmpty())
    }
}

/**
 * Swift `Reminders.refresh(store)`: builds the next 14 days from LabPlan and the streak from AppStore, then reschedules.
 * Called at launch, when the app goes to the background, and when the plan or the reminders switch changes.
 */
fun Reminders.refreshFromPlan(context: android.content.Context) {
    val store = com.skillerai.soccerlab.data.AppStore.shared
    val a = store.answers
    val lab = com.skillerai.soccerlab.data.Lab.shared
    val start = java.time.LocalDate.now()
    val days = (0 until 14).map { i ->
        val date = start.plusDays(i.toLong())
        val kind = when (com.skillerai.soccerlab.data.LabPlan.kind(com.skillerai.soccerlab.data.todayKey(date), a)) {
            com.skillerai.soccerlab.data.LabPlan.DayKind.training -> Reminders.Kind.train
            com.skillerai.soccerlab.data.LabPlan.DayKind.sharpen -> Reminders.Kind.sharpen
            com.skillerai.soccerlab.data.LabPlan.DayKind.match -> Reminders.Kind.match
            com.skillerai.soccerlab.data.LabPlan.DayKind.afterMatch -> Reminders.Kind.afterMatch
            com.skillerai.soccerlab.data.LabPlan.DayKind.rest -> Reminders.Kind.rest
        }
        val drills = com.skillerai.soccerlab.data.LabPlan.session(a, date)
        Reminders.Day(i, kind, com.skillerai.soccerlab.data.LabPlan.dayTitle(a, date), drills.sumOf { it.min }, drills.size)
    }
    val air = com.skillerai.soccerlab.data.AirStreak.compute(store.trained)
    refresh(
        context = context,
        enabled = a.notify == true,
        firstName = a.firstName,
        days = days,
        trainedToday = !(lab.done[lab.today] ?: emptyList()).isEmpty(),
        streakDays = air.days,
        streakAlive = air.alive,
        keptToday = air.keptToday,
        streakDeadlineMillis = air.deadline,
    )
}
