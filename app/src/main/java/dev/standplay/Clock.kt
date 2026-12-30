package dev.standplay

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

internal fun LocalDateTime.time() = format(DateTimeFormatter.ofPattern("H:mm"))

// Scale the actual glyph bounds, so font ascenders never push the clock off screen.
@Composable
internal fun Digits(value: String, color: Color, modifier: Modifier, glass: Boolean = false,
                    fillBounds: Boolean = false, weightBoost: Float = 0f) {
    val font = LocalStyle.current.font
    if (font == Letter.Segment && !glass && value.all { it in "0123456789:" }) {
        Segments(value, color, modifier)
        return
    }
    val resolved = font.resolve()
    Spacer(modifier.semantics { contentDescription = value }.drawWithCache {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = resolved
            textSize = 300f
            this.color = color.toArgb()
        }
        val glyphs = android.graphics.Path()
        paint.getTextPath(value, 0, value.length, 0f, 0f, glyphs)
        val bounds = RectF()
        glyphs.computeBounds(bounds, true)
        val matrix = android.graphics.Matrix()
        val inset = size.height * weightBoost * .5f
        matrix.setRectToRect(bounds, RectF(inset, inset, size.width - inset, size.height - inset),
            if (fillBounds) android.graphics.Matrix.ScaleToFit.FILL else android.graphics.Matrix.ScaleToFit.CENTER)
        glyphs.transform(matrix)
        if (weightBoost > 0f) {
            paint.style = Paint.Style.FILL_AND_STROKE
            paint.strokeWidth = inset * 2f
            paint.strokeJoin = Paint.Join.ROUND
        }
        val rim = Paint(paint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.dp.toPx()
            this.color = Color.White.copy(.82f).toArgb()
        }
        if (glass) {
            paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, size.height,
                intArrayOf(0xEFFFFFFF.toInt(), 0x60D3ECFF, 0xBDFFFFFF.toInt()),
                null, android.graphics.Shader.TileMode.CLAMP)
        }
        onDrawBehind {
            drawIntoCanvas {
                it.nativeCanvas.drawPath(glyphs, paint)
                if (glass) it.nativeCanvas.drawPath(glyphs, rim)
            }
        }
    })
}

// Shared labels and song titles use the chosen style only inside the face or its preview.
internal val LocalFaceText = staticCompositionLocalOf { false }

@Composable
internal fun Label(value: String, size: Dp, tint: Color, symbol: ImageVector? = null, iconTint: Color = tint) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (symbol != null) {
            Icon(symbol, null, Modifier.size(size * 1.13f), tint = iconTint)
            Spacer(Modifier.width(size * .24f))
        }
        val fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { size.toSp() }
        if (LocalFaceText.current) {
            Text(value, color = tint, fontFamily = LocalStyle.current.font.textFamily(), fontSize = fontSize, maxLines = 1)
        } else {
            UiText(value, color = tint, fontSize = fontSize, maxLines = 1)
        }
    }
}

