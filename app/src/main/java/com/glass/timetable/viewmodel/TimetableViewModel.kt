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
import com.glass.timetable.data.entity.ScheduleEvent
import com.glass.timetable.data.entity.Semester
import com.glass.timetable.notify.ReminderPreview
import androidx.glance.appwidget.updateAll
import com.glass.timetable.widget.TimetableWidget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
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

    /**
     * 下一条已经排进闹钟的提醒（上课 / 作业 / 考试里最近的那一条）。
     * 设置页拿它当「提醒在不在工作」的证据 —— 以前开了开关完全看不到任何反馈。
     */
    val reminderNext: StateFlow<ReminderPreview?> = reminderScheduler.next

    /** 设置页的「发送测试提醒」：3 秒后走一遍真实链路发一条通知 */
    fun sendTestReminder() = reminderScheduler.triggerTest()

    /** 当前学期那一路的 Room 查询是否已经回来过一次（用于就绪门，见 [ready]）。 */
    private val semesterQueried = MutableStateFlow(false)

    val activeSemester: StateFlow<Semester?> = repo.observeActiveSemester()
        .onEach { semesterQueried.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val semesters: StateFlow<List<Semester>> = repo.observeSemesters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val periods: StateFlow<List<Period>> = repo.observePeriods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    /** 课程表那一路的 Room 查询是否已经回来过一次（用于冷启动就绪门，见 [ready]）。 */
    private val coursesQueried = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val courses: StateFlow<List<Course>> = activeSemester.flatMapLatest { semester ->
        if (semester != null) {
            // 只有学期已确定、真的去查了课程表，才算这一路就绪。
            // 学期未到时不能置位：那走的是 flowOf(emptyList())，一订阅就 emit 空，
            // 会把 ready 提前放成 true，又闪一次空态。
            repo.observeCourses(semester.id).onEach { coursesQueried.value = true }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val homework: StateFlow<List<Homework>> = repo.observeHomework()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val exams: StateFlow<List<Exam>> = repo.observeExams()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    /** 自定义日程（日历页手动添加的那些）。 */
    val events: StateFlow<List<ScheduleEvent>> = repo.observeEvents()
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

    /**
     * 「今天」的推进器：跨过零点时吐一次新时间戳。
     *
     * 以前 currentWeek 只在学期/作息变化时重算 —— 挂在后台过一夜再回来，
     * 「第 N 周」还停在上周，统计页的课时、课表胶囊的高亮全都跟着错一周。
     * 睡到明天 00:00:01 再醒，一天一次，不需要秒级轮询。
     */
    private val dayTick = MutableStateFlow(System.currentTimeMillis())

    init {
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val untilTomorrow = WeekUtils.startOfDay(now) + 86_400_000L + 1_000L - now
                delay(untilTomorrow.coerceAtLeast(1_000L))
                dayTick.value = System.currentTimeMillis()
            }
        }
    }

    val currentWeek: StateFlow<Int> = combine(activeSemester, periods, dayTick) { sem, _, now ->
        sem?.let { WeekUtils.currentWeek(it.startDate, it.totalWeeks, now) } ?: 1
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1)

    /**
     * 数据库第一次查询是否已经回来。
     *
     * 所有列表都用 `stateIn(initialValue = empty)`，冷启动时 Room 还没开完库，
     * 前一两帧拿到的是「空列表」—— 于是界面会先画一遍「还没有学期 / 还没有课程」，
     * 半秒后才换成真数据，看起来像闪了一下错误状态。
     *
     * 就绪信号必须同时覆盖「学期表查过一轮」和「课程表查过一轮」：
     * courses 走的是 activeSemester.flatMapLatest{ observeCourses(it.id) }，学期先到、
     * 课程那一路还要再查一次 DB，两者之间隔了几帧。旧版只看学期，于是 ready=true 时
     * courses 还是 initialValue=empty，课表页就闪一下「还没有课程」。
     *
     * 课程那一路用 [coursesQueried] 标记（在 courses 的 onEach 里置位，只有 Room 真的
     * emit 过一次才 true）。哪怕课程结果是空（确实没课）也算就绪——空态是真实情况，
     * 不是加载中的假象。
     */
    // 学期查过 + 课程查过才算 ready。学期为真时 currentWeek 已按真实 startDate 算出，
    // 此时 UI 才创建 pager，initialPage 直接是本周，不会先画第 1 周再跳过去。
    //
    // **没有学期时不能等课程那一路**：courses 走 `activeSemester.flatMapLatest`，
    // 学期为 null 时它给的是 `flowOf(emptyList())`，按设计**不会**置 coursesQueried
    // （否则会闪一次空态）。于是「库是空的、又没有 active 学期」这种状态（数据被清、
    // 或者上一次 seeding 写了一半就被系统杀掉）会永远等不到 ready —— 界面卡在转圈上，
    // 而正确行为是立刻显示「还没有学期，去设置里新建」。
    // 所以学期真查过一轮、且确实没有学期时，直接算就绪。
    val ready: StateFlow<Boolean> = combine(
        semesterQueried,
        activeSemester,
        coursesQueried,
    ) { semOk, semester, coursesOk ->
        semOk && (coursesOk || semester == null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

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

    fun upsertEvent(e: ScheduleEvent) = viewModelScope.launch { repo.upsertEvent(e); refreshReminders() }
    fun deleteEvent(id: Long) = viewModelScope.launch { repo.deleteEvent(id); refreshReminders() }

    fun upsertExam(e: Exam) = viewModelScope.launch { repo.upsertExam(e); refreshReminders() }
    fun deleteExam(id: Long) = viewModelScope.launch { repo.deleteExam(id); refreshReminders() }

    fun upsertGrade(g: Grade) = viewModelScope.launch { repo.upsertGrade(g) }
    fun deleteGrade(id: Long) = viewModelScope.launch { repo.deleteGrade(id) }

    fun cancelCourseWeek(course: Course, week: Int) = viewModelScope.launch {
        repo.cancelCourseWeek(course.semesterId, course.id, week)
        refreshReminders()
    }

    /**
     * 停课周段：一次写多条，但**只重排一次提醒**。
     *
     * `reschedule()` 会先 cancel 掉所有已存闹钟再把整学期重新排一遍，
     * 停 8 周若每周调一次就是 8 轮全量重排（每轮都遍历所有课程 × 周次），既慢又白耗电。
     */
    fun cancelCourseWeeks(course: Course, weeks: Collection<Int>) = viewModelScope.launch {
        if (weeks.isEmpty()) return@launch
        repo.cancelCourseWeeks(course.semesterId, course.id, weeks)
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
        repo.exportBackupJson()
    }.onFailure { Log.e("TimetableVM", "exportBackup failed", it) }.getOrDefault("")

    suspend fun exportCalendar(): String = runCatching {
        val snapshot = repo.snapshot()
        val active = snapshot.semesters.firstOrNull { it.isActive } ?: snapshot.semesters.firstOrNull() ?: return ""
        IcsExporter.export(
            semester = active,
            courses = snapshot.courses.filter { it.semesterId == active.id },
            periods = snapshot.periods,
            exams = snapshot.exams,
            cancellations = snapshot.cancellations.filter { it.semesterId == active.id },
            reschedules = snapshot.reschedules.filter { it.semesterId == active.id },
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
