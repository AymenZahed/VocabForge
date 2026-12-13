package com.vocabforge.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationChannels {
    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            ReminderWorker.CHANNEL_ID,
            "Study reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Reminds you when vocabulary cards are due" }
        manager.createNotificationChannel(channel)
    }
}
