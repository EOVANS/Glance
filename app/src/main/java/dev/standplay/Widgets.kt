package dev.standplay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.BatteryManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.time.LocalDateTime
import kotlin.math.roundToInt

private data class Palette(val title: String, val ground: Color, val ink: Color)

private val palettes = mapOf(
    Page.Stocks to Palette("股市", Color(0xFF091717), Color(0xFFFF8175)),
    Page.Water to Palette("今日饮水", Color(0xFFB6DAFF), Color(0xFF114CA4)),
    Page.Phone to Palette("本机电量", Sage, Color(0xFF183F25)),
    Page.Devices to Palette("设备电量", Color(0xFF1D1928), Color(0xFFD0BDFD)),
    Page.Recorder to Palette("录音机", Color(0xFF21151E), Color(0xFFFF776B))
)

internal enum class BatteryStatus { Charging, Full, NotCharging, Discharging, Unknown }

internal data class BatteryInfo(val percent: Int = -1, val status: BatteryStatus = BatteryStatus.Unknown, val plugged: Boolean = false) {
    val statusText: String get() = when (status) {
        BatteryStatus.Charging -> "正在充电"
        BatteryStatus.Full -> "充电完成"
        BatteryStatus.NotCharging, BatteryStatus.Discharging -> "未在充电"
        BatteryStatus.Unknown -> "电量未知"
    }
}

internal fun batteryInfo(level: Int, scale: Int, status: Int, plugged: Int): BatteryInfo {
    val percent = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt().coerceIn(0, 100) else -1
    val state = when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> BatteryStatus.Charging
        BatteryManager.BATTERY_STATUS_FULL -> BatteryStatus.Full
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> BatteryStatus.NotCharging
        BatteryManager.BATTERY_STATUS_DISCHARGING -> if (plugged != 0) BatteryStatus.NotCharging else BatteryStatus.Discharging
        else -> BatteryStatus.Unknown
    }
    return BatteryInfo(percent, state, plugged != 0)
}

private fun batteryFrom(intent: Intent?): BatteryInfo? {
    if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return null
    return batteryInfo(
        intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
        intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
        intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN),
        intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
    )
}

@Composable
internal fun rememberBattery(resumed: Boolean): BatteryInfo {
    val context = LocalContext.current
    var info by remember {
        mutableStateOf(batteryFrom(ContextCompat.registerReceiver(context, null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)) ?: BatteryInfo())
    }
    DisposableEffect(resumed, context) {
        if (!resumed) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) { batteryFrom(intent)?.let { info = it } }
        }
        val sticky = ContextCompat.registerReceiver(context, receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        batteryFrom(sticky)?.let { info = it }
        onDispose { context.unregisterReceiver(receiver) }
    }
    return info
}

@Composable
internal fun Split(wide: Boolean, modifier: Modifier, first: @Composable () -> Unit, second: @Composable () -> Unit) {
    if (wide) Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { first() }
        Box(Modifier.weight(1.16f), contentAlignment = Alignment.Center) { second() }
    } else Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { first() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { second() }
    }
}


@Composable
internal fun Widget(page: Page, now: LocalDateTime, active: Boolean = false) {
    if (page == Page.Weather) {
        WeatherScreen(now)
        return
    }
    val (title, ground, ink) = palettes.getValue(page)
    BoxWithConstraints(Modifier.fillMaxSize().background(ground)) {
        val wide = maxWidth > maxHeight
        val s = if (wide) minOf(maxHeight, maxWidth * .55f) else minOf(maxWidth, maxHeight * .62f)
        Column(Modifier.fillMaxSize().padding(horizontal = maxWidth * .055f, vertical = maxHeight * .06f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Label(title, s * .082f, ink)
                Label(now.time(), s * .082f, ink)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (page) {
                    Page.Stocks -> Stocks(wide, s, active)
                    Page.Water -> Water(wide, s, ink, now.toLocalDate())
                    Page.Devices -> Devices(wide, s, ink, active)
                    Page.Recorder -> Recorder(wide, s, ink, active)
                    Page.Phone -> BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val side = minOf(maxWidth, maxHeight)
                        BatteryCard(LocalBattery.current, Modifier.size(side * .96f))
                    }
                    else -> Unit
                }
            }
        }
    }
}

