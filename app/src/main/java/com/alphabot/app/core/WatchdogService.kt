package com.alphabot.app.core

import android.app.Service
import android.content.Intent
import android.os.IBinder

// ميزة 180: خدمة دايمة عشان أندرويد ميقفلش التطبيق
class WatchdogService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ForegroundHelper.start(this, 1, "شغال في الخلفية")
        return START_STICKY
    }
}
