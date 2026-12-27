package dev.standplay

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.core.content.edit
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal data class Drink(val time: String, val ml: Int)
internal fun drinks(line: String): List<Drink> = line.split(';').mapNotNull {
    val ml = it.substringAfter('=', "").toIntOrNull() ?: return@mapNotNull null
    val time = it.substringBefore('=')
    if (ml in 1..9999 && time.matches(Regex("[0-9]{2}:[0-9]{2}"))) Drink(time, ml) else null
}
internal fun List<Drink>.encodeDrinks() = joinToString(";") { "${it.time}=${it.ml}" }

@Composable
internal fun Water(wide: Boolean, s: Dp, ink: Color, day: LocalDate) {
    val prefs = LocalContext.current.getSharedPreferences("hydration", 0)
    val key = day.toString()
    var log by remember(day) { mutableStateOf(drinks(prefs.getString(key, "").orEmpty())) }
    var goal by remember { mutableIntStateOf(prefs.getInt("target", 2000).coerceIn(1, 99999)) }
    var dialog by remember(day) { mutableStateOf("") }
    val total = log.sumOf { it.ml }
    val percent by animateIntAsState((100L * total / goal).coerceAtMost(100).toInt(), label = "饮水进度")
    fun set(values: List<Drink>) {
        log = values
        prefs.edit { if (log.isEmpty()) remove(key) else putString(key, log.encodeDrinks()) }
    }
    fun add(ml: Int) {
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        set(log + Drink(time, ml))
    }
    SecondaryTheme(dark = false, accent = ink) {
        Split(wide, Modifier.fillMaxSize(), {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Label("$total mL", s * if (total < 10000) .126f else .092f, ink)
                SubButton(onClick = { dialog = "每日目标" }, style = SubButtonStyle.Transparent) {
                    SubText("目标 $goal mL  ·  修改", kind = SubTextKind.Button)
                }
                SubButton(onClick = { dialog = "饮水记录" }, style = SubButtonStyle.Transparent) {
                    SubText(if (log.isEmpty()) "查看记录" else "上次 ${log.last().time}  ·  共 ${log.size} 次", kind = SubTextKind.Button)
                }
            }
        }, {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.clickable { dialog = "添加饮水" }) {
                    Gauge(percent, Icons.Rounded.WaterDrop, ink, minOf(s * .35f, 170.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("+250 mL", primary = true) { add(250) }
                    Choice("自定义") { dialog = "添加饮水" }
                }
                SubButton(onClick = { set(log.dropLast(1)) }, enabled = log.isNotEmpty(), style = SubButtonStyle.Transparent) {
                    SubText(if (log.isEmpty()) "暂无记录" else "撤销上次 ${log.last().ml} mL", kind = SubTextKind.Button)
                }
            }
        })
        SubDialog(
            visible = dialog == "饮水记录",
            title = "近七天饮水记录",
            confirmLabel = "完成",
            onConfirm = { dialog = "" },
            onDismiss = { dialog = "" },
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(7) {
                    val date = day.minusDays(it.toLong())
                    val entries = if (it == 0) log else drinks(prefs.getString(date.toString(), "").orEmpty())
                    SubText("$date   ·   ${entries.sumOf { d -> d.ml }} mL", kind = SubTextKind.Title)
                    if (entries.isNotEmpty()) SubText(entries.joinToString("    ") { d -> "${d.time} +${d.ml}" }, kind = SubTextKind.Summary)
                }
            }
        }
        val target = dialog == "每日目标"
        SubInputDialog(
            visible = dialog == "每日目标" || dialog == "添加饮水",
            title = dialog,
            initial = if (target) "$goal" else "",
            placeholder = "毫升",
            numeric = true,
            maxLength = if (target) 5 else 4,
            confirmEnabled = { (it.toIntOrNull() ?: 0) > 0 },
            onConfirm = { text ->
                val amount = text.toIntOrNull() ?: 0
                if (target) { goal = amount; prefs.edit { putInt("target", goal) } } else add(amount)
                dialog = ""
            },
            onDismiss = { dialog = "" },
        )
    }
}
