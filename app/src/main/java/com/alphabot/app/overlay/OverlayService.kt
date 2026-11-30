package com.alphabot.app.overlay

import android.app.Service
import android.content.Intent
import android.os.IBinder

// الفقاعة العايمة، هنكتبها في مرحلة الواجهة
class OverlayService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
