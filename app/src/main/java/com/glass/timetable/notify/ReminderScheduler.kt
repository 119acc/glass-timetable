package com.glass.timetable.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.glass.timetable.data.entity.Course
import java.util.Calendar

/** Schedules local pre-class reminders via AlarmManager; no persistent background service. */
object ReminderScheduler {
    const val CHANNEL_ID = "class_reminder"
    const val EXTRA_COURSE_NAME = "course_name"
    const val EXTRA_ROOM = "course_room"
    private const val REQUEST_CODE_BASE = 10000

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "上课提醒", NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "课程开始前提醒" }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    fun scheduleReminder(context: Context, course: Course, leadMinutes: Int = 15) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val calendar = nextClassStart(course) ?: return
        calendar.add(Calendar.MINUTE, -leadMinutes)

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_COURSE_NAME, course.name)
            putExtra(EXTRA_ROOM, course.room)
        }
        val pending = PendingIntent.getBroadcast(
            context, REQUEST_CODE_BASE + course.id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
    }

    fun cancelReminder(context: Context, course: Course) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context, REQUEST_CODE_BASE + course.id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pending)
    }

    private fun nextClassStart(course: Course): Calendar? {
        val dayMap = mapOf(1 to Calendar.MONDAY, 2 to Calendar.TUESDAY, 3 to Calendar.WEDNESDAY,
            4 to Calendar.THURSDAY, 5 to Calendar.FRIDAY, 6 to Calendar.SATURDAY, 7 to Calendar.SUNDAY)
        val target = dayMap[course.dayOfWeek] ?: return null
        val cal = Calendar.getInstance()
        while (cal.get(Calendar.DAY_OF_WEEK) != target) cal.add(Calendar.DAY_OF_YEAR, 1)
        val startHour = if (course.startPeriod <= 4) 8 + (course.startPeriod - 1) / 2 else 14 + (course.startPeriod - 5) / 2
        val startMinute = if (course.startPeriod % 2 == 1) 0 else 55
        cal.set(Calendar.HOUR_OF_DAY, startHour)
        cal.set(Calendar.MINUTE, startMinute)
        cal.set(Calendar.SECOND, 0)
        if (cal.before(Calendar.getInstance())) cal.add(Calendar.DAY_OF_YEAR, 7)
        return cal
    }
}
