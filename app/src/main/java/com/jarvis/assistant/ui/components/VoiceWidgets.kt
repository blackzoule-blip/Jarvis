package com.jarvis.assistant.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.theme.Jarvis
import kotlin.math.*

enum class VoiceState(val label: String, val color: Color, val amplitude: Float) {
    Idle("Ready", Jarvis.Cyan, 0.18f),
    Listening("Listening...", Jarvis.Cyan, 0.9f),
    Processing("Processing...", Color(0xFFFFB300), 0.45f),
    Speaking("Speaking...", Jarvis.Blue, 0.75f),
    Error("Error", Jarvis.Red, 0.1f)
}

@Composable
fun Waveform(state: VoiceState, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "p")
    val amp by animateFloatAsState(state.amplitude, tween(400), label = "amp")
    Canvas(modifier) {
        val n = 61
        val gap = size.width / n
        val mid = size.height / 2f
        for (i in 0 until n) {
            val x = gap * (i + 0.5f)
            val env = exp(-((i - n / 2f).pow(2)) / (2f * 12f * 12f))
            val wob = 0.55f + 0.45f * sin(phase * 2 + i * 0.7f).absoluteValue
            val h = (mid * amp * env * wob * (0.6f + 0.4f * sin(phase + i * 0.35f).absoluteValue)).coerceAtLeast(1.5f)
            drawLine(
                Brush.verticalGradient(listOf(state.color, Jarvis.Blue), mid - h, mid + h),
                Offset(x, mid - h), Offset(x, mid + h), strokeWidth = gap * 0.45f, cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun MicButton(state: VoiceState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "mic")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "s")
    val pulse by t.animateFloat(0.92f, 1.04f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pl")
    Box(
        modifier.size(124.dp).clickable(indication = null, interactionSource = MutableInteractionSource(), onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(124.dp)) {
            val c = center
            val R = size.minDimension / 2f
            val live = state == VoiceState.Listening || state == VoiceState.Speaking
            val k = if (live) pulse else 1f
            drawCircle(Brush.radialGradient(listOf(state.color.copy(alpha = 0.35f), Color.Transparent), c, R * 1.1f), R * 1.1f, c)
            drawCircle(Jarvis.Blue.copy(alpha = 0.9f), R * 0.98f * k, c, style = Stroke(3f))
            rotate(spin, c) {
                drawArc(Jarvis.Red, 20f, 80f, false, Offset(c.x - R * 0.86f, c.y - R * 0.86f), Size(R * 1.72f, R * 1.72f), style = Stroke(5f, cap = StrokeCap.Round))
                drawArc(Jarvis.Red, 200f, 80f, false, Offset(c.x - R * 0.86f, c.y - R * 0.86f), Size(R * 1.72f, R * 1.72f), style = Stroke(5f, cap = StrokeCap.Round))
            }
            rotate(-spin * 1.5f, c) {
                drawArc(state.color, 100f, 90f, false, Offset(c.x - R * 0.7f, c.y - R * 0.7f), Size(R * 1.4f, R * 1.4f), style = Stroke(4f, cap = StrokeCap.Round))
                drawArc(state.color, 280f, 90f, false, Offset(c.x - R * 0.7f, c.y - R * 0.7f), Size(R * 1.4f, R * 1.4f), style = Stroke(4f, cap = StrokeCap.Round))
            }
            drawCircle(Color(0xFF020A14), R * 0.55f, c)
            drawCircle(state.color, R * 0.55f, c, style = Stroke(2.5f))
        }
        Icon(Icons.Filled.Mic, "Microphone", tint = Jarvis.Text, modifier = Modifier.size(46.dp))
    }
}
