package dev.standplay

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import kotlin.math.abs

@Composable
internal fun Editor(prefs: Preferences, face: Face, now: LocalDateTime, onClose: () -> Unit,
                    apply: (Face) -> Unit, navigate: (Page) -> Unit) {
    val faces = prefs.faces
    val pager = rememberPagerState(faces.indexOf(face).coerceAtLeast(0)) { faces.size }
    val selected = faces[pager.currentPage.coerceIn(0, faces.lastIndex)]
    var draft by rememberSaveable { mutableStateOf<Style?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Face?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(faces.size) { if (pager.currentPage > faces.lastIndex) pager.scrollToPage(faces.lastIndex) }
    BackHandler { when { settings -> settings = false; draft != null -> draft = null; else -> onClose() } }
    SecondaryTheme {
    CompositionLocalProvider(LocalStatic provides true) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).clickable(
            interactionSource = null, indication = null, onClick = {}).safeDrawingPadding()) {
            val wide = maxWidth > maxHeight
            AnimatedContent(when { settings -> 2; draft != null -> 1; else -> 0 },
                transitionSpec = {
                    (fadeIn(tween(230)) + scaleIn(tween(290), .91f)) togetherWith
                        (fadeOut(tween(160)) + scaleOut(tween(240), 1.08f))
                }, label = "自定义") { mode ->
                when (mode) {
                    2 -> Options(prefs, { settings = false }, navigate)
                    1 -> {
                        val style = draft ?: prefs[selected]
                        Customize(style, now, wide, { draft = it }, { draft = null }) {
                            prefs.save(style)
                            apply(style.face)
                        }
                    }
                    else -> Column(Modifier.fillMaxSize().padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween,
                            Alignment.CenterVertically) {
                            ChoiceIcon(false, onClose) { SubIcon(Icons.Rounded.Close, "取消") }
                            Text(selected.title, color = Color.White, fontWeight = FontWeight.Bold)
                            ChoiceIcon(false, { settings = true }) { SubIcon(Icons.Rounded.Settings, "设置") }
                        }
                        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = this@BoxWithConstraints.maxWidth * if (wide) .2f else .11f),
                            pageSpacing = 16.dp) { index ->
                            val f = faces[index]
                            var pullY by remember(f) { mutableFloatStateOf(0f) }
                            var pullJob by remember(f) { mutableStateOf<Job?>(null) }
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Box(Modifier.graphicsLayer {
                                    val distance = abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                                    scaleX = 1f - distance * .12f
                                    scaleY = scaleX
                                    val lift = (-pullY / 320.dp.toPx()).coerceIn(0f, .5f)
                                    alpha = (1f - distance * .61f) * (1f - lift)
                                    translationY = pullY
                                }.aspectRatio(if (wide) 2.1f else .55f).clip(RoundedCornerShape(22.dp))
                                    .border(1.dp, Color.White.copy(.25f), RoundedCornerShape(22.dp)).clickable { apply(f) }
                                    .then(if (index == pager.currentPage) Modifier.pointerInput(f, faces.size) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            var total = Offset.Zero
                                            var vertical = false
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (change.isConsumed && !vertical) break
                                                if (!change.isConsumed) total += change.positionChange()
                                                if (!vertical) {
                                                    if (abs(total.y) > viewConfiguration.touchSlop && abs(total.y) > abs(total.x) * 1.2f) vertical = true
                                                    else if (abs(total.x) > viewConfiguration.touchSlop) break
                                                }
                                                if (vertical) {
                                                    change.consume()
                                                    pullJob?.cancel()
                                                    pullY = total.y.coerceAtMost(0f)
                                                }
                                                if (!change.pressed) {
                                                    if (vertical && total.y < -56.dp.toPx()) {
                                                        if (faces.size > 1) deleteTarget = f
                                                        else Toast.makeText(context, "至少保留一个样式", Toast.LENGTH_SHORT).show()
                                                    }
                                                    break
                                                }
                                            }
                                            if (pullY != 0f) pullJob = scope.launch {
                                                animate(pullY, 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> pullY = v }
                                            }
                                        }
                                    } else Modifier)) {
                                    ClockFace(now, prefs[f])
                                }
                            }
                        }
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Choice("自定义") { draft = prefs[selected] }
                            Choice("使用此样式", true) { apply(selected) }
                        }
                    }
                }
            }
            val target = deleteTarget
            if (target != null) SubDialog(visible = true, title = "删除样式", confirmLabel = "删除", dismissLabel = "取消",
                confirmPrimary = false, message = "确定删除「${target.title}」？删除后可在设置中恢复。",
                onConfirm = {
                    val index = faces.indexOf(target)
                    if (prefs.delete(target)) {
                        val remain = prefs.faces
                        scope.launch { pager.scrollToPage(index.coerceIn(0, remain.lastIndex)) }
                        Toast.makeText(context, "已删除「${target.title}」，可在设置中恢复", Toast.LENGTH_SHORT).show()
                    }
                    deleteTarget = null
                }, onDismiss = { deleteTarget = null })
        }
    }
}
}

