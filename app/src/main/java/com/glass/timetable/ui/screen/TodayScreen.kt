package com.glass.timetable.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import com.glass.timetable.domain.ScheduleCalculator
import com.glass.timetable.domain.ScheduledCourse
import com.glass.timetable.ui.component.LiquidGlassSurface
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** Today overview driven by the same semester, week and period rules as the week grid. */
@Composable
fun TodayScreen(
    courses: List<Course>,
    semester: Semester?,
    periods: List<Period>,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = LocalDateTime.now()
        }
    }
    val todayCourses = ScheduleCalculator.coursesOn(courses, semester, periods, now.toLocalDate())
    val current = todayCourses.firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }
    val next = todayCourses.firstOrNull { it.start.isAfter(now) }
    val upcoming = todayCourses.filter { it.start.isAfter(now) }.drop(1)
    val currentWeek = ScheduleCalculator.teachingWeek(semester, now.toLocalDate())
    val dateText = remember(now.toLocalDate()) {
        now.toLocalDate().format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("今日课程", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        currentWeek?.let { "第 $it 周 · 今天 ${todayCourses.size} 门课" } ?: dateText,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
                    )
                }
                Text(dateText, style = MaterialTheme.typography.labelMedium)
            }
        }

        if (todayCourses.isEmpty()) {
            item {
                val message = when {
                    semester == null -> "请先在设置中配置学期和作息"
                    currentWeek == null -> "今天不在本学期教学周内"
                    else -> "今天没有课程，可以休息一下"
                }
                LiquidGlassSurface(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(24.dp)) {
                        Text(message, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "可通过周课表查看其他周的安排",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        } else {
            current?.let { scheduled ->
                item(key = "current-${scheduled.course.id}") {
                    CourseSummaryCard(scheduled, "正在上", true) { onCourseClick(scheduled.course) }
                }
            }
            next?.let { scheduled ->
                item(key = "next-${scheduled.course.id}") {
                    CourseSummaryCard(scheduled, "下一节", false) { onCourseClick(scheduled.course) }
                }
            }
            if (current == null && next == null) {
                item { Text("今日课程已结束", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)) }
            }
            if (upcoming.isNotEmpty()) {
                item { Text("后续课程", style = MaterialTheme.typography.titleMedium) }
                items(upcoming, key = { "upcoming-${it.course.id}" }) { scheduled ->
                    CourseSummaryCard(scheduled, scheduled.start.toLocalTime().toString(), false) {
                        onCourseClick(scheduled.course)
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseSummaryCard(
    scheduled: ScheduledCourse,
    label: String,
    highlight: Boolean,
    onClick: () -> Unit
) {
    val course = scheduled.course
    val tint = runCatching { Color(android.graphics.Color.parseColor(course.colorHex)) }
        .getOrDefault(MaterialTheme.colorScheme.primary)
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        tint = tint,
        alpha = if (highlight) 0.42f else 0.24f,
        onClick = onClick
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(course.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(
                "${scheduled.start.toLocalTime()}–${scheduled.end.toLocalTime()} · 第${course.startPeriod}节起",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
            )
            if (course.room.isNotBlank() || course.teacher.isNotBlank()) {
                Text(
                    listOf(course.room, course.teacher).filter { it.isNotBlank() }.joinToString(" · "),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                )
            }
        }
    }
}
