package com.qingjian.checkin

import android.app.Application
import com.qingjian.checkin.remind.Notifier

class CheckinApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannel(this)
    }
}
