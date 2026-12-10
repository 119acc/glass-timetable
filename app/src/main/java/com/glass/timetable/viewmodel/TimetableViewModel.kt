package com.glass.timetable.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glass.timetable.GlassApp
import com.glass.timetable.data.BackupModel
import com.glass.timetable.data.BackupModelMapper
import com.glass.timetable.data.DefaultData
import com.glass.timetable.data.CourseColors
import com.glass.timetable.data.IcsExporter
import com.glass.timetable.data.ShiguangFile
import com.glass.timetable.data.ShiguangJson
import com.glass.timetable.data.TimetableRepository
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseCancellation
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Grade
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import androidx.glance.appwidget.updateAll
import com.glass.timetable.widget.TimetableWidget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TimetableViewModel : ViewModel() {
    private val repo: TimetableRepository = GlassApp.instance.repository
    val settings = GlassApp.instance.settings
    private val reminderScheduler get() = GlassApp.instance.reminderScheduler

    private fun refreshReminders() {
        reminderScheduler.rescheduleAsync()
        viewModelScope.launch {
            runCatching { TimetableWidget().updateAll(GlassApp.instance) }
        }
    }

    /** 设置变更后由 UI 触发重排提醒。 */
    fun triggerReminderReschedule() = refreshReminders()

    val activeSemester: StateFlow<Semester?> = repo.observeActiveSemester()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val semesters: StateFlow<List<Semester>> = repo.observeSemesters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val periods: StateFlow<List<Period>> = repo.observePeriods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    @OptIn(ExperimentalCoroutinesApi::class)
    val courses: StateFlow<List<Course>> = activeSemester.flatMapLatest { semester ->
        semester?.let { repo.observeCourses(it.id) } ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val homework: StateFlow<List<Homework>> = repo.observeHomework()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val exams: StateFlow<List<Exam>> = repo.observeExams()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    @OptIn(ExperimentalCoroutinesApi::class)
    val grades: StateFlow<List<Grade>> = activeSemester.flatMapLatest { semester ->
        semester?.let { repo.observeGrades(it.id) } ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    @OptIn(ExperimentalCoroutinesApi::class)
    val cancellations: StateFlow<List<CourseCancellation>> = activeSemester.flatMapLatest { semester ->
        semester?.let { repo.observeCancellations(it.id) } ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    @OptIn(ExperimentalCoroutinesApi::class)
    val reschedules: StateFlow<List<CourseReschedule>> = activeSemester.flatMapLatest { semester ->
        semester?.let { repo.observeReschedules(it.id) } ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentWeek: StateFlow<Int> = activeSemester.combine(periods) { sem, _ ->
        sem?.let { WeekUtils.currentWeek(it.startDate, it.totalWeeks) } ?: 1
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1)

    fun upsertCourse(course: Course) = viewModelScope.launch {
        repo.upsertCourse(course)
        refreshReminders()
    }
    fun deleteCourse(id: Long) = viewModelScope.launch { repo.deleteCourse(id); refreshReminders() }

    fun upsertHomework(h: Homework) = viewModelScope.launch { repo.upsertHomework(h); refreshReminders() }
    fun toggleHomework(id: Long, done: Boolean) = viewModelScope.launch {
        val existing = homework.value.firstOrNull { it.id == id } ?: return@launch
        repo.upsertHomework(existing.copy(done = done))
        refreshReminders()
    }
    fun deleteHomework(id: Long) = viewModelScope.launch { repo.deleteHomework(id); refreshReminders() }

    fun upsertExam(e: Exam) = viewModelScope.launch { repo.upsertExam(e); refreshReminders() }
    fun deleteExam(id: Long) = viewModelScope.launch { repo.deleteExam(id); refreshReminders() }

    fun upsertGrade(g: Grade) = viewModelScope.launch { repo.upsertGrade(g) }
    fun deleteGrade(id: Long) = viewModelScope.launch { repo.deleteGrade(id) }

    fun cancelCourseWeek(course: Course, week: Int) = viewModelScope.launch {
        repo.cancelCourseWeek(course.semesterId, course.id, week)
        refreshReminders()
    }
    fun restoreCourseWeek(courseId: Long, week: Int) = viewModelScope.launch {
        repo.restoreCourseWeek(courseId, week)
        refreshReminders()
    }
    fun restoreWeek(week: Int) = viewModelScope.launch {
        activeSemester.value?.let { repo.restoreWeek(it.id, week) }
        refreshReminders()
    }

    fun setReschedule(
        course: Course,
        week: Int,
        weekday: Int,
        startPeriod: Int,
        endPeriod: Int,
        classroom: String,
    ) = viewModelScope.launch {
        repo.upsertReschedule(
            CourseReschedule(
                semesterId = course.semesterId,
                courseId = course.id,
                week = week,
                weekday = weekday,
                startPeriod = startPeriod,
                endPeriod = endPeriod,
                classroom = classroom,
            )
        )
        refreshReminders()
    }

    fun restoreReschedule(courseId: Long, week: Int) = viewModelScope.launch {
        repo.restoreReschedule(courseId, week)
        refreshReminders()
    }

    fun upsertSemester(s: Semester) = viewModelScope.launch { repo.upsertSemester(s); refreshReminders() }
    fun setActiveSemester(id: Long) = viewModelScope.launch { repo.setActiveSemester(id); refreshReminders() }
    fun deleteSemester(id: Long) = viewModelScope.launch { repo.deleteSemester(id); refreshReminders() }
    fun replacePeriods(p: List<Period>) = viewModelScope.launch { repo.replacePeriods(p); refreshReminders() }

    /** 教务 / CSV 导入：由用户在预览中明确选择合并或替换。 */
    suspend fun importCourses(list: List<Course>, replaceExisting: Boolean): Boolean {
        val semId = activeSemester.value?.id ?: return false
        return runCatching {
            // 教务课表一般不带颜色，导入时按「同名同色、相邻不撞色」自动配一遍，
            // 否则几十门课全是同一个色，课表看起来像没上色。
            val colored = CourseColors.assignPalette(list)
            val courses = colored.map { it.copy(semesterId = semId, id = 0) }
            if (replaceExisting) repo.replaceCourses(semId, courses) else repo.insertCourses(courses)
            refreshReminders()
            true
        }.onFailure { Log.e("TimetableVM", "importCourses failed", it) }.getOrDefault(false)
    }

    suspend fun exportBackup(): String = runCatching {
        val snapshot = repo.snapshot()
        val active = snapshot.semesters.firstOrNull { it.isActive } ?: snapshot.semesters.firstOrNull() ?: return ""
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
        )
        BackupModelMapper.encode(model)
    }.onFailure { Log.e("TimetableVM", "exportBackup failed", it) }.getOrDefault("")

    suspend fun exportCalendar(): String = runCatching {
        val snapshot = repo.snapshot()
        val active = snapshot.semesters.firstOrNull { it.isActive } ?: snapshot.semesters.firstOrNull() ?: return ""
        IcsExporter.export(
            semester = active,
            courses = snapshot.courses.filter { it.semesterId == active.id },
            periods = snapshot.periods,
            exams = snapshot.exams,
        )
    }.onFailure { Log.e("TimetableVM", "exportCalendar failed", it) }.getOrDefault("")

    suspend fun isPeriodInUse(number: Int): Boolean = repo.isPeriodInUse(number)

    /** 导入拾光课程表 JSON：同步学期起始/总周数、作息，并合并或替换课程。 */
    suspend fun importShiguang(file: ShiguangFile, replaceExisting: Boolean): Boolean = runCatching {
        val current = activeSemester.value ?: DefaultData.defaultSemester()
        val startDate = file.config?.semesterStartDate
            ?.let(ShiguangJson::parseStartDate)
            ?: current.startDate
        val totalWeeks = file.config?.semesterTotalWeeks?.coerceIn(1, 52) ?: current.totalWeeks
        val semesterId = repo.upsertSemester(
            current.copy(
                id = current.id,
                startDate = WeekUtils.startOfWeek(startDate),
                totalWeeks = totalWeeks,
                isActive = true,
            )
        )
        val slots = file.timeSlots.filter {
            it.number > 0 &&
                WeekUtils.parseTime(it.startTime) >= 0 &&
                WeekUtils.parseTime(it.endTime) > WeekUtils.parseTime(it.startTime)
        }
        if (slots.isNotEmpty()) {
            repo.replacePeriods(slots.sortedBy { it.number }.map { Period(it.number, it.startTime, it.endTime, "") })
        }
        val parsed = ShiguangJson.toCourses(file, semesterId, totalWeeks)
        // 拾光没带颜色的课也补一遍自动配色，不留下 -1 的灰块
        val colored = CourseColors.assignPalette(parsed.courses)
        if (replaceExisting) repo.replaceCourses(semesterId, colored)
        else repo.insertCourses(colored)
        refreshReminders()
        parsed.courses.isNotEmpty()
    }.onFailure { Log.e("TimetableVM", "importShiguang failed", it) }.getOrDefault(false)

    suspend fun exportShiguang(): String = runCatching {
        val snapshot = repo.snapshot()
        val active = snapshot.semesters.firstOrNull { it.isActive }
            ?: snapshot.semesters.firstOrNull() ?: return ""
        ShiguangJson.encode(
            semester = active,
            courses = snapshot.courses.filter { it.semesterId == active.id },
            periods = snapshot.periods,
        )
    }.onFailure { Log.e("TimetableVM", "exportShiguang failed", it) }.getOrDefault("")

    suspend fun importBackup(json: String): Boolean = runCatching {
        repo.restoreBackup(BackupModelMapper.decode(json))
        refreshReminders()
        true
    }.onFailure { Log.e("TimetableVM", "importBackup failed", it) }.getOrDefault(false)
}
