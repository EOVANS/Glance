package dev.standplay

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

internal enum class Sky {
    Clear, Rain, Snow, Fog, Cloud, Unknown;
    val title: String get() = when (this) {
        Clear -> tr("晴", "Clear", "晴れ")
        Rain -> tr("雨", "Rain", "雨")
        Snow -> tr("雪", "Snow", "雪")
        Fog -> tr("大雾", "Fog", "霧")
        Cloud -> tr("多云", "Cloudy", "くもり")
        Unknown -> tr("天气未知", "Unknown", "天気不明")
    }
}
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
