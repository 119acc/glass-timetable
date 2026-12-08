package com.glass.timetable.ui.screen

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import com.glass.timetable.ui.viewmodel.TimetableViewModel
import java.time.LocalDate
import java.time.LocalTime

private val accentPresets = listOf(
    "#6C8CFF", "#8FD3FF", "#B79CFF", "#FF9FB2", "#7BD8A8", "#FFC47E"
)

/** Bottom sheet for semester settings, period schedule, backup/restore and ICS export. */
@Composable
fun SettingsSheet(viewModel: TimetableViewModel, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val semester by viewModel.semester.collectAsStateWithLifecycle()
    val periods by viewModel.periods.collectAsStateWithLifecycle()
    val backupJson by viewModel.backupJson.collectAsStateWithLifecycle()
    val icsText by viewModel.icsText.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val glassAlpha by viewModel.glassAlpha.collectAsStateWithLifecycle()

    var name by remember { mutableStateOf(semester?.name ?: "本学期") }
    var startDate by remember { mutableStateOf(semester?.startDate ?: "2026-09-01") }
    var totalWeeks by remember { mutableStateOf((semester?.totalWeeks ?: 16).toString()) }
    var semesterError by remember { mutableStateOf<String?>(null) }
    var backupText by remember { mutableStateOf("") }
    var csvText by remember { mutableStateOf("") }
    var academicText by remember { mutableStateOf("") }
    var webdavUrl by remember { mutableStateOf(viewModel.webdavUrl.value) }
    var webdavUser by remember { mutableStateOf(viewModel.webdavUser.value) }
    var webdavPass by remember { mutableStateOf(viewModel.webdavPass.value) }

    LaunchedEffect(semester?.id) {
        name = semester?.name ?: "本学期"
        startDate = semester?.startDate ?: "2026-09-01"
        totalWeeks = (semester?.totalWeeks ?: 16).toString()
    }

    LaunchedEffect(backupJson) {
        val json = backupJson
        if (!json.isNullOrBlank()) {
            shareText(context, json, "application/json", "课表备份 JSON")
            viewModel.consumeBackup()
        }
    }
    LaunchedEffect(icsText) {
        val ics = icsText
        if (!ics.isNullOrBlank()) {
            shareText(context, ics, "text/calendar", "课表日历 ICS")
            viewModel.consumeIcs()
        }
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("学期设置", style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(name, { name = it }, label = { Text("学期名称") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(startDate, { startDate = it }, label = { Text("开学日期 yyyy-MM-dd") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(totalWeeks, { totalWeeks = it }, label = { Text("教学周数") },
            singleLine = true, modifier = Modifier.fillMaxWidth())

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val weeks = totalWeeks.toIntOrNull()
                val validDate = runCatching { LocalDate.parse(startDate.trim()) }.isSuccess
                semesterError = when {
                    name.isBlank() -> "请填写学期名称"
                    !validDate -> "开学日期格式应为 yyyy-MM-dd"
                    weeks == null || weeks !in 1..60 -> "教学周数应在 1–60 之间"
                    else -> null
                }
                if (semesterError == null && weeks != null) {
                    viewModel.saveSemester(Semester(
                        id = semester?.id ?: 0,
                        name = name.trim(),
                        startDate = startDate.trim(),
                        totalWeeks = weeks,
                        currentWeek = semester?.currentWeek ?: 1
                    ))
                }
            }) { Text("保存学期") }
            Button(onClick = { viewModel.buildBackupJson() }) { Text("分享备份") }
            Button(onClick = { viewModel.exportIcs() }) { Text("分享 ICS") }
        }
        semesterError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.exportToCalendar() }) { Text("写入系统日历") }
        }

        Spacer(Modifier.height(4.dp))
        Text("外观", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            accentPresets.forEach { hex ->
                val swatch = runCatching { Color(android.graphics.Color.parseColor(hex)) }
                    .getOrDefault(Color(0xFF6C8CFF))
                Box(
                    Modifier
                        .size(36.dp)
                        .background(swatch, CircleShape)
                        .clickable { viewModel.setAccent(hex) }
                )
            }
        }
        Text(
            "玻璃透明度 ${String.format("%.2f", glassAlpha)}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
        )
        Slider(
            value = glassAlpha,
            onValueChange = { viewModel.setGlassAlpha(it) },
            valueRange = 0.1f..0.6f
        )

        Spacer(Modifier.height(4.dp))
        Text("作息节次", style = MaterialTheme.typography.titleMedium)
        periods.forEach { period ->
            PeriodRow(
                period = period,
                onSave = { viewModel.savePeriod(it) },
                onDelete = { viewModel.deletePeriod(period.id) }
            )
        }
        TextButton(onClick = {
            val nextIndex = periods.size + 1
            viewModel.savePeriod(
                Period(
                    index = nextIndex, name = "第${nextIndex}节",
                    startTime = "08:00", endTime = "08:45"
                )
            )
        }) { Text("＋ 添加节次") }

        Spacer(Modifier.height(4.dp))
        OutlinedTextField(backupText, { backupText = it }, label = { Text("粘贴备份 JSON 恢复") },
            modifier = Modifier.fillMaxWidth())
        Button(onClick = { viewModel.restoreBackup(backupText) }) { Text("恢复备份") }

        Spacer(Modifier.height(4.dp))
        Text("CSV 导入课程", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(csvText, { csvText = it },
            label = { Text("格式：课程,教师,教室,星期,开始节次,连续节数[,周规则,备注]") },
            modifier = Modifier.fillMaxWidth())
        Button(onClick = { viewModel.importCsv(csvText) }) { Text("导入 CSV") }

        Spacer(Modifier.height(4.dp))
        Text("教务系统课表导入", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(academicText, { academicText = it },
            label = { Text("粘贴教务系统网页表格或复制的课表文本（含星期表头、节次行）") },
            modifier = Modifier.fillMaxWidth())
        Button(onClick = { viewModel.importAcademic(academicText) }) { Text("解析并导入") }

        Spacer(Modifier.height(4.dp))
        Text("WebDAV 云端备份", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(webdavUrl, { webdavUrl = it },
            label = { Text("服务器地址（目录下备份 JSON 文件）") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(webdavUser, { webdavUser = it },
                label = { Text("账号") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(webdavPass, { webdavPass = it },
                label = { Text("密码") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.saveWebdavConfig(webdavUrl.trim(), webdavUser.trim(), webdavPass) }) {
                Text("保存配置")
            }
            Button(onClick = { viewModel.backupToWebdav() }) { Text("上传备份") }
            Button(onClick = { viewModel.restoreFromWebdav() }) { Text("下载恢复") }
        }

        status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    }
}

@Composable
private fun PeriodRow(
    period: Period,
    onSave: (Period) -> Unit,
    onDelete: () -> Unit
) {
    var start by remember(period.id, period.startTime, period.endTime) { mutableStateOf(period.startTime) }
    var end by remember(period.id, period.startTime, period.endTime) { mutableStateOf(period.endTime) }
    var invalid by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                start, { start = it; invalid = false },
                label = { Text("${period.name} 开始") }, singleLine = true, modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                end, { end = it; invalid = false },
                label = { Text("结束") }, singleLine = true, modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (invalid) {
                Text(
                    "时间无效",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f).padding(top = 12.dp)
                )
            }
            TextButton(onClick = onDelete) { Text("删除") }
            TextButton(onClick = {
                invalid = !isValidPeriodTime(start, end)
                if (!invalid) onSave(period.copy(startTime = start, endTime = end))
            }) { Text("保存") }
        }
    }
}

private fun isValidPeriodTime(start: String, end: String): Boolean {
    val format = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    if (!format.matches(start) || !format.matches(end)) return false
    return runCatching { LocalTime.parse(start).isBefore(LocalTime.parse(end)) }.getOrDefault(false)
}

private fun shareText(context: Context, text: String, mime: String, subject: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}
