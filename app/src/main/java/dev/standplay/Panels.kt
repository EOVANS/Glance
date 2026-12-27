package dev.standplay

import androidx.core.net.toUri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

internal val symbols = listOf(Icons.Rounded.ArrowUpward, Icons.Rounded.NorthEast, Icons.AutoMirrored.Rounded.ArrowForward,
    Icons.Rounded.SouthEast, Icons.Rounded.ArrowDownward, Icons.Rounded.SouthWest, Icons.AutoMirrored.Rounded.ArrowBack,
    Icons.Rounded.NorthWest, Icons.Rounded.Flight, Icons.Rounded.Favorite, Icons.Rounded.Star,
    Icons.Rounded.WbSunny, Icons.Rounded.Home, Icons.Rounded.MusicNote, Icons.Rounded.Train, Icons.AutoMirrored.Rounded.DirectionsBike)

@Composable
internal fun PanelContent(panel: Panel, now: LocalDateTime, openPlayer: () -> Unit) {
    val style = LocalStyle.current
    val (bg, fg, accent) = style.colors
    val context = LocalContext.current
    val charge = LocalCharge.current
    val media = LocalPlayback.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val s = minOf(maxWidth, maxHeight)
        val density = LocalDensity.current
        @Composable fun copy(value: String, scale: Float, ink: Color, lines: Int = 2) {
            val fontSize = with(density) { (s * scale).toSp() }
            Text(value, color = ink, fontFamily = style.font.textFamily(), maxLines = lines, overflow = TextOverflow.Ellipsis,
                fontSize = fontSize, lineHeight = fontSize * 1.07f)
        }
        when (panel) {
            Panel.Dial -> Analog(now, false)
            Panel.Music -> {
                val live = media.controller != null
                val interactive = !LocalStatic.current
                Column(Modifier.size(s).clickable(enabled = interactive, onClick = openPlayer),
                    verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Cover(media, s * .54f)
                        Icon(Icons.Rounded.MusicNote, null, Modifier.size(s * .13f), tint = fg)
                    }
                    MediaText(if (live) media.title else media.accessTitle, s * .075f, fg)
                    Row(Modifier.height(s * .18f).clip(CircleShape).background(fg.copy(.16f))
                        .clickable(enabled = interactive && (!live || media.canToggle)) {
                            if (live) media.toggle() else openPlayer()
                        }.padding(horizontal = s * .07f), verticalAlignment = Alignment.CenterVertically) {
                        Label(if (!live) tr("查看", "View", "表示") else if (media.active) tr("暂停", "Pause", "一時停止") else tr("播放", "Play", "再生"), s * .083f, fg,
                            if (media.active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow)
                    }
                }
            }
            Panel.Date -> Column(Modifier.size(s * .91f), verticalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(s * .035f)) {
                    Label(now.weekday(), s * .15f, accent)
                    Label(monthShort(now.monthValue), s * .15f, fg.copy(.6f))
                }
                Digits(now.dayOfMonth.toString(), fg, Modifier.fillMaxHeight(.86f)
                    .fillMaxWidth(if (now.dayOfMonth < 10) .5f else .96f))
            }
            Panel.Avatar -> {
                val image by produceState<android.graphics.Bitmap?>(null, style.photo) {
                    value = if (style.photo.isBlank()) null else withContext(Dispatchers.IO) {
                        readCover(context, style.photo.toUri())
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(s * .58f).clip(CircleShape).background(
                        Brush.verticalGradient(listOf(Sage, Color(0xFF1F6635)))), contentAlignment = Alignment.Center) {
                        val art = image
                        if (art != null) Image(art.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Icon(Icons.Rounded.Face, null, Modifier.size(s * .4f), tint = Color.White)
                    }
                    Spacer(Modifier.height(s * .06f))
                    copy(if (style.name == "我") tr("我", "Me", "私") else style.name, .09f, fg, 1)
                }
            }
            Panel.Tile -> Box(Modifier.size(s).border(s * .005f, fg.copy(.24f), RoundedCornerShape(17))
                .padding(s * .09f)) {
                if (style.battery) Label(if (charge >= 0) "$charge%" else "—", s * .05f, fg.copy(.56f))
                if (style.date) Column(Modifier.align(Alignment.TopEnd), horizontalAlignment = Alignment.End) {
                    Label(now.weekday(), s * .06f, fg.copy(.56f))
                    Label(dateShort(now.monthValue, now.dayOfMonth), s * .06f, fg.copy(.56f))
                }
                Digits(style.clock(now), fg, Modifier.align(Alignment.BottomEnd)
                    .size(s * if (style.seconds) .72f else .49f, s * .15f))
            }
            Panel.Agenda -> Column(Modifier.size(s * .94f), verticalArrangement = Arrangement.spacedBy(s * .04f)) {
                Label("${dateShort(now.monthValue, now.dayOfMonth)}  ${now.weekday()}", s * .089f, accent)
                copy(style.memo.ifBlank { tr("今天没有安排", "No plans today", "今日の予定はありません") }, .093f, fg, 5)
                if (style.memo.isBlank()) copy(tr("享受自由时间", "Enjoy your free time", "自由時間を楽しもう"), .084f, fg.copy(.48f))
            }
            Panel.Month -> Column(Modifier.size(s)) {
                Label(monthShort(now.monthValue), s * .076f, accent)
                Month(now.toLocalDate())
            }
            Panel.Power -> BatteryCard(LocalBattery.current, Modifier.size(s * .96f))
            Panel.Sign, Panel.Arrow -> {
                val sign = panel == Panel.Sign
                Column(Modifier.size(s * .92f)) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = if (sign) Alignment.TopStart else Alignment.TopEnd) {
                        if (sign) copy(style.greeting, .145f, fg, 3)
                        else Icon(symbols[style.symbol.mod(symbols.size)], null, Modifier.size(s * .46f), tint = fg)
                    }
                    Spacer(Modifier.fillMaxWidth().height(s * .011f).background(fg))
                    Spacer(Modifier.height(s * .088f))
                    Row(Modifier.fillMaxWidth().height(s * .214f),
                        horizontalArrangement = if (sign) Arrangement.spacedBy(s * .024f) else Arrangement.End,
                        verticalAlignment = Alignment.Bottom) {
                        if (sign) {
                            style.codes.trim().split(Regex("\\s+")).take(3).forEachIndexed { i, token ->
                                Box(Modifier.size(s * .21f).background(listOf(Color(0xFF448FDD),Color.White,accent)[i],
                                    CircleShape), contentAlignment = Alignment.Center) {
                                    copy(token.take(2), .105f, if (i == 1) Color.Black else Color.White, 1)
                                }
                            }
                        } else {
                            if (style.twelve) Label(if (now.hour < 12) "AM " else "PM ", s * .054f, fg)
                            Digits(style.clock(now, true), fg, Modifier.size(s * .68f, s * .164f))
                        }
                    }
                }
            }
        }
    }
}
