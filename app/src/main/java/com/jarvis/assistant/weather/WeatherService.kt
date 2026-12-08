package com.jarvis.assistant.weather

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import com.jarvis.assistant.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class Day(val date: String, val min: Double, val max: Double, val desc: String)

sealed class WeatherState {
    object NotSet : WeatherState()
    object Loading : WeatherState()
    data class Ready(
        val place: String, val tempC: Double, val feelsC: Double, val humidity: Int, val windKmh: Double,
        val desc: String, val days: List<Day>, val at: Long
    ) : WeatherState()
    data class Failed(val msg: String) : WeatherState()
}

data class Place(val label: String, val lat: Double, val lon: Double)

class WeatherException(msg: String) : Exception(msg)

/** Live weather from Open-Meteo (no API key). Nothing is shown unless it was actually fetched. */
class WeatherService(private val settings: SettingsStore) {
    private val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()

    suspend fun geocode(name: String): Place? = withContext(Dispatchers.IO) {
        val url = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", name.trim()).addQueryParameter("count", "1")
            .addQueryParameter("language", "en").addQueryParameter("format", "json").build()
        try {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) throw WeatherException("Geocoding failed (HTTP ${r.code}).")
                val arr = JSONObject(r.body?.string() ?: "{}").optJSONArray("results")
                val o = arr?.optJSONObject(0)
                if (o == null) null else Place(
                    listOf(o.optString("name"), o.optString("admin1"), o.optString("country")).filter { it.isNotBlank() }.distinct().joinToString(", "),
                    o.getDouble("latitude"), o.getDouble("longitude")
                )
            }
        } catch (e: IOException) { throw WeatherException("I can't reach the weather service. Check your internet connection.") }
    }

    suspend fun current(): WeatherState = withContext(Dispatchers.IO) {
        if (!settings.weatherSet) return@withContext WeatherState.NotSet
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", settings.weatherLat).addQueryParameter("longitude", settings.weatherLon)
            .addQueryParameter("current", "temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code")
            .addQueryParameter("daily", "weather_code,temperature_2m_max,temperature_2m_min")
            .addQueryParameter("forecast_days", "3").addQueryParameter("timezone", "auto").build()
        try {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) WeatherState.Failed("HTTP ${r.code}")
                else {
                    val o = JSONObject(r.body?.string() ?: "{}")
                    val c = o.getJSONObject("current")
                    val d = o.getJSONObject("daily")
                    val t = d.getJSONArray("time")
                    val days = (0 until t.length()).map {
                        Day(t.getString(it), d.getJSONArray("temperature_2m_min").getDouble(it),
                            d.getJSONArray("temperature_2m_max").getDouble(it), describe(d.getJSONArray("weather_code").getInt(it)))
                    }
                    WeatherState.Ready(
                        settings.weatherName.ifBlank { "your location" },
                        c.getDouble("temperature_2m"), c.getDouble("apparent_temperature"),
                        c.getInt("relative_humidity_2m"), c.getDouble("wind_speed_10m"),
                        describe(c.getInt("weather_code")), days, System.currentTimeMillis()
                    ).also { last = it }
                }
            }
        } catch (e: IOException) { WeatherState.Failed("offline") }
        catch (e: Exception) { WeatherState.Failed("unreadable response") }
    }

    companion object {
        @Volatile var last: WeatherState.Ready? = null

        /** One line of real weather for the AI's device status, or empty if nothing was fetched. */
        fun cacheLine(): String = last?.let {
            val t = LocalDateTime.ofInstant(Instant.ofEpochMilli(it.at), ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a"))
            " Weather in ${it.place}: ${it.tempC.roundToInt()}°C, ${it.desc.lowercase()} (fetched at $t)."
        } ?: ""

        fun describe(code: Int) = when (code) {
            0 -> "Clear sky"; 1 -> "Mainly clear"; 2 -> "Partly cloudy"; 3 -> "Overcast"
            45, 48 -> "Fog"; 51, 53, 55 -> "Drizzle"; 56, 57 -> "Freezing drizzle"
            61 -> "Light rain"; 63 -> "Rain"; 65 -> "Heavy rain"; 66, 67 -> "Freezing rain"
            71, 73, 75, 77 -> "Snow"; 80, 81, 82 -> "Rain showers"; 85, 86 -> "Snow showers"
            95 -> "Thunderstorm"; 96, 99 -> "Thunderstorm with hail"
            else -> "Unknown"
        }
    }
}

/** Most recent coarse location the system already has (needs ACCESS_COARSE_LOCATION). Null if none. */
@SuppressLint("MissingPermission")
fun lastKnownLocation(ctx: Context): Location? = try {
    val lm = ctx.getSystemService(LocationManager::class.java)
    lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
} catch (e: SecurityException) { null }
