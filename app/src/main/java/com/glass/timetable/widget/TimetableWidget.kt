package com.glass.timetable.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.glass.timetable.GlassApp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period

/** 桌面小组件：展示今日课程列表（深色玻璃风）。 */
class TimetableWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as GlassApp
        val sem = app.repository.getActiveSemester()
        val start = sem?.startDate ?: System.currentTimeMillis()
        val total = sem?.totalWeeks ?: 20
        val courses = sem?.let { app.repository.listCourses(it.id) } ?: emptyList()
        val periods = app.repository.listPeriods().associateBy { it.number }
        val now = System.currentTimeMillis()
        val wd = WeekUtils.weekdayOf(now)
        val week = WeekUtils.currentWeek(start, total)
        val today = courses
            .filter { it.weekday == wd && it.occursInWeek(week) }
            .sortedBy { it.startPeriod }
        provideContent {
            WidgetContent(
                title = sem?.name ?: "今日课表",
                date = WeekUtils.dateText(now),
                today = today,
                periods = periods,
            )
        }
    }
}

@Composable
private fun WidgetContent(
    title: String,
    date: String,
    today: List<Course>,
    periods: Map<Int, Period>,
) {
    val bg = Color(0xFF1C1C1E)
    val white = ColorProvider(Color.White)
    val muted = ColorProvider(Color(0xFFAEAEB2))
    val accent = ColorProvider(Color(0xFF64B5F6))
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bg)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(title, style = TextStyle(fontWeight = FontWeight.Bold, color = white, fontSize = 14.sp))
        Text(date, style = TextStyle(color = muted, fontSize = 11.sp))
        Spacer(GlanceModifier.padding(top = 4.dp))
        if (today.isEmpty()) {
            Text("今天没有课", style = TextStyle(color = muted, fontSize = 12.sp))
        } else {
            today.take(6).forEach { c ->
                val t = periods[c.startPeriod]?.startTime.orEmpty()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t, style = TextStyle(color = accent, fontSize = 11.sp))
                    Spacer(GlanceModifier.padding(start = 6.dp))
                    Text(c.name, style = TextStyle(color = white, fontSize = 12.sp), maxLines = 1)
                }
            }
        }
    }
}

class TimetableWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TimetableWidget()
}
