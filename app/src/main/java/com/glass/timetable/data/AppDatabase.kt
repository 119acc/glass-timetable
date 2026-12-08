package com.glass.timetable.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.glass.timetable.data.dao.AssignmentDao
import com.glass.timetable.data.dao.CourseDao
import com.glass.timetable.data.dao.ExamDao
import com.glass.timetable.data.dao.PeriodDao
import com.glass.timetable.data.dao.SemesterDao
import com.glass.timetable.data.entity.Assignment
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester

@Database(
    entities = [Course::class, Period::class, Semester::class, Assignment::class, Exam::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun periodDao(): PeriodDao
    abstract fun semesterDao(): SemesterDao
    abstract fun assignmentDao(): AssignmentDao
    abstract fun examDao(): ExamDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "glass-timetable.db"
                ).fallbackToDestructiveMigration()
                    .build().also { INSTANCE = it }
            }
    }
}
