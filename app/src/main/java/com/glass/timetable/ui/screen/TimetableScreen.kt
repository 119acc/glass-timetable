package com.glass.timetable.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.viewmodel.TimetableViewModel

private val days = listOf("周一", "周二", "周三", "周四", "周五")
private val periods = (1..8).toList()

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    viewModel: TimetableViewModel
) {
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    var nav by remember { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = nav == 0,
                    onClick = { nav = 0 },
                    icon = { Text("课表") },
                    label = { Text("课表") }
                )
                NavigationBarItem(
                    selected = nav == 1,
                    onClick = { nav = 1 },
                    icon = { Text("任务") },
                    label = { Text("任务") }
                )
                NavigationBarItem(
                    selected = nav == 2,
                    onClick = { nav = 2 },
                    icon = { Text("考试") },
                    label = { Text("考试") }
                )
                NavigationBarItem(
                    selected = nav == 3,
                    onClick = { nav = 3 },
                    icon = { Text("统计") },
                    label = { Text("统计") }
                )
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = nav,
            label = "nav-switch",
            transitionSpec = {
                (fadeIn(tween(220)) togetherWith fadeOut(tween(220)))
            }
        ) { currentNav ->
            when (currentNav) {
                0 -> TimetableBody(viewModel, Modifier.padding(innerPadding))
                1 -> AssignmentScreen(viewModel)
                2 -> ExamScreen(viewModel)
                3 -> StatsScreen(courses = courses, modifier = Modifier.padding(innerPadding))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TimetableBody(viewModel: TimetableViewModel, modifier: Modifier) {
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val glassAlpha by viewModel.glassAlpha.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Course?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (tab == 0) "周课表" else "今日",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = { showSettings = true }) { Text("设置") }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { tab = 0 }) { Text("周课表") }
            TextButton(onClick = { tab = 1 }) { Text("今日") }
        }

        if (tab == 0) {
            WeekGrid(courses = courses, alpha = glassAlpha, onEdit = { editing = it; showSheet = true },
                onDelete = { viewModel.delete(it) })
        } else {
            TodayScreen(courses = courses, modifier = Modifier.fillMaxSize())
        }
    }

    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomEnd) {
        FloatingActionButton(onClick = { editing = null; showSheet = true }) {
            Text("+", fontSize = 22.sp)
        }
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            CourseEditSheet(
                existing = editing,
                onDismiss = { showSheet = false },
                onSave = { course ->
                    viewModel.save(course)
                    showSheet = false
                }
            )
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            SettingsSheet(viewModel = viewModel, onDismiss = { showSettings = false })
        }
    }
}

@Composable
private fun WeekGrid(
    courses: List<Course>,
    alpha: Float,
    onEdit: (Course) -> Unit,
    onDelete: (Course) -> Unit
) {
    if (courses.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                "还没有课程，点右下角 + 添加",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Spacer(Modifier.width(40.dp))
        days.forEach { day ->
            Text(
                text = day,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
    Spacer(Modifier.height(8.dp))

    periods.forEach { period ->
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = period.toString(),
                modifier = Modifier.width(40.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(days.size) { dayIndex ->
                    val course = courses.firstOrNull { course ->
                        course.dayOfWeek == dayIndex + 1 && course.startPeriod == period
                    }
                    Box(Modifier.weight(1f).fillMaxSize().padding(2.dp)) {
                        if (course != null) {
                            GlassCourseCard(
                                course = course,
                                alpha = alpha,
                                onClick = { onEdit(course) },
                                onLongClick = { onDelete(course) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassCourseCard(
    course: Course,
    alpha: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val courseColor = runCatching { Color(android.graphics.Color.parseColor(course.colorHex)) }
        .getOrDefault(Color(0xFF6C8CFF))
    Card(
        modifier = Modifier
            .fillMaxSize()
            .padding(2.dp)
            .border(1.dp, courseColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = courseColor.copy(alpha = alpha)
        )
    ) {
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.Center) {
            Text(
                text = course.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (course.room.isNotBlank()) {
                Text(
                    text = course.room,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
            }
        }
    }
}
