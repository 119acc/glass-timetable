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
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glass.timetable.data.entity.Assignment
import com.glass.timetable.ui.viewmodel.TimetableViewModel

/** Homework / assignment list with an editor bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignmentScreen(viewModel: TimetableViewModel) {
    val assignments by viewModel.assignments.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Assignment?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(assignments, key = { it.id }) { assignment ->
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
                        Checkbox(
                            checked = assignment.done,
                            onCheckedChange = { viewModel.toggleAssignment(assignment) }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                assignment.title,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                textDecoration = if (assignment.done) TextDecoration.LineThrough else null
                            )
                            if (assignment.courseName.isNotBlank()) {
                                Text(assignment.courseName, fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                            }
                            Text(
                                "截止 ${assignment.dueDate}${if (assignment.dueTime.isNotBlank()) " ${assignment.dueTime}" else ""}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                            )
                        }
                        TextButton(onClick = { viewModel.deleteAssignment(assignment.id) }) {
                            Text("删除")
                        }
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
            AssignmentEditor(
                existing = editing,
                onDismiss = { showSheet = false },
                onSave = { assignment ->
                    viewModel.saveAssignment(assignment)
                    showSheet = false
                }
            )
        }
    }
}

@Composable
private fun AssignmentEditor(
    existing: Assignment?,
    onDismiss: () -> Unit,
    onSave: (Assignment) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var courseName by remember { mutableStateOf(existing?.courseName ?: "") }
    var dueDate by remember { mutableStateOf(existing?.dueDate ?: "") }
    var dueTime by remember { mutableStateOf(existing?.dueTime ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (existing == null) "添加作业" else "编辑作业",
            style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(title, { title = it }, label = { Text("作业标题") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(courseName, { courseName = it }, label = { Text("关联课程") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(dueDate, { dueDate = it }, label = { Text("截止日期 yyyy-MM-dd") },
                singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(dueTime, { dueTime = it }, label = { Text("时间") },
                singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(note, { note = it }, label = { Text("备注") },
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(onClick = {
                if (title.isBlank()) return@TextButton
                onSave(
                    Assignment(
                        id = existing?.id ?: 0,
                        title = title.trim(),
                        courseName = courseName.trim(),
                        dueDate = dueDate.trim(),
                        dueTime = dueTime.trim(),
                        note = note.trim(),
                        done = existing?.done ?: false,
                        priority = existing?.priority ?: 0
                    )
                )
            }) { Text("保存") }
        }
    }
}
