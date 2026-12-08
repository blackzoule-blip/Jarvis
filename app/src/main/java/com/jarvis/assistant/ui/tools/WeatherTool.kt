package com.jarvis.assistant.ui.tools

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.settings.Field
import com.jarvis.assistant.ui.theme.Jarvis
import com.jarvis.assistant.weather.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun WeatherTool() {
    val ctx = LocalContext.current
    val settings = SettingsStore.get(ctx)
    val svc = remember { WeatherService(settings) }
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf(settings.weatherName) }
    var state by remember { mutableStateOf<WeatherState>(if (settings.weatherSet) WeatherState.Loading else WeatherState.NotSet) }
    var status by remember { mutableStateOf("") }

    fun refresh() {
        if (!settings.weatherSet) { state = WeatherState.NotSet; return }
        state = WeatherState.Loading
        scope.launch { state = svc.current() }
    }
    fun useLocation() {
        val loc = lastKnownLocation(ctx)
        if (loc == null) status = "${settings.userName}, I couldn't get a recent location fix. Type your city instead."
        else {
            settings.weatherName = "My location"; settings.weatherLat = loc.latitude.toString(); settings.weatherLon = loc.longitude.toString()
            city = ""; status = ""; refresh()
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) useLocation() else status = "${settings.userName}, I need location permission for that. Type your city instead."
    }
    LaunchedEffect(Unit) { refresh() }

    ToolColumn {
        Field("City", city, { city = it }, "e.g. Chennai")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Set city", Modifier.weight(1f), city.isNotBlank()) {
                scope.launch {
                    status = "Looking up $city..."
                    try {
                        val p = svc.geocode(city)
                        if (p == null) status = "I couldn't find a place called \"$city\"."
                        else { settings.weatherName = p.label; settings.weatherLat = p.lat.toString(); settings.weatherLon = p.lon.toString(); city = p.label; status = ""; refresh() }
                    } catch (e: WeatherException) { status = "${settings.userName}, ${e.message}" }
                }
            }
            Btn("Use my location", Modifier.weight(1f), true) {
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) useLocation()
                else launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
        when (val s = state) {
            WeatherState.NotSet -> Text("Choose a city to see live weather.", fontSize = 14.sp, color = Jarvis.Text.copy(alpha = 0.7f))
            WeatherState.Loading -> Text("Fetching live weather...", fontSize = 14.sp, color = Jarvis.Cyan)
            is WeatherState.Failed -> Text("Weather is unavailable right now (${s.msg}).", fontSize = 14.sp, color = Jarvis.Red)
            is WeatherState.Ready -> {
                HudPanel(Modifier.fillMaxWidth(), accent = Jarvis.Red) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(s.place, fontSize = 14.sp, color = Jarvis.Cyan)
                        Text("${s.tempC.roundToInt()}°C  ${s.desc}", fontSize = 28.sp, color = Jarvis.Text)
                        Text("Feels like ${s.feelsC.roundToInt()}°C  •  Humidity ${s.humidity}%  •  Wind ${s.windKmh.roundToInt()} km/h", fontSize = 13.sp, color = Jarvis.Text)
                    }
                }
                s.days.forEach { d ->
                    HudPanel(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp)) {
                            Text(d.date, Modifier.weight(1f), fontSize = 14.sp, color = Jarvis.Text)
                            Text("${d.desc}  ${d.min.roundToInt()}° / ${d.max.roundToInt()}°C", fontSize = 14.sp, color = Jarvis.Cyan)
                        }
                    }
                }
                val t = LocalDateTime.ofInstant(Instant.ofEpochMilli(s.at), ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a"))
                Text("Source: Open-Meteo, fetched at $t", fontSize = 11.sp, color = Jarvis.Text.copy(alpha = 0.6f))
            }
        }
    }
}
