package dev.standplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.time.LocalDateTime
import java.time.format.TextStyle as DateText
import java.util.Locale
import kotlin.math.*

internal fun ordinal(day: Int): String {
    val suffix = when {
        day in 11..13 -> "th"
        day % 10 == 1 -> "st"
        day % 10 == 2 -> "nd"
        day % 10 == 3 -> "rd"
        else -> "th"
    }
    return "$day$suffix"
}

internal fun reelMinute(minute: Int, offset: Int) = twoDigits(Math.floorMod(minute + offset, 60))
private fun twoDigits(n: Int) = n.toString().padStart(2, '0')

private class ClockCopy(now: LocalDateTime, style: Style) {
    val english = style.englishDate || appLang == AppLang.En
    val weekday = if (english) now.dayOfWeek.getDisplayName(DateText.FULL, Locale.ENGLISH) else now.weekday()
    val month = now.month.getDisplayName(DateText.SHORT, Locale.ENGLISH)
    val short = if (english) "$month ${now.dayOfMonth}" else dateShort(now.monthValue, now.dayOfMonth)
    val full = if (english) now.month.getDisplayName(DateText.FULL, Locale.ENGLISH) + " " +
        ordinal(now.dayOfMonth) else short
    val period = when {
        !style.twelve -> ""
        now.hour < 12 -> "am"
        else -> "pm"
    }
    val clock = style.clock(now)
    val padded = style.clock(now, true)
    val hour = padded.substringBefore(':')
    val minute = twoDigits(now.minute)
    val second = twoDigits(now.second)
    val time = clock + period
    val sentence = if (english) "$weekday, $full at $time" else "$full $weekday  $time"
    val greeting = if (english) {
        val part = when (now.hour) {
            in 5..11 -> "in the morning."
            in 12..17 -> "in the afternoon."
            in 18..21 -> "in the evening."
            else -> "at night."
        }
        listOf("It’s $weekday,", "$month. ${ordinal(now.dayOfMonth)} at $time", part)
    } else listOf("$short  $weekday", time)
}

@Composable
private fun Caption(
    text: String, size: Dp, color: Color, modifier: Modifier = Modifier, bold: Boolean = false,
    shaded: Boolean = false
) {
    val px = LocalDensity.current
    val maxSize = with(px) { size.toSp() }
    val minSize = with(px) { (size * .48f).toSp() }
    val shadow = if (shaded) Shadow(Color.Black.copy(.42f), Offset.Zero, with(px) { size.toPx() * .3f }) else null
    BasicText(text, modifier, maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minSize, maxSize, with(px) { (size * .02f).toSp() }),
        style = TextStyle(color = color, fontFamily = LocalStyle.current.font.textFamily(),
            fontWeight = if (bold) FontWeight.Bold else null, shadow = shadow))
}

