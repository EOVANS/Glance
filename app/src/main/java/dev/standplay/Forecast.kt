package dev.standplay

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

internal enum class Sky(val title: String) { Clear("晴"), Rain("雨"), Snow("雪"), Fog("大雾"), Cloud("多云"), Unknown("天气未知") }
internal fun skyOf(code: Int) = when (code) {
    0, 1 -> Sky.Clear
    2, 3 -> Sky.Cloud
    45, 48 -> Sky.Fog
    in 51..67, in 80..82, in 95..99 -> Sky.Rain
    in 71..77, 85, 86 -> Sky.Snow
    else -> Sky.Unknown
}
internal data class Day(val date: LocalDate, val max: Int, val min: Int, val sky: Sky)
internal data class Forecast(val current: Int, val sky: Sky, val daylight: Boolean,
                             val updated: LocalDateTime, val days: List<Day>, val sunrise: String, val sunset: String)

internal fun forecastUrl(lat: Double, lon: Double): String {
    require(lat in -90.0..90.0 && lon in -180.0..180.0)
    val params = String.format(Locale.US, "latitude=%.2f&longitude=%.2f", lat, lon)
    return "https://api.open-meteo.com/v1/forecast?$params" +
        "&current=temperature_2m,weather_code,is_day" +
        "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset&timezone=auto&forecast_days=5"
}
