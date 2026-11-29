package com.bdcoder.sathi

import android.app.Application
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Notifier

class SathiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        Store.init(this)
        Notifier.channels(this)
        Alarms.rescheduleAll(this)
        // files left by forms that were closed without saving
        val d = Store.current
        com.bdcoder.sathi.data.Photos.cleanup(this, d.medicines.mapNotNull { it.photo }.toSet() + "camera.jpg")
        com.bdcoder.sathi.data.VoiceClips.cleanup(this, d.profiles.mapNotNull { it.voiceFile }.toSet())
    }
}
