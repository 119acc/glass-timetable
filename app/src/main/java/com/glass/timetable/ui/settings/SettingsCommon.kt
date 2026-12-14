package com.glass.timetable.ui.settings

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.theme.MochiTheme

/**
 * 设置页拆成「索引 + 四个二级页」之后，这些是它们共用的小零件。
 *
 * 之前全塞在 SettingsScreen.kt 里靠 private 兜着，一拆文件就得全改成 public ——
 * 收进这一个文件、统一 internal，至少让它们只在设置目录里流动。
 */

internal fun toast(context: Context, msg: String) =
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

internal suspend fun readText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
    }.getOrDefault("")
}

internal suspend fun writeText(context: Context, uri: Uri, content: String): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
            stream.bufferedWriter().use { it.write(content) }
            true
        }.getOrDefault(false)
    }

internal data class PasteState(val title: String, val hint: String, val onConfirm: (String) -> Unit)

@Composable
internal fun PasteDialog(
    title: String,
    hint: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("导入", MochiDialogActionRole.Primary, enabled = text.isNotBlank()) { onConfirm(text) },
    )
    ui.feice.mochi.basic.MochiDialog(true, onDismiss, title, actions) {
        MochiTextField(text, { text = it }, placeholder = hint, singleLine = false, maxLines = 10)
    }
}

/**
 * 一条提醒的「开关 + 参数」。四路提醒结构一样，抽出来免得四份代码各自漂移。
 *
 * 关掉时把参数区一起收起来：留一个当前用不到的控件在列表里，只会让人以为它还在生效。
 */
@Composable
internal fun ReminderGroup(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    MochiListRow(
        title,
        subtitle = if (enabled) subtitle else "已关闭",
        trailing = { MochiSwitch(checked = enabled, onCheckedChange = onToggle) },
    )
    if (enabled) content()
}

/** 作业 / 考试的提前量档位（分钟）。这两类按小时算，「30 分钟前提醒交作业」才有意义。 */
internal val LeadChoices = listOf(30, 60, 180, 1440)
private val LeadChoiceLabels = persistentListOf("30 分钟", "1 小时", "3 小时", "1 天")

/**
 * 粗粒度提前量选档。
 *
 * 这里**故意不用滑杆**：作业/考试跨度是「半小时到一天」，映射到 0~1440 的滑杆上，
 * 默认的「1 小时」会贴在轨道最左边，看着像「几乎没设」，拖动又很难停在想要的位置。
 * 四个档位一眼看全、一点就到，才是这类粗量该有的形状。
 */
@Composable
internal fun ReminderLeadChoice(selected: Int, onSelect: (Int) -> Unit) {
    // 老存档里可能是任意分钟数（比如 45），取最接近的一档来显示，不修改原值
    val index = LeadChoices.indices.minByOrNull { kotlin.math.abs(LeadChoices[it] - selected) } ?: 1
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        MochiSegmentedControl(
            selectedIndex = index,
            onSelect = { onSelect(LeadChoices[it]) },
            items = LeadChoiceLabels,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    // 选中态：外层细环 + 内圈留白，色块本身不缩水也不被粗黑边压住，比直接描边更精致。
    Box(
        Modifier
            .size(40.dp)
            .then(
                if (selected) {
                    Modifier.border(2.dp, MochiTheme.colorScheme.onSurface.copy(alpha = 0.35f), CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(if (selected) 28.dp else 32.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
internal fun LicenseLine(name: String, license: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            name,
            Modifier.weight(1f),
            color = MochiTheme.colorScheme.onSurface,
            style = TextStyle(fontSize = 13.sp),
        )
        Text(
            license,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            style = TextStyle(fontSize = 13.sp),
        )
    }
}

/**
 * 「下一条提醒」的时间文案：今天 / 明天 / 本周内的星期几 / 更远的月日 + HH:mm。
 *
 * 不用绝对日期是因为大多数人只关心「还有多久」：写成「12月12日 周六 08:50」，
 * 还得自己心算今天几号、差几天。
 */
internal fun reminderTimeText(at: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = at }
    val hm = String.format(
        java.util.Locale.CHINA,
        "%02d:%02d",
        c.get(java.util.Calendar.HOUR_OF_DAY),
        c.get(java.util.Calendar.MINUTE),
    )
    val today = com.glass.timetable.data.WeekUtils.startOfDay(System.currentTimeMillis())
    val target = com.glass.timetable.data.WeekUtils.startOfDay(at)
    val days = ((target - today) / 86_400_000L).toInt()
    val day = when {
        days <= 0 -> "今天"
        days == 1 -> "明天"
        days < 7 -> com.glass.timetable.data.WeekUtils.dayName(com.glass.timetable.data.WeekUtils.weekdayOf(at))
        else -> com.glass.timetable.data.WeekUtils.dateText(at)
    }
    return "$day $hm"
}

internal fun openAppNotificationSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

internal fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

/** 精确闹钟权限当前是否给到（S 以下没有这个概念，一律算可以）。 */
internal fun exactAlarmAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

internal fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

internal fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    cm?.setPrimaryClip(android.content.ClipData.newPlainText("text", text))
}
