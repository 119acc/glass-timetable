package com.glass.timetable.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.glass.timetable.BuildConfig
import com.glass.timetable.data.dao.CourseCancellationDao
import com.glass.timetable.data.dao.CourseDao
import com.glass.timetable.data.dao.CourseRescheduleDao
import com.glass.timetable.data.dao.ExamDao
import com.glass.timetable.data.dao.GradeDao
import com.glass.timetable.data.dao.HomeworkDao
import com.glass.timetable.data.dao.PeriodDao
import com.glass.timetable.data.dao.ScheduleEventDao
import com.glass.timetable.data.dao.SemesterDao
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseCancellation
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Grade
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.ScheduleEvent
import com.glass.timetable.data.entity.Semester

@Database(
    entities = [
        Course::class, Semester::class, Period::class, Homework::class, Exam::class, Grade::class,
        CourseCancellation::class, CourseReschedule::class, ScheduleEvent::class,
    ],
    version = 6,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun semesterDao(): SemesterDao
    abstract fun periodDao(): PeriodDao
    abstract fun homeworkDao(): HomeworkDao
    abstract fun examDao(): ExamDao
    abstract fun gradeDao(): GradeDao
    abstract fun courseCancellationDao(): CourseCancellationDao
    abstract fun courseRescheduleDao(): CourseRescheduleDao
    abstract fun scheduleEventDao(): ScheduleEventDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "glass_timetable.db"
            ).apply {
                // 调试期允许破坏性迁移：改 schema 后不会因迁移缺失而启动崩溃。
                // Release 保持严格，强制在升级前编写正式迁移策略（见 RELEASE_NOTES 已知限制）。
                if (BuildConfig.DEBUG) fallbackToDestructiveMigration(dropAllTables = false)
            }.build()
                .also { INSTANCE = it }
        }
    }
}
