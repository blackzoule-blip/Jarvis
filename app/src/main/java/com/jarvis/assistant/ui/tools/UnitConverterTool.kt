package com.jarvis.assistant.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.settings.Field
import com.jarvis.assistant.ui.theme.Jarvis

private data class UnitDef(val name: String, val f: Double)

private val categories: Map<String, List<UnitDef>> = linkedMapOf(
    "Length" to listOf(UnitDef("m", 1.0), UnitDef("km", 1000.0), UnitDef("cm", 0.01), UnitDef("mm", 0.001), UnitDef("in", 0.0254), UnitDef("ft", 0.3048), UnitDef("yd", 0.9144), UnitDef("mi", 1609.344)),
    "Mass" to listOf(UnitDef("kg", 1.0), UnitDef("g", 0.001), UnitDef("mg", 1e-6), UnitDef("t", 1000.0), UnitDef("lb", 0.45359237), UnitDef("oz", 0.028349523125)),
    "Temperature" to listOf(UnitDef("°C", 1.0), UnitDef("°F", 1.0), UnitDef("K", 1.0)),
    "Volume" to listOf(UnitDef("L", 1.0), UnitDef("mL", 0.001), UnitDef("tsp", 0.00492892159375), UnitDef("tbsp", 0.01478676478125), UnitDef("cup", 0.2365882365), UnitDef("gal (US)", 3.785411784)),
    "Speed" to listOf(UnitDef("km/h", 1 / 3.6), UnitDef("m/s", 1.0), UnitDef("mph", 0.44704), UnitDef("knot", 0.5144444444)),
    "Area" to listOf(UnitDef("m²", 1.0), UnitDef("cm²", 1e-4), UnitDef("km²", 1e6), UnitDef("ha", 1e4), UnitDef("ft²", 0.09290304), UnitDef("acre", 4046.8564224)),
    "Data" to listOf(UnitDef("MB", 1048576.0), UnitDef("B", 1.0), UnitDef("KB", 1024.0), UnitDef("GB", 1073741824.0), UnitDef("TB", 1099511627776.0))
)

private fun convert(cat: String, from: UnitDef, to: UnitDef, v: Double): Double =
    if (cat == "Temperature") {
        val c = when (from.name) { "°C" -> v; "°F" -> (v - 32) * 5 / 9; else -> v - 273.15 }
        when (to.name) { "°C" -> c; "°F" -> c * 9 / 5 + 32; else -> c + 273.15 }
    } else v * from.f / to.f

@Composable
fun UnitConverterTool() {
    var cat by remember { mutableStateOf("Length") }
    val units = categories.getValue(cat)
    var from by remember(cat) { mutableStateOf(units[0]) }
    var to by remember(cat) { mutableStateOf(units[1]) }
    var input by remember { mutableStateOf("1") }
    val out = remember(cat, from, to, input) {
        input.toDoubleOrNull()?.let { runCatching { fmtNum(convert(cat, from, to, it)) }.getOrDefault("—") } ?: "—"
    }
    ToolColumn {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.keys.forEach { c -> ToolChip(c, c == cat) { cat = c } }
        }
        Field("Value", input, { input = it }, "Enter a number")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UnitPicker("From", from.name, units.map { it.name }, Modifier.weight(1f)) { n -> from = units.first { it.name == n } }
            UnitPicker("To", to.name, units.map { it.name }, Modifier.weight(1f)) { n -> to = units.first { it.name == n } }
        }
        HudPanel(Modifier.fillMaxWidth(), accent = Jarvis.Red) {
            Column(Modifier.padding(16.dp)) {
                Text("$input ${from.name} =", fontSize = 14.sp, color = Jarvis.Text.copy(alpha = 0.7f))
                Text("$out ${to.name}", fontSize = 26.sp, color = Jarvis.Cyan)
            }
        }
    }
}

@Composable
private fun UnitPicker(label: String, selected: String, options: List<String>, modifier: Modifier, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        HudPanel(Modifier.fillMaxWidth().clickable { open = true }) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(label, fontSize = 11.sp, color = Jarvis.Cyan)
                Text(selected, fontSize = 16.sp, color = Jarvis.Text)
            }
        }
        DropdownMenu(open, { open = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(o) }, onClick = { onSelect(o); open = false }) }
        }
    }
}
