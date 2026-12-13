package com.glass.timetable.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.UpdateInfo
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.theme.MochiTheme

/**
 * 版本更新弹窗。
 *
 * 两处调用（启动静默检查、设置页手动检查）以前各自抄了一份内容区，
 * 而且都只取 Release 正文的前 3 行、还把所有 `#` 开头的行直接过滤掉了 ——
 * 真正常的更新说明恰恰是「## 新增 / ## 修复」这种分节写的，结果常常一个字都不显示。
 * 这里统一成一份：按 Markdown 的粗粒度渲染（标题 / 列表 / 段落），内容完整可滚动。
 *
 * @param dismissLabel 「以后再说」/「关闭」这类次要按钮的文案
 * @param onDismiss 关闭（调用方决定要不要记「这个版本别再提示」）
 */
@Composable
fun UpdateDialog(
    info: UpdateInfo,
    currentVersion: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val actions = persistentListOf(
        MochiDialogAction(dismissLabel, MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("下载", MochiDialogActionRole.Primary) { onDownload() },
    )
    val colors = MochiTheme.colorScheme
    val meta = listOfNotNull(
        info.publishedAt.ifBlank { null },
        info.apkSizeText.ifBlank { null },
    ).joinToString(" · ")

    MochiDialog(true, { onDismiss() }, "新版本 ${info.version}", actions) {
        // 版本对比行：把「从哪个版本升到哪个版本」摆在最前面，一眼能确认自己是不是真的旧了
        Text("当前 $currentVersion → 最新 ${info.version}")
        if (meta.isNotBlank()) {
            Text(
                meta,
                Modifier.padding(top = 4.dp),
                color = colors.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp),
            )
        }
        if (info.notes.isBlank()) {
            Text(
                "作者这次没写更新说明，点「下载」会打开 Release 页面。",
                Modifier.padding(top = 10.dp),
                color = colors.onSurfaceVariant,
                style = TextStyle(fontSize = 13.sp),
            )
        } else {
            UpdateNotes(info.notes, Modifier.padding(top = 10.dp))
        }
    }
}

/** 更新说明正文：最高 [MaxNotesHeight]，超出内部滚动。 */
private val MaxNotesHeight = 232.dp

@Composable
private fun UpdateNotes(notes: String, modifier: Modifier = Modifier) {
    val colors = MochiTheme.colorScheme
    val lines = remember(notes) { parseNotes(notes) }
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = MaxNotesHeight)
            .verticalScroll(rememberScrollState()),
    ) {
        lines.forEach { line ->
            when (line.kind) {
                NoteKind.Blank -> Text(" ", style = TextStyle(fontSize = 6.sp))
                NoteKind.Heading -> Text(
                    line.text,
                    Modifier.padding(top = 8.dp, bottom = 2.dp),
                    color = colors.onSurface,
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                )
                NoteKind.Bullet -> Row(Modifier.padding(top = 3.dp)) {
                    Text("·", color = colors.primary, style = TextStyle(fontSize = 13.sp))
                    Text(
                        line.text,
                        Modifier.padding(start = 6.dp),
                        color = colors.onSurfaceVariant,
                        style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                    )
                }
                NoteKind.Text -> Text(
                    line.text,
                    Modifier.padding(top = 3.dp),
                    color = colors.onSurfaceVariant,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
            }
        }
    }
}

private enum class NoteKind { Heading, Bullet, Text, Blank }

private class NoteLine(val kind: NoteKind, val text: String)

/**
 * 只认识 Release 正文里最常见的那几种写法：
 * `#` 标题、`-` / `*` 列表、空行分段，其余按普通段落。
 * 代码块整体跳过（更新说明里通常是日志或命令，塞进弹窗只会更乱）。
 */
private fun parseNotes(raw: String): List<NoteLine> {
    val out = ArrayList<NoteLine>()
    var inFence = false
    for (rawLine in raw.lineSequence()) {
        val line = rawLine.trimEnd()
        if (line.trimStart().startsWith("```")) {
            inFence = !inFence
            continue
        }
        if (inFence) continue
        val t = line.trim()
        when {
            t.isEmpty() -> if (out.isNotEmpty() && out.last().kind != NoteKind.Blank) out += NoteLine(NoteKind.Blank, "")
            t.startsWith("#") -> {
                val text = clean(t.trimStart('#'))
                if (text.isNotEmpty()) out += NoteLine(NoteKind.Heading, text)
            }
            t.startsWith("- ") || t.startsWith("* ") || t.startsWith("+ ") ->
                out += NoteLine(NoteKind.Bullet, clean(t.drop(2)))
            t.startsWith("> ") -> out += NoteLine(NoteKind.Text, clean(t.drop(2)))
            // 分隔线 `---` 之类没有信息量，画一条空行就够
            t.all { it == '-' || it == '*' || it == '_' } && t.length >= 3 ->
                if (out.isNotEmpty() && out.last().kind != NoteKind.Blank) out += NoteLine(NoteKind.Blank, "")
            else -> out += NoteLine(NoteKind.Text, clean(t))
        }
    }
    while (out.isNotEmpty() && out.last().kind == NoteKind.Blank) out.removeAt(out.lastIndex)
    return out
}

/** 去掉 `**粗体**`、`__粗体__`、`` `代码` ``、`[文字](链接)` 这些行内标记，留下纯文字。 */
private fun clean(s: String): String = s
    .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1")
    .replace("**", "")
    .replace("__", "")
    .replace("`", "")
    .trim()