@Composable
internal fun AlbumEditor(prefs: Preferences, now: LocalDateTime, onClose: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(prefs.album) }
    var colorEdit by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                draft = draft.copy(photo = uri.toString())
            } catch (_: SecurityException) {
                Toast.makeText(context, "无法保存图片访问权限，请换一张本地图片", Toast.LENGTH_SHORT).show()
            }
        }
    }
    SecondaryTheme {
        CompositionLocalProvider(LocalStatic provides true) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).clickable(
                interactionSource = null, indication = null, onClick = {}).safeDrawingPadding()) {
                val wide = maxWidth > maxHeight
                Column(Modifier.fillMaxSize().padding(vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween,
                        Alignment.CenterVertically) {
                        ChoiceIcon(false, onClose) { SubIcon(Icons.Rounded.Close, "取消修改") }
                        Text("图片背景", color = Color.White, fontWeight = FontWeight.Bold)
                        ChoiceIcon(true, { prefs.saveAlbum(draft); onClose() }) { SubIcon(Icons.Rounded.Check, "保存") }
                    }
                    @Composable fun preview(modifier: Modifier) {
                        Box(modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.aspectRatio(2.12f).clip(RoundedCornerShape(18.dp))
                                .border(1.dp, Color.White.copy(.75f), RoundedCornerShape(18.dp))) {
                                Album(now, draft)
                            }
                        }
                    }
                    @Composable fun controls(modifier: Modifier) {
                        Column(modifier.padding(horizontal = 12.dp).verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("图片", color = Sage)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Choice("选择图片") { picker.launch(arrayOf("image/*")) }
                                if (draft.photo.isNotBlank()) Choice("使用默认图片") { draft = draft.copy(photo = "") }
                            }
                            Text(if (draft.photo.isBlank()) "当前使用内置冰川图片" else "当前使用自定义图片",
                                color = Color.LightGray, fontSize = 13.sp)
                            Text("字体", color = Sage)
                            Letter.entries.forEach { font ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(if (font == draft.font) Color(0xFF223348) else Color(0xFF242625))
                                    .clickable { draft = draft.copy(font = font) }.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    ChoiceMark(draft.font == font)
                                    Text(font.title, color = Color.White)
                                    CompositionLocalProvider(LocalStyle provides LocalStyle.current.copy(font = font)) {
                                        Digits("9:41", Color.White, Modifier.size(84.dp, 36.dp))
                                    }
                                }
                            }
                            Text("颜色", color = Sage)
                            ColorRow("时钟颜色", Color(draft.color), draft.color != 0xFFFFFFFF.toInt()) { colorEdit = true }
                            Text("位置", color = Sage)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AlbumPosition.entries.forEach { pos ->
                                    Choice(pos.title, pos == draft.position) { draft = draft.copy(position = pos) }
                                }
                            }
                            Choice("恢复默认样式") { draft = AlbumStyle() }
                        }
                    }
                    if (wide) Row(Modifier.fillMaxSize()) {
                        preview(Modifier.weight(1.6f).fillMaxHeight())
                        controls(Modifier.weight(1f).fillMaxHeight())
                    } else Column(Modifier.fillMaxSize()) {
                        preview(Modifier.fillMaxWidth().heightIn(max = 210.dp))
                        controls(Modifier.fillMaxWidth().weight(1f))
                    }
                }
                if (colorEdit) ColorPickerDialog("时钟颜色", Color(draft.color),
                    onDismiss = { colorEdit = false },
                    onConfirm = { draft = draft.copy(color = it.toArgb()); colorEdit = false })
            }
        }
    }
}

