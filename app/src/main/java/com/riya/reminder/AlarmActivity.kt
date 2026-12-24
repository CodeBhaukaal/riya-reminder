package com.riya.reminder

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import com.riya.reminder.ui.AlarmScreen
import com.riya.reminder.ui.RiyaTheme

/** The full-screen character, also over the lock screen. */
class AlarmActivity : ComponentActivity() {
    private var asked by mutableLongStateOf(0L)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(Lang.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 27) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        asked = intent.getLongExtra("id", 0)
        setContent { RiyaTheme { AlarmScreen(asked, onClose = ::finish) } }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); asked = intent.getLongExtra("id", 0) }
}
