package dev.standplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Tip(val icon: ImageVector, val title: String, val detail: String)

private fun gestureTips() = listOf(
    Tip(Icons.Rounded.SwapHoriz, tr("左右滑动", "Swipe left or right", "左右スワイプ"),
        tr("切换表盘与相册，自动记住当前样式", "Switch between clock faces and the album; remembers your choice", "文字盤とアルバムを切り替え、選択を記憶します")),
    Tip(Icons.Rounded.SwapVert, tr("上下滑动", "Swipe up or down", "上下スワイプ"),
        tr("上滑看天气，下滑进入音乐播放页", "Swipe up for weather, down for music playback", "上で天気、下で音楽プレーヤー")),
    Tip(Icons.Rounded.TouchApp, tr("长按表盘", "Long-press a clock face", "文字盤を長押し"),
        tr("打开样式选择器：横滑挑选、上滑删除、齿轮进设置", "Open the style picker: swipe to browse, swipe up to delete, gear for settings", "スタイル選択を開く：横スワイプで選択、上スワイプで削除、歯車で設定")),
    Tip(Icons.Rounded.PhotoLibrary, tr("长按相册", "Long-press the album", "アルバムを長押し"),
        tr("编辑图片背景：选图、字体、颜色与位置", "Edit the photo background: picture, font, color and position", "画像背景を編集：写真、フォント、色、位置")),
)

private fun featureTips() = listOf(
    Tip(Icons.Rounded.Palette, tr("样式与字体", "Styles & fonts", "スタイルとフォント"),
        tr("六种字体、十套配色与调色盘，可随时「添加样式」", "Six fonts, ten palettes and a color wheel; add styles anytime", "6種のフォント、10色のパレットとカラーピッカー。「スタイルを追加」でいつでも追加")),
    Tip(Icons.Rounded.Settings, tr("设置与小组件", "Settings & widgets", "設定とウィジェット"),
        tr("长按表盘后点齿轮：常亮、夜间调暗与各类小组件", "Long-press a face, then tap the gear: keep-awake, night dimming and widgets", "文字盤を長押しして歯車へ：常時点灯、夜間の暗転、各種ウィジェット")),
    Tip(Icons.Rounded.Notifications, tr("音乐与通知", "Music & notifications", "音楽と通知"),
        tr("授权后显示媒体控制、波浪进度与通知动效", "After granting access: media controls, wavy progress and notification animations", "許可するとメディア操作、波型の進捗、通知アニメーションを表示")),
    Tip(Icons.Rounded.BatteryFull, tr("天气与电量", "Weather & battery", "天気とバッテリー"),
        tr("上滑查看当地天气，小组件实时显示电量", "Swipe up for local weather; widgets show battery in real time", "上スワイプで現地の天気、ウィジェットでバッテリーをリアルタイム表示")),
)

@Composable
internal fun Onboarding(onDone: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val pages = 3
    SecondaryTheme {
        CompositionLocalProvider(LocalStatic provides true) {
            BackHandler { if (step > 0) step-- else onDone() }
            BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).clickable(
                interactionSource = null, indication = null, onClick = {}).safeDrawingPadding()) {
                val wide = maxWidth > maxHeight
                Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 44.dp else 22.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        SubButton(onClick = onDone, style = SubButtonStyle.Transparent,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            SubText(tr("跳过", "Skip", "スキップ"), kind = SubTextKind.Button, color = Color(0xFF9AA19B))
                        }
                    }
                    AnimatedContent(step, Modifier.weight(1f).fillMaxWidth(), transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(140))
                    }, label = "引导页") { page ->
                        when (page) {
                            0 -> WelcomePage(wide)
                            1 -> TipsPage(tr("手势操作", "Gestures", "ジェスチャー"),
                                tr("这些手势贯穿整个应用", "These gestures work throughout the app", "これらのジェスチャーはアプリ全体で使えます"),
                                gestureTips(), wide)
                            else -> TipsPage(tr("更多功能", "More features", "その他の機能"),
                                tr("个性样式、小组件与通知", "Styles, widgets and notifications", "スタイル、ウィジェット、通知"),
                                featureTips(), wide)
                        }
                    }
                    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(pages) { i ->
                            Box(Modifier.size(if (i == step) 8.dp else 7.dp).clip(CircleShape)
                                .background(if (i == step) Sage else Color.White.copy(.22f)))
                        }
                    }
                    Choice(if (step == pages - 1) tr("开始使用", "Get started", "はじめる") else tr("下一步", "Next", "次へ"), primary = true,
                        modifier = Modifier.widthIn(min = 200.dp)) {
                        if (step < pages - 1) step++ else onDone()
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun AppMark(size: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF063B3B)), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.launcher_mark), null, Modifier.requiredSize(size * 1.5f))
    }
}

@Composable
private fun WelcomePage(wide: Boolean) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppMark(if (wide) 84.dp else 96.dp)
            Spacer(Modifier.height(if (wide) 12.dp else 18.dp))
            Text("Glance", color = Color.White, fontSize = if (wide) 32.sp else 36.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(tr("v1.1 正式版", "v1.1 Release", "v1.1 正式版"), color = Sage, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(if (wide) 10.dp else 16.dp))
            Text(tr("打开即见的极简待机时钟", "A minimal standby clock, always in view", "開くだけのミニマルな待機時計"),
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(tr("左右滑动切换表盘，上滑看天气，下滑控制音乐。", "Swipe sideways for clock faces, up for weather, down for music.",
                "左右で文字盤を切り替え、上で天気、下で音楽。"), color = Color(0xFFA9B0AB),
                fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TipsPage(title: String, subtitle: String, tips: List<Tip>, wide: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 880.dp).fillMaxWidth().padding(top = 2.dp)) {
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = Color(0xFF9AA19B), fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            if (wide) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tips.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { TipCard(it, Modifier.weight(1f)) }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tips.forEach { TipCard(it, Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

@Composable
private fun TipCard(tip: Tip, modifier: Modifier) {
    Row(modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF171A19)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF232826)), contentAlignment = Alignment.Center) {
            SubIcon(tip.icon, null, Modifier.size(21.dp), tint = Sage)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tip.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(tip.detail, color = Color(0xFFA9B0AB), fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
}
