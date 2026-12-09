package com.glass.timetable.data

import androidx.room.withTransaction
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

data class TimetableSnapshot(
    val semesters: List<Semester>,
    val periods: List<Period>,
    val courses: List<Course>,
    val homework: List<Homework>,
    val exams: List<Exam>,
)

class TimetableRepository(
    private val database: AppDatabase,
    private val courseDao: CourseDao,
    private val semesterDao: SemesterDao,
    private val periodDao: PeriodDao,
    private val homeworkDao: HomeworkDao,
    private val examDao: ExamDao,
) {
    fun observeActiveSemester(): Flow<Semester?> = semesterDao.observeActive()
    fun observeSemesters(): Flow<List<Semester>> = semesterDao.observeAll()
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
    suspend fun isPeriodInUse(number: Int): Boolean = courseDao.countUsingPeriod(number) > 0

    /** 在同一个 Room 事务里读取一致快照，避免导出时混用不同 StateFlow 的新旧值。 */
    suspend fun snapshot(): TimetableSnapshot = database.withTransaction {
        TimetableSnapshot(
            semesters = semesterDao.listAll(),
            periods = periodDao.listAll(),
            courses = courseDao.listAll(),
            homework = homeworkDao.listAll(),
            exams = examDao.listAll(),
        )
    }

    suspend fun upsertSemester(s: Semester): Long = database.withTransaction {
        val id = if (s.id == 0L) semesterDao.insert(s) else { semesterDao.update(s); s.id }
        if (s.isActive || semesterDao.getActive() == null) {
            semesterDao.clearActive()
            semesterDao.setActive(id)
        }
        id
    }

    suspend fun setActiveSemester(id: Long) = database.withTransaction {
        semesterDao.clearActive()
        semesterDao.setActive(id)
    }

    suspend fun replacePeriods(periods: List<Period>) = database.withTransaction {
        periodDao.clear()
        periodDao.insertAll(periods)
    }

    suspend fun upsertCourse(c: Course): Long =
        if (c.id == 0L) courseDao.insert(c) else { courseDao.update(c); c.id }

    suspend fun insertCourses(courses: List<Course>) = courseDao.insertAll(courses)
    suspend fun deleteCourse(id: Long) = database.withTransaction {
        homeworkDao.clearCourseReference(id)
        examDao.clearCourseReference(id)
        courseDao.deleteById(id)
    }

    suspend fun replaceCourses(semesterId: Long, courses: List<Course>) = database.withTransaction {
        homeworkDao.clearCourseReferencesBySemester(semesterId)
        examDao.clearCourseReferencesBySemester(semesterId)
        courseDao.deleteBySemester(semesterId)
        courseDao.insertAll(courses.map { it.copy(id = 0, semesterId = semesterId) })
    }

    suspend fun deleteSemester(id: Long) = database.withTransaction {
        val wasActive = semesterDao.getById(id)?.isActive == true
        homeworkDao.clearCourseReferencesBySemester(id)
        examDao.clearCourseReferencesBySemester(id)
        courseDao.deleteBySemester(id)
        semesterDao.deleteById(id)
        if (wasActive) semesterDao.getLatest()?.let { semesterDao.setActive(it.id) }
    }

    suspend fun upsertHomework(h: Homework): Long =
        if (h.id == 0L) homeworkDao.insert(h) else { homeworkDao.update(h); h.id }
    suspend fun deleteHomework(id: Long) = homeworkDao.deleteById(id)

    suspend fun upsertExam(e: Exam): Long =
        if (e.id == 0L) examDao.insert(e) else { examDao.update(e); e.id }
    suspend fun deleteExam(id: Long) = examDao.deleteById(id)

    /** 原子恢复全量备份，并将旧学期、课程 id 映射到恢复后的新 id。 */
    suspend fun restoreBackup(model: BackupModel) = database.withTransaction {
        require(model.app == "glass-timetable" && model.version in 1..3) { "不支持的备份版本" }
        val semesters = model.semesters.ifEmpty { listOf(model.semester) }
        require(semesters.isNotEmpty() && semesters.all {
            it.name.isNotBlank() && it.startDate > 0 && it.totalWeeks in 1..104
        })
        if (model.version >= 3) {
            require(model.semesters.isNotEmpty() && semesters.all { it.key.isNotBlank() })
            require(semesters.map { it.key }.distinct().size == semesters.size)
            require(model.courses.all { it.semesterKey.isNotBlank() })
        }
        require(model.periods.isNotEmpty() && model.periods.all {
            it.number > 0 && WeekUtils.parseTime(it.startTime) >= 0 &&
                WeekUtils.parseTime(it.endTime) > WeekUtils.parseTime(it.startTime)
        })
        require(model.periods.map { it.number }.distinct().size == model.periods.size)
        require(model.courses.all {
            it.name.isNotBlank() && it.weekday in 1..7 && it.startPeriod >= 1 &&
                it.endPeriod >= it.startPeriod && it.weekStart >= 1 && it.weekEnd >= it.weekStart &&
                it.weekEnd <= 104 && it.weekParity in 0..2
        })

        homeworkDao.clear()
        examDao.clear()
        courseDao.clear()
        semesterDao.clear()
        periodDao.clear()

        val semesterIds = mutableMapOf<String, Long>()
        semesters.forEachIndexed { index, dto ->
            val key = dto.key.ifBlank { "legacy-$index" }
            semesterIds[key] = semesterDao.insert(
                Semester(
                    name = dto.name,
                    startDate = dto.startDate,
                    totalWeeks = dto.totalWeeks,
                    isActive = false,
                )
            )
        }
        val activeKey = semesters.firstOrNull { it.isActive }?.key
        val activeSemesterId = semesterIds[activeKey] ?: semesterIds.values.first()
        semesterDao.setActive(activeSemesterId)
        periodDao.insertAll(model.periods.map { Period(it.number, it.startTime, it.endTime, it.label) })

        val firstSemesterId = semesterIds.values.first()
        val courseIds = mutableMapOf<String, Long>()
        val courseIdsByName = mutableMapOf<String, Long>()
        model.courses.forEach { dto ->
            val semesterId = if (dto.semesterKey.isBlank()) {
                firstSemesterId
            } else {
                requireNotNull(semesterIds[dto.semesterKey]) { "课程引用了不存在的学期" }
            }
            val id = courseDao.insert(BackupModelMapper.run { dto.toEntity(semesterId) })
            if (dto.key.isNotBlank()) courseIds[dto.key] = id
            courseIdsByName.putIfAbsent(dto.name, id)
        }
        fun courseId(key: String?, legacyName: String?): Long? =
            key?.let(courseIds::get) ?: legacyName?.let(courseIdsByName::get)

        homeworkDao.insertAll(model.homework.map {
            Homework(
                title = it.title,
                courseId = courseId(it.courseKey, it.courseName),
                dueAt = it.dueAt,
                note = it.note,
                done = it.done,
                priority = it.priority,
            )
        })
        examDao.insertAll(model.exams.map {
            Exam(
                title = it.title,
                courseId = courseId(it.courseKey, it.courseName),
                classroom = it.classroom,
                date = it.date,
                startTime = it.startTime,
                endTime = it.endTime,
                note = it.note,
            )
        })
    }
}
