package com.glass.timetable.widget

import android.content.Context
import androidx.compose.runtime.Composable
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
import com.glass.timetable.data.entity.Course
import kotlinx.coroutines.flow.first
import java.util.Calendar

/** Minimal home-screen widget: lists today's courses from the local Room database. */
class TimetableWidget : GlanceAppWidget() {

    /** Force every placed widget to re-read the database after a course change. */
    suspend fun refresh(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        manager.getGlanceIds(TimetableWidget::class.java).forEach { id ->
            update(context, id)
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = AppDatabase.get(context)
        val courses = db.courseDao().observeCourses().first()
        val today = Calendar.getInstance().toDayOfWeek()
        val todayCourses = courses.filter { it.dayOfWeek == today }.sortedBy { it.startPeriod }

        provideContent {
            WidgetContent(todayCourses)
        }
    }

    @Composable
    private fun WidgetContent(courses: List<Course>) {
        Column(GlanceModifier.background(androidx.compose.ui.graphics.Color(0xFF1B1F2E))) {
            Text("今日课程")
            LazyColumn {
                items(courses.size) { index ->
                    val course = courses[index]
                    Text("第${course.startPeriod}节 · ${course.name}")
                }
            }
        }
    }

    private fun Calendar.toDayOfWeek(): Int = when (get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4; Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6; else -> 7
    }
}

class TimetableWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TimetableWidget()
}
