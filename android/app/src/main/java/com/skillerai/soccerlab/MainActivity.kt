package com.skillerai.soccerlab

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.Supabase
import com.skillerai.soccerlab.ui.SoccerLabTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        current = this
        handle(intent)
        setContent { SoccerLabTheme { Root() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** soccerlab://login?code=... : the browser sign-in (Apple) came back. */
    private fun handle(i: Intent?) {
        val uri = i?.data ?: return
        if (uri.scheme == "soccerlab" && uri.host == "login") {
            lifecycleScope.launch {
                try { if (Supabase.finishBrowserSignIn(uri)) Account.afterSignIn() } catch (e: Exception) { Account.error = Account.say(e) }
            }
        }
    }

    /** Keep the screen on while a drill clock runs (Swift: isIdleTimerDisabled). */
    fun keepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        var current: MainActivity? = null
            private set
    }
}
