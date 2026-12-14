package com.glass.timetable.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.glass.timetable.data.WeekUtils
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId

/**
 * 全 App 共用的「今天」。
 *
 * 之前各页各算：日历页自己开了 30 秒轮询，统计页和任务页直接读 `System.currentTimeMillis()`，
 * 课表的「第 N 周」靠 `currentWeek` 这个派生流碰巧重组才更新。挂一夜之后就是三页三个日期。
 *
 * 两件事保证它是对的：
 * 1. **睡到明天 00:00:01**，而不是定长轮询 —— 一天一次唤醒就能翻页，日历页原来那套
 *    30 秒一跳在后台挂一夜是 2880 次唤醒，白白耗电。
 * 2. **`LifecycleResumeEffect` 回前台先校一次** —— 进程被冻结/回收期间 `delay` 不走，
 *    只靠定时器会在亮屏那一刻还停在昨天；回前台补一次就不需要为了保险而缩短轮询周期。
 *
 * 用法：需要「今天是几号」用 [rememberToday]，需要「今天零点的时间戳」用 [rememberTodayStartMillis]。
 */
@Composable
fun rememberToday(): LocalDate {
    val state = remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        val now = LocalDate.now()
        if (now != state.value) state.value = now
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val nowMs = System.currentTimeMillis()
            // +1000ms：落在明天 00:00:01，避免刚好卡在 00:00:00.000 边界上算回今天。
            val untilTomorrow = WeekUtils.startOfDay(nowMs) + DayMs + 1_000L - nowMs
            delay(untilTomorrow.coerceAtLeast(1_000L))
            val today = LocalDate.now()
            if (today != state.value) state.value = today
        }
    }
    return state.value
}

/** 今天 00:00 的 epoch millis，随 [rememberToday] 一起在跨天时变。 */
@Composable
fun rememberTodayStartMillis(): Long {
    val today = rememberToday()
    return remember(today) { today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
}

private const val DayMs = 86_400_000L
