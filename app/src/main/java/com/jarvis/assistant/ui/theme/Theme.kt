package com.jarvis.assistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Jarvis {
    val Black = Color(0xFF000000)
    val Cyan = Color(0xFF00E5FF)
    val Blue = Color(0xFF1E88FF)
    val DeepBlue = Color(0xFF07182B)
    val Red = Color(0xFFFF2B3A)
    val Green = Color(0xFF22FF55)
    val Text = Color(0xFFEAF6FF)
}

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Jarvis.Cyan, secondary = Jarvis.Red,
            background = Jarvis.Black, surface = Jarvis.DeepBlue,
            onPrimary = Jarvis.Black, onBackground = Jarvis.Text, onSurface = Jarvis.Text
        ),
        content = content
    )
}