@Composable
private fun Customize(style: Style, now: LocalDateTime, wide: Boolean, update: (Style) -> Unit,
                      cancel: () -> Unit, save: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var colorEdit by remember { mutableStateOf<Pair<String, Color>?>(null) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                update(style.copy(photo = uri.toString()))
            } catch (_: SecurityException) {
                Toast.makeText(context, "无法保存图片访问权限，请换一张本地图片", Toast.LENGTH_SHORT).show()
            }
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            ChoiceIcon(false, cancel) { SubIcon(Icons.Rounded.Close, "取消修改") }
            Tabs(listOf("样式", "颜色", "字体", "控件"), tab, Modifier.weight(1f).padding(horizontal = 8.dp)) { tab = it }
            ChoiceIcon(true, save) { SubIcon(Icons.Rounded.Check, "保存并使用") }
        }
        @Composable fun preview(modifier: Modifier) {
            Box(modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.aspectRatio(2.12f).clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color.White.copy(.75f), RoundedCornerShape(18.dp))) {
                    Crossfade(style, animationSpec = tween(175), label = "样式预览") { ClockFace(now, it) }
                }
            }
        }
        @Composable fun choices(modifier: Modifier) {
            Column(modifier.padding(horizontal = 12.dp).verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when(tab) {
                    0 -> {
                        Text(style.face.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Toggle("12 小时制", style.twelve) { update(style.copy(twelve = !style.twelve)) }
                        Toggle("显示秒数 / 秒针", style.seconds) { update(style.copy(seconds = !style.seconds)) }
                        if (style.left == null || Panel.Tile in listOf(style.left, style.right)) {
                            Toggle("日期信息", style.date) { update(style.copy(date = !style.date)) }
                        }
                        Choice("重置为默认样式") { update(Style(style.face)) }
                    }
                    1 -> {
                        Text("配色", color = Color.White)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            schemes.forEachIndexed { i, scheme ->
                                Box(Modifier.size(43.dp).clip(CircleShape).background(scheme.bg).border(
                                    if (style.palette == i) 2.dp else 1.dp,
                                    if (style.palette == i) Color.White else Color.Gray, CircleShape)
                                    .clickable { update(style.copy(palette = i, customBg = null, customInk = null, customAccent = null)) },
                                    contentAlignment = Alignment.Center) {
                                    Text("12", color = scheme.fg, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                        Text("自定义颜色", color = Color(0xFF9A9A9A), fontSize = 13.sp)
                        ColorRow("背景", style.colors.bg, style.customBg != null) { colorEdit = "背景" to style.colors.bg }
                        ColorRow("文字", style.colors.fg, style.customInk != null) { colorEdit = "文字" to style.colors.fg }
                        ColorRow("强调色", style.colors.accent, style.customAccent != null) { colorEdit = "强调色" to style.colors.accent }
                        if (style.customBg != null || style.customInk != null || style.customAccent != null)
                            Choice("恢复默认配色") { update(style.copy(customBg = null, customInk = null, customAccent = null)) }
                    }
                    2 -> Letter.entries.forEach { font ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (font == style.font) Color(0xFF223348) else Color(0xFF242625))
                            .clickable { update(style.copy(font = font)) }.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            val ink = Color.White
                            ChoiceMark(style.font == font)
                            Text(font.title, color = ink)
                            CompositionLocalProvider(LocalStyle provides style.copy(font = font)) {
                                Digits("9:41", ink, Modifier.size(84.dp, 36.dp))
                            }
                        }
                    }
                    3 -> {
                        val panels = listOf(style.left, style.right)
                        if (style.left != null) {
                            var right by rememberSaveable { mutableStateOf(false) }
                            Tabs(listOf("左 / 上", "右 / 下"), if (right) 1 else 0, Modifier.fillMaxWidth()) { right = it == 1 }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Panel.entries.forEach { panel ->
                                    Choice(panel.title, panel == if (right) style.right else style.left) {
                                        update(if (right) style.copy(right = panel) else style.copy(left = panel))
                                    }
                                }
                            }
                        } else {
                            Toggle("日期信息", style.date) { update(style.copy(date = !style.date)) }
                            Toggle("显示秒数 / 秒针", style.seconds) { update(style.copy(seconds = !style.seconds)) }
                        }
                        if (Panel.Tile in panels || style.face in listOf(Face.Digital, Face.Ocean, Face.Night))
                            Toggle("本机电量", style.battery) { update(style.copy(battery = !style.battery)) }
                        if (Panel.Avatar in panels) {
                            Field("名字", style.name, 16) { update(style.copy(name = it)) }
                            Choice("选择头像") { picker.launch(arrayOf("image/*")) }
                        }
                        if (Panel.Agenda in panels) Field("今日安排", style.memo, 80) { update(style.copy(memo = it)) }
                        if (Panel.Sign in panels) {
                            Field("欢迎语", style.greeting, 36) { update(style.copy(greeting = it)) }
                            Field("三个站号，用空格分隔", style.codes, 12) { update(style.copy(codes = it)) }
                        }
                        if (Panel.Arrow in panels) FlowRow {
                            symbols.forEachIndexed { i, icon ->
                                IconButton({ update(style.copy(symbol = i)) }) {
                                    SubIcon(icon, "方向图标 ${i+1}", tint = if (style.symbol == i) Sage else Color.Gray)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (wide) Row(Modifier.fillMaxSize()) {
            preview(Modifier.weight(1.6f).fillMaxHeight())
            key(tab) { choices(Modifier.weight(1f).fillMaxHeight()) }
        } else Column(Modifier.fillMaxSize()) {
            preview(Modifier.fillMaxWidth().heightIn(max = 210.dp))
            key(tab) { choices(Modifier.fillMaxWidth().weight(1f)) }
        }
        val editing = colorEdit
        if (editing != null) ColorPickerDialog("${editing.first}颜色", editing.second,
            onDismiss = { colorEdit = null },
            onConfirm = { picked ->
                val argb = picked.toArgb()
                update(when (editing.first) {
                    "背景" -> style.copy(customBg = argb)
                    "文字" -> style.copy(customInk = argb)
                    else -> style.copy(customAccent = argb)
                })
                colorEdit = null
            })
    }
}

@Composable
private fun Field(name: String, value: String, limit: Int, change: (String) -> Unit) {
    ChoiceInput(name, value, 3) { change(it.take(limit)) }
}

@Composable
private fun ColorRow(label: String, color: Color, custom: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF1D211F))
        .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Color(0xFFE8E8E8), fontSize = 16.sp)
            if (custom) Text("已自定义", color = Sage, fontSize = 12.sp)
        }
        Box(Modifier.size(34.dp).clip(CircleShape).background(color)
            .border(1.dp, Color.White.copy(.35f), CircleShape))
    }
}

private fun hsvColor(hue: Float, sat: Float, value: Float): Color =
    Color(android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))

