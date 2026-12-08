package com.jarvis.assistant.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.jarvis.assistant.ui.theme.Jarvis
import kotlin.math.*

/** Stylised holographic globe: wireframe sphere, orbit rings, scan arcs, particles, platform. */
@Composable
fun HoloGlobe(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "globe")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(26000, easing = LinearEasing)), label = "spin")
    val ring by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "ring")
    val glow by t.animateFloat(0.75f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow")

    Canvas(modifier) {
        val cx = size.width / 2f
        val r = size.minDimension * 0.30f
        val cy = size.height * 0.40f
        val platY = cy + r * 1.45f
        val stroke = size.minDimension / 420f

        // projection beam
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Jarvis.Cyan.copy(alpha = 0.35f * glow)), cy + r, platY),
            Offset(cx - r * 0.12f, cy + r), Size(r * 0.24f, platY - cy - r)
        )
        // platform
        for (i in 0..5) {
            val w = r * (1.9f - i * 0.28f)
            drawOval(
                (if (i == 1) Jarvis.Red else Jarvis.Cyan).copy(alpha = 0.25f + 0.1f * i),
                Offset(cx - w, platY - w * 0.17f), Size(2 * w, w * 0.34f), style = Stroke(stroke * 1.5f)
            )
        }
        // sphere body
        drawCircle(
            Brush.radialGradient(listOf(Jarvis.Blue.copy(alpha = 0.55f * glow), Jarvis.DeepBlue.copy(alpha = 0.25f), Color.Transparent), Offset(cx - r * 0.3f, cy - r * 0.3f), r * 1.4f),
            r, Offset(cx, cy)
        )
        drawCircle(Jarvis.Cyan.copy(alpha = 0.9f), r, Offset(cx, cy), style = Stroke(stroke * 2f))

        // meridians (rotate with spin)
        val a0 = Math.toRadians(spin.toDouble())
        for (i in 0 until 8) {
            val w = (r * abs(cos(a0 + i * PI / 8))).toFloat().coerceAtLeast(1f)
            drawOval(Jarvis.Cyan.copy(alpha = 0.45f), Offset(cx - w, cy - r), Size(2 * w, 2 * r), style = Stroke(stroke))
        }
        // parallels
        for (lat in listOf(-60, -30, 0, 30, 60)) {
            val rad = Math.toRadians(lat.toDouble())
            val y = cy + r * sin(rad).toFloat()
            val hw = r * cos(rad).toFloat()
            drawOval(Jarvis.Blue.copy(alpha = 0.55f), Offset(cx - hw, y - hw * 0.16f), Size(2 * hw, hw * 0.32f), style = Stroke(stroke))
        }
        // orbit rings
        rotate(-18f, Offset(cx, cy)) {
            drawOval(Jarvis.Cyan.copy(alpha = 0.7f), Offset(cx - r * 1.45f, cy - r * 0.32f), Size(r * 2.9f, r * 0.64f), style = Stroke(stroke * 1.4f))
        }
        rotate(14f, Offset(cx, cy)) {
            drawOval(Jarvis.Blue.copy(alpha = 0.6f), Offset(cx - r * 1.3f, cy - r * 0.42f), Size(r * 2.6f, r * 0.84f), style = Stroke(stroke))
        }
        // scan arcs
        val sr = r * 1.3f
        rotate(ring, Offset(cx, cy)) {
            drawArc(Jarvis.Red.copy(alpha = 0.9f), 0f, 70f, false, Offset(cx - sr, cy - sr), Size(2 * sr, 2 * sr), style = Stroke(stroke * 3f))
        }
        rotate(-ring * 0.7f + 180f, Offset(cx, cy)) {
            drawArc(Jarvis.Cyan.copy(alpha = 0.8f), 0f, 50f, false, Offset(cx - sr * 1.08f, cy - sr * 1.08f), Size(2 * sr * 1.08f, 2 * sr * 1.08f), style = Stroke(stroke * 2f))
        }
        // particles
        for (i in 0 until 28) {
            val ang = Math.toRadians((ring * (1 + (i % 3) * 0.4f) + i * 360f / 28).toDouble())
            val d = r * (1.05f + (i % 5) * 0.12f)
            drawCircle(Jarvis.Cyan.copy(alpha = 0.4f + 0.4f * ((i % 4) / 3f)), stroke * 1.6f, Offset(cx + d * cos(ang).toFloat(), cy + d * sin(ang).toFloat() * 0.9f))
        }
    }
}
