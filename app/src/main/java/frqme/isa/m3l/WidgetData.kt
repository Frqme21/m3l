package frqme.isa.m3l

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.provider.CalendarContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

internal const val PREFS_WIDGETS = "m3l_settings"
private const val KEY_WEATHER_CACHE = "widget_weather_cache"

internal fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

internal enum class WeatherKind { Sun, PartlyCloudy, Cloudy, Rain, Snow, Storm, Fog }

internal data class WeatherNow(
    val tempC: Int,
    val highC: Int,
    val lowC: Int,
    val kind: WeatherKind,
    val label: String,
)

internal data class AgendaEntry(
    val title: String,
    val time: String,
    val isAlarm: Boolean,
)

// ---------------------------------------------------------------------------
// Weather (Open-Meteo, no API key needed)
// ---------------------------------------------------------------------------

@Composable
internal fun rememberWeather(
    context: Context,
    enabled: Boolean,
    locationGranted: Boolean,
): WeatherNow? {
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
    }
    var weather by remember { mutableStateOf(readWeatherCache(prefs)) }

    LaunchedEffect(enabled, locationGranted) {
        if (!enabled || !locationGranted) return@LaunchedEffect
        while (true) {
            val location = currentCoarseLocation(context)
            if (location == null) {
                android.util.Log.w("M3LWeather", "no location fix")
            }
            if (location != null) {
                val fresh = fetchWeather(location.latitude, location.longitude)
                if (fresh != null) {
                    weather = fresh
                    writeWeatherCache(prefs, fresh)
                }
            }
            delay(30 * 60_000L)
        }
    }

    return if (enabled) weather else null
}

@Suppress("MissingPermission")
private suspend fun currentCoarseLocation(context: Context): Location? {
    if (!hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) &&
        !hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
    ) {
        return null
    }
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val providers = listOf(
        LocationManager.FUSED_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER,
    ).filter { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }

    for (provider in providers) {
        manager.getLastKnownLocation(provider)?.let { if (it.isRecent()) return it }
    }
    for (provider in providers) {
        val location = withTimeoutOrNull(6_000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { continuation ->
                    runCatching {
                        manager.getCurrentLocation(provider, null, context.mainExecutor) { fix ->
                            if (continuation.isActive) continuation.resume(fix)
                        }
                    }.onFailure {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            }
        }
        if (location != null) return location
    }
    return null
}

private fun Location.isRecent(): Boolean =
    System.currentTimeMillis() - time < 6 * 60 * 60 * 1000L

private suspend fun fetchWeather(latitude: Double, longitude: Double): WeatherNow? =
    withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${"%.3f".format(Locale.US, latitude)}" +
            "&longitude=${"%.3f".format(Locale.US, longitude)}" +
            "&current=temperature_2m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=1"
        val body = runCatching {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Accept", "application/json")
            try {
                if (connection.responseCode !in 200..299) {
                    android.util.Log.w("M3LWeather", "HTTP ${connection.responseCode}")
                    return@runCatching null
                }
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }.onFailure {
            android.util.Log.w("M3LWeather", "fetch failed", it)
        }.getOrNull() ?: return@withContext null

        runCatching {
            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val daily = root.getJSONObject("daily")
            val code = current.getInt("weather_code")
            WeatherNow(
                tempC = current.getDouble("temperature_2m").roundToInt(),
                highC = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
                lowC = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
                kind = weatherKind(code),
                label = weatherLabel(code),
            )
        }.getOrNull()
    }

private fun weatherKind(code: Int): WeatherKind = when (code) {
    0 -> WeatherKind.Sun
    1, 2 -> WeatherKind.PartlyCloudy
    3 -> WeatherKind.Cloudy
    45, 48 -> WeatherKind.Fog
    51, 53, 55, 56, 57 -> WeatherKind.Rain
    61, 63, 65, 66, 67, 80, 81, 82 -> WeatherKind.Rain
    71, 73, 75, 77, 85, 86 -> WeatherKind.Snow
    95, 96, 99 -> WeatherKind.Storm
    else -> WeatherKind.Cloudy
}

private fun weatherLabel(code: Int): String = when (code) {
    0 -> "Clear"
    1 -> "Mostly clear"
    2 -> "Partly cloudy"
    3 -> "Cloudy"
    45, 48 -> "Foggy"
    51, 53, 55, 56, 57 -> "Drizzle"
    61, 63, 65, 66, 67 -> "Rain"
    71, 73, 75, 77 -> "Snow"
    80, 81, 82 -> "Showers"
    85, 86 -> "Snow showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Cloudy"
}

