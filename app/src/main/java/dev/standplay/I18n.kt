package dev.standplay

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

internal enum class AppLang { Zh, En, Ja }

// 应用内语言，由 MainActivity 根据系统或应用语言设置；默认中文（预览与单元测试）
internal var appLang by mutableStateOf(AppLang.Zh)

internal fun langOf(locale: Locale): AppLang = when (locale.language) {
    "zh" -> AppLang.Zh
    "ja" -> AppLang.Ja
    else -> AppLang.En
}

internal fun tr(zh: String, en: String, ja: String): String = when (appLang) {
    AppLang.Zh -> zh
    AppLang.En -> en
    AppLang.Ja -> ja
}

private fun weekdayOf(day: DayOfWeek): String = when (appLang) {
    AppLang.Zh -> "周${"一二三四五六日"[day.value - 1]}"
    AppLang.En -> day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    AppLang.Ja -> "月火水木金土日"[day.value - 1].toString()
}

internal fun LocalDateTime.weekday(): String = weekdayOf(dayOfWeek)
internal fun LocalDate.weekday(): String = weekdayOf(dayOfWeek)

internal fun monthShort(month: Int): String = when (appLang) {
    AppLang.Zh, AppLang.Ja -> "${month}月"
    AppLang.En -> Month.of(month).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
}

internal fun dateShort(month: Int, day: Int): String = when (appLang) {
    AppLang.Zh, AppLang.Ja -> "${month}月${day}日"
    AppLang.En -> "${monthShort(month)} $day"
}

internal fun yearMonth(year: Int, month: Int): String = when (appLang) {
    AppLang.Zh, AppLang.Ja -> "${year}年${month}月"
    AppLang.En -> "${monthShort(month)} $year"
}

// 月历首行：周日到周六
internal fun weekdayHeader(col: Int): String = when (appLang) {
    AppLang.Zh -> "日一二三四五六"[col].toString()
    AppLang.En -> listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")[col]
    AppLang.Ja -> "日月火水木金土"[col].toString()
}
