package com.glass.timetable

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.glass.timetable.ui.screen.TimetableScreen
import com.glass.timetable.ui.theme.GlassTimetableTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GlassTimetableTheme {
                TimetableScreen()
            }
        }
    }
}
