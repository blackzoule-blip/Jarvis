package com.jarvis.assistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.theme.Jarvis

/** Chamfered, glowing glass panel used by every HUD element. */
@Composable
fun HudPanel(
    modifier: Modifier = Modifier,
    accent: Color = Jarvis.Cyan,
    cut: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = CutCornerShape(cut)
    Box(
        modifier
            .shadow(8.dp, shape, ambientColor = accent, spotColor = accent)
            .background(Brush.verticalGradient(listOf(Color(0xE60A2038), Color(0xE6020A14))), shape)
            .border(1.2.dp, Brush.linearGradient(listOf(accent, Jarvis.Blue.copy(alpha = 0.5f), accent)), shape),
        content = content
    )
}
