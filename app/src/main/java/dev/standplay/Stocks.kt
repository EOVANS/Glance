package dev.standplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.edit
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

private val indices = listOf("sh000001", "sz399001", "sz399006", "sh000300", "sh000688")

private fun indexName(id: String): String = when (id) {
    "sh000001" -> tr("上证指数", "SSE Composite", "上海総合指数")
    "sz399001" -> tr("深证成指", "SZSE Component", "深セン成分指数")
    "sz399006" -> tr("创业板指", "ChiNext", "創業板指数")
    "sh000300" -> tr("沪深 300", "CSI 300", "CSI 300")
    "sh000688" -> tr("科创 50", "STAR 50", "科創板 50")
    else -> id
}

internal fun marketCode(input: String): String? {
    val value = input.trim().lowercase(Locale.ROOT)
    return when {
        value.matches(Regex("(sh|sz)[0-9]{6}")) -> value
        value.matches(Regex("[569][0-9]{5}")) -> "sh$value"
        value.matches(Regex("[0123][0-9]{5}")) -> "sz$value"
        else -> null
    }
}

internal data class Quote(val name: String, val price: Double, val change: Double, val time: LocalDateTime,
                          val points: List<Double>)

internal fun quoteFields(code: String, fields: List<String>, date: String, ticks: List<String>): Quote {
    require(fields.size > 32 && fields[2] == code.drop(2) && fields[1].isNotBlank())
    val price = fields[3].toDouble()
    val change = fields[32].toDouble()
    require(price.isFinite() && price > 0 && change.isFinite())
    val timestamp = LocalDateTime.parse(fields[30], DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
    val points = if (fields[30].take(8) == date) ticks.mapNotNull {
        it.substringAfter(' ', "").substringBefore(' ').toDoubleOrNull()?.takeIf { p -> p.isFinite() && p > 0 }
    } else emptyList()
    return Quote(fields[1], price, change, timestamp, points)
}

private suspend fun fetchQuote(code: String): Quote = withContext(Dispatchers.IO) {
    require(marketCode(code) == code)
    val url = URL("https://web.ifzq.gtimg.cn/appstock/app/minute/query?code=$code")
    val http = url.openConnection() as HttpsURLConnection
    val data = try {
        http.connectTimeout = 8000
        http.readTimeout = 10000
        http.setRequestProperty("Referer", "https://gu.qq.com/")
        http.useCaches = false
        check(http.responseCode == 200)
        http.inputStream.bufferedReader().use { JSONObject(it.readText()) }.getJSONObject("data").getJSONObject(code)
    } finally { http.disconnect() }
    val fields = data.getJSONObject("qt").getJSONArray(code)
    val minute = data.optJSONObject("data")
    val ticks = minute?.optJSONArray("data")
    quoteFields(code, List(fields.length()) { fields.optString(it) }, minute?.optString("date").orEmpty(),
        if (ticks == null) emptyList() else List(ticks.length()) { ticks.optString(it) })
}

@Composable
internal fun Stocks(wide: Boolean, s: Dp, active: Boolean) {
    val prefs = LocalContext.current.getSharedPreferences("stocks", 0)
    var code by remember { mutableStateOf(prefs.getString("symbol", null)?.let(::marketCode) ?: indices.first()) }
    var choose by remember { mutableStateOf(false) }
    var input by remember(choose) { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var data by remember(code) { mutableStateOf<Quote?>(null) }
    var error by remember(code) { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(code, active, refresh) {
        if (!active) return@LaunchedEffect
        while (isActive) {
            loading = true
            try {
                data = fetchQuote(code)
                error = false
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = true }
            finally { loading = false }
            delay(60000)
        }
    }
    val q = data
    val ink = when {
        q == null || q.change == 0.0 -> Color.White
        q.change > 0 -> Color(0xFFFF8175)
        else -> Color(0xFF58DDA0)
    }
    val title = q?.name ?: indices.firstOrNull { it == code }?.let(::indexName) ?: code
    fun select(value: String) {
        code = value
        prefs.edit { putString("symbol", value) }
        choose = false
    }
    SecondaryTheme {
        Split(wide, Modifier.fillMaxSize(), {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SubButton(onClick = { choose = true }, style = SubButtonStyle.Transparent,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)) {
                    SubText("$title  ▾", kind = SubTextKind.Title, color = Color.White,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (q != null) {
                    Label(String.format(Locale.US, "%,.2f", q.price), s * .123f, Color.White)
                    Label(String.format(Locale.US, "%+.2f%%", q.change), s * .083f, ink)
                    SubText(q.time.format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")) + " " + tr("北京时间", "Beijing time", "北京時間"),
                        kind = SubTextKind.Summary, color = Color.LightGray)
                } else if (error && !loading) {
                    SubText(tr("未取得行情，请检查代码或网络", "No quotes available. Check the code or network.", "相場を取得できません。コードかネットワークを確認してください"),
                        kind = SubTextKind.Title, color = Color.White, textAlign = TextAlign.Center)
                } else {
                    SubText(tr("正在获取行情…", "Fetching quotes…", "相場を取得中…"), kind = SubTextKind.Summary, color = Color.LightGray)
                }
                SubButton(onClick = { refresh++ }, enabled = !loading, style = SubButtonStyle.Transparent) {
                    SubText(if (loading) tr("正在刷新…", "Refreshing…", "更新中…") else if (error) tr("刷新失败 · 重试", "Refresh failed · Retry", "更新失敗 · 再試行") else tr("腾讯证券 · 刷新", "Tencent Quotes · Refresh", "Tencent 証券 · 更新"),
                        kind = SubTextKind.Button)
                }
            }
        }, {
            val points = q?.points.orEmpty()
            if (points.size < 2) {
                SubText(if (q == null) tr("分时行情", "Intraday chart", "分足チャート") else tr("本交易日暂无分时数据", "No intraday data for this session", "本日の分足データはありません"),
                    kind = SubTextKind.Summary, color = Color.LightGray)
            } else Column(Modifier.fillMaxWidth(.92f)) {
                val low = points.min()
                val high = points.max()
                SubText(high.toString(), kind = SubTextKind.Value, color = Color.LightGray)
                Canvas(Modifier.fillMaxWidth().height(s * .33f).padding(5.dp)) {
                    val line = Path()
                    points.forEachIndexed { i, value ->
                        val x = size.width * i / points.lastIndex
                        val y = if (high == low) center.y else size.height * ((high - value) / (high - low)).toFloat()
                        if (i == 0) line.moveTo(x,y) else line.lineTo(x,y)
                        if (i == points.lastIndex) drawCircle(ink, 4.dp.toPx(), Offset(x,y))
                    }
                    drawPath(line, ink, style = Stroke(1.8.dp.toPx(), join = StrokeJoin.Round))
                    line.lineTo(size.width, size.height)
                    line.lineTo(0f, size.height)
                    drawPath(line, Brush.verticalGradient(listOf(ink.copy(.34f), Color.Transparent)))
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    SubText(low.toString(), kind = SubTextKind.Value, color = Color.LightGray)
                    SubText("$code · " + tr("分时", "Intraday", "分足"), kind = SubTextKind.Value, color = Color.LightGray)
                }
            }
        })
        SubDialog(
            visible = choose,
            title = tr("切换行情", "Switch symbol", "銘柄を切り替え"),
            confirmLabel = tr("查看", "View", "表示"),
            dismissLabel = tr("取消", "Cancel", "キャンセル"),
            confirmEnabled = marketCode(input) != null,
            onConfirm = { marketCode(input)?.let(::select) },
            onDismiss = { choose = false },
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                indices.forEach { id ->
                    Choice("${indexName(id)}   $id", modifier = Modifier.fillMaxWidth()) { select(id) }
                }
                ChoiceInput(tr("沪深代码，如 sh600000", "Code, e.g. sh600000", "コード例: sh600000"), input) { input = it.take(8) }
            }
        }
    }
}
