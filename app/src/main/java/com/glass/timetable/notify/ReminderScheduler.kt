package com.glass.timetable.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.glass.timetable.GlassApp
import com.glass.timetable.data.TimetableRepository
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 上课 / 作业提醒调度：用 AlarmManager 精确唤醒，由 [ReminderReceiver] 弹出通知。
 * 每次数据变更后调用 [reschedule] 重算（先取消旧闹钟再排新的）。
 */
class ReminderScheduler(
    private val context: Context,
    private val repo: TimetableRepository,
) {
    private val app: GlassApp get() = context.applicationContext as GlassApp
    private val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val nm = NotificationManagerCompat.from(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java)
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(CHANNEL_ID, "课程提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "上课与作业截止提醒"
                enableVibration(true)
            }
            mgr.createNotificationChannel(ch)
        }
    }

    /** 异步触发重算（不阻塞调用方）。 */
    fun rescheduleAsync() {
        scope.launch { runCatching { reschedule() } }
    }

    suspend fun reschedule() {
        createChannel()
        cancelAll()
        val settings = app.settings
        if (!settings.remindersEnabled.first()) return
        val lead = settings.reminderLead.first().coerceAtLeast(0)
        val sem = repo.getActiveSemester() ?: return
        val periods = repo.listPeriods().associateBy { it.number }
        val courses = repo.listCourses(sem.id)
        val now = System.currentTimeMillis()

        // 课程：取未来 3 周内该课最早一次发生
        val currentWeek = WeekUtils.currentWeek(sem.startDate, sem.totalWeeks)
        for (c in courses) {
            val next = nextOccurrence(c, periods, sem.startDate, currentWeek, now) ?: continue
            val trigger = next.first - lead * 60_000L
            if (trigger <= now) continue
            scheduleExact(
                requestCode = COURSE_BASE + c.id.toInt(),
                trigger = trigger,
                title = "即将上课：${c.name}",
                text = buildString {
                    append(next.second)
                    if (c.classroom.isNotBlank()) append(" · ${c.classroom}")
                    if (c.teacher.isNotBlank()) append(" · ${c.teacher}")
                },
            )
        }

        // 作业：截止前提醒
        for (h in repo.observeHomework().first()) {
            if (h.done || h.dueAt <= 0) continue
            val trigger = h.dueAt - lead * 60_000L
            if (trigger <= now) continue
            scheduleExact(
                requestCode = HOMEWORK_BASE + h.id.toInt(),
                trigger = trigger,
                title = "作业即将截止：${h.title}",
                text = h.note.ifBlank { "记得完成哦" },
            )
        }
    }

    private fun nextOccurrence(
        c: Course,
        periods: Map<Int, com.glass.timetable.data.entity.Period>,
        semesterStart: Long,
        startWeek: Int,
        now: Long,
    ): Pair<Long, String>? {
        val period = periods[c.startPeriod] ?: return null
        val startMin = WeekUtils.parseTime(period.startTime)
        if (startMin < 0) return null
        for (w in startWeek..(startWeek + 2)) {
            if (w < c.weekStart || w > c.weekEnd) {
                val extras = c.extraWeeks.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                if (w !in extras) continue
            }
            if (!c.occursInWeek(w)) continue
            val day = WeekUtils.weekMonday(semesterStart, w) + (c.weekday - 1).toLong() * 86400_000
            val cal = Calendar.getInstance().apply {
                timeInMillis = day
                set(Calendar.HOUR_OF_DAY, startMin / 60)
                set(Calendar.MINUTE, startMin % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis > now) {
                return cal.timeInMillis to "${WeekUtils.dateText(cal.timeInMillis)} ${period.startTime}"
            }
        }
        return null
    }

    private fun scheduleExact(requestCode: Int, trigger: Long, title: String, text: String) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMIND
            putExtra(EXTRA_ID, requestCode)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_TEXT, text)
        }
        val pi = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    private fun cancelAll() {
        for (kind in intArrayOf(COURSE_BASE, HOMEWORK_BASE)) {
            // 已排过的 ID 区间：简单按实体 id 上限清理（id 递增，扫一个足够大的窗口）
            for (i in 0 until 10_000) {
                val code = kind + i
                val pi = PendingIntent.getBroadcast(
                    context, code,
                    Intent(context, ReminderReceiver::class.java).apply { action = ACTION_REMIND },
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pi != null) {
                    am.cancel(pi)
                    pi.cancel()
                } else if (i > 200) break
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "glass_reminders"
        const val ACTION_REMIND = "com.glass.timetable.action.REMIND"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"
        private const val COURSE_BASE = 1_000_000
        private const val HOMEWORK_BASE = 2_000_000
    }
}
