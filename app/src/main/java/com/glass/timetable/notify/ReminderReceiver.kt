package com.glass.timetable.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.glass.timetable.GlassApp
import com.glass.timetable.MainActivity
import kotlin.random.Random

/** 接收 AlarmManager 唤醒，弹出课程 / 作业提醒通知。 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMIND) return
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: return
        val text = intent.getStringExtra(ReminderScheduler.EXTRA_TEXT) ?: ""
        val id = intent.getIntExtra(ReminderScheduler.EXTRA_ID, Random.nextInt(1000, 9000))

        val app = context.applicationContext as? GlassApp
        app?.reminderScheduler?.createChannel()

        val tap = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()

        // POST_NOTIFICATIONS（API 33+）未授予时静默失败，不崩溃。
        runCatching {
            androidx.core.app.NotificationManagerCompat.from(context).notify(id, notif)
        }

        // 当前提醒已经消费，立即排入该课程的下一次发生及最新作业/考试。
        app?.reminderScheduler?.rescheduleAsync()
    }
}