@Composable
internal fun MotionClock(now: LocalDateTime, style: Style) {
    val glass = when (style.face) {
        Face.Aurora, Face.Lava, Face.Halftone, Face.Prism -> rememberGlassLayer()
        else -> null
    }
    val (_, ink, accent) = style.colors
    val copy = remember(now, style, appLang) { ClockCopy(now, style) }
    val temperature = LocalWeather.current.takeIf { it.status == WeatherStatus.Ready }?.forecast?.current
    val description = if (style.date) "${copy.full} ${copy.weekday} ${copy.time}" else copy.time
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().clearAndSetSemantics { contentDescription = description }) {
        MotionBackground(style, glass)
        val wide = maxWidth > maxHeight
        // Measurements are relative to the short edge of the reference recordings.
        val u = minOf(maxHeight, maxWidth / if (wide) 1.85f else 1f) / 326f
        val bottom = u * if (wide) 26 else 72
        when (style.face) {
            Face.Brush -> {
                Column(Modifier.align(Alignment.Center).padding(horizontal = u*24),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (wide && style.date) Caption(copy.sentence, u*32, ink,
                        Modifier.widthIn(max = this@BoxWithConstraints.maxWidth*.772f), shaded = true)
                    else {
                        if (style.date) Caption("${copy.weekday}  ${copy.full}", u*23, accent, shaded = true)
                        Caption(copy.time, u*46, ink, shaded = true)
                    }
                }
            }
            Face.Aurora -> {
                @Composable fun capsule(text: String, modifier: Modifier, color: Color) {
                    Box(modifier.glassPanel(glass, u*26, Color.White.copy(.095f))
                        .padding(horizontal = u*14, vertical = u*4), contentAlignment = Alignment.Center) {
                        Caption(text, u*28, color, shaded = true)
                    }
                }
                if (wide) {
                    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = u*24)
                        .padding(bottom = bottom), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        if (style.date) capsule(copy.full, Modifier.widthIn(max = this@BoxWithConstraints.maxWidth*.43f), accent)
                        else Spacer(Modifier)
                        capsule((copy.padded + " " + copy.period).trim(), Modifier.widthIn(max = this@BoxWithConstraints.maxWidth*.39f), ink)
                    }
                } else {
                    if (style.date) capsule(copy.full, Modifier.align(Alignment.TopCenter).padding(top = u*52), accent)
                    capsule(copy.time, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom), ink)
                }
            }
            Face.Ribbon -> {
                if (style.date) {
                    Row(Modifier.align(Alignment.TopEnd).padding(horizontal = u*30, vertical = u*28),
                        horizontalArrangement = Arrangement.spacedBy(if (wide) u*38 else u*18)) {
                        if (temperature != null) Caption("$temperature°", u*11, accent)
                        Caption(copy.short.uppercase(Locale.ROOT), u*11, accent)
                        Caption(copy.weekday.uppercase(Locale.ROOT), u*11, accent)
                    }
                }
                Row(Modifier.align(Alignment.BottomEnd).padding(end = u*33, bottom = bottom)) {
                    Caption(copy.padded, u*31, ink)
                    if (style.twelve) Caption(copy.period.uppercase(Locale.ROOT), u*11, accent, Modifier.padding(start = u*6, top = u*5))
                }
            }
            Face.Lava -> {
                val groups = if (style.seconds) listOf(copy.hour, copy.minute, copy.second) else listOf(copy.hour, copy.minute)
                @Composable fun tile(value: String) {
                    Box(Modifier.size(u*152,u*140).glassPanel(glass, u*28, accent.copy(.24f), .065f),
                        contentAlignment = Alignment.Center) {
                        if (style.font == Letter.Narrow) {
                            Row(horizontalArrangement = Arrangement.spacedBy(u*5)) {
                                for (digit in value) {
                                    Digits(digit.toString(), ink, Modifier.size(u * if (digit == '1') 47 else 59, u*116),
                                        fillBounds = true, weightBoost = .067f)
                                }
                            }
                        } else Digits(value, ink, Modifier.size(u*123,u*116), fillBounds = true)
                    }
                }
                if (wide) Row(Modifier.align(Alignment.Center), Arrangement.spacedBy(u*8)) {
                    groups.forEach { tile(it) }
                } else Column(Modifier.align(Alignment.Center), Arrangement.spacedBy(u*9)) {
                    groups.forEach { tile(it) }
                }
                if (style.date) Caption("${copy.weekday}  ${copy.short}", u*16, ink,
                    Modifier.align(Alignment.TopCenter).padding(top = u*24))
            }
            Face.Halftone -> {
                Box(Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter)
                    .padding(end = if (wide) u*20 else 0.dp, bottom = if (wide) 0.dp else bottom)
                    .size(if (wide) u*335 else u*286, u*286)
                    .glassPanel(glass, u*43, Color(0xFF252527).copy(.73f), .008f).padding(u*26)) {
                    if (style.date) {
                        if (temperature != null) Caption("$temperature°", u*14, accent)
                        Column(Modifier.align(Alignment.TopEnd), horizontalAlignment = Alignment.End) {
                            Caption(copy.weekday, u*14, accent)
                            Caption(copy.full, u*14, accent)
                        }
                    }
                    Digits(copy.clock, ink, Modifier.align(Alignment.BottomStart)
                        .size(u * (copy.clock.length * 35), u*50), fillBounds = true, weightBoost = .012f)
                }
            }
            Face.Reel -> MinuteReel(now, style, copy, u, wide)
            Face.Dusk -> {
                Column(Modifier.align(Alignment.CenterStart).padding(horizontal = u * if (wide) 80 else 31)) {
                    if (style.date) copy.greeting.forEachIndexed { i, text ->
                        Caption(text, u * if (wide) 27 else 24, if (i == 1) ink else accent, bold = true, shaded = true)
                    } else Caption(copy.time, u*46, ink, bold = true, shaded = true)
                }
            }
            Face.Prism -> {
                Box(Modifier.align(Alignment.Center).size(u*300, u*192)
                    .glassPanel(glass, u*95, Color(0xFF162345).copy(.14f), .07f)) {
                    PrismDial(now, style, u)
                }
                if (style.date) Caption("${copy.weekday}  ${copy.short}", u*15, accent,
                    Modifier.align(Alignment.TopCenter).padding(top = u*24), shaded = true)
            }
            else -> Unit
        }
    }
}

