package com.glass.timetable.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.entity.Course

/** Credit and weekly-hour overview derived from the local course list. */
@Composable
fun StatsScreen(courses: List<Course>, modifier: Modifier = Modifier) {
    val totalCredits = courses.sumOf { it.credits }
    val courseCount = courses.size
    val weeklyPeriods = courses.sumOf { it.periodSpan }
    val weeklyHours = weeklyPeriods * 45 / 60.0

    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("学分与课时", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        StatCard("总学分", String.format("%.1f", totalCredits))
        StatCard("课程门数", courseCount.toString())
        StatCard("每周课时", String.format("%.1f 小时", weeklyHours))
    }
}

@Composable
private fun StatCard(label: String, value: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
            Text(value, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        }
    }
}