private fun colorHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv
}

private val colorSwatches = listOf(
    Color(0xFFFFFFFF), Color(0xFFE8E4DE), Color(0xFFFFDE93), Color(0xFFB4C9AA), Color(0xFF6EC6FF), Color(0xFF3A8DFF),
    Color(0xFF000000), Color(0xFF1F1F1F), Color(0xFF71618D), Color(0xFF033F40), Color(0xFF361719), Color(0xFFFF4D51)
)
private val hueStops = listOf(Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF),
    Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000))

@Composable
private fun ColorPickerDialog(title: String, initial: Color, onDismiss: () -> Unit, onConfirm: (Color) -> Unit) {
    val start = remember(initial) { colorHsv(initial) }
    var hue by remember(initial) { mutableFloatStateOf(start[0]) }
    var sat by remember(initial) { mutableFloatStateOf(start[1]) }
    var value by remember(initial) { mutableFloatStateOf(start[2]) }
    val color = hsvColor(hue, sat, value)
    SubDialog(visible = true, title = title, confirmLabel = "应用", dismissLabel = "取消", confirmPrimary = true,
        onConfirm = { onConfirm(color) }, onDismiss = onDismiss) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 300.dp) Row(verticalAlignment = Alignment.CenterVertically) {
                SvPanel(hue, sat, value, Modifier.size(136.dp)) { s, v -> sat = s; value = v }
                Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorPreview(color)
                    HueBar(hue, Modifier.fillMaxWidth()) { hue = it }
                    Swatches(color) { picked -> val h = colorHsv(picked); hue = h[0]; sat = h[1]; value = h[2] }
                }
            } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SvPanel(hue, sat, value, Modifier.fillMaxWidth().height(150.dp)) { s, v -> sat = s; value = v }
                HueBar(hue, Modifier.fillMaxWidth()) { hue = it }
                ColorPreview(color)
                Swatches(color) { picked -> val h = colorHsv(picked); hue = h[0]; sat = h[1]; value = h[2] }
            }
        }
    }
}

@Composable
private fun ColorPreview(color: Color) {
    Box(Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(15.dp)).background(color)
        .border(1.dp, Color.White.copy(.22f), RoundedCornerShape(15.dp)))
}

@Composable
private fun SvPanel(hue: Float, sat: Float, value: Float, modifier: Modifier, onChange: (Float, Float) -> Unit) {
    Canvas(modifier.clip(RoundedCornerShape(18.dp)).pointerInput(Unit) {
        val r = minOf(size.width, size.height) * .06f
        val w = size.width - 2 * r
        val h = size.height - 2 * r
        fun update(pos: Offset) = onChange(((pos.x - r) / w).coerceIn(0f, 1f), (1f - (pos.y - r) / h).coerceIn(0f, 1f))
        awaitEachGesture {
            val down = awaitFirstDown()
            update(down.position)
            down.consume()
            drag(down.id) { change ->
                update(change.position)
                change.consume()
            }
        }
    }) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, hsvColor(hue, 1f, 1f))))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val r = size.minDimension * .06f
        val cx = r + sat.coerceIn(0f, 1f) * (size.width - 2 * r)
        val cy = r + (1f - value.coerceIn(0f, 1f)) * (size.height - 2 * r)
        drawCircle(Color.Black.copy(.35f), r * 1.35f, Offset(cx, cy))
        drawCircle(Color.White, r, Offset(cx, cy))
    }
}

