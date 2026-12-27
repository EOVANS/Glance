package dev.standplay

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.resume
import kotlin.math.roundToInt

internal fun Context.canLocate() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

internal enum class CacheAge { Fresh, Stale, Expired }

internal fun cacheAge(ageNanos: Long): CacheAge = when {
    ageNanos < 0 || ageNanos > 6 * 60 * 60 * 1_000_000_000L -> CacheAge.Expired
    ageNanos <= 10 * 60 * 1_000_000_000L -> CacheAge.Fresh
    else -> CacheAge.Stale
}

@SuppressLint("MissingPermission")
private suspend fun Context.position(): Location? {
    if (!canLocate()) return null
    val manager = getSystemService(LocationManager::class.java)
    val providers = manager.getProviders(true)
    val now = SystemClock.elapsedRealtimeNanos()
    val cached = providers.mapNotNull {
        try { manager.getLastKnownLocation(it) } catch (_: SecurityException) { null }
    }.filter { cacheAge(now - it.elapsedRealtimeNanos) != CacheAge.Expired }
        .maxByOrNull { it.elapsedRealtimeNanos }
    if (cached != null && cacheAge(now - cached.elapsedRealtimeNanos) == CacheAge.Fresh) return cached
    val sources = buildList {
        if (Build.VERSION.SDK_INT >= 31 && manager.hasProvider(LocationManager.FUSED_PROVIDER)) add(LocationManager.FUSED_PROVIDER)
        if (LocationManager.NETWORK_PROVIDER in providers) add(LocationManager.NETWORK_PROVIDER)
    }
    if (sources.isEmpty()) return cached
    val fix = withTimeoutOrNull(if (cached != null) 3000L else 8000L) {
        suspendCancellableCoroutine<Location?> { cont ->
            val cancel = CancellationSignal()
            cont.invokeOnCancellation { cancel.cancel() }
            var pending = sources.size
            var settled = false
            fun settle(location: Location?) {
                if (settled) return
                if (location != null) {
                    settled = true
                    cancel.cancel()
                    if (cont.isActive) cont.resume(location)
                } else if (--pending == 0) {
                    settled = true
                    if (cont.isActive) cont.resume(null)
                }
            }
            for (source in sources) try {
                LocationManagerCompat.getCurrentLocation(manager, source, cancel,
                    ContextCompat.getMainExecutor(this@position)) { settle(it) }
            } catch (_: IllegalArgumentException) { settle(null) }
            catch (_: SecurityException) { settle(null) }
        }
    }
    return fix ?: cached
}

private suspend fun fetchForecast(fix: Location) = withContext(Dispatchers.IO) {
    val connection = URL(forecastUrl(fix.latitude, fix.longitude)).openConnection() as HttpsURLConnection
    val root = try {
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.instanceFollowRedirects = false
        check(connection.responseCode == 200)
        connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
    } finally { connection.disconnect() }
    val current = root.getJSONObject("current")
    val daily = root.getJSONObject("daily")
    val days = List(5) { index ->
        Day(LocalDate.parse(daily.getJSONArray("time").getString(index)),
            daily.getJSONArray("temperature_2m_max").getDouble(index).roundToInt(),
            daily.getJSONArray("temperature_2m_min").getDouble(index).roundToInt(),
            skyOf(daily.getJSONArray("weather_code").getInt(index)))
    }
    fun sun(field: String) = daily.getJSONArray(field).optString(0).substringAfter('T', "").take(5)
    Forecast(current.getDouble("temperature_2m").roundToInt(), skyOf(current.getInt("weather_code")),
        current.getInt("is_day") == 1, LocalDateTime.parse(current.getString("time")), days, sun("sunrise"), sun("sunset"))
}

internal enum class WeatherStatus(val message: String) {
    Permission("需要大致位置"), Locating("正在定位…"), Disabled("系统定位已关闭"),
    NoFix("暂时无法定位"), Updating("正在获取当地天气…"), Offline("无法连接天气源"), Ready("")
}
internal class Weather {
    var forecast by mutableStateOf<Forecast?>(null)
    var status by mutableStateOf(WeatherStatus.Permission)
    var lastFetch = 0L
    var requested by mutableIntStateOf(0)
    fun refresh() { lastFetch = 0; requested++ }
}
internal val LocalWeather = compositionLocalOf { Weather() }

@Composable
internal fun rememberWeather(resumed: Boolean): Weather {
    val context = LocalContext.current
    val weather = remember { Weather() }
    LaunchedEffect(resumed, weather.requested) {
        if (!resumed) return@LaunchedEffect
        if (!context.canLocate()) {
            weather.status = WeatherStatus.Permission
            weather.forecast = null
            weather.lastFetch = 0
            return@LaunchedEffect
        }
        while (isActive) {
            if (weather.lastFetch > 0) {
                val due = weather.lastFetch + 900_000 - SystemClock.elapsedRealtime()
                if (due > 0) delay(due)
            }
            try {
                if (!LocationManagerCompat.isLocationEnabled(context.getSystemService(LocationManager::class.java))) {
                    weather.status = WeatherStatus.Disabled
                } else {
                    weather.status = WeatherStatus.Locating
                    val fix = context.position()
                    if (fix == null) weather.status = WeatherStatus.NoFix
                    else {
                        weather.status = WeatherStatus.Updating
                        weather.forecast = fetchForecast(fix)
                        weather.status = WeatherStatus.Ready
                        weather.lastFetch = SystemClock.elapsedRealtime()
                    }
                }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: SecurityException) {
                weather.status = WeatherStatus.Permission
                weather.forecast = null
                return@LaunchedEffect
            } catch (_: Exception) { weather.status = WeatherStatus.Offline }
            if (weather.status != WeatherStatus.Ready) delay(60000)
        }
    }
    return weather
}
