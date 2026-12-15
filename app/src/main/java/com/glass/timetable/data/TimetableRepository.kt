package com.glass.timetable.data

import androidx.room.withTransaction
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
import kotlinx.coroutines.flow.Flow

data class TimetableSnapshot(
    val semesters: List<Semester>,
    val periods: List<Period>,
    val courses: List<Course>,
    val homework: List<Homework>,
    val exams: List<Exam>,
    val grades: List<Grade> = emptyList(),
    val cancellations: List<CourseCancellation> = emptyList(),
    val reschedules: List<CourseReschedule> = emptyList(),
    val events: List<ScheduleEvent> = emptyList(),
)

class TimetableRepository(
    private val database: AppDatabase,
    private val courseDao: CourseDao,
    private val semesterDao: SemesterDao,
    private val periodDao: PeriodDao,
    private val homeworkDao: HomeworkDao,
    private val examDao: ExamDao,
    private val gradeDao: GradeDao,
    private val cancellationDao: CourseCancellationDao,
    private val rescheduleDao: CourseRescheduleDao,
    private val eventDao: ScheduleEventDao,
) {
    fun observeActiveSemester(): Flow<Semester?> = semesterDao.observeActive()
    fun observeSemesters(): Flow<List<Semester>> = semesterDao.observeAll()
    fun observePeriods(): Flow<List<Period>> = periodDao.observeAll()
    fun observeCourses(semesterId: Long): Flow<List<Course>> = courseDao.observeBySemester(semesterId)
    fun observeHomework(): Flow<List<Homework>> = homeworkDao.observeAll()
    fun observeUpcomingHomework(): Flow<List<Homework>> = homeworkDao.observeUpcoming()
    fun observeExams(): Flow<List<Exam>> = examDao.observeAll()
    fun observeExamsFrom(from: Long): Flow<List<Exam>> = examDao.observeFrom(from)
    fun observeGrades(semesterId: Long): Flow<List<Grade>> = gradeDao.observeBySemester(semesterId)
    fun observeCancellations(semesterId: Long): Flow<List<CourseCancellation>> =
        cancellationDao.observeBySemester(semesterId)
    fun observeReschedules(semesterId: Long): Flow<List<CourseReschedule>> =
        rescheduleDao.observeBySemester(semesterId)
    fun observeEvents(): Flow<List<ScheduleEvent>> = eventDao.observeAll()

    suspend fun getActiveSemester(): Semester? = semesterDao.getActive()
    suspend fun listPeriods(): List<Period> = periodDao.listAll()
    suspend fun listCourses(semesterId: Long): List<Course> = courseDao.listBySemester(semesterId)
    suspend fun getCourse(id: Long): Course? = courseDao.getById(id)
    suspend fun isPeriodInUse(number: Int): Boolean = courseDao.countUsingPeriod(number) > 0
    suspend fun listGrades(semesterId: Long): List<Grade> = gradeDao.listBySemester(semesterId)
    suspend fun listCancellations(semesterId: Long): List<CourseCancellation> =
        cancellationDao.listBySemester(semesterId)
    suspend fun listReschedules(semesterId: Long): List<CourseReschedule> =
        rescheduleDao.listBySemester(semesterId)
    suspend fun listEvents(): List<ScheduleEvent> = eventDao.listAll()

    /** 在同一个 Room 事务里读取一致快照，避免导出时混用不同 StateFlow 的新旧值。 */
    suspend fun snapshot(): TimetableSnapshot = database.withTransaction {
        TimetableSnapshot(
            semesters = semesterDao.listAll(),
            periods = periodDao.listAll(),
            courses = courseDao.listAll(),
            homework = homeworkDao.listAll(),
            exams = examDao.listAll(),
            grades = gradeDao.listAll(),
            cancellations = cancellationDao.listAll(),
            reschedules = rescheduleDao.listAll(),
            events = eventDao.listAll(),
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
        cancellationDao.deleteByCourse(id)
        rescheduleDao.deleteByCourse(id)
        courseDao.deleteById(id)
    }

    suspend fun replaceCourses(semesterId: Long, courses: List<Course>) = database.withTransaction {
        homeworkDao.clearCourseReferencesBySemester(semesterId)
        examDao.clearCourseReferencesBySemester(semesterId)
        cancellationDao.deleteBySemester(semesterId)
        rescheduleDao.deleteBySemester(semesterId)
        courseDao.deleteBySemester(semesterId)
        courseDao.insertAll(courses.map { it.copy(id = 0, semesterId = semesterId) })
    }

    suspend fun deleteSemester(id: Long) = database.withTransaction {
        val wasActive = semesterDao.getById(id)?.isActive == true
        homeworkDao.clearCourseReferencesBySemester(id)
        examDao.clearCourseReferencesBySemester(id)
        gradeDao.deleteBySemester(id)
        cancellationDao.deleteBySemester(id)
        rescheduleDao.deleteBySemester(id)
        courseDao.deleteBySemester(id)
        semesterDao.deleteById(id)
        if (wasActive) semesterDao.getLatest()?.let { semesterDao.setActive(it.id) }
    }

    suspend fun upsertHomework(h: Homework): Long =
        if (h.id == 0L) homeworkDao.insert(h) else { homeworkDao.update(h); h.id }
    suspend fun deleteHomework(id: Long) = homeworkDao.deleteById(id)

    suspend fun upsertEvent(e: ScheduleEvent): Long =
        if (e.id == 0L) eventDao.insert(e) else { eventDao.update(e); e.id }
    suspend fun deleteEvent(id: Long) = eventDao.deleteById(id)

    suspend fun upsertExam(e: Exam): Long =
        if (e.id == 0L) examDao.insert(e) else { examDao.update(e); e.id }
    suspend fun deleteExam(id: Long) = examDao.deleteById(id)

    /**
     * 静默归一历史考试时间：格式非法（非 HH:mm、结束不晚于开始、只填了一边）的
     * 起止时间清空，按全天处理。启动时跑一次，脏数据不再被调度器回退成默认钟点。
     */
    suspend fun normalizeExamTimes() = database.withTransaction {
        val bad = examDao.listAll().filter { !WeekUtils.examTimeRangeValid(it.startTime, it.endTime) }
        bad.forEach { examDao.update(it.copy(startTime = "", endTime = "")) }
    }

    /** 同上：归一自定义日程的非法起止时间（非 HH:mm、结束不晚于开始），清空为全天。 */
    suspend fun normalizeEventTimes() = database.withTransaction {
        val bad = eventDao.listAll().filter { !WeekUtils.timeRangeValid(it.startTime, it.endTime) }
        bad.forEach { eventDao.update(it.copy(startTime = "", endTime = "")) }
    }

    suspend fun upsertGrade(g: Grade): Long =
        if (g.id == 0L) gradeDao.insert(g) else { gradeDao.update(g); g.id }
    suspend fun deleteGrade(id: Long) = gradeDao.deleteById(id)

    /**
     * 整库快照 → 备份 JSON。
     *
     * 放在 repository 而不是 ViewModel：自动备份（[AutoBackup]，跑在 Application 的
     * IO 作用域里，没有 ViewModel）和设置页的手动导出用的是同一份序列化逻辑，
     * 两份实现迟早会漂移（比如以后加了新表只改一处）。
     */
    suspend fun exportBackupJson(): String {
        val snapshot = snapshot()
        val active = snapshot.semesters.firstOrNull { it.isActive }
            ?: snapshot.semesters.firstOrNull() ?: return ""
        val courseNameById = snapshot.courses.associate { it.id to it.name }
        val model = BackupModel(
            semester = BackupModelMapper.run { active.toDto() },
            semesters = snapshot.semesters.map { BackupModelMapper.run { it.toDto() } },
            periods = snapshot.periods.map { BackupModelMapper.run { it.toDto() } },
            courses = snapshot.courses.map { BackupModelMapper.run { it.toDto() } },
            homework = snapshot.homework.map { BackupModelMapper.run { it.toDto(courseNameById[it.courseId]) } },
            exams = snapshot.exams.map { BackupModelMapper.run { it.toDto(courseNameById[it.courseId]) } },
            grades = snapshot.grades.map { BackupModelMapper.run { it.toDto() } },
            cancellations = snapshot.cancellations.map { BackupModelMapper.run { it.toDto() } },
            reschedules = snapshot.reschedules.map { BackupModelMapper.run { it.toDto() } },
            events = snapshot.events.map { BackupModelMapper.run { it.toDto() } },
        )
        return BackupModelMapper.encode(model)
    }

    suspend fun cancelCourseWeek(semesterId: Long, courseId: Long, week: Int) =
        cancellationDao.insert(CourseCancellation(semesterId = semesterId, courseId = courseId, week = week))

    /**
     * 一次停一串周（停课周段）。
     *
     * 一条一条 insert 看起来也能用，但每 insert 一次 Room 就发一次 invalidation、
     * 界面上的 `observeCancellations` 就重发一次列表，连停 8 周会闪 8 遍；
     * `insertAll` 是同一个事务，只发一次。
     */
    suspend fun cancelCourseWeeks(semesterId: Long, courseId: Long, weeks: Collection<Int>) {
        if (weeks.isEmpty()) return
        cancellationDao.insertAll(
            weeks.map { CourseCancellation(semesterId = semesterId, courseId = courseId, week = it) },
        )
    }

    suspend fun restoreCourseWeek(courseId: Long, week: Int) =
        cancellationDao.deleteByCourseAndWeek(courseId, week)

    suspend fun restoreWeek(semesterId: Long, week: Int) =
        cancellationDao.deleteBySemesterAndWeek(semesterId, week)

    suspend fun upsertReschedule(item: CourseReschedule) = rescheduleDao.insert(item)

    suspend fun restoreReschedule(courseId: Long, week: Int) =
        rescheduleDao.deleteByCourseAndWeek(courseId, week)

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
        eventDao.clear()
        gradeDao.clear()
        cancellationDao.clear()
        rescheduleDao.clear()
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
        // 同名课程列出全部 id：旧备份按课程名兜底关联时，只有唯一同名才能挂上，
        // 重名歧义则留空（courseId 可空），避免错挂到第一条同名课。
        val nameToIds = mutableMapOf<String, MutableList<Long>>()
        model.courses.forEach { dto ->
            val semesterId = if (dto.semesterKey.isBlank()) {
                firstSemesterId
            } else {
                requireNotNull(semesterIds[dto.semesterKey]) { "课程引用了不存在的学期" }
            }
            val id = courseDao.insert(BackupModelMapper.run { dto.toEntity(semesterId) })
            if (dto.key.isNotBlank()) courseIds[dto.key] = id
            nameToIds.getOrPut(dto.name) { mutableListOf() }.add(id)
        }
        fun courseId(key: String?, legacyName: String?): Long? =
            key?.let(courseIds::get)
                ?: legacyName?.let { n -> nameToIds[n]?.takeIf { it.size == 1 }?.first() }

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
        require(model.events.all { it.title.isNotBlank() && it.date >= 0 && it.remindLead in 0..1440 })
        eventDao.insertAll(model.events.map { BackupModelMapper.run { it.toEntity() } })
        require(model.grades.all {
            it.courseName.isNotBlank() && it.credits in 0f..30f && it.score in 0f..100f
        })
        gradeDao.insertAll(model.grades.map {
            val semesterId = if (it.semesterKey.isBlank()) {
                activeSemesterId
            } else {
                requireNotNull(semesterIds[it.semesterKey]) { "成绩引用了不存在的学期" }
            }
            Grade(
                semesterId = semesterId,
                courseName = it.courseName,
                credits = it.credits,
                score = it.score,
                note = it.note,
            )
        })
        require(model.cancellations.all { it.courseKey.isNotBlank() && it.week in 1..104 })
        cancellationDao.insertAll(model.cancellations.map {
            val semesterId = if (it.semesterKey.isBlank()) {
                activeSemesterId
            } else {
                requireNotNull(semesterIds[it.semesterKey]) { "停课记录引用了不存在的学期" }
            }
            CourseCancellation(
                semesterId = semesterId,
                courseId = requireNotNull(courseIds[it.courseKey]) { "停课记录引用了不存在的课程" },
                week = it.week,
            )
        })
        require(model.reschedules.all {
            it.courseKey.isNotBlank() && it.week in 1..104 &&
                it.weekday in 1..7 && it.startPeriod >= 1 && it.endPeriod >= it.startPeriod
        })
        rescheduleDao.insertAll(model.reschedules.map {
            val semesterId = if (it.semesterKey.isBlank()) {
                activeSemesterId
            } else {
                requireNotNull(semesterIds[it.semesterKey]) { "调课记录引用了不存在的学期" }
            }
            CourseReschedule(
                semesterId = semesterId,
                courseId = requireNotNull(courseIds[it.courseKey]) { "调课记录引用了不存在的课程" },
                week = it.week,
                weekday = it.weekday,
                startPeriod = it.startPeriod,
                endPeriod = it.endPeriod,
                classroom = it.classroom,
            )
        })
    }
}
