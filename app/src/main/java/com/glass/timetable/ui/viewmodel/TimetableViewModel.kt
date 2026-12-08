package com.glass.timetable.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.glass.timetable.data.BackupPayload
import com.glass.timetable.data.CourseRepository
import com.glass.timetable.data.IcsExporter
import com.glass.timetable.data.entity.Assignment
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import com.glass.timetable.data.toDto
import com.glass.timetable.data.toEntity
import com.glass.timetable.notify.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class TimetableViewModel(app: Application, private val repository: CourseRepository) :
    AndroidViewModel(app) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    val courses: StateFlow<List<Course>> = repository.observeCourses()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val semester: StateFlow<Semester?> = repository.observeSemester()
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val periods: StateFlow<List<Period>> = repository.observePeriods()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val assignments: StateFlow<List<Assignment>> = repository.observeAssignments()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val exams: StateFlow<List<Exam>> = repository.observeExams()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _backupJson = MutableStateFlow<String?>(null)
    val backupJson: StateFlow<String?> = _backupJson

    private val _icsText = MutableStateFlow<String?>(null)
    val icsText: StateFlow<String?> = _icsText

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status

    init {
        viewModelScope.launch { repository.seedPeriodsIfEmpty() }
    }

    fun save(course: Course) = viewModelScope.launch {
        val id = repository.save(course)
        val saved = course.copy(id = id)
        ReminderScheduler.scheduleReminder(getApplication(), saved)
    }

    fun delete(course: Course) = viewModelScope.launch {
        ReminderScheduler.cancelReminder(getApplication(), course)
        repository.delete(course)
    }

    fun saveSemester(semester: Semester) = viewModelScope.launch {
        repository.saveSemester(semester)
    }

    fun savePeriod(period: Period) = viewModelScope.launch {
        repository.savePeriod(period)
    }

    fun deletePeriod(id: Long) = viewModelScope.launch {
        repository.deletePeriod(id)
    }

    fun saveAssignment(assignment: Assignment) = viewModelScope.launch {
        repository.saveAssignment(assignment)
    }

    fun deleteAssignment(id: Long) = viewModelScope.launch {
        repository.deleteAssignment(id)
    }

    fun toggleAssignment(assignment: Assignment) = viewModelScope.launch {
        repository.saveAssignment(assignment.copy(done = !assignment.done))
    }

    fun saveExam(exam: Exam) = viewModelScope.launch {
        repository.saveExam(exam)
    }

    fun deleteExam(id: Long) = viewModelScope.launch {
        repository.deleteExam(id)
    }

    fun buildBackupJson() = viewModelScope.launch {
        val sem = semester.value
        val payload = BackupPayload(
            courses = courses.value.map { it.toDto() },
            periods = periods.value.map { it.toDto() },
            semester = sem?.toDto()
        )
        _backupJson.value = json.encodeToString(BackupPayload.serializer(), payload)
    }

    fun exportIcs() = viewModelScope.launch {
        val sem = semester.value
        val start = sem?.startDate ?: "2026-09-01"
        val weeks = sem?.totalWeeks ?: 16
        _icsText.value = IcsExporter.export(courses.value, start, weeks)
    }

    fun restoreBackup(jsonText: String) = viewModelScope.launch {
        runCatching {
            val payload = json.decodeFromString(BackupPayload.serializer(), jsonText)
            repository.replaceAllCourses(payload.courses.map { it.toEntity() })
            payload.semester?.toEntity()?.let { repository.saveSemester(it) }
            payload.periods.map { it.toEntity() }.forEach { repository.savePeriod(it) }
            _status.value = "备份恢复成功"
        }.onFailure { _status.value = "恢复失败：${it.message}" }
    }

    fun consumeStatus() { _status.value = null }

    fun consumeBackup() { _backupJson.value = null }

    fun consumeIcs() { _icsText.value = null }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return TimetableViewModel(app, CourseRepository.get(app)) as T
        }
    }
}
