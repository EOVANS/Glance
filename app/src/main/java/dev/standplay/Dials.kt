package dev.standplay

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.*

internal fun calendarCells(today: LocalDate): List<LocalDate> {
    val first = today.withDayOfMonth(1)
    val start = first.minusDays(first.dayOfWeek.value.toLong() % 7)
    return List(42) { start.plusDays(it.toLong()) }
}

@Composable
internal fun Month(today: LocalDate, poster: Boolean = false) {
    val style = LocalStyle.current
    val (bg, fg, accent) = style.colors
    val cells = remember(today) { calendarCells(today) }
    val highlight = if (poster) fg else accent
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val d = minOf(maxWidth, maxHeight) / 7
        val fontSize = with(LocalDensity.current) { (d * .54f).toSp() }
        Column(Modifier.fillMaxSize()) {
            repeat(7) { row ->
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    repeat(7) { col ->
                        val date = if (row == 0) null else cells[(row - 1) * 7 + col]
                        val current = date == today
                        val ink = when {
                            current -> bg
                            date != null && date.month != today.month -> fg.copy(.24f)
                            else -> fg
                        }
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (current) Spacer(Modifier.size(d * .95f).background(highlight, CircleShape))
                            Text(date?.dayOfMonth?.toString() ?: weekdayHeader(col),
                                color = ink, fontSize = fontSize, lineHeight = fontSize,
                                fontFamily = style.font.textFamily())
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Poster(now: LocalDateTime) {
    val style = LocalStyle.current
    val (_, _, accent) = style.colors
    BoxWithConstraints(Modifier.fillMaxSize().padding(0.dp)) {
        val s = minOf(maxWidth, maxHeight)
        val landscape = maxWidth > maxHeight
        val inset = s * .085f
        Column(Modifier.align(Alignment.TopStart).padding(inset)) {
            if (style.date) Label(yearMonth(now.year, now.monthValue), s * .069f, accent)
            Label(style.clock(now), s * .071f, accent)
        }
        Box(Modifier.align(if (landscape) Alignment.CenterEnd else Alignment.BottomCenter)
            .fillMaxWidth(if (landscape) .645f else 1f)
            .fillMaxHeight(if (landscape) 1f else .7f).padding(inset)) {
            Digits(now.dayOfMonth.toString(), accent, Modifier.align(Alignment.Center)
                .fillMaxHeight(.9f).fillMaxWidth(if (now.dayOfMonth < 10) .48f else .9f))
            Month(now.toLocalDate(), true)
        }
    }
}

// Positions use the dial's sixty tick marks. Always sample all hands together,
// including the first frame after a static preview and the minute rollover.
internal data class DialHands(val hour: Float, val minute: Float, val second: Float)

internal fun dialHands(time: LocalDateTime): DialHands {
    val seconds = time.second + time.nano / 1_000_000_000f
    val minutes = time.minute + seconds / 60f
    return DialHands((time.hour % 12 + minutes / 60f) * 5f, minutes, seconds)
}

@Composable
internal fun Analog(now: LocalDateTime, full: Boolean) {
    val style = LocalStyle.current
    val (bg, fg, accent) = style.colors
    val resolved = style.font.resolve()
    val paint = remember(resolved, fg) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = resolved
            textAlign = Paint.Align.CENTER
            color = fg.toArgb()
        }
    }
    val smooth = style.seconds && !LocalStatic.current
    val frame = remember(smooth) { mutableStateOf(dialHands(now)) }
    LaunchedEffect(smooth) {
        while (smooth) {
            withFrameNanos { frame.value = dialHands(LocalDateTime.now()) }
        }
    }
    val clockLabel = if (full) style.clock(now) else ""
    val dateLabel = if (full && style.date) "${now.weekday()} ${now.dayOfMonth}" else ""
    Canvas(Modifier.fillMaxSize()) {
        val d = size.minDimension
        val radius = d * .454f
        val w = if (full) size.width * .444f else radius
        val h = if (full) size.height * .425f else radius
        fun vector(n: Float): Offset {
            val rad = n * PI / 30
            return Offset(sin(rad).toFloat(), -cos(rad).toFloat())
        }
        fun number(value: String, at: Offset, height: Float, stretch: Float = 1f) {
            paint.textSize = height
            paint.textScaleX = stretch
            drawIntoCanvas { it.nativeCanvas.drawText(value, at.x, at.y - (paint.ascent() + paint.descent()) * .5f, paint) }
        }
        for (i in 0..59) {
            val v = vector(i.toFloat())
            val edge = minOf(w / abs(v.x), h / abs(v.y))
            val major = i % 5 == 0
            val outer = if (full) edge else radius
            val len = when {
                !full -> d * .03f
                i % 15 == 0 -> outer * .16f
                major -> maxOf(d * .088f, (outer - radius) * .72f)
                else -> d * .056f
            }
            drawLine(if (major) fg else fg.copy(.34f), center + v * (outer - len),
                center + v * outer, if (major) d * .012f else d * .008f, StrokeCap.Round)
            if (major && (!full || i % 15 == 0)) {
                number((if (i == 0) 12 else i / 5).toString(), center + v * outer * if (full) .68f else .78f,
                    d * if (full) .18f else .092f, if (full) 1.17f else 1f)
            }
        }
        if (full) {
            val vertical = size.width < size.height
            fun info(f: Float) = if (vertical) Offset(center.x, center.y + f * h) else Offset(center.x + f * w, center.y)
            val sizeHint = minOf(d * .056f, w * .061f)
            number(clockLabel, info(-.415f), sizeHint)
            if (style.date) number(dateLabel, info(.415f), sizeHint)
        }
        val position = if (smooth) frame.value else dialHands(now)
        val hands = if (full && style.customInk == null && style.palette == 3) Color.White else fg
        fun hand(n: Float, length: Float, width: Float) {
            val v = vector(n)
            drawLine(hands, center, center + v * d * length, d * width * .46f, StrokeCap.Round)
            drawLine(hands, center + v * d * .068f, center + v * d * length, d * width, StrokeCap.Round)
        }
        hand(position.hour, .225f, .035f)
        hand(position.minute, if (full) .37f else .425f, .032f)
        drawCircle(hands, d * .025f)
        if (style.seconds) {
            val v = vector(position.second)
            val reach = if (full) minOf(w / abs(v.x), h / abs(v.y)) else radius
            drawLine(accent, center - v * d * .076f, center + v * reach, d * .006f, StrokeCap.Round)
            drawCircle(accent, d * .016f)
        }
        drawCircle(bg, d * .008f)
    }
}

internal val LocalStatic = compositionLocalOf { false }
