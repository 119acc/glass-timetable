package com.glass.timetable.ui.components

import android.app.DatePickerDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Calendar

/** 弹出系统日期选择器，返回当天 00:00 的 epoch millis。 */
@Composable
fun rememberDatePicker(): (Long, (Long) -> Unit) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { initial: Long, onSelected: (Long) -> Unit ->
            val c = Calendar.getInstance().apply { if (initial > 0) timeInMillis = initial }
            DatePickerDialog(
                context,
                { _, y, m, d ->
                    val cal = Calendar.getInstance().apply {
                        set(y, m, d, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onSelected(cal.timeInMillis)
                },
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH),
            ).show()
        }
    }
}
