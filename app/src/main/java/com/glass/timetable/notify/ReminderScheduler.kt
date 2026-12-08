package com.glass.timetable.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import com.glass.timetable.domain.ScheduleCalculator
import java.time.LocalDateTime
import java.time.ZoneId

/** Schedules local pre-class reminders from the real semester and period schedule. */
object ReminderScheduler {
    const val CHANNEL_ID = "class_reminder"
    const val EXTRA_COURSE_ID = "course_id"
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

    fun syncAll(
        context: Context,
        courses: List<Course>,
        semester: Semester?,
        periods: List<Period>
    ) {
        courses.forEach { course ->
            cancelReminder(context, course.id)
            scheduleReminder(context, course, semester, periods)
        }
    }

    fun scheduleReminder(
        context: Context,
        course: Course,
        semester: Semester?,
        periods: List<Period>,
        leadMinutes: Int = 15,
        now: LocalDateTime = LocalDateTime.now()
    ) {
        val occurrence = ScheduleCalculator.nextOccurrence(
            course, semester, periods, now, leadMinutes
        ) ?: return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = occurrence.start.minusMinutes(leadMinutes.toLong())
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pending = pendingIntent(context, course.id, course.name, course.room)

        val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        try {
            if (canScheduleExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    fun cancelReminder(context: Context, courseId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(context, courseId)
        alarmManager.cancel(pending)
        pending.cancel()
    }

    private fun pendingIntent(
        context: Context,
        courseId: Long,
        name: String = "",
        room: String = ""
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_COURSE_ID, courseId)
            putExtra(EXTRA_COURSE_NAME, name)
            putExtra(EXTRA_ROOM, room)
        }
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE_BASE + courseId.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
