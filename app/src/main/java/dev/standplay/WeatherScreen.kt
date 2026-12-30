package dev.standplay

import android.Manifest
import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

private data class Atmosphere(val sky: Sky, val daylight: Boolean)
private fun Atmosphere.gradient() = when (sky) {
    Sky.Rain -> if (daylight) 0xFF547994 to 0xFF102E47 else 0xFF171F40 to 0xFF040913
    Sky.Snow -> if (daylight) 0xFF7CA4BA to 0xFF385779 else 0xFF363865 to 0xFF100F2D
    Sky.Fog -> if (daylight) 0xFF908979 to 0xFF474E55 else 0xFF264042 to 0xFF091821
    Sky.Clear -> if (daylight) 0xFF106DC1 to 0xFF56A9DA else 0xFF070A28 to 0xFF303465
    else -> if (daylight) 0xFF3F749C to 0xFF224360 else 0xFF172640 to 0xFF080F20
}

internal fun Sky.icon(day: Boolean = true) = when (this) {
    Sky.Rain -> Icons.Rounded.WaterDrop
    Sky.Snow -> Icons.Rounded.AcUnit
    Sky.Fog -> Icons.Rounded.Dehaze
    Sky.Clear -> if (day) Icons.Rounded.WbSunny else Icons.Rounded.DarkMode
    else -> Icons.Rounded.Cloud
}

@Composable
private fun SkyBackdrop(scene: Atmosphere) {
    val (top, bottom) = scene.gradient()
    val day = scene.daylight
    val still = LocalStatic.current || LocalInspectionMode.current
    val random = remember {
        val r = Random(328)
        FloatArray(480) { r.nextFloat() }
    }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(still, scene) {
        if (!still) {
            val start = withFrameMillis { it }
            while (true) {
                withFrameMillis { time = (it - start) / 1000f }
                delay(if (scene.sky == Sky.Rain || scene.sky == Sky.Snow) 25L else 60L)
            }
        }
    }
    Canvas(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(top), Color(bottom))))) {
        val t = time
        val d = size.minDimension
        val w = size.width
        val h = size.height
        val lamp = Offset(w * .69f, h * .19f)
        fun glow(at: Offset, radius: Float, ink: Color) {
            drawCircle(Brush.radialGradient(listOf(ink, ink.copy(alpha = 0f)), at, radius), radius, at)
        }
        if (!day) {
            repeat(90) { i ->
                drawCircle(Color.White.copy(.45f + .27f * sin(i + t * .95f)), d * (.0008f + random[i] * .002f),
                    Offset(random[i+90] * w, random[i+190] * h * .66f))
            }
        }
        if (scene.sky == Sky.Clear || scene.sky == Sky.Fog || !day) {
            val tint = if (day) Color(0xFFFFE299) else Color(0xFFD3ECFF)
            glow(lamp, d * (.43f + .024f * sin(t * .7f)), tint.copy(if (day) .72f else .3f))
            drawCircle(tint, d * if (day) .077f else .056f, lamp)
            if (!day) drawCircle(lerp(Color(top), Color(bottom), .19f), d * .05f, lamp + Offset(.024f*d,-.017f*d))
        }
        if (scene.sky == Sky.Fog) {
            repeat(9) { i ->
                val at = Offset(w * (.5f + .46f * sin(t * .11f + i * 5f)), h * (i * .104f + .03f))
                scale(1f, .22f, at) {
                    glow(at, w * .86f, (if (day) Color(0xFFF6EFDB) else Color(0xFFA1BCC3)).copy(.31f))
                }
            }
        } else if (scene.sky != Sky.Clear) {
            repeat(24) { i ->
                val x = ((random[i] + t * .008f) % 1f) * (w + d * 1.4f) - d * .7f
                val y = random[i+35] * h * .36f
                val tone = if (scene.sky == Sky.Rain || !day) Color(0xFF101828) else Color.White
                glow(Offset(x,y), d * (.3f + .39f * random[i+80]), tone.copy(.22f))
            }
        } else if (day) {
            glow(Offset(w * .22f,h * 1.18f), h * .94f, Color(0xFFF3EAD8).copy(.4f))
        }
        if (scene.sky == Sky.Rain || scene.sky == Sky.Snow) {
            val rain = scene.sky == Sky.Rain
            repeat(144) { i ->
                val depth = .4f + .6f * random[i]
                val v = (random[i+144] + t * depth * if (rain) 1.17f else .12f) % 1f
                val x = (1f + random[i+288] + if (rain) -.085f * v else .021f * sin(i + t * .9f)) % 1f
                val pos = Offset(x*w, v*(h+.1f*d) - .05f*d)
                if (rain) drawLine(Color(0xFFD4F2FF).copy(.35f * depth), pos,
                    pos + Offset(-.006f * w, .064f * h) * depth, d * .0019f * depth, StrokeCap.Round)
                else drawCircle(Color.White.copy(depth * .89f), d * .006f * depth * depth, pos)
            }
        }
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(.14f), Color.Black.copy(.07f), Color.Black.copy(.36f))))
    }
}

