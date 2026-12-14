package com.glass.timetable.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.components.StyleSliderRow
import com.glass.timetable.viewmodel.TimetableViewModel
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold

/**
 * 「提醒」二级页，分成两段：
 *
 * 上半是设置（四类提醒各自的开关与提前量），下半是排障（下一条什么时候响、发一条测试、
 * 缺哪个系统权限）。上一版这七样东西挤在同一张卡里，设置一项要跨过三行诊断信息。
 */
@Composable
fun ReminderSettingsScreen(
    vm: TimetableViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    val classRemindersEnabled by vm.settings.classRemindersEnabled.collectAsState()
    val classReminderLead by vm.settings.classReminderLead.collectAsState()
    val homeworkRemindersEnabled by vm.settings.homeworkRemindersEnabled.collectAsState()
    val homeworkReminderLead by vm.settings.homeworkReminderLead.collectAsState()
    val examRemindersEnabled by vm.settings.examRemindersEnabled.collectAsState()
    val examReminderLead by vm.settings.examReminderLead.collectAsState()
    val eventRemindersEnabled by vm.settings.eventRemindersEnabled.collectAsState()
    val eventReminderLead by vm.settings.eventReminderLead.collectAsState()
    val reminderNext by vm.reminderNext.collectAsState()

    // 这两个都是 binder 调用（问 NotificationManager 要开关状态、问 AlarmManager 要精确闹钟权限），
    // 直接写在组合里等于「每次重组都跨进程问一次」—— 拨一个开关就会重组好几次，
    // 一开页面的那几帧正好撞在一起，观感就是「打开设置有点卡」。
    // 改成只在进入页面和从系统设置返回时各问一次。
    var notifEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var canExact by remember { mutableStateOf(exactAlarmAllowed(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                canExact = exactAlarmAllowed(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val reschedule = { vm.triggerReminderReschedule() }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "提醒",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item {
            GlassSection(
                // 页面大标题已经是「提醒」，这里再来一个同名小标题是重复
                footer = "四类互相独立：上课按分钟算（临出门），作业/考试/日程按小时算（留出真正能动手的时间）。",
            ) {
                GlassListCard {
                    ReminderGroup(
                        title = "上课提醒",
                        subtitle = "课前提醒这节课在哪、几点上",
                        enabled = classRemindersEnabled,
                        onToggle = {
                            vm.settings.setClassRemindersEnabled(it)
                            reschedule()
                        },
                    ) {
                        // 上课是分钟级的事：滑杆比选项更合适（10 / 20 / 30 分钟都有意义）
                        StyleSliderRow(
                            title = "提前",
                            value = classReminderLead.toFloat(),
                            valueRange = 0f..120f,
                            steps = 11,
                            valueText = if (classReminderLead == 0) "上课时" else "$classReminderLead 分钟",
                            onValueChange = { vm.settings.setClassReminderLead(it.toInt()) },
                            onValueChangeFinished = reschedule,
                        )
                    }
                    ReminderGroup(
                        title = "作业提醒",
                        subtitle = "截止前留出能动手的时间",
                        enabled = homeworkRemindersEnabled,
                        onToggle = {
                            vm.settings.setHomeworkRemindersEnabled(it)
                            reschedule()
                        },
                    ) {
                        ReminderLeadChoice(
                            selected = homeworkReminderLead,
                            onSelect = {
                                vm.settings.setHomeworkReminderLead(it)
                                reschedule()
                            },
                        )
                    }
                    ReminderGroup(
                        title = "考试提醒",
                        subtitle = "开考前提醒考场和场次",
                        enabled = examRemindersEnabled,
                        onToggle = {
                            vm.settings.setExamRemindersEnabled(it)
                            reschedule()
                        },
                    ) {
                        ReminderLeadChoice(
                            selected = examReminderLead,
                            onSelect = {
                                vm.settings.setExamReminderLead(it)
                                reschedule()
                            },
                        )
                    }
                    ReminderGroup(
                        title = "日程提醒",
                        subtitle = "日历页新建的日程，按各自设定的提前量提醒",
                        enabled = eventRemindersEnabled,
                        onToggle = {
                            vm.settings.setEventRemindersEnabled(it)
                            reschedule()
                        },
                    ) {
                        ReminderLeadChoice(
                            selected = eventReminderLead,
                            onSelect = {
                                vm.settings.setEventReminderLead(it)
                                reschedule()
                            },
                        )
                    }
                }
            }
        }

        // 排障区：开了开关却完全看不到反馈，是「提醒没效果」最常见的那种困惑 ——
        // 排上了没有、下一次什么时候响、缺哪个权限，全摊在这里，缺权限时才出现对应的行。
        item {
            GlassSection(
                header = "通知",
                footer = "开了开关却没收到提醒时，先看下面这条时间，再发一条测试通知确认通道是通的。",
            ) {
                GlassListCard {
                    MochiListRow(
                        "下一条提醒",
                        subtitle = reminderNext?.let { "${reminderTimeText(it.triggerAt)} · ${it.title}" }
                            ?: "没有可提醒的内容（四类都关了、或学期已结束）",
                    )
                    MochiListButton("发送一条测试提醒", onClick = {
                        if (!notifEnabled) {
                            toast(context, "请先开启通知权限")
                            openAppNotificationSettings(context)
                        } else {
                            vm.sendTestReminder()
                            toast(context, "3 秒后应收到通知，没收到就点下面的权限项检查")
                        }
                    })
                    if (!notifEnabled) {
                        MochiListRow(
                            "开启通知权限",
                            subtitle = "提醒需要通知权限",
                            chevron = true,
                            onClick = { openAppNotificationSettings(context) },
                        )
                    }
                    if (!canExact) {
                        MochiListRow(
                            "授予精确闹钟权限",
                            subtitle = "让提醒准时触发",
                            chevron = true,
                            onClick = { openExactAlarmSettings(context) },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }
}