private val BatteryGreen = Color(0xFF3ADA66)
private val BatteryGreenLight = Color(0xFF6CFB92)

@Composable
internal fun BatteryCard(info: BatteryInfo, modifier: Modifier = Modifier) {
    val shown = info.percent in 0..100
    val fraction by animateFloatAsState(if (shown) info.percent / 100f else 0f,
        tween(650, easing = FastOutSlowInEasing), label = "电量进度")
    val value = if (shown) "${info.percent}%" else "--%"
    val status = info.statusText
    val statusPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif", Typeface.BOLD) } }
    val valuePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-black", Typeface.NORMAL) } }
    BoxWithConstraints(modifier.semantics { contentDescription = "电量 $value，$status" }) {
        val side = minOf(maxWidth, maxHeight)
        val shape = RoundedCornerShape(side * .101f)
        Canvas(Modifier.fillMaxSize().shadow(side * .03f, shape).clip(shape)) {
            val w = size.width
            val h = size.height
            val s = minOf(w, h)
            drawRect(Brush.linearGradient(listOf(Color(0xFF1B1B1A), Color(0xFF171817)), start = Offset(0f, 0f), end = Offset(0f, h)))
            drawRect(Brush.radialGradient(listOf(Color(0x243ADA66), Color.Transparent), center = Offset(w * .02f, h * .56f), radius = s * .64f))
            drawRect(Brush.radialGradient(listOf(Color(0x1498E0A6), Color.Transparent), center = Offset(w * .55f, h * 1.02f), radius = s * .6f))
            val trackW = w * .7956f
            val trackH = h * .1846f
            val trackX = (w - trackW) / 2
            val trackY = h * .899f - trackH
            val trackR = trackH / 2
            val pad = s * .0418f
            val fillH = h * .1055f
            val fillY = trackY + (trackH - fillH) / 2
            val innerW = trackW - pad * 2
            val fillX = trackX + pad
            val fillW = innerW * fraction.coerceIn(0f, 1f)
            if (fillW > 0f) drawRect(Brush.radialGradient(listOf(Color(0x383ADA66), Color.Transparent),
                center = Offset(fillX + fillW * .5f, trackY + trackH * .5f), radius = trackW * .58f))
            drawRoundRect(Color(0xFF343A32), Offset(trackX, trackY), Size(trackW, trackH), CornerRadius(trackR))
            drawRoundRect(Color(0xFF5A5D57), Offset(trackX, trackY), Size(trackW, trackH), CornerRadius(trackR),
                style = Stroke(width = maxOf(1.5.dp.toPx(), s * .0044f)))
            if (fillW > 0f) drawRoundRect(
                Brush.horizontalGradient(listOf(BatteryGreen, BatteryGreenLight), startX = fillX, endX = fillX + innerW),
                Offset(fillX, fillY), Size(fillW, fillH), CornerRadius(minOf(fillH / 2, fillW / 2)))
            statusPaint.textSize = w * .088f
            statusPaint.color = 0xFFE8E8E8.toInt()
            val sb = Rect()
            statusPaint.getTextBounds(status, 0, status.length, sb)
            drawIntoCanvas { it.nativeCanvas.drawText(status, w * .105f - sb.left, h * .121f - sb.top, statusPaint) }
            valuePaint.textSize = w * .235f
            valuePaint.color = 0xFF3ADA66.toInt()
            val vb = Rect()
            valuePaint.getTextBounds(value, 0, value.length, vb)
            drawIntoCanvas { it.nativeCanvas.drawText(value, w * .103f - vb.left, h * .286f - vb.top, valuePaint) }
        }
    }
}

@Composable
internal fun Gauge(percent: Int, icon: ImageVector, ink: Color, diameter: Dp) {
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(diameter * .06f)) {
            val stroke = Stroke(size.width * .1f, cap = StrokeCap.Round)
            drawCircle(ink.copy(.16f), style = stroke)
            drawArc(ink, -90f, 3.6f * percent, false, style = stroke)
        }
        SubIcon(icon, null, Modifier.size(diameter * .43f), tint = ink)
    }
}
