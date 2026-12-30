package dev.standplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime

@Composable
private fun PulseTarget(modifier: Modifier, icon: @Composable () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "操作目标")
    val amount by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1350, easing = LinearOutSlowInEasing)), label = "轻触提示")
    Box(modifier.size(58.dp), contentAlignment = Alignment.Center) {
        Spacer(Modifier.size(40.dp).graphicsLayer {
            scaleX = 1f + amount*.51f
            scaleY = scaleX
            alpha = 1f - amount
        }.border(2.dp, Color(0xFFAAFFDC), CircleShape))
        Box(Modifier.size(39.dp).background(Color(0xFFAFF4D6), CircleShape), contentAlignment = Alignment.Center) { icon() }
    }
}

@Composable
internal fun Onboarding(prefs: Preferences, now: LocalDateTime, onDone: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val examples = remember { listOf(Face.Dusk, Face.Prism, Face.Reel) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var position by remember { mutableStateOf<Float?>(null) }
    val titles = listOf(
        tr("轻触，唤出横条", "Tap to reveal the dots", "画面をタップ"),
        tr("点选另一款表盘", "Pick a different face", "別の文字盤を選ぶ"),
        tr("长按打开编辑器", "Hold to edit", "長押しで編集"),
        tr("点击齿轮", "Tap the gear", "歯車をタップ"),
        tr("选择界面模式", "Make it yours", "外観を選ぶ")
    )
    val hints = listOf(
        tr("点击时钟。待机时，横条会在 3 秒后自动隐藏。", "Tap the clock. The dots hide after three seconds of inactivity.", "時計をタップします。操作しないと3秒後にドットが消えます。"),
        tr("点击下方圆点，或按住横条左右拖动。最右侧是相册。", "Tap a dot or drag across the strip. Photos are on the far right.", "下のドットをタップするかドラッグ。右端はアルバムです。"),
        tr("按住时钟，直到出现样式选择器。相册也能长按编辑。", "Hold the clock until the style picker opens. This works on photos too.", "文字盤を長押ししてスタイル一覧を開きます。写真も同様です。"),
        tr("齿轮打开设置。「自定义」可更改字体、颜色和小组件。", "The gear opens Settings. Customize changes fonts, colors and widgets.", "歯車で設定を開きます。フォントや色はカスタマイズから。"),
        tr("上滑打开小组件，下滑控制音乐。可在「关于 Glenten」重看引导。", "Swipe up for your widget and down for music. Replay this tour in About Glenten.", "上でウィジェット、下で音楽。「Glenten について」で再表示できます。")
    )
    GlentenUi(prefs.appearance) {
        BackHandler { if (step == 0) onDone() else step-- }
        BoxWithConstraints(Modifier.fillMaxSize().background(ui.background)
            .clickable(interactionSource = null, indication = null, onClick = {})
            .secondaryInsets().navigationBottom().windowInsetsPadding(topSafeArea).padding(18.dp)) {
            val wide = maxWidth > maxHeight
            @Composable fun copy(modifier: Modifier) {
                Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        UiText("Glenten", color = ui.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        if (step < 4) SubButton(onClick = onDone, style = SubButtonStyle.Transparent) {
                            SubText(tr("跳过", "Skip", "スキップ"), color = ui.note)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(titles.size) { i ->
                            Spacer(Modifier.size(if (step == i) 26.dp else 7.dp, 6.dp).background(
                                if (i <= step) ui.accent else ui.note.copy(.25f), CircleShape))
                        }
                    }
                    AnimatedContent(step, transitionSpec = {
                        fadeIn(tween(180)) + slideInVertically(spring(.91f, 400f)) { it/6 } togetherWith fadeOut(tween(95))
                    }, label = "步骤") { i ->
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            UiText(titles[i], color = ui.ink, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp)
                            UiText(hints[i], color = ui.note, fontSize = 15.sp, lineHeight = 22.sp)
                        }
                    }
                    if (step == 4) {
                        Tabs(Appearance.entries.map { it.title }, prefs.appearance.ordinal, Modifier.fillMaxWidth()) {
                            prefs.setMode(Appearance.entries[it])
                        }
                        Choice(tr("开始使用", "Start Glenten", "Glenten を始める"), true, Modifier.fillMaxWidth(), click = onDone)
                    }
                }
            }
            @Composable fun demo(modifier: Modifier) {
                Box(modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                    val zoom by animateFloatAsState(if (step == 3) .89f else 1f, spring(.82f, 350f), label = "引导预览")
                    Box(Modifier.aspectRatio(1.84f).graphicsLayer { scaleX = zoom; scaleY = zoom }
                        .clip(RoundedCornerShape(24.dp)).background(Color.Black)
                        .combinedClickable(onClick = { if (step == 0) step = 1 },
                            onLongClick = { if (step == 2) step = 3 })) {
                        val index = position?.let { (it+.5f).toInt() } ?: selected
                        CompositionLocalProvider(LocalStatic provides true) {
                            if (index == examples.size) Album(now)
                            else ClockFace(now, Style(examples[index]))
                        }
                        when (step) {
                            0, 2 -> PulseTarget(Modifier.align(Alignment.Center)) {
                                SubIcon(Icons.Rounded.TouchApp, null, tint = Color(0xFF113D30))
                            }
                            1 -> {
                                UiText(tr("点这里", "Tap here", "タップ"), Modifier.align(Alignment.BottomCenter).padding(bottom = 53.dp)
                                    .background(Color(0xBB10241B), CircleShape).padding(horizontal = 9.dp, vertical = 3.dp), color = Color.White, fontSize = 12.sp)
                                StyleScrubber(examples, position ?: selected.toFloat(), position != null, true,
                                    { position = it }, { next ->
                                        position = null
                                        if (next != selected) { selected = next; step = 2 }
                                    }, { position = null }, Modifier.align(Alignment.BottomCenter), spacious = true)
                            }
                            3 -> PulseTarget(Modifier.align(Alignment.TopEnd).padding(6.dp).clickable { step = 4 }) {
                                SubIcon(Icons.Rounded.Settings, tr("设置", "Settings", "設定"), tint = Color(0xFF113D30))
                            }
                        }
                    }
                    if (step == 2) {
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            Choice(tr("点按打开", "Tap to open", "タップで開く")) { step = 3 }
                        }
                    }
                }
            }
            if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                copy(Modifier.weight(1f))
                demo(Modifier.weight(1.25f))
            } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                copy(Modifier.weight(1f, fill = false))
                demo(Modifier.fillMaxWidth())
            }
        }
    }
}
