package com.jarvis.assistant.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis

private val keys = listOf(
    listOf("C", "(", ")", "⌫"), listOf("7", "8", "9", "÷"), listOf("4", "5", "6", "×"),
    listOf("1", "2", "3", "−"), listOf("0", ".", "%", "+"), listOf("√", "^", "π", "=")
)

@Composable
fun CalculatorTool() {
    var expr by remember { mutableStateOf("") }
    val preview = remember(expr) { if (expr.isBlank()) "" else runCatching { fmtNum(Calc.eval(expr)) }.getOrDefault("") }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HudPanel(Modifier.fillMaxWidth().heightIn(min = 110.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.End) {
                Text(expr.ifEmpty { "0" }, fontSize = 28.sp, color = Jarvis.Text, maxLines = 3)
                Text(preview, fontSize = 20.sp, color = Jarvis.Cyan)
            }
        }
        keys.forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    HudPanel(
                        Modifier.weight(1f).fillMaxHeight().clickable {
                            val cur = if (expr == "Error") "" else expr
                            expr = when (k) {
                                "C" -> ""
                                "⌫" -> cur.dropLast(1)
                                "=" -> runCatching { fmtNum(Calc.eval(cur)) }.getOrDefault("Error")
                                "√" -> cur + "sqrt("
                                else -> cur + k
                            }
                        },
                        accent = if (k in listOf("÷", "×", "−", "+", "=")) Jarvis.Red else Jarvis.Cyan
                    ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(k, fontSize = 22.sp, color = Jarvis.Text) } }
                }
            }
        }
    }
}
