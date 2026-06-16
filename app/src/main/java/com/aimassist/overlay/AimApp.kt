package com.aimassist.overlay

import android.app.Application
import com.aimassist.overlay.service.NotificationHelper

class AimApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
    }
}
