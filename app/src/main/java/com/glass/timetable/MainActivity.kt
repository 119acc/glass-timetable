package com.glass.timetable

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glass.timetable.notify.ReminderScheduler
import com.glass.timetable.ui.screen.TimetableScreen
import com.glass.timetable.ui.theme.GlassTimetableTheme
import com.glass.timetable.ui.viewmodel.TimetableViewModel

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val viewModel: TimetableViewModel = viewModel(
                factory = TimetableViewModel.Factory(application)
            )
            val accent by viewModel.accent.collectAsStateWithLifecycle()
            GlassTimetableTheme(accentHex = accent) {
                TimetableScreen(viewModel = viewModel)
            }
        }
    }
}
