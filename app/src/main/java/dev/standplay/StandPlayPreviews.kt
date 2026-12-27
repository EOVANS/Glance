package dev.standplay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime

private val morning = LocalDateTime.of(2026, 12, 25, 8, 56)

@Preview(name = "01 · 横屏首页", widthDp = 844, heightDp = 390)
@Preview(name = "02 · 竖屏首页", widthDp = 390, heightDp = 844)
@Preview(name = "03 · 平板", widthDp = 1200, heightDp = 800)
@Composable private fun DayPreview() = ClockFace(morning, Style(Face.Digital))

@Preview(name = "04 · 夜间", widthDp = 390, heightDp = 844)
@Composable private fun NightPreview() = ClockFace(morning.withHour(23).withMinute(16), Style(Face.Night))

@Preview(name = "05 · 相册", widthDp = 844, heightDp = 390)
@Composable private fun AlbumPreview() = Album(morning)

@Preview(name = "06 · 播放控制", widthDp = 844, heightDp = 390)
@Composable private fun AudioPreview() = Player(morning)

@Preview(name = "07 · 设置", widthDp = 390, heightDp = 844)
@Composable private fun SettingsPreview() {
    MaterialTheme(colorScheme = darkColorScheme(primary = Sage)) {
        Options(Preferences(androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("preview", 0)), {}, {})
    }
}

@Preview(name = "08 · 小组件", widthDp = 880, heightDp = 624)
@Composable private fun WidgetPreviews() {
    Column(Modifier.fillMaxSize().background(Color.Black).padding(6.dp), Arrangement.spacedBy(6.dp)) {
        widgets.chunked(2).forEach { pair ->
            Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                pair.forEach { page ->
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))) { Widget(page, morning) }
                }
            }
        }
    }
}

@Preview(name = "Music", widthDp = 844, heightDp = 390)
@Composable private fun MusicPreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalStatic provides true) {
        ClockFace(morning, Style(Face.Music))
    }
}

@Preview(name = "Profile", widthDp = 844, heightDp = 390)
@Composable private fun ProfilePreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalStatic provides true) {
        ClockFace(morning, Style(Face.Profile))
    }
}

@Preview(name = "Agenda", widthDp = 844, heightDp = 390)
@Composable private fun AgendaPreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalStatic provides true) {
        ClockFace(morning, Style(Face.Agenda))
    }
}

@Preview(name = "Poster", widthDp = 844, heightDp = 390)
@Composable private fun PosterPreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalStatic provides true) {
        ClockFace(morning, Style(Face.Poster))
    }
}

@Preview(name = "Dial", widthDp = 844, heightDp = 390)
@Composable private fun DialPreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalStatic provides true) {
        ClockFace(morning, Style(Face.Dial))
    }
}

@Preview(name = "Transit", widthDp = 844, heightDp = 390)
@Composable private fun TransitPreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalStatic provides true) {
        ClockFace(morning, Style(Face.Transit))
    }
}

@Preview(name = "Calendar", widthDp = 844, heightDp = 390)
@Composable private fun CalendarPreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalStatic provides true) {
        ClockFace(morning, Style(Face.Calendar))
    }
}
