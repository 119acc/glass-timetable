package com.glass.timetable.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun GlassTimetableTheme(
    accentHex: String = "#6C8CFF",
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val accent = runCatching { Color(android.graphics.Color.parseColor(accentHex)) }
        .getOrDefault(Color(0xFF6C8CFF))

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            secondary = Color(0xFFA8E0FF),
            background = Color(0xFF10131F),
            surface = Color(0xFF1B1F2E)
        )
    } else {
        lightColorScheme(
            primary = accent,
            secondary = Color(0xFF8FD3FF),
            background = Color(0xFFEEF2FF),
            surface = Color(0xFFFFFFFF)
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
