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

private const val DIALOG_LOG = "log"
private const val DIALOG_GOAL = "goal"
private const val DIALOG_ADD = "add"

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
                SubButton(onClick = { dialog = DIALOG_GOAL }, style = SubButtonStyle.Transparent) {
                    SubText(tr("目标 $goal mL  ·  修改", "Goal $goal mL  ·  Edit", "目標 $goal mL  ·  変更"), kind = SubTextKind.Button)
                }
                SubButton(onClick = { dialog = DIALOG_LOG }, style = SubButtonStyle.Transparent) {
                    SubText(if (log.isEmpty()) tr("查看记录", "View log", "記録を見る") else tr("上次 ${log.last().time}  ·  共 ${log.size} 次", "Last ${log.last().time}  ·  ${log.size} times", "前回 ${log.last().time}  ·  計 ${log.size} 回"),
                        kind = SubTextKind.Button)
                }
            }
        }, {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.clickable { dialog = DIALOG_ADD }) {
                    Gauge(percent, Icons.Rounded.WaterDrop, ink, minOf(s * .35f, 170.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("+250 mL", primary = true) { add(250) }
                    Choice(tr("自定义", "Custom", "カスタム")) { dialog = DIALOG_ADD }
                }
                SubButton(onClick = { set(log.dropLast(1)) }, enabled = log.isNotEmpty(), style = SubButtonStyle.Transparent) {
                    SubText(if (log.isEmpty()) tr("暂无记录", "No records", "記録なし") else tr("撤销上次 ${log.last().ml} mL", "Undo last ${log.last().ml} mL", "前回 ${log.last().ml} mL を取り消す"),
                        kind = SubTextKind.Button)
                }
            }
        })
        SubDialog(
            visible = dialog == DIALOG_LOG,
            title = tr("近七天饮水记录", "Last 7 days", "直近7日間の記録"),
            confirmLabel = tr("完成", "Done", "完了"),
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
        val target = dialog == DIALOG_GOAL
        SubInputDialog(
            visible = dialog == DIALOG_GOAL || dialog == DIALOG_ADD,
            title = if (target) tr("每日目标", "Daily goal", "1日の目標") else tr("添加饮水", "Add water", "水分を追加"),
            initial = if (target) "$goal" else "",
            placeholder = tr("毫升", "mL", "mL"),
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