private fun readWeatherCache(
    prefs: android.content.SharedPreferences,
): WeatherNow? {
    val raw = prefs.getString(KEY_WEATHER_CACHE, null) ?: return null
    return runCatching {
        val json = JSONObject(raw)
        WeatherNow(
            tempC = json.getInt("temp"),
            highC = json.getInt("high"),
            lowC = json.getInt("low"),
            kind = WeatherKind.valueOf(json.getString("kind")),
            label = json.getString("label"),
        )
    }.getOrNull()
}

private fun writeWeatherCache(
    prefs: android.content.SharedPreferences,
    weather: WeatherNow,
) {
    val json = JSONObject()
        .put("temp", weather.tempC)
        .put("high", weather.highC)
        .put("low", weather.lowC)
        .put("kind", weather.kind.name)
        .put("label", weather.label)
    prefs.edit().putString(KEY_WEATHER_CACHE, json.toString()).apply()
}

// ---------------------------------------------------------------------------
// At a Glance agenda: next calendar event, or the next alarm as a fallback
// ---------------------------------------------------------------------------

@Composable
internal fun rememberAgenda(
    context: Context,
    enabled: Boolean,
    calendarGranted: Boolean,
): AgendaEntry? {
    var entry by remember { mutableStateOf<AgendaEntry?>(null) }

    LaunchedEffect(enabled, calendarGranted) {
        if (!enabled) {
            entry = null
            return@LaunchedEffect
        }
        while (true) {
            entry = nextAgendaEntry(context, calendarGranted)
            delay(60_000L)
        }
    }

    return if (enabled) entry else null
}

private fun nextAgendaEntry(context: Context, calendarGranted: Boolean): AgendaEntry? {
    val now = System.currentTimeMillis()
    val event = if (calendarGranted) nextCalendarEvent(context, now) else null
    val alarm = nextAlarm(context)
    return when {
        event != null && alarm != null ->
            if (event.second <= alarm.triggerAt) event.first else alarm.entry
        event != null -> event.first
        else -> alarm?.entry
    }
}

private fun nextCalendarEvent(context: Context, now: Long): Pair<AgendaEntry, Long>? =
    runCatching {
        val end = now + 7 * 24 * 60 * 60 * 1000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(now.toString())
            .appendPath(end.toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY,
        )
        context.contentResolver.query(
            uri,
            projection,
            "${CalendarContract.Instances.BEGIN} >= ?",
            arrayOf(now.toString()),
            "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val title = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: "Event"
            val begin = cursor.getLong(1)
            val allDay = cursor.getInt(2) == 1
            AgendaEntry(
                title = title,
                time = formatEventTime(begin, allDay),
                isAlarm = false,
            ) to begin
        }
    }.getOrNull()

private fun formatEventTime(beginMillis: Long, allDay: Boolean): String {
    val locale = Locale.getDefault()
    val zone = ZoneId.systemDefault()
    val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(beginMillis), zone)
    if (allDay) return "All day"
    return if (dateTime.toLocalDate() == LocalDate.now(zone)) {
        DateTimeFormatter.ofPattern("HH:mm", locale).format(dateTime)
    } else {
        DateTimeFormatter.ofPattern("EEE HH:mm", locale).format(dateTime)
    }
}

private data class AlarmEntry(val entry: AgendaEntry, val triggerAt: Long)

private fun nextAlarm(context: Context): AlarmEntry? {
    val manager = context.getSystemService(AlarmManager::class.java) ?: return null
    val clock = runCatching { manager.nextAlarmClock }.getOrNull() ?: return null
    val time = LocalDateTime.ofInstant(
        Instant.ofEpochMilli(clock.triggerTime),
        ZoneId.systemDefault(),
    )
    val label = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()).format(time)
    return AlarmEntry(
        entry = AgendaEntry(
            title = "Alarm",
            time = label,
            isAlarm = true,
        ),
        triggerAt = clock.triggerTime,
    )
}

// ---------------------------------------------------------------------------
// Battery
// ---------------------------------------------------------------------------

internal data class BatteryInfo(val percent: Int, val charging: Boolean)

@Composable
internal fun rememberBattery(context: Context): BatteryInfo {
    var info by remember { mutableStateOf(BatteryInfo(0, false)) }
    LaunchedEffect(Unit) {
        while (true) {
            info = readBatteryInfo(context)
            delay(60_000L)
        }
    }
    return info
}

private fun readBatteryInfo(context: Context): BatteryInfo {
    val manager = context.getSystemService(android.os.BatteryManager::class.java)
        ?: return BatteryInfo(0, false)
    val percent = manager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
    return BatteryInfo(
        percent = percent.coerceIn(0, 100),
        charging = manager.isCharging,
    )
}
