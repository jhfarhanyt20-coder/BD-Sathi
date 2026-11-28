package com.bdcoder.sathi

import android.app.Application
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Notifier

class SathiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Notifier.channels(this)
        Alarms.rescheduleAll(this)
    }
}
