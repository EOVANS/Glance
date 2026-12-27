package dev.standplay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.time.LocalDateTime
import kotlin.math.roundToInt

private data class Palette(val ground: Color, val ink: Color)

private val palettes = mapOf(
    Page.Stocks to Palette(Color(0xFF091717), Color(0xFFFF8175)),
    Page.Water to Palette(Color(0xFFB6DAFF), Color(0xFF114CA4)),
    Page.Phone to Palette(Sage, Color(0xFF183F25)),
    Page.Devices to Palette(Color(0xFF1D1928), Color(0xFFD0BDFD)),
    Page.Recorder to Palette(Color(0xFF21151E), Color(0xFFFF776B))
)

internal fun pageTitle(page: Page): String = when (page) {
    Page.Weather -> tr("天气", "Weather", "天気")
    Page.Stocks -> tr("股市", "Stocks", "株価")
    Page.Water -> tr("今日饮水", "Hydration", "今日の水分")
    Page.Phone -> tr("本机电量", "Battery", "本体バッテリー")
    Page.Devices -> tr("设备电量", "Device Battery", "デバイスのバッテリー")
    Page.Recorder -> tr("录音机", "Recorder", "レコーダー")
    else -> ""
}

internal enum class BatteryStatus { Charging, Full, NotCharging, Discharging, Unknown }

internal data class BatteryInfo(val percent: Int = -1, val status: BatteryStatus = BatteryStatus.Unknown, val plugged: Boolean = false) {
    val statusText: String get() = when (status) {
        BatteryStatus.Charging -> tr("正在充电", "Charging", "充電中")
        BatteryStatus.Full -> tr("充电完成", "Fully charged", "充電完了")
        BatteryStatus.NotCharging, BatteryStatus.Discharging -> tr("未在充电", "Not charging", "充電していません")
        BatteryStatus.Unknown -> tr("电量未知", "Battery unknown", "バッテリー不明")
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
    val (ground, ink) = palettes.getValue(page)
    BoxWithConstraints(Modifier.fillMaxSize().background(ground)) {
        val wide = maxWidth > maxHeight
        val s = if (wide) minOf(maxHeight, maxWidth * .55f) else minOf(maxWidth, maxHeight * .62f)
        Column(Modifier.fillMaxSize().padding(horizontal = maxWidth * .055f, vertical = maxHeight * .06f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Label(pageTitle(page), s * .082f, ink)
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

// 与其他小组件保持同一套语言：环形进度 + 主题字体百分比 + 状态说明
@Composable
internal fun BatteryCard(info: BatteryInfo, modifier: Modifier = Modifier) {
    val style = LocalStyle.current
    val (_, fg, accent) = style.colors
    val shown = info.percent in 0..100
    val percent by animateIntAsState(if (shown) info.percent else 0,
        tween(650, easing = FastOutSlowInEasing), label = "电量进度")
    val value = if (shown) "${info.percent}%" else "--%"
    val status = info.statusText
    val icon = when (info.status) {
        BatteryStatus.Charging -> Icons.Rounded.Bolt
        BatteryStatus.Full -> Icons.Rounded.BatteryFull
        else -> Icons.Rounded.Battery5Bar
    }
    SecondaryTheme(dark = style.colors.bg.luminance() < .5f, accent = accent) {
        BoxWithConstraints(modifier.semantics {
            contentDescription = tr("电量 $value，$status", "Battery $value, $status", "バッテリー $value、$status")
        }, contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(side * .045f)) {
                Gauge(percent, icon, accent, side * .5f)
                Label(value, side * .185f, fg)
                Label(status, side * .085f, fg.copy(.72f))
            }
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
