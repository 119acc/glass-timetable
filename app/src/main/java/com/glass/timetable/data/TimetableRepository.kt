package com.glass.timetable.data

import com.glass.timetable.data.dao.CourseDao
import com.glass.timetable.data.dao.ExamDao
import com.glass.timetable.data.dao.HomeworkDao
import com.glass.timetable.data.dao.PeriodDao
import com.glass.timetable.data.dao.SemesterDao
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import kotlinx.coroutines.flow.Flow

class TimetableRepository(
    private val courseDao: CourseDao,
    private val semesterDao: SemesterDao,
    private val periodDao: PeriodDao,
    private val homeworkDao: HomeworkDao,
    private val examDao: ExamDao,
) {
    fun observeActiveSemester(): Flow<Semester?> = semesterDao.observeActive()
    fun observePeriods(): Flow<List<Period>> = periodDao.observeAll()
    fun observeCourses(semesterId: Long): Flow<List<Course>> = courseDao.observeBySemester(semesterId)
    fun observeHomework(): Flow<List<Homework>> = homeworkDao.observeAll()
    fun observeUpcomingHomework(): Flow<List<Homework>> = homeworkDao.observeUpcoming()
    fun observeExams(): Flow<List<Exam>> = examDao.observeAll()
    fun observeExamsFrom(from: Long): Flow<List<Exam>> = examDao.observeFrom(from)

    suspend fun getActiveSemester(): Semester? = semesterDao.getActive()
    suspend fun listPeriods(): List<Period> = periodDao.listAll()
    suspend fun listCourses(semesterId: Long): List<Course> = courseDao.listBySemester(semesterId)
    suspend fun getCourse(id: Long): Course? = courseDao.getById(id)

    suspend fun upsertSemester(s: Semester): Long {
        val id = if (s.id == 0L) semesterDao.insert(s) else { semesterDao.update(s); s.id }
        if (s.isActive) {
            semesterDao.clearActive()
            semesterDao.setActive(id)
        }
        return id
    }

    suspend fun setActiveSemester(id: Long) {
        semesterDao.clearActive()
        semesterDao.setActive(id)
    }

    suspend fun replacePeriods(periods: List<Period>) {
        periodDao.clear()
        periodDao.insertAll(periods)
    }

    suspend fun upsertCourse(c: Course): Long =
        if (c.id == 0L) courseDao.insert(c) else { courseDao.update(c); c.id }

    suspend fun insertCourses(courses: List<Course>) = courseDao.insertAll(courses)
    suspend fun deleteCourse(id: Long) = courseDao.deleteById(id)
    suspend fun deleteCoursesBySemester(semesterId: Long) = courseDao.deleteBySemester(semesterId)

    suspend fun upsertHomework(h: Homework): Long =
        if (h.id == 0L) homeworkDao.insert(h) else { homeworkDao.update(h); h.id }
    suspend fun deleteHomework(id: Long) = homeworkDao.deleteById(id)

    suspend fun upsertExam(e: Exam): Long =
        if (e.id == 0L) examDao.insert(e) else { examDao.update(e); e.id }
    suspend fun deleteExam(id: Long) = examDao.deleteById(id)

    suspend fun replaceAll(
        semester: Semester,
        periods: List<Period>,
        courses: List<Course>,
        homework: List<Homework>,
        exams: List<Exam>,
    ) {
        val semId = semesterDao.insert(semester.copy(isActive = true))
        semesterDao.clearActive()
        semesterDao.setActive(semId)
        periodDao.clear()
        periodDao.insertAll(periods.map { it.copy() })
        courseDao.deleteBySemester(semId)
        courseDao.insertAll(courses.map { it.copy(semesterId = semId, id = 0) })
        homeworkDao.insertAll(homework.map { it.copy(id = 0) })
        examDao.insertAll(exams.map { it.copy(id = 0) })
    }
}
