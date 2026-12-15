package com.glass.timetable

import android.app.Application
import com.glass.timetable.data.AppDatabase
import com.glass.timetable.data.AutoBackup
import com.glass.timetable.data.DefaultData
import com.glass.timetable.data.SettingsManager
import com.glass.timetable.data.TimetableRepository
import com.glass.timetable.notify.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class GlassApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: TimetableRepository
        private set
    lateinit var settings: SettingsManager
        private set
    lateinit var reminderScheduler: ReminderScheduler
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        val db = AppDatabase.get(this)
        repository = TimetableRepository(
            database = db,
            courseDao = db.courseDao(),
            semesterDao = db.semesterDao(),
            periodDao = db.periodDao(),
            homeworkDao = db.homeworkDao(),
            examDao = db.examDao(),
            gradeDao = db.gradeDao(),
            cancellationDao = db.courseCancellationDao(),
            rescheduleDao = db.courseRescheduleDao(),
            eventDao = db.scheduleEventDao(),
        )
        settings = SettingsManager(this)
        reminderScheduler = ReminderScheduler(this, repository)
        reminderScheduler.createChannel()

        appScope.launch { seedIfEmpty() }
    }

    private suspend fun seedIfEmpty() {
        if (!settings.seeded.first()) {
            if (repository.getActiveSemester() == null) {
                repository.upsertSemester(DefaultData.defaultSemester())
                repository.replacePeriods(DefaultData.defaultPeriods())
            }
            settings.markSeeded()
        }
        // 每次启动都重排一次提醒（数据可能在别处变更、闹钟可能失效）。
        reminderScheduler.reschedule()
        // 归一历史考试时间里的脏数据（非法起止时间清空为全天）。
        repository.normalizeExamTimes()
        // 同上归一自定义日程的非法起止时间。
        repository.normalizeEventTimes()
        // 顺手做一次自动备份：内部按 24h 节流，一天最多写一份，保留最近 5 份。
        // 放在 reschedule 之后，备份里的数据就是这一轮整理过的库。
        AutoBackup.runIfDue(this@GlassApp) { repository.exportBackupJson() }
    }

    companion object {
        lateinit var instance: GlassApp
            private set
    }
}
