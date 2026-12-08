package com.glass.timetable.data

import android.content.Context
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
import kotlinx.coroutines.flow.Flow

/** Thin repository over the DAOs; keeps UI layer decoupled from Room details. */
class CourseRepository(
    private val courseDao: CourseDao,
    private val periodDao: PeriodDao,
    private val semesterDao: SemesterDao,
    private val assignmentDao: AssignmentDao,
    private val examDao: ExamDao
) {
    fun observeCourses(): Flow<List<Course>> = courseDao.observeCourses()

    suspend fun getCourse(id: Long): Course? = courseDao.getCourse(id)

    suspend fun save(course: Course): Long = courseDao.upsert(course)

    suspend fun delete(course: Course) = courseDao.delete(course)

    suspend fun deleteById(id: Long) = courseDao.deleteById(id)

    suspend fun seedPeriodsIfEmpty() {
        if (periodDao.count() == 0) {
            periodDao.seed(SampleData.defaultPeriods)
        }
    }

    fun observeSemester(): Flow<Semester?> = semesterDao.observeCurrent()

    suspend fun saveSemester(semester: Semester): Long = semesterDao.upsert(semester)

    fun observePeriods(): Flow<List<Period>> = periodDao.observePeriods()

    suspend fun savePeriod(period: Period): Long = periodDao.upsert(period)

    suspend fun deletePeriod(id: Long) = periodDao.deleteById(id)

    suspend fun replaceAllCourses(courses: List<Course>) {
        courseDao.clearAll()
        courses.forEach { courseDao.upsert(it) }
    }

    fun observeAssignments(): Flow<List<Assignment>> = assignmentDao.observeAssignments()

    suspend fun saveAssignment(assignment: Assignment): Long = assignmentDao.upsert(assignment)

    suspend fun deleteAssignment(id: Long) = assignmentDao.deleteById(id)

    fun observeExams(): Flow<List<Exam>> = examDao.observeExams()

    suspend fun saveExam(exam: Exam): Long = examDao.upsert(exam)

    suspend fun deleteExam(id: Long) = examDao.deleteById(id)

    companion object {
        @Volatile
        private var INSTANCE: CourseRepository? = null

        fun get(context: Context): CourseRepository {
            val db = AppDatabase.get(context)
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CourseRepository(
                    db.courseDao(), db.periodDao(), db.semesterDao(),
                    db.assignmentDao(), db.examDao()
                ).also { INSTANCE = it }
            }
        }
    }
}
