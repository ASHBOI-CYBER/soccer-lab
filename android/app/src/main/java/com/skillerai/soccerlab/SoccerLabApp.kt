package com.skillerai.soccerlab

import android.app.Application
import com.skillerai.soccerlab.core.Analytics
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.Prefs
import com.skillerai.soccerlab.core.Purchases
import com.skillerai.soccerlab.core.Supabase
import com.skillerai.soccerlab.ui.Haptics

/** The app process: everything that must exist before the first screen (settings, words, account, haptics). */
class SoccerLabApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        Prefs.start(this)
        Lang.start(this)
        Supabase.start()
        Haptics.start(this)
        Startup.add { Analytics.start(it) }
        Startup.add { Purchases.start(it) }
        Startup.run(this)
    }

    companion object {
        lateinit var instance: SoccerLabApp
            private set
    }
}

/** Launch work the ported data layer and services add to (purchases, analytics, reminders). */
object Startup {
    private val steps = mutableListOf<(Application) -> Unit>()
    fun add(step: (Application) -> Unit) { steps += step }
    fun run(app: Application) { steps.forEach { runCatching { it(app) } } }
}
