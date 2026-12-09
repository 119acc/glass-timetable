package com.glass.timetable.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.glass.timetable.GlassApp
import com.glass.timetable.data.TimetableRepository
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Period
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

/** 上课、作业和考试提醒。每次触发后由 [ReminderReceiver] 再次滚动调度。 */
class ReminderScheduler(
    private val context: Context,
    private val repo: TimetableRepository,
) {
    private val app: GlassApp get() = context.applicationContext as GlassApp
    private val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val rescheduleMutex = Mutex()

    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(CHANNEL_ID, "课程提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "上课、作业截止与考试开始提醒"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun rescheduleAsync() {
        scope.launch { runCatching { reschedule() } }
    }

    suspend fun reschedule() = rescheduleMutex.withLock {
        createChannel()
        cancelStoredAlarms()
        val scheduledCodes = mutableSetOf<Int>()
        try {
            val settings = app.settings
            if (!settings.remindersEnabled.first()) return@withLock
            val lead = settings.reminderLead.first().coerceAtLeast(0)
            val semester = repo.getActiveSemester() ?: return@withLock
            val periods = repo.listPeriods().associateBy { it.number }
            val canceledWeeks = repo.listCancellations(semester.id)
                .groupBy { it.courseId }
                .mapValues { entry -> entry.value.map { it.week }.toSet() }
            val reschedulesByCourse = repo.listReschedules(semester.id)
                .groupBy { it.courseId }
                .mapValues { entry -> entry.value.associateBy { it.week } }
            val now = System.currentTimeMillis()

            for (course in repo.listCourses(semester.id)) {
                val next = nextCourseReminder(
                    course = course,
                    periods = periods,
                    semesterStart = semester.startDate,
                    totalWeeks = semester.totalWeeks,
                    now = now,
                    leadMinutes = lead,
                    canceledWeeks = canceledWeeks[course.id].orEmpty(),
                    reschedules = reschedulesByCourse[course.id].orEmpty(),
                ) ?: continue
                scheduleExact(
                    requestCode = COURSE_BASE + course.id.toInt(),
                    trigger = next.first,
                    title = "即将上课：${course.name}",
                    text = buildString {
                        append(next.second)
                        if (course.classroom.isNotBlank()) append(" · ${course.classroom}")
                        if (course.teacher.isNotBlank()) append(" · ${course.teacher}")
                    },
                    scheduledCodes = scheduledCodes,
                )
            }

            for (homework in repo.observeHomework().first()) {
                if (homework.done || homework.dueAt <= 0) continue
                val trigger = homework.dueAt - lead * 60_000L
                if (trigger <= now) continue
                scheduleExact(
                    requestCode = HOMEWORK_BASE + homework.id.toInt(),
                    trigger = trigger,
                    title = "作业即将截止：${homework.title}",
                    text = homework.note.ifBlank { "记得完成哦" },
                    scheduledCodes = scheduledCodes,
                )
            }

            for (exam in repo.observeExams().first()) {
                val startMinute = WeekUtils.parseTime(exam.startTime).takeIf { it >= 0 } ?: (9 * 60)
                val examStart = Calendar.getInstance().run {
                    timeInMillis = exam.date
                    set(Calendar.HOUR_OF_DAY, startMinute / 60)
                    set(Calendar.MINUTE, startMinute % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    timeInMillis
                }
                val trigger = examStart - lead * 60_000L
                if (trigger <= now) continue
                scheduleExact(
                    requestCode = EXAM_BASE + exam.id.toInt(),
                    trigger = trigger,
                    title = "考试即将开始：${exam.title}",
                    text = buildString {
                        append("${WeekUtils.dateText(examStart)} ${exam.startTime.ifBlank { "09:00" }}")
                        if (exam.classroom.isNotBlank()) append(" · ${exam.classroom}")
                    },
                    scheduledCodes = scheduledCodes,
                )
            }
        } finally {
            prefs.edit().putStringSet(KEY_SCHEDULED_CODES, scheduledCodes.map(Int::toString).toSet()).apply()
        }
    }

    private fun scheduleExact(
        requestCode: Int,
        trigger: Long,
        title: String,
        text: String,
        scheduledCodes: MutableSet<Int>,
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMIND
            putExtra(EXTRA_ID, requestCode)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_TEXT, text)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
            scheduledCodes += requestCode
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
            scheduledCodes += requestCode
        }
    }

    private fun cancelStoredAlarms() {
        val codes = prefs.getStringSet(KEY_SCHEDULED_CODES, emptySet()).orEmpty()
        codes.mapNotNull(String::toIntOrNull).forEach(::cancelAlarm)
        prefs.edit().remove(KEY_SCHEDULED_CODES).apply()
    }

    private fun cancelAlarm(requestCode: Int) {
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode,
            Intent(context, ReminderReceiver::class.java).apply { action = ACTION_REMIND },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        am.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    companion object {
        const val CHANNEL_ID = "glass_reminders"
        const val ACTION_REMIND = "com.glass.timetable.action.REMIND"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"
        private const val PREFS_NAME = "glass_reminder_schedule"
        private const val KEY_SCHEDULED_CODES = "scheduled_codes"
        private const val COURSE_BASE = 1_000_000
        private const val HOMEWORK_BASE = 2_000_000
        private const val EXAM_BASE = 3_000_000
    }
}

/** 找到整个学期内下一条仍在未来的课程提醒，而不是只搜索未来三周。 */
internal fun nextCourseReminder(
    course: Course,
    periods: Map<Int, Period>,
    semesterStart: Long,
    totalWeeks: Int,
    now: Long,
    leadMinutes: Int,
    canceledWeeks: Set<Int> = emptySet(),
    reschedules: Map<Int, CourseReschedule> = emptyMap(),
): Pair<Long, String>? {
    val firstWeek = WeekUtils.currentWeek(semesterStart, totalWeeks, now)
    for (week in firstWeek..totalWeeks) {
        if (!course.occursInWeek(week)) continue
        if (week in canceledWeeks) continue
        val adjust = reschedules[week]
        val startPeriod = adjust?.startPeriod ?: course.startPeriod
        val weekday = adjust?.weekday ?: course.weekday
        val period = periods[startPeriod] ?: continue
        val startMinute = WeekUtils.parseTime(period.startTime)
        if (startMinute < 0) continue
        val classTime = Calendar.getInstance().apply {
            timeInMillis = WeekUtils.weekMonday(semesterStart, week)
            add(Calendar.DAY_OF_YEAR, weekday - 1)
            set(Calendar.HOUR_OF_DAY, startMinute / 60)
            set(Calendar.MINUTE, startMinute % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val trigger = classTime - leadMinutes.coerceAtLeast(0) * 60_000L
        if (trigger > now) {
            return trigger to "${WeekUtils.dateText(classTime)} ${period.startTime}"
        }
    }
    return null
}