@Composable
private fun BoxScope.MinuteReel(now: LocalDateTime, style: Style, copy: ClockCopy, unit: Dp, wide: Boolean) {
    val u = unit * if (wide) .90f else .77f
    val (_, ink, accent) = style.colors
    val still = LocalStatic.current
    val slide = remember { Animatable(0f) }
    var previous by remember { mutableIntStateOf(now.minute) }
    LaunchedEffect(now.minute, still) {
        val advance = now.minute == (previous + 1) % 60
        previous = now.minute
        if (!still && advance) {
            slide.snapTo(1f)
            slide.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
        } else slide.snapTo(0f)
    }
    @Composable fun date() {
        Column {
            Caption(copy.weekday.uppercase(Locale.ROOT), u*12, accent)
            Caption(copy.short.uppercase(Locale.ROOT).replace(" ", " — "), u*12, accent)
        }
    }
    @Composable fun numbers(value: String, modifier: Modifier) {
        Digits(value, ink, modifier.size(u*153, u*90), fillBounds = true,
            weightBoost = if (style.font == Letter.Sans) .036f else 0f)
    }
    Row(Modifier.align(Alignment.Center).offset(y = if (wide) -unit*10 else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(u*26)) {
        numbers(copy.hour, Modifier)
        Box(Modifier.size(u*153,u*312).clipToBounds(), contentAlignment = Alignment.Center) {
            for (i in -2..1) {
                val offset = i + slide.value
                if (abs(offset) < 1.65f) {
                    numbers(reelMinute(now.minute, i), Modifier.offset(y = u*(100f*offset))
                        .alpha(1f - .72f * abs(offset).coerceAtMost(1f)))
                }
            }
        }
        if (wide && (style.date || style.seconds)) Column {
            if (style.date) date()
            if (style.seconds) Caption(copy.second, u*21, ink)
        }
    }
    if (!wide) Column(Modifier.align(Alignment.Center).offset(y = u*194)) {
        if (style.date) date()
        if (style.seconds) Caption(copy.second, u*21, ink)
    }
}

@Composable
private fun BoxScope.PrismDial(now: LocalDateTime, style: Style, u: Dp) {
    val (_, ink, accent) = style.colors
    for (number in listOf(12, 3, 6, 9)) {
        val dx = when (number) { 9 -> -122; 3 -> 122; else -> 0 }
        val dy = when (number) { 12 -> -67; 6 -> 67; else -> 0 }
        Digits(number.toString(), ink, Modifier.align(Alignment.Center).offset(u*dx, u*dy)
            .size(u * if (number == 12) 43 else 24, u*28), fillBounds = true)
    }
    Canvas(Modifier.fillMaxSize()) {
        val scale = size.width / 300
        fun unit(n: Float): Offset {
            val a = n * PI / 30
            return Offset(sin(a).toFloat(), -cos(a).toFloat())
        }
        for (i in 0 until 12) {
            if (i%3 == 0) continue
            val dir = unit(5f*i)
            val pos = center + Offset(dir.x * 109, dir.y * 78)*scale
            val dash = Offset(dir.x*.9f, dir.y)*scale
            drawLine(accent, pos - dash*8f, pos + dash*8f, 3.4f*scale, StrokeCap.Round)
        }
        val minute = now.minute + now.second / 60f
        val hour = (now.hour % 12) * 5 + minute / 12f
        drawLine(ink, center, center + unit(hour)*(40*scale), 8*scale, StrokeCap.Round)
        drawLine(ink, center, center + unit(minute)*(66*scale), 7*scale, StrokeCap.Round)
        if (style.seconds) drawLine(accent, center, center + unit(now.second.toFloat())*(76*scale), 1.8f*scale, StrokeCap.Round)
    }
}
