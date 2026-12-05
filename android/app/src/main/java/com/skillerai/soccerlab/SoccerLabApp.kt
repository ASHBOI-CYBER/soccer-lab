package com.skillerai.soccerlab

import android.app.Application

/** The app process: everything that must exist before the first screen (settings, words, purchases, analytics). */
class SoccerLabApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: SoccerLabApp
            private set
    }
}
