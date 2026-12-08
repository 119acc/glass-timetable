package com.glass.timetable.notify

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.glass.timetable.R
import com.glass.timetable.data.AppDatabase
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Posts the reminder and schedules the following valid occurrence. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val courseId = intent.getLongExtra(ReminderScheduler.EXTRA_COURSE_ID, 0)
        val name = intent.getStringExtra(ReminderScheduler.EXTRA_COURSE_NAME) ?: "课程"
        val room = intent.getStringExtra(ReminderScheduler.EXTRA_ROOM).orEmpty()
        val text = if (room.isNotBlank()) "$name · $room" else name
        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("即将上课")
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        context.getSystemService(NotificationManager::class.java)
            ?.notify(if (courseId != 0L) courseId.hashCode() else name.hashCode(), notification)

        if (courseId == 0L) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(appContext)
                val course = db.courseDao().getCourse(courseId) ?: return@launch
                ReminderScheduler.scheduleReminder(
                    appContext,
                    course,
                    db.semesterDao().getCurrent(),
                    db.periodDao().observePeriods().first(),
                    now = LocalDateTime.now().plusSeconds(1)
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
