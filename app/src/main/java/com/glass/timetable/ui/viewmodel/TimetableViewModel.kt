package com.glass.timetable.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.glass.timetable.data.AcademicParser
import com.glass.timetable.data.AppPreferences
import com.glass.timetable.data.BackupPayload
import com.glass.timetable.data.CalendarWriter
import com.glass.timetable.data.CourseRepository
import com.glass.timetable.data.IcsExporter
import com.glass.timetable.data.WebDavClient
import com.glass.timetable.widget.TimetableWidget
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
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

    val accent: StateFlow<String> = AppPreferences.accent
    val glassAlpha: StateFlow<Float> = AppPreferences.glassAlpha

    val webdavUrl: StateFlow<String> = AppPreferences.webdavUrl
    val webdavUser: StateFlow<String> = AppPreferences.webdavUser
    val webdavPass: StateFlow<String> = AppPreferences.webdavPass

    init {
        AppPreferences.init(getApplication())
        viewModelScope.launch {
            repository.seedPeriodsIfEmpty()
            syncReminders()
        }
    }

    fun setAccent(hex: String) = AppPreferences.setAccent(hex)

    fun setGlassAlpha(alpha: Float) = AppPreferences.setGlassAlpha(alpha)

    private suspend fun syncReminders() {
        ReminderScheduler.syncAll(
            getApplication(),
            repository.observeCourses().first(),
            repository.observeSemester().first(),
            repository.observePeriods().first()
        )
    }

    private suspend fun refreshWidget() {
        TimetableWidget().refresh(getApplication())
    }

    fun save(course: Course) = viewModelScope.launch {
        repository.save(course)
        syncReminders()
        refreshWidget()
    }

    fun delete(course: Course) = viewModelScope.launch {
        ReminderScheduler.cancelReminder(getApplication(), course.id)
        repository.delete(course)
        syncReminders()
        refreshWidget()
    }

    fun saveSemester(semester: Semester) = viewModelScope.launch {
        repository.saveSemester(semester)
        syncReminders()
        refreshWidget()
    }

    fun savePeriod(period: Period) = viewModelScope.launch {
        repository.savePeriod(period)
        syncReminders()
        refreshWidget()
    }

    fun deletePeriod(id: Long) = viewModelScope.launch {
        repository.deletePeriod(id)
        syncReminders()
        refreshWidget()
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

    /** Import courses from pasted CSV/TSV text: name,teacher,room,day,startPeriod,span[,weekRule,note]. */
    fun importCsv(csv: String) = viewModelScope.launch {
        val rows = csv.lines().filter { it.isNotBlank() }
        var imported = 0
        rows.forEachIndexed { index, line ->
            if (index == 0 && line.contains("name", ignoreCase = true)) return@forEachIndexed
            val cols = line.split(",", "\t").map { it.trim() }
            if (cols.size < 6) return@forEachIndexed
            val course = Course(
                name = cols[0],
                teacher = cols[1],
                room = cols[2],
                dayOfWeek = cols[3].toIntOrNull() ?: 1,
                startPeriod = cols[4].toIntOrNull() ?: 1,
                periodSpan = cols[5].toIntOrNull() ?: 1,
                weekRule = cols.getOrNull(6)?.toIntOrNull() ?: 0,
                note = cols.getOrNull(7).orEmpty()
            )
            repository.save(course)
            imported++
        }
        syncReminders()
        refreshWidget()
        _status.value = if (imported > 0) "CSV 导入 $imported 门课程" else "CSV 没有可导入的课程"
    }

    /** Import courses from a copied academic-system HTML timetable table. */
    fun importAcademic(text: String) = viewModelScope.launch {
        val parsed = AcademicParser.parse(text)
        parsed.forEach { course -> repository.save(course) }
        syncReminders()
        refreshWidget()
        _status.value = if (parsed.isNotEmpty()) {
            "教务表格导入 ${parsed.size} 门课程"
        } else {
            "未能识别课程，请检查粘贴内容（需含星期表头和节次行）"
        }
    }

    private fun currentPayloadJson(): String {
        val sem = semester.value
        val payload = BackupPayload(
            courses = courses.value.map { it.toDto() },
            periods = periods.value.map { it.toDto() },
            assignments = assignments.value.map { it.toDto() },
            exams = exams.value.map { it.toDto() },
            semester = sem?.toDto()
        )
        return json.encodeToString(BackupPayload.serializer(), payload)
    }

    fun buildBackupJson() = viewModelScope.launch {
        _backupJson.value = currentPayloadJson()
    }

    fun saveWebdavConfig(url: String, user: String, pass: String) =
        AppPreferences.setWebdavConfig(url, user, pass)

    fun backupToWebdav() = viewModelScope.launch(Dispatchers.IO) {
        val url = AppPreferences.webdavUrl.value
        if (url.isBlank()) {
            _status.value = "请先填写 WebDAV 服务器地址"
            return@launch
        }
        val ok = WebDavClient.upload(
            url, currentPayloadJson(),
            AppPreferences.webdavUser.value, AppPreferences.webdavPass.value
        )
        _status.value = if (ok) "WebDAV 备份已上传" else "WebDAV 上传失败"
    }

    fun restoreFromWebdav() = viewModelScope.launch(Dispatchers.IO) {
        val url = AppPreferences.webdavUrl.value
        if (url.isBlank()) {
            _status.value = "请先填写 WebDAV 服务器地址"
            return@launch
        }
        val text = WebDavClient.download(
            url, AppPreferences.webdavUser.value, AppPreferences.webdavPass.value
        )
        if (text.isNullOrBlank()) {
            _status.value = "WebDAV 下载失败或文件为空"
            return@launch
        }
        launch(Dispatchers.Main) { restoreBackup(text) }
    }

    fun exportIcs() = viewModelScope.launch {
        val sem = semester.value
        val start = sem?.startDate ?: "2026-09-01"
        val weeks = sem?.totalWeeks ?: 16
        _icsText.value = IcsExporter.export(courses.value, start, weeks)
    }

    fun exportToCalendar() = viewModelScope.launch {
        val n = CalendarWriter.write(
            getApplication(), courses.value, periods.value, semester.value
        )
        _status.value = when {
            n > 0 -> "已写入 $n 个日历事件"
            n == -1 -> "缺少日历权限，请在系统设置授权"
            n == -2 -> "未找到可用日历账户"
            else -> "没有可写入的课程"
        }
    }

    fun restoreBackup(jsonText: String) = viewModelScope.launch {
        runCatching {
            val payload = json.decodeFromString(BackupPayload.serializer(), jsonText)
            repository.observeCourses().first().forEach {
                ReminderScheduler.cancelReminder(getApplication(), it.id)
            }
            repository.replaceAllCourses(payload.courses.map { it.toEntity() })
            payload.semester?.toEntity()?.let { repository.saveSemester(it) }
            payload.periods.map { it.toEntity() }.forEach { repository.savePeriod(it) }
            payload.assignments.map { it.toEntity() }.forEach { repository.saveAssignment(it) }
            payload.exams.map { it.toEntity() }.forEach { repository.saveExam(it) }
            syncReminders()
            refreshWidget()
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