@Composable
internal fun ClockFace(now: LocalDateTime, style: Style, openPlayer: () -> Unit = {}) {
    CompositionLocalProvider(LocalStyle provides style, LocalFaceText provides true) {
        val c = style.colors
        BoxWithConstraints(Modifier.fillMaxSize().background(c.bg)) {
            if (style.face.motion != null) {
                MotionClock(now, style)
            } else when (style.face) {
                Face.Video -> VideoClock(now, style)
                Face.Dial -> Analog(now, true)
                Face.Poster -> Poster(now)
                Face.Ocean, Face.Digital, Face.Night -> Digital(now)
                else -> {
                    val a = style.left ?: return@BoxWithConstraints
                    val b = style.right ?: return@BoxWithConstraints
                    val inset = minOf(maxWidth, maxHeight) * .07f
                    if (maxWidth > maxHeight) {
                        Row(Modifier.fillMaxSize().padding(inset), horizontalArrangement = Arrangement.spacedBy(inset)) {
                            Box(Modifier.weight(1f)) { PanelContent(a, now, openPlayer) }
                            Box(Modifier.weight(1f)) { PanelContent(b, now, openPlayer) }
                        }
                    } else {
                        Column(Modifier.fillMaxSize().padding(inset), verticalArrangement = Arrangement.spacedBy(inset)) {
                            Box(Modifier.weight(1f)) { PanelContent(a, now, openPlayer) }
                            Box(Modifier.weight(1f)) { PanelContent(b, now, openPlayer) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Digital(now: LocalDateTime) {
    val style = LocalStyle.current
    val (_, ink, accent) = style.colors
    val date = "${now.weekday()} ${now.dayOfMonth}"
    val charge = LocalCharge.current
    val forecast = LocalWeather.current.takeIf { it.status == WeatherStatus.Ready }?.forecast
    val power = if (charge in 0..100) "$charge%" else "—"
    val suffix = if (style.twelve) if (now.hour < 12) "AM" else "PM" else monthShort(now.monthValue)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            val scale = minOf(maxHeight, maxWidth * .48f)
            val detail = style.date || style.battery || style.twelve
            Row(Modifier.fillMaxSize().padding(horizontal = maxWidth * .065f, vertical = maxHeight * .115f),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Digits(style.clock(now), ink, Modifier.fillMaxWidth(if (detail) .71f else 1f).fillMaxHeight())
                if (detail) Column(Modifier.fillMaxHeight().width(this@BoxWithConstraints.maxWidth * .208f)) {
                    if (style.date) Label(date, scale * .092f, ink)
                    if (forecast != null && style.date) {
                        Label("${forecast.current}°", scale * .078f, accent, forecast.sky.icon(forecast.daylight))
                    }
                    if (style.twelve || (forecast == null && style.date)) Label(suffix, scale * .078f, accent)
                    Spacer(Modifier.weight(1f))
                    if (style.battery) Label(power, scale * .081f, accent, BatteryBolt)
                }
            }
        } else {
            val scale = minOf(maxWidth, maxHeight * .65f)
            Column(Modifier.fillMaxSize().padding(horizontal = maxWidth * .08f, vertical = maxHeight * .075f),
                verticalArrangement = Arrangement.spacedBy(maxHeight * .024f)) {
                if (style.date) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Label("${dateShort(now.monthValue, now.dayOfMonth)} ${now.weekday()}", scale * .062f, ink)
                    if (forecast != null) Label("${forecast.current}°", scale * .062f, accent, forecast.sky.icon(forecast.daylight))
                }
                style.clock(now, true).split(":").forEach {
                    Digits(it, ink, Modifier.weight(1f).fillMaxWidth())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (style.twelve) Label(suffix, scale * .059f, accent)
                    if (style.battery) Label(power, scale * .059f, accent, BatteryBolt)
                }
            }
        }
    }
}

@Composable
internal fun Album(now: LocalDateTime, style: AlbumStyle = AlbumStyle()) {
    val art = rememberCover(style.photo, maxEdge = 2048)
    val backdrop = rememberGlassLayer()
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.fillMaxSize().glassSource(backdrop)) {
            if (art != null) Image(art.asImageBitmap(), tr("相册背景", "Album background", "アルバム背景"),
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Image(painterResource(R.drawable.glacier), tr("冰川", "Glacier", "氷河"), Modifier.fillMaxSize(),
                alignment = BiasAlignment(-.5f, 0f), contentScale = ContentScale.Crop)
            style.live?.let { MovieBackground(it, style.playLive, poster = false) }
        }
        val short = minOf(maxHeight, maxWidth)
        val ink = Color(style.color)
        val alignment = when (style.position) {
            AlbumPosition.BottomEnd -> Alignment.BottomEnd
            AlbumPosition.BottomStart -> Alignment.BottomStart
            AlbumPosition.TopEnd -> Alignment.TopEnd
            AlbumPosition.TopStart -> Alignment.TopStart
            AlbumPosition.Center -> Alignment.Center
        }
        CompositionLocalProvider(LocalStyle provides LocalStyle.current.copy(font = style.font)) {
            GlassTime(now.format(DateTimeFormatter.ofPattern("HH:mm")), ink, backdrop,
                Modifier.align(alignment).padding(short * .1f)
                    .size(short * .67f, short * .3f))
        }
    }
}

@Composable
private fun Segments(value: String, ink: Color, modifier: Modifier) {
    Canvas(modifier.semantics { contentDescription = value }) {
        val width = size.width / (value.length - value.count { it == ':' } * .55f)
        val h = size.height
        val stroke = minOf(width * .19f, h * .13f)
        val bits = intArrayOf(63, 6, 91, 79, 102, 109, 125, 7, 127, 111)
        var x = 0f
        for (digit in value) {
            if (digit == ':') {
                for (y in listOf(.3f,.7f)) drawCircle(ink, stroke * .54f, Offset(x + width * .225f, h * y))
                x += width * .45f
                continue
            }
            val l = x + width * .16f
            val r = x + width * .84f
            val t = stroke / 2
            val b = h - t
            val m = h / 2
            val corners = listOf(Offset(l,t), Offset(r,t), Offset(r,m), Offset(r,b), Offset(l,b), Offset(l,m))
            for (i in 0..6) if (bits[digit.digitToInt()] and (1 shl i) != 0) {
                drawLine(ink, if (i == 6) corners[5] else corners[i],
                    if (i == 6) corners[2] else corners[(i+1)%6], stroke, StrokeCap.Round)
            }
            x += width
        }
    }
}
