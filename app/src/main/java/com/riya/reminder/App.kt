package com.riya.reminder

import android.app.Application
import android.content.res.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val dp = createDeviceProtectedStorageContext()
        prefs = PrefStore(dp)
        Lang.init(this)
        store = Store(dp)
        voice = Voice(dp, prefs)
        engine = Engine(this, store, prefs)
        Notes.createChannels(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig); Lang.refresh() }

    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); voice.trim() }

    companion object {
        lateinit var prefs: PrefStore; private set
        lateinit var store: Store; private set
        lateinit var engine: Engine; private set
        lateinit var voice: Voice; private set
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
}
