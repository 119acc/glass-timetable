package com.glass.timetable.notify

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.glass.timetable.R

/** Broadcast receiver that posts the pre-class reminder notification. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra(ReminderScheduler.EXTRA_COURSE_NAME) ?: "课程"
        val room = intent.getStringExtra(ReminderScheduler.EXTRA_ROOM).orEmpty()
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val text = if (room.isNotBlank()) "$name · $room" else name
        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("即将上课")
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(name.hashCode(), notification)
    }
}
