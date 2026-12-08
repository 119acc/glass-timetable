package com.glass.timetable

import android.app.Application
import com.glass.timetable.data.AppDatabase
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
            courseDao = db.courseDao(),
            semesterDao = db.semesterDao(),
            periodDao = db.periodDao(),
            homeworkDao = db.homeworkDao(),
            examDao = db.examDao(),
        )
        settings = SettingsManager(this)
        reminderScheduler = ReminderScheduler(this, repository)
        reminderScheduler.createChannel()

        appScope.launch { seedIfEmpty() }
    }

    private suspend fun seedIfEmpty() {
        if (!settings.seeded.first()) {
            if (repository.getActiveSemester() == null) {
                val sem = DefaultData.defaultSemester()
                val semId = repository.upsertSemester(sem)
                repository.replacePeriods(DefaultData.defaultPeriods())
                repository.insertCourses(DefaultData.sampleCourses(semId))
                DefaultData.sampleHomework().forEach { repository.upsertHomework(it) }
                DefaultData.sampleExams().forEach { repository.upsertExam(it) }
            }
            settings.markSeeded()
        }
        // 每次启动都重排一次提醒（数据可能在别处变更、闹钟可能失效）。
        reminderScheduler.reschedule()
    }

    companion object {
        lateinit var instance: GlassApp
            private set
    }
}