@Composable
private fun HueBar(hue: Float, modifier: Modifier, onChange: (Float) -> Unit) {
    Canvas(modifier.height(34.dp).pointerInput(Unit) {
        val pad = 10.dp.toPx()
        val usable = size.width - 2 * pad
        fun update(x: Float) = onChange(((x - pad) / usable).coerceIn(0f, 1f) * 360f)
        awaitEachGesture {
            val down = awaitFirstDown()
            update(down.position.x)
            down.consume()
            drag(down.id) { change ->
                update(change.position.x)
                change.consume()
            }
        }
    }) {
        val pad = 10.dp.toPx()
        val barH = 24.dp.toPx()
        val top = (size.height - barH) / 2
        drawRoundRect(Brush.horizontalGradient(hueStops), Offset(pad, top),
            Size(size.width - 2 * pad, barH), CornerRadius(barH / 2))
        val cx = pad + (hue / 360f).coerceIn(0f, 1f) * (size.width - 2 * pad)
        drawCircle(Color.Black.copy(.45f), 11.dp.toPx(), Offset(cx, size.height / 2))
        drawCircle(Color.White, 8.dp.toPx(), Offset(cx, size.height / 2))
    }
}

@Composable
private fun Swatches(selected: Color, onPick: (Color) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        colorSwatches.forEach { swatch ->
            val active = swatch.toArgb() == selected.toArgb()
            Box(Modifier.size(26.dp).clip(CircleShape).background(swatch)
                .border(if (active) 2.dp else 1.dp, if (active) Color.White else Color.White.copy(.28f), CircleShape)
                .clickable { onPick(swatch) })
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, change: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF1D211F))
        .clickable(onClick = change).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Color(0xFFE8E8E8))
        ChoiceSwitch(on, change)
    }
}

@Composable
internal fun Options(prefs: Preferences, close: () -> Unit, navigate: (Page) -> Unit) {
    val context = LocalContext.current
    val media = LocalPlayback.current
    var scenes by rememberSaveable { mutableStateOf(false) }
    if (scenes) {
        BackHandler { scenes = false }
        WeatherGallery { scenes = false }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 580.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChoiceIcon(false, close) { SubIcon(Icons.Rounded.Close, "关闭设置") }
                Text("设置", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            }
            Toggle("屏幕常亮", prefs.keep, prefs::toggleKeep)
            Toggle("夜间调暗    22:00 – 07:00", prefs.dim, prefs::toggleDim)
            Text("音乐与通知", color = Sage)
            Text("通知使用权用于连接系统播放器和显示新通知。消息只在前台显示，不保存、不上传。", color = Color.LightGray)
            Choice(if (media.allowed) "已授权 · 管理通知使用权" else "授予通知使用权", true) { requestMedia(context) }
            Toggle("全屏通知", prefs.notices, prefs::toggleNotices)
            Choice("预览通知动画") {
                Notices.current = Notice("standplay-preview", "Glance",
                    context.applicationInfo.loadIcon(context.packageManager).toBitmap(240, 240),
                    "Glance", "这是一条通知动效预览")
            }
            if (prefs.notices) {
                Toggle("显示发送者与正文", prefs.details, prefs::toggleDetails)
                Toggle("前台请求隐藏系统横幅", prefs.hush, prefs::toggleHush)
                Text("此请求可能同时静音、关闭振动。部分系统仍会显示横幅。离开应用即撤销请求。", color = Color.LightGray)
            }
            Text("小组件", color = Sage)
            Choice("预览天气动效") { scenes = true }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("天气","股市","喝水","本机电量","设备电量","录音机").forEachIndexed { i, label ->
                    Choice(label) { navigate(widgets[i]) }
                }
            }
            if (prefs.deleted.isNotEmpty()) {
                Text("样式", color = Sage)
                Choice("恢复已删除的样式（${prefs.deleted.size}）") {
                    prefs.restoreFaces()
                    Toast.makeText(context, "已恢复已删除的样式", Toast.LENGTH_SHORT).show()
                }
            }
            Text("Glance v1.0 正式版 · 饮水记录与录音保存在本机。", color = Color.Gray)
        }
    }
}
