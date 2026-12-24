package com.riya.reminder

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.riya.reminder.ui.MainScreen
import com.riya.reminder.ui.RiyaTheme

class MainActivity : ComponentActivity() {
    private var shared by mutableStateOf<String?>(null)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(Lang.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) take(intent)
        setContent { RiyaTheme { MainScreen(shared, onSharedTaken = { shared = null }) } }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); take(intent) }

    private fun take(i: Intent) { if (i.action == Intent.ACTION_SEND) shared = i.getStringExtra(Intent.EXTRA_TEXT)?.take(8_000) }

    override fun onStop() { super.onStop(); if (App.engine.ringing.value.isEmpty()) App.voice.stop() }
}
