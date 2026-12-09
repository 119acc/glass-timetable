package com.glass.timetable.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme

/** 玻璃质感的空状态提示。 */
@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier, icon: String = "ellipse") {
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MochiGlassSurface(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            cornerRadius = 28.dp,
            material = MochiGlass(tint = MochiTheme.colorScheme.primary.copy(alpha = 0.10f)),
        ) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                MochiIonicon(icon, tint = MochiTheme.colorScheme.primary)
                Text(
                    message,
                    Modifier.padding(top = 10.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
