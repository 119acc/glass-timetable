package com.glass.timetable.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glass.timetable.GlassApp
import com.glass.timetable.data.BackupModel
import com.glass.timetable.data.BackupModelMapper
import com.glass.timetable.data.TimetableRepository
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import androidx.glance.appwidget.updateAll
import com.glass.timetable.widget.TimetableWidget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val periods: StateFlow<List<Period>> = repo.observePeriods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val courses: StateFlow<List<Course>> = repo.observeCourses(-1)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val homework: StateFlow<List<Homework>> = repo.observeHomework()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val exams: StateFlow<List<Exam>> = repo.observeExams()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    fun upsertExam(e: Exam) = viewModelScope.launch { repo.upsertExam(e) }
    fun deleteExam(id: Long) = viewModelScope.launch { repo.deleteExam(id) }

    fun upsertSemester(s: Semester) = viewModelScope.launch { repo.upsertSemester(s); refreshReminders() }
    fun replacePeriods(p: List<Period>) = viewModelScope.launch { repo.replacePeriods(p) }

    /** 教务 / CSV 导入：覆盖当前学期的全部排课。 */
    fun replaceCourses(list: List<Course>) = viewModelScope.launch {
        val semId = activeSemester.value?.id ?: return@launch
        repo.deleteCoursesBySemester(semId)
        repo.insertCourses(list.map { it.copy(semesterId = semId, id = 0) })
        refreshReminders()
    }

    fun exportBackup(): String {
        val sem = activeSemester.value ?: return ""
        val courses = courses.value
        val courseNameById = courses.associate { it.id to it.name }
        val model = BackupModel(
            semester = BackupModelMapper.run { sem.toDto() },
            periods = periods.value.map { BackupModelMapper.run { it.toDto() } },
            courses = courses.map { BackupModelMapper.run { it.toDto() } },
            homework = homework.value.map { BackupModelMapper.run { it.toDto(courseNameById[it.courseId]) } },
            exams = exams.value.map { BackupModelMapper.run { it.toDto(courseNameById[it.courseId]) } },
        )
        return BackupModelMapper.encode(model)
    }

    suspend fun importBackup(json: String): Boolean = runCatching {
        val model = BackupModelMapper.decode(json)
        val sem = model.semester
        val semEntity = Semester(name = sem.name, startDate = sem.startDate, totalWeeks = sem.totalWeeks, isActive = true)
        val periods = model.periods.map { Period(it.number, it.startTime, it.endTime, it.label) }
        val courses = model.courses.map { BackupModelMapper.run { it.toEntity(0L) } }
        val homework = model.homework.map {
            Homework(title = it.title, dueAt = it.dueAt, note = it.note, done = it.done, priority = it.priority)
        }
        val exams = model.exams.map {
            Exam(title = it.title, classroom = it.classroom, date = it.date, startTime = it.startTime, endTime = it.endTime, note = it.note)
        }
        repo.replaceAll(semEntity, periods, courses, homework, exams)
        true
    }.getOrDefault(false)
}
