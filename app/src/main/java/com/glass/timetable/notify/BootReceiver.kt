package com.glass.timetable.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.glass.timetable.GlassApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 开机后重新排定提醒（精确闹钟在重启后会丢失）。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val supportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        if (intent.action !in supportedActions) return
        val pending = goAsync()
        val app = context.applicationContext as? GlassApp ?: run { pending.finish(); return }
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            runCatching { app.reminderScheduler.reschedule() }
            pending.finish()
        }
    }
}
