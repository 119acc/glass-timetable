package com.glass.timetable.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import com.glass.timetable.domain.ScheduleCalculator
import com.glass.timetable.ui.component.LiquidGlassBackground
import com.glass.timetable.ui.component.LiquidGlassCourseCard
import com.glass.timetable.ui.component.LiquidGlassSurface
import com.glass.timetable.ui.viewmodel.TimetableViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(viewModel: TimetableViewModel) {
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    var nav by rememberSaveable { mutableIntStateOf(0) }

    LiquidGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
                    tonalElevation = 0.dp
                ) {
                    val items = listOf("课表" to "课", "任务" to "事", "考试" to "考", "统计" to "览")
                    items.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = nav == index,
                            onClick = { nav = index },
                            icon = { Text(item.second) },
                            label = { Text(item.first) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            AnimatedContent(
                targetState = nav,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                label = "nav-switch",
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) }
            ) { currentNav ->
                when (currentNav) {
                    0 -> TimetableBody(viewModel)
                    1 -> AssignmentScreen(viewModel)
                    2 -> ExamScreen(viewModel)
                    3 -> StatsScreen(courses = courses)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimetableBody(viewModel: TimetableViewModel) {
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val semester by viewModel.semester.collectAsStateWithLifecycle()
    val periods by viewModel.periods.collectAsStateWithLifecycle()
    val glassAlpha by viewModel.glassAlpha.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Course?>(null) }
    var detail by remember { mutableStateOf<Course?>(null) }
    var pendingDelete by remember { mutableStateOf<Course?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selectedWeek by rememberSaveable { mutableIntStateOf(1) }
    val actualWeek = ScheduleCalculator.teachingWeek(semester, LocalDate.now())
    val totalWeeks = semester?.totalWeeks?.takeIf { it > 0 } ?: 16
    val weekDates = ScheduleCalculator.datesForWeek(semester, selectedWeek)

    LaunchedEffect(semester?.startDate, totalWeeks, actualWeek) {
        selectedWeek = (actualWeek ?: 1).coerceIn(1, totalWeeks)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        semester?.name ?: "我的课表",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (actualWeek != null) "当前第 $actualWeek 周" else "配置学期，开始安排课程",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                TextButton(onClick = { showSettings = true }) { Text("设置") }
            }

            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                alpha = 0.18f
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { selectedWeek-- },
                        enabled = selectedWeek > 1
                    ) { Text("上一周") }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("第 $selectedWeek 周", fontWeight = FontWeight.Bold)
                        weekDates?.let { (start, end) ->
                            Text(
                                "${start.format(DateTimeFormatter.ofPattern("M/d"))} – ${end.format(DateTimeFormatter.ofPattern("M/d"))}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                            )
                        }
                    }
                    TextButton(
                        onClick = { selectedWeek++ },
                        enabled = selectedWeek < totalWeeks
                    ) { Text("下一周") }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { tab = 0 }) {
                        Text("周课表", fontWeight = if (tab == 0) FontWeight.Bold else FontWeight.Normal)
                    }
                    TextButton(onClick = { tab = 1 }) {
                        Text("今日", fontWeight = if (tab == 1) FontWeight.Bold else FontWeight.Normal)
                    }
                }
                TextButton(
                    onClick = { actualWeek?.let { selectedWeek = it } },
                    enabled = actualWeek != null && selectedWeek != actualWeek
                ) { Text("回到本周") }
            }

            if (tab == 0) {
                val visibleCourses = courses.filter { ScheduleCalculator.occursInWeek(it, semester, selectedWeek) }
                WeekGrid(
                    courses = visibleCourses,
                    periods = periods,
                    weekDates = weekDates,
                    alpha = glassAlpha,
                    onCourseClick = { detail = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                TodayScreen(
                    courses = courses,
                    semester = semester,
                    periods = periods,
                    onCourseClick = { detail = it }
                )
            }
        }

        FloatingActionButton(
            onClick = { editing = null; showEditor = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            shape = RoundedCornerShape(22.dp),
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
        ) { Text("+", fontSize = 24.sp) }
    }

    detail?.let { course ->
        ModalBottomSheet(onDismissRequest = { detail = null }) {
            CourseDetailSheet(
                course = course,
                periods = periods,
                onEdit = {
                    editing = course
                    detail = null
                    showEditor = true
                },
                onDelete = {
                    pendingDelete = course
                    detail = null
                }
            )
        }
    }

    if (showEditor) {
        ModalBottomSheet(onDismissRequest = { showEditor = false }) {
            CourseEditSheet(
                existing = editing,
                periods = periods,
                totalWeeks = totalWeeks,
                onDismiss = { showEditor = false },
                onSave = {
                    viewModel.save(it)
                    showEditor = false
                }
            )
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            SettingsSheet(viewModel = viewModel, onDismiss = { showSettings = false })
        }
    }

    pendingDelete?.let { course ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除“${course.name}”？") },
            text = { Text("课程及其后续提醒将被移除，此操作不能撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(course)
                    pendingDelete = null
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun WeekGrid(
    courses: List<Course>,
    periods: List<Period>,
    weekDates: Pair<LocalDate, LocalDate>?,
    alpha: Float,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier
) {
    if (periods.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("请先在设置中添加作息节次")
        }
        return
    }
    val sortedPeriods = remember(periods) { periods.sortedBy { it.index } }
    val validCourses = courses.filter { ScheduleCalculator.courseTime(it, sortedPeriods) != null }
    val invalidCourses = courses.filter { ScheduleCalculator.courseTime(it, sortedPeriods) == null }
    val timeWidth = 58.dp
    val dayWidth = 112.dp
    val rowHeight = 72.dp

    Column(modifier.verticalScroll(rememberScrollState())) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            Column {
                Row(Modifier.height(50.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(timeWidth))
                    dayNames.forEachIndexed { index, day ->
                        Column(Modifier.width(dayWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(day, style = MaterialTheme.typography.labelLarge)
                            weekDates?.let { (start, _) ->
                                Text(
                                    start.plusDays(index.toLong()).format(DateTimeFormatter.ofPattern("M/d")),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }
                }
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .width(timeWidth + dayWidth * 7)
                        .height(rowHeight * sortedPeriods.size)
                ) {
                    Column {
                        sortedPeriods.forEach { period ->
                            Row(Modifier.height(rowHeight)) {
                                Column(
                                    Modifier.width(timeWidth).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(period.index.toString(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(
                                        period.startTime,
                                        fontSize = 8.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                    )
                                }
                                repeat(7) {
                                    Box(
                                        Modifier
                                            .width(dayWidth)
                                            .fillMaxHeight()
                                            .border(
                                                0.5.dp,
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
                                            )
                                    )
                                }
                            }
                        }
                    }
                    validCourses.forEach { course ->
                        val startRow = sortedPeriods.indexOfFirst { it.index == course.startPeriod }
                        if (startRow >= 0) {
                            val time = ScheduleCalculator.courseTime(course, sortedPeriods)
                            key(course.id) {
                                LiquidGlassCourseCard(
                                    course = course,
                                    timeLabel = time?.let { "${it.start}–${it.end}" }.orEmpty(),
                                    alpha = alpha,
                                    onClick = { onCourseClick(course) },
                                    modifier = Modifier
                                        .offset(
                                            x = timeWidth + dayWidth * (course.dayOfWeek - 1) + 4.dp,
                                            y = rowHeight * startRow + 4.dp
                                        )
                                        .width(dayWidth - 8.dp)
                                        .height(rowHeight * course.periodSpan - 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (courses.isEmpty()) {
            Text(
                "这一周还没有课程，点右下角 + 添加",
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.60f)
            )
        }
        if (invalidCourses.isNotEmpty()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("以下课程的作息需要修正", color = MaterialTheme.colorScheme.error)
                invalidCourses.forEach { course ->
                    TextButton(onClick = { onCourseClick(course) }) { Text(course.name) }
                }
            }
        }
        Spacer(Modifier.height(84.dp))
    }
}
