package com.alphabot.app.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build

object ForegroundHelper {
    fun start(service: Service, id: Int, text: String) {
        val nm = service.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("alpha_bg", "ALPHA BOT", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = Notification.Builder(service, "alpha_bg")
            .setContentTitle("ALPHA BOT")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            service.startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            service.startForeground(id, notification)
        }
    }
}
