package com.glass.timetable.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.domain.ScheduleCalculator
import com.glass.timetable.ui.component.LiquidGlassSurface

@Composable
fun CourseDetailSheet(
    course: Course,
    periods: List<Period>,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val day = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        .getOrElse(course.dayOfWeek - 1) { "日期待修正" }
    val rule = when (course.weekRule) {
        0 -> "每周"
        1 -> "单周"
        2 -> "双周"
        else -> "周规则待修正"
    }
    val time = ScheduleCalculator.courseTime(course, periods)
    val lastPeriod = course.startPeriod + course.periodSpan - 1
    val schedule = buildString {
        append("$day · 第${course.startPeriod}节")
        if (lastPeriod > course.startPeriod) append("–${lastPeriod}节")
        if (time != null) append(" · ${time.start}–${time.end}")
    }
    val tint = runCatching { Color(android.graphics.Color.parseColor(course.colorHex)) }
        .getOrDefault(MaterialTheme.colorScheme.primary)

    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        LiquidGlassSurface(tint = tint, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(course.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(schedule, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f))
                Text("${course.weekRange} · $rule", color = MaterialTheme.colorScheme.primary)
                if (time == null) {
                    Text("作息时间待修正，暂不会生成提醒", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (course.teacher.isNotBlank()) DetailLine("教师", course.teacher)
        if (course.room.isNotBlank()) DetailLine("教室", course.room)
        if (course.credits > 0) DetailLine("学分", course.credits.toString())
        if (course.note.isNotBlank()) DetailLine("备注", course.note)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) { Text("删除") }
            Button(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("编辑课程") }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
