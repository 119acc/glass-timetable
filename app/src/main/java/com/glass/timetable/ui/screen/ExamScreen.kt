package com.glass.timetable.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.ui.viewmodel.TimetableViewModel

/** Exam schedule list with an editor bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScreen(viewModel: TimetableViewModel) {
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Exam?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(exams, key = { it.id }) { exam ->
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(exam.courseName, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(
                                "${exam.date}${if (exam.startTime.isNotBlank()) " ${exam.startTime}" else ""}" +
                                    "${if (exam.endTime.isNotBlank()) " - ${exam.endTime}" else ""}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                            )
                            if (exam.room.isNotBlank()) {
                                Text("教室 ${exam.room}", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                            }
                        }
                        TextButton(onClick = { viewModel.deleteExam(exam.id) }) { Text("删除") }
                    }
                }
            }
        }

        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomEnd) {
            FloatingActionButton(onClick = { editing = null; showSheet = true }) {
                Text("+", fontSize = 22.sp)
            }
        }
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            ExamEditor(
                existing = editing,
                onDismiss = { showSheet = false },
                onSave = { exam ->
                    viewModel.saveExam(exam)
                    showSheet = false
                }
            )
        }
    }
}

@Composable
private fun ExamEditor(
    existing: Exam?,
    onDismiss: () -> Unit,
    onSave: (Exam) -> Unit
) {
    var courseName by remember { mutableStateOf(existing?.courseName ?: "") }
    var room by remember { mutableStateOf(existing?.room ?: "") }
    var date by remember { mutableStateOf(existing?.date ?: "") }
    var startTime by remember { mutableStateOf(existing?.startTime ?: "") }
    var endTime by remember { mutableStateOf(existing?.endTime ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (existing == null) "添加考试" else "编辑考试",
            style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(courseName, { courseName = it }, label = { Text("课程名称") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(room, { room = it }, label = { Text("教室") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(date, { date = it }, label = { Text("考试日期 yyyy-MM-dd") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(startTime, { startTime = it }, label = { Text("开始") },
                singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(endTime, { endTime = it }, label = { Text("结束") },
                singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(note, { note = it }, label = { Text("备注") },
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(onClick = {
                if (courseName.isBlank()) return@TextButton
                onSave(
                    Exam(
                        id = existing?.id ?: 0,
                        courseName = courseName.trim(),
                        room = room.trim(),
                        date = date.trim(),
                        startTime = startTime.trim(),
                        endTime = endTime.trim(),
                        note = note.trim()
                    )
                )
            }) { Text("保存") }
        }
    }
}
