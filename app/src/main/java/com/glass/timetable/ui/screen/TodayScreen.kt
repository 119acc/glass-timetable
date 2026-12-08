package com.glass.timetable.ui.screen

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.entity.Course
import java.util.Calendar

/** Today-only overview: current course, next course and remaining list. */
@Composable
fun TodayScreen(courses: List<Course>, modifier: Modifier = Modifier) {
    val calendar = Calendar.getInstance()
    val today = calendar.toDayOfWeek()
    val nowMinute = calendar.run { get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }
    val todayCourses = courses.filter { it.dayOfWeek == today }.sortedBy { it.startPeriod }
    val current = todayCourses.firstOrNull { nowMinute in periodRange(it) }
    val next = todayCourses.firstOrNull { it.startPeriod > current?.startPeriod ?: -1 }
    val dateText = remember { formatDate(calendar) }

    Column(modifier = modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("今日课程", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(dateText, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
        }

        if (todayCourses.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("今天没有课程", style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text("可以休息一下，或提前看看明天的安排",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    }
                }
            }
            return
        }

        current?.let { CourseSummaryCard(it, "正在上", highlight = true) }
        next?.let { CourseSummaryCard(it, "下一节", highlight = false) }

        Text("今日剩余", style = MaterialTheme.typography.titleMedium)
        todayCourses.filter { it.startPeriod > (current?.startPeriod ?: -1) }.forEach { course ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(course.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (course.teacher.isNotBlank()) Text(course.teacher, fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                    if (course.room.isNotBlank()) Text("教室 ${course.room}", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                }
            }
        }
    }
}

private fun Calendar.toDayOfWeek(): Int = when (get(Calendar.DAY_OF_WEEK)) {
    Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3
    Calendar.THURSDAY -> 4; Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6; else -> 7
}

private fun formatDate(calendar: Calendar): String {
    val week = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val day = calendar.toDayOfWeek()
    val month = calendar.get(Calendar.MONTH) + 1
    val date = calendar.get(Calendar.DAY_OF_MONTH)
    return "${month}月${date}日 ${week[day - 1]}"
}

private fun periodRange(course: Course): IntRange {
    val start = periodStartMinute(course.startPeriod)
    val end = start + course.periodSpan * 45
    return start..end
}

private fun periodStartMinute(period: Int): Int {
    val hour = if (period <= 4) 8 + (period - 1) / 2 else 14 + (period - 5) / 2
    val minute = if (period % 2 == 1) 0 else 55
    return hour * 60 + minute
}

@Composable
private fun CourseSummaryCard(course: Course, label: String, highlight: Boolean) {
    val borderColor = if (highlight) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f)
    Card(
        Modifier.fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
            Text(course.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            if (course.teacher.isNotBlank()) Text(course.teacher, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
            if (course.room.isNotBlank()) Text(course.room, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
        }
    }
}
