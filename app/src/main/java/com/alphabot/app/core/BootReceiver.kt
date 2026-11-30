package com.alphabot.app.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // هنشغّل الحارس هنا بعد ما نظبط إذن المايك في مرحلة لاحقة
    }
}
