package com.glass.timetable.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.glass.timetable.GlassApp
import com.glass.timetable.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
            .setSmallIcon(com.glass.timetable.R.drawable.ic_notification)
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
        //
        // 这里必须 goAsync()：进程多半是被这条闹钟才拉起来的，onReceive 返回后系统
        // 几秒内就可能把它回收，而重排要做几次 Room 查询。不做 async 的话，第一声提醒
        // 之后链条就断了 —— 表现就是「第一次之后再也不提醒」，也是「提醒没有效果」的来源之一。
        val pendingResult = goAsync()
        val scheduler = app?.reminderScheduler
        if (scheduler == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            runCatching { scheduler.reschedule() }
            pendingResult.finish()
        }
    }
}
