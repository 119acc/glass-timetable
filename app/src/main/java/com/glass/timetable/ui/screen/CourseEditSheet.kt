package com.glass.timetable.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.unit.dp
import com.glass.timetable.data.entity.Course

private const val MAX_PERIODS = 10
private val days = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
private val weekRules = listOf("每周", "单周", "双周")
private val palette = listOf(
    "#6C8CFF", "#8FD3FF", "#B79CFF", "#7ED6A7", "#FFB86B", "#FF8FA3", "#9AD7FF"
)

@Composable
fun CourseEditSheet(
    existing: Course?,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var teacher by remember { mutableStateOf(existing?.teacher ?: "") }
    var room by remember { mutableStateOf(existing?.room ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var day by remember { mutableIntStateOf((existing?.dayOfWeek ?: 1) - 1) }
    var startPeriod by remember { mutableIntStateOf(existing?.startPeriod ?: 1) }
    var span by remember { mutableIntStateOf(existing?.periodSpan ?: 1) }
    var weekRule by remember { mutableIntStateOf(existing?.weekRule ?: 0) }
    var credits by remember { mutableStateOf(existing?.credits?.takeIf { it > 0 }?.toString() ?: "") }
    var color by remember { mutableStateOf(existing?.colorHex ?: palette.first()) }
    var dayMenuOpen by remember { mutableStateOf(false) }
    var ruleMenuOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Text(
            text = if (existing == null) "添加课程" else "编辑课程",
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("课程名") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = teacher,
                onValueChange = { teacher = it },
                label = { Text("教师") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = room,
                onValueChange = { room = it },
                label = { Text("教室") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { dayMenuOpen = true }) {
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
            OutlinedButton(onClick = { ruleMenuOpen = true }) {
                Text(weekRules[weekRule])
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
        Spacer(Modifier.height(8.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = startPeriod.toString(),
                onValueChange = { v -> startPeriod = v.toIntOrNull()?.coerceIn(1, MAX_PERIODS) ?: 1 },
                label = { Text("开始节次") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = span.toString(),
                onValueChange = { v -> span = v.toIntOrNull()?.coerceIn(1, MAX_PERIODS) ?: 1 },
                label = { Text("连续节数") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = credits,
            onValueChange = { credits = it },
            label = { Text("学分（如 3.0）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        Text("课程颜色")
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            palette.forEach { hex ->
                OutlinedButton(
                    onClick = { color = hex },
                    modifier = Modifier.width(44.dp)
                ) {
                    Text(if (color == hex) "●" else "", color = androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex)))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("备注") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(
                onClick = {
                    if (name.isBlank()) return@TextButton
                    onSave(
                        Course(
                            id = existing?.id ?: 0,
                            name = name.trim(),
                            teacher = teacher.trim(),
                            room = room.trim(),
                            dayOfWeek = day + 1,
                            startPeriod = startPeriod,
                            periodSpan = span,
                            weekRule = weekRule,
                            note = note.trim(),
                            colorHex = color,
                            credits = credits.toDoubleOrNull() ?: 0.0
                        )
                    )
                }
            ) { Text("保存") }
        }
    }
}