@Composable
internal fun WeatherScreen(now: java.time.LocalDateTime) {
    val weather = LocalWeather.current
    val data = weather.forecast
    val context = LocalContext.current
    var asked by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        asked = true
        weather.refresh()
    }
    val status = weather.status
    val loading = status == WeatherStatus.Locating || status == WeatherStatus.Updating
    SecondaryTheme {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF122539))) {
            val wide = maxWidth > maxHeight
            val s = minOf(maxWidth, maxHeight)
            if (data != null) {
                Crossfade(Atmosphere(data.sky, data.daylight), animationSpec = tween(820), label = "天气变化") { SkyBackdrop(it) }
                Column(Modifier.fillMaxSize().windowInsetsPadding(navigationSafeArea)
                    .padding(horizontal = maxWidth * .055f, vertical = maxHeight * .07f)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Label(data.sky.title, s * .085f, Color.White, data.sky.icon(data.daylight))
                        Label(now.time(), s * .085f, Color.White)
                    }
                    val today = data.days.first()
                    Label(tr("最高 ${today.max}°   最低 ${today.min}°", "High ${today.max}°   Low ${today.min}°", "最高 ${today.max}°  最低 ${today.min}°"), s * .054f, Color.White.copy(.83f))
                    Split(wide, Modifier.fillMaxWidth().weight(1f), {
                        val value = "${data.current}°"
                        Digits(value, Color.White, Modifier.size(s * minOf(.78f, .26f * value.length), s * .424f), glass = true)
                    }, {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                            for (day in data.days.drop(1)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(s * .021f)) {
                                    Label(day.date.atStartOfDay().weekday(), s * .054f, Color.White)
                                    SubIcon(day.sky.icon(), day.sky.title, Modifier.size(s * .1f),
                                        tint = if (day.sky == Sky.Clear) Color(0xFFFFD253) else Color.White)
                                    Label("${day.max}°", s * .069f, Color.White)
                                    Label("${day.min}°", s * .055f, Color.White.copy(.7f))
                                }
                            }
                        }
                    })
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        SubText("Open-Meteo", Modifier.clickable {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://open-meteo.com/".toUri())) }
                        }, kind = SubTextKind.Summary, color = Color.White.copy(.8f))
                        SubText(if (status == WeatherStatus.Ready) tr("当地 ${data.updated.time()} · 刷新", "Local ${data.updated.time()} · Refresh", "現地 ${data.updated.time()} · 更新") else status.message + tr(" · 重试", " · Retry", " · 再試行"),
                            Modifier.clickable(enabled = !loading) { weather.refresh() },
                            kind = SubTextKind.Summary, color = Color.White)
                    }
                }
            } else if (!loading) Column(Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SubIcon(Icons.Rounded.Cloud, null, Modifier.size(54.dp), tint = Color(0xFFBADBFF))
                Label(status.message, 23.dp, Color.White)
                if (status == WeatherStatus.Permission) SubText(
                    tr("仅在前台获取大致位置，将保留两位小数的经纬度发给 Open-Meteo 查询天气。",
                        "Approximate location is read in the foreground only, and coordinates rounded to two decimals are sent to Open-Meteo for the forecast.",
                        "おおよその位置情報は前面時のみ取得し、小数点以下2桁に丸めた緯度経度を Open-Meteo に送信して天気を取得します。"),
                    kind = SubTextKind.Summary, color = Color.LightGray, textAlign = TextAlign.Center)
                Choice(label = when (status) {
                    WeatherStatus.Disabled -> tr("开启系统定位", "Turn on location", "位置情報をオンにする")
                    WeatherStatus.Permission -> if (asked) tr("打开应用设置", "Open app settings", "アプリ設定を開く") else tr("允许大致位置", "Allow approximate location", "おおよその位置を許可")
                    else -> tr("重新获取", "Try again", "再取得")
                }, primary = true) {
                    when {
                        status == WeatherStatus.Disabled -> context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        status == WeatherStatus.Permission && asked -> context.startActivity(Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
                        status == WeatherStatus.Permission -> request.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        else -> weather.refresh()
                    }
                }
            }
            SubLoading(data == null && loading, status.message)
        }
    }
}

@Composable
internal fun WeatherGallery(close: () -> Unit) {
    var day by remember { mutableStateOf(true) }
    var sky by remember { mutableStateOf(Sky.Clear) }
    SecondaryTheme {
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalStatic provides false) {
                Crossfade(Atmosphere(sky, day), animationSpec = tween(720), label = "预览天气") { SkyBackdrop(it) }
            }
            Row(Modifier.fillMaxWidth().windowInsetsPadding(topSafeArea).padding(14.dp),
                Arrangement.SpaceBetween, Alignment.CenterVertically) {
                ChoiceIcon(false, close) { SubIcon(Icons.Rounded.Close, tr("关闭天气预览", "Close weather preview", "天気プレビューを閉じる"), tint = Color.White) }
                SubText(tr("天气动效预览", "Weather effects preview", "天気エフェクトのプレビュー"), kind = SubTextKind.Title, color = Color.White)
                Choice(if (day) tr("切到夜晚", "Switch to night", "夜に切り替え") else tr("切到白天", "Switch to day", "昼に切り替え")) { day = !day }
            }
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                SubIcon(sky.icon(day), null, Modifier.size(58.dp), tint = Color.White)
                Label((if (day) tr("白天 · ", "Day · ", "昼 · ") else tr("夜晚 · ", "Night · ", "夜 · ")) + sky.title, 28.dp, Color.White)
            }
            Row(Modifier.align(Alignment.BottomCenter).navigationBottom().horizontalScroll(rememberScrollState()).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sky.entries.filter { it != Sky.Unknown }.forEach { item ->
                    Choice(item.title, primary = item == sky) { sky = item }
                }
            }
        }
    }
}
