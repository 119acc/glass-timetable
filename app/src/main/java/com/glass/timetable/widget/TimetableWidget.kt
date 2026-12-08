package com.glass.timetable.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.text.Text
import com.glass.timetable.data.AppDatabase
import com.glass.timetable.domain.ScheduleCalculator
import com.glass.timetable.domain.ScheduledCourse
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** Home-screen widget using the same daily schedule rules as the app. */
class TimetableWidget : GlanceAppWidget() {

    suspend fun refresh(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        manager.getGlanceIds(TimetableWidget::class.java).forEach { id ->
            update(context, id)
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = AppDatabase.get(context)
        val courses = ScheduleCalculator.coursesOn(
            db.courseDao().observeCourses().first(),
            db.semesterDao().getCurrent(),
            db.periodDao().observePeriods().first(),
            LocalDate.now()
        )
        provideContent { WidgetContent(courses) }
    }

    @Composable
    private fun WidgetContent(courses: List<ScheduledCourse>) {
        Column(GlanceModifier.background(Color(0xFF1B1F2E))) {
            Text("今日课程")
            LazyColumn {
                items(courses.size) { index ->
                    val scheduled = courses[index]
                    Text("${scheduled.start.toLocalTime()} · ${scheduled.course.name}")
                }
            }
        }
    }
}

class TimetableWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TimetableWidget()
}
