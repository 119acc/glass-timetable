package com.glass.timetable.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.domain.ScheduleCalculator

private val days = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
private val weekRules = listOf("每周", "单周", "双周")
private val palette = listOf(
    "#6C8CFF", "#8FD3FF", "#B79CFF", "#7ED6A7", "#FFB86B", "#FF8FA3", "#9AD7FF"
)

@Composable
fun CourseEditSheet(
    existing: Course?,
    periods: List<Period>,
    totalWeeks: Int,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var teacher by remember { mutableStateOf(existing?.teacher ?: "") }
    var room by remember { mutableStateOf(existing?.room ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var day by remember { mutableIntStateOf(((existing?.dayOfWeek ?: 1) - 1).coerceIn(0, 6)) }
    var startPeriod by remember { mutableStateOf((existing?.startPeriod ?: 1).toString()) }
    var span by remember { mutableStateOf((existing?.periodSpan ?: 1).toString()) }
    var weekRule by remember { mutableIntStateOf(existing?.weekRule ?: 0) }
    var weekRange by remember { mutableStateOf(existing?.weekRange ?: "1-$totalWeeks") }
    var credits by remember { mutableStateOf(existing?.credits?.takeIf { it > 0 }?.toString() ?: "") }
    var color by remember { mutableStateOf(existing?.colorHex ?: palette.first()) }
    var error by remember { mutableStateOf<String?>(null) }
    var dayMenuOpen by remember { mutableStateOf(false) }
    var ruleMenuOpen by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (existing == null) "添加课程" else "编辑课程", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; error = null },
            label = { Text("课程名 *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                teacher, { teacher = it }, label = { Text("教师") }, singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                room, { room = it }, label = { Text("教室") }, singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { dayMenuOpen = true }, modifier = Modifier.weight(1f)) {
                Text(days[day])
            }
            DropdownMenu(expanded = dayMenuOpen, onDismissRequest = { dayMenuOpen = false }) {
                days.forEachIndexed { index, label ->
                    DropdownMenuItem(text = { Text(label) }, onClick = {
                        day = index
                        dayMenuOpen = false
                    })
                }
            }
            OutlinedButton(onClick = { ruleMenuOpen = true }, modifier = Modifier.weight(1f)) {
                Text(weekRules.getOrElse(weekRule) { "周规则待修正" })
            }
            DropdownMenu(expanded = ruleMenuOpen, onDismissRequest = { ruleMenuOpen = false }) {
                weekRules.forEachIndexed { index, label ->
                    DropdownMenuItem(text = { Text(label) }, onClick = {
                        weekRule = index
                        ruleMenuOpen = false
                    })
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = startPeriod,
                onValueChange = { startPeriod = it.filter(Char::isDigit); error = null },
                label = { Text("开始节次") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = span,
                onValueChange = { span = it.filter(Char::isDigit); error = null },
                label = { Text("连续节数") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = weekRange,
            onValueChange = { weekRange = it; error = null },
            label = { Text("上课周，如 1-8,10-16") },
            supportingText = { Text("支持多段范围；单双周由上方规则控制") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            credits, { credits = it; error = null }, label = { Text("学分（可选）") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )

        Text("课程颜色", style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            palette.forEach { hex ->
                val swatch = Color(android.graphics.Color.parseColor(hex))
                Box(
                    Modifier
                        .size(38.dp)
                        .background(swatch, CircleShape)
                        .border(
                            width = if (color == hex) 3.dp else 1.dp,
                            color = if (color == hex) MaterialTheme.colorScheme.onSurface else Color.White,
                            shape = CircleShape
                        )
                        .clickable { color = hex }
                )
            }
        }
        OutlinedTextField(
            note, { note = it }, label = { Text("备注") }, modifier = Modifier.fillMaxWidth()
        )

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(onClick = {
                val start = startPeriod.toIntOrNull()
                val periodSpan = span.toIntOrNull()
                val creditValue = if (credits.isBlank()) 0.0 else credits.toDoubleOrNull()
                val parsedWeeks = ScheduleCalculator.parseWeekRange(weekRange)
                val candidate = if (start != null && periodSpan != null) Course(
                    id = existing?.id ?: 0,
                    name = name.trim(),
                    teacher = teacher.trim(),
                    room = room.trim(),
                    dayOfWeek = day + 1,
                    startPeriod = start,
                    periodSpan = periodSpan,
                    weekRule = weekRule,
                    weekRange = weekRange.trim(),
                    note = note.trim(),
                    colorHex = color,
                    credits = creditValue ?: 0.0,
                    timetableId = existing?.timetableId ?: 1
                ) else null
                error = when {
                    name.isBlank() -> "请填写课程名"
                    start == null || periodSpan == null -> "请填写有效节次"
                    weekRule !in 0..2 -> "请选择有效周规则"
                    parsedWeeks == null || parsedWeeks.none { it in 1..totalWeeks } ->
                        "周范围无效，或不在本学期的 1–$totalWeeks 周内"
                    creditValue == null || creditValue < 0 -> "请输入有效学分"
                    candidate == null || ScheduleCalculator.courseTime(candidate, periods) == null ->
                        "课程节次与当前作息不匹配，请检查开始节次和连续节数"
                    else -> null
                }
                if (error == null && candidate != null) onSave(candidate)
            }) { Text("保存") }
        }
    }
}
