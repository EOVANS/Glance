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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import kotlin.math.abs

@Composable
internal fun Editor(prefs: Preferences, face: Face, now: LocalDateTime, onClose: () -> Unit,
                    apply: (Face) -> Unit, navigate: (Page) -> Unit) {
    val faces = prefs.faces
    val paused = LocalStatic.current
    val pager = rememberPagerState(faces.indexOf(face).coerceAtLeast(0)) { faces.size }
    val selected = faces[pager.currentPage.coerceIn(0, faces.lastIndex)]
    val stableTime = remember(now.toLocalDate(), now.hour, now.minute) { now }
    fun previewTime(style: Style) = if (style.face == Face.Dial || style.left == Panel.Dial ||
        style.right == Panel.Dial) now else stableTime
    var draft by rememberSaveable { mutableStateOf<Style?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var widget by rememberSaveable { mutableStateOf<Page?>(null) }
    var addStyle by rememberSaveable { mutableStateOf(false) }
    var jumpFace by remember { mutableStateOf<Face?>(null) }
    var deleteTarget by remember { mutableStateOf<Face?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(faces.size) { if (pager.currentPage > faces.lastIndex) pager.scrollToPage(faces.lastIndex) }
    LaunchedEffect(faces, jumpFace) {
        val target = jumpFace ?: return@LaunchedEffect
        val index = faces.indexOf(target)
        if (index >= 0) pager.scrollToPage(index)
        jumpFace = null
    }
    val mode = when { settings -> 2; draft != null -> 1; addStyle -> 3; else -> 0 }
    val pages = pageTransition(mode, 0, mode != 0 && widget == null, prefs.predictiveBack, "自定义") {
        when (mode) {
            1 -> draft = null
            2 -> settings = false
            3 -> addStyle = false
        }
    }
    GlentenUi(prefs.appearance) {
    CompositionLocalProvider(LocalStatic provides true, LocalBackEnabled provides (widget == null)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(ui.background).clickable(
            interactionSource = null, indication = null, onClick = {}).secondaryInsets()) {
            val wide = maxWidth > maxHeight
            pages.AnimatedContent(transitionSpec = {
                if (targetState == 0) {
                    returnLayers()
                } else {
                    (fadeIn(tween(175)) + scaleIn(spring(.88f, 420f), .945f)) togetherWith
                        (fadeOut(tween(160)) + scaleOut(spring(.94f, 550f), 1.045f))
                }
            }) { page ->
                PageLayer {
                when (page) {
                    2 -> Options(prefs, { settings = false }) { target ->
                        if (target in widgets) widget = target else navigate(target)
                    }
                    1 -> {
                        val style = draft ?: prefs[selected]
                        CompositionLocalProvider(LocalStatic provides (paused || (style.face.motion == null && style.face != Face.Video))) {
                            Customize(style, previewTime(style), wide, { draft = it }, { draft = null }) {
                                prefs.save(style)
                                apply(style.face)
                            }
                        }
                    }
                    3 -> StyleLibrary(prefs, stableTime, onClose = { addStyle = false }, onPick = { f ->
                        val added = prefs.add(f)
                        addStyle = false
                        jumpFace = f
                        if (added) Toast.makeText(context, tr("已添加「${f.title}」", "Added \"${f.title}\"", "「${f.title}」を追加しました"), Toast.LENGTH_SHORT).show()
                    })
                    else -> EdgePage(Modifier.fillMaxSize(), header = {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween,
                            Alignment.CenterVertically) {
                            ChoiceIcon(false, onClose) { SubIcon(Icons.Rounded.Close, tr("取消", "Cancel", "キャンセル")) }
                            UiText(selected.title, color = ui.ink, fontWeight = FontWeight.Bold)
                            ChoiceIcon(false, { settings = true }) { SubIcon(Icons.Rounded.Settings, tr("设置", "Settings", "設定")) }
                        }
                    }) { insets ->
                        Column(Modifier.fillMaxSize().padding(insets).navigationBottom().padding(bottom = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = this@BoxWithConstraints.maxWidth * if (wide) .2f else .11f),
                                key = { faces[it] }, pageSpacing = 16.dp,
                                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = spring(.91f, 455f))) { index ->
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
                                        .border(1.dp, ui.ink.copy(.25f), RoundedCornerShape(22.dp)).clickable { apply(f) }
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
                                                            else Toast.makeText(context, tr("至少保留一个样式", "Keep at least one style", "スタイルは最低1つ必要です"), Toast.LENGTH_SHORT).show()
                                                        }
                                                        break
                                                    }
                                                }
                                                if (pullY != 0f) pullJob = scope.launch {
                                                    animate(pullY, 0f, animationSpec = spring(dampingRatio = .86f, stiffness = 430f)) { v, _ -> pullY = v }
                                                }
                                            }
                                        } else Modifier)) {
                                        CompositionLocalProvider(LocalStatic provides
                                            (paused || (f.motion == null && f != Face.Video) || pager.isScrollInProgress || index != pager.settledPage)) {
                                            ClockFace(previewTime(prefs[f]), prefs[f])
                                        }
                                    }
                                }
                            }
                            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Choice(tr("自定义", "Customize", "カスタマイズ")) { draft = prefs[selected] }
                                Choice(tr("使用此样式", "Use this style", "このスタイルを使う"), true) { apply(selected) }
                                Choice(tr("添加样式", "Add style", "スタイルを追加")) { addStyle = true }
                            }
                        }
                    }
                }
                }
            }
            val target = deleteTarget
            if (target != null) SubDialog(visible = true, title = tr("删除样式", "Delete style", "スタイルを削除"),
                confirmLabel = tr("删除", "Delete", "削除"), dismissLabel = tr("取消", "Cancel", "キャンセル"),
                confirmPrimary = false, message = tr("确定删除「${target.title}」？删除后可在「添加样式」或设置中恢复。",
                    "Delete \"${target.title}\"? You can add it back via \"Add style\" or Settings.",
                    "「${target.title}」を削除しますか？「スタイルを追加」または設定から戻せます。"),
                onConfirm = {
                    val index = faces.indexOf(target)
                    if (prefs.delete(target)) {
                        val remain = prefs.faces
                        scope.launch { pager.scrollToPage(index.coerceIn(0, remain.lastIndex)) }
                        Toast.makeText(context, tr("已删除「${target.title}」，可在「添加样式」中恢复", "Deleted \"${target.title}\"; add it back via \"Add style\"", "「${target.title}」を削除しました。「スタイルを追加」から戻せます"), Toast.LENGTH_SHORT).show()
                    }
                    deleteTarget = null
                }, onDismiss = { deleteTarget = null })
        }
    }
        SettingsWidget(widget, prefs, now, dismiss = { widget = null }, edit = {
            widget = null
            settings = false
        })
    }
}

// Keep the settings list mounted below the full-screen widget, including its scroll position.
@Composable
private fun SettingsWidget(page: Page?, prefs: Preferences, now: LocalDateTime,
                           dismiss: () -> Unit, edit: () -> Unit) {
    val overlay = pageTransition(page, null, page != null, prefs.predictiveBack, "设置小组件", dismiss)
    val shade by overlay.animateFloat(transitionSpec = { tween(BackMillis) }, label = "遮罩") {
        if (it == null) 0f else UnderlayDim
    }
    if (overlay.currentState != null || overlay.targetState != null) {
        Spacer(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = shade)) }
            .clickable(interactionSource = null, indication = null, onClick = {}))
    }
    overlay.AnimatedVisibility({ it != null },
        enter = slideInHorizontally(spring(.93f, 340f)) { it / 3 } + fadeIn(tween(265)),
        exit = returnExit()) {
        val item = overlay.currentState ?: overlay.targetState ?: return@AnimatedVisibility
        PageLayer {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onLongPress = { edit() }) }
                .pointerInput(item) {
                    var dy = 0f
                    detectVerticalDragGestures(onDragStart = { dy = 0f }, onDragEnd = {
                        if (abs(dy) > 42.dp.toPx() && (item != Page.Weather || dy > 0)) dismiss()
                    }) { change, delta -> change.consume(); dy += delta }
                }) {
                Widget(item, now, active = !LocalStatic.current && page == item)
            }
        }
    }
}

@Composable
private fun StyleLibrary(prefs: Preferences, now: LocalDateTime, onClose: () -> Unit, onPick: (Face) -> Unit) {
    EdgePage(Modifier.fillMaxSize(), header = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            ChoiceIcon(false, onClose) { SubIcon(Icons.Rounded.Close, tr("返回", "Back", "戻る")) }
            UiText(tr("添加样式", "Add style", "スタイルを追加"), color = ui.ink, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(42.dp))
        }
    }) { insets ->
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = insets.calculateTopPadding() + 8.dp,
                bottom = navigationSafeArea.asPaddingValues().calculateBottomPadding() + 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { UiText(tr("从样式库中自由选择要加入预览廊的样式，已添加的样式会直接定位。",
                "Choose freely from the style library to add to the carousel; styles already added are located directly.",
                "スタイルライブラリから自由に選んで追加できます。追加済みのスタイルはそのまま移動します。"), color = ui.note, fontSize = 13.sp)
            }
            items(Face.entries.chunked(2), key = { it.first().name }) { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { f ->
                        val added = f in prefs.faces
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(ui.surface)
                            .clickable { onPick(f) }.padding(8.dp)) {
                            Box(Modifier.fillMaxWidth().aspectRatio(2.12f).clip(RoundedCornerShape(16.dp))
                                .border(1.dp, ui.ink.copy(.18f), RoundedCornerShape(16.dp))) {
                                CompositionLocalProvider(LocalStatic provides true) { ClockFace(now, prefs[f]) }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp),
                                Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                UiText(f.title, color = ui.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                UiText(if (added) tr("已添加", "Added", "追加済み") else tr("添加", "Add", "追加"), color = if (added) ui.note else ui.accent, fontSize = 13.sp)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun AlbumEditor(prefs: Preferences, now: LocalDateTime, onClose: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(prefs.album) }
    var colorEdit by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberMediaPicker(ImportKind.Photo, busy, { busy = it }) { photo, clip ->
        draft = draft.copy(photo = photo, live = clip, playLive = true)
    }
    val companion = rememberMediaPicker(ImportKind.Companion, busy, { busy = it }) { _, clip ->
        draft = draft.copy(live = clip, playLive = true)
    }
    val paused = LocalStatic.current
    GlentenUi(prefs.appearance) {
        CompositionLocalProvider(LocalStatic provides true) {
            BoxWithConstraints(Modifier.fillMaxSize().background(ui.background).clickable(
                interactionSource = null, indication = null, onClick = {}).secondaryInsets()) {
                val wide = maxWidth > maxHeight
                EdgePage(Modifier.fillMaxSize(), header = {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween,
                        Alignment.CenterVertically) {
                        ChoiceIcon(false, onClose) { SubIcon(Icons.Rounded.Close, tr("取消修改", "Cancel changes", "変更をキャンセル")) }
                        UiText(tr("图片背景", "Photo background", "画像の背景"), color = ui.ink, fontWeight = FontWeight.Bold)
                        ChoiceIcon(true, { prefs.saveAlbum(draft); onClose() }, enabled = !busy) { SubIcon(Icons.Rounded.Check, tr("保存", "Save", "保存")) }
                    }
                }) { insets ->
                    @Composable fun preview(modifier: Modifier) {
                        Box(modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.aspectRatio(2.12f).clip(RoundedCornerShape(18.dp))
                                .border(1.dp, ui.ink.copy(.75f), RoundedCornerShape(18.dp))) {
                                CompositionLocalProvider(LocalStatic provides paused) { Album(now, draft) }
                            }
                        }
                    }
                    @Composable fun controls(modifier: Modifier) {
                        val scroll = rememberScrollState()
                        Column(modifier.padding(horizontal = 12.dp).graphicsLayer().verticalScroll(scroll)
                            .then(if (wide) Modifier.padding(insets) else Modifier).navigationBottom()
                            .padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            UiText(tr("图片", "Picture", "画像"), color = ui.accent)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Choice(tr("选择图片或实况", "Photo or Motion Photo", "写真・モーションフォト"), true, enabled = !busy, click = pick)
                                if (draft.photo.isNotBlank()) Choice(tr("默认图片", "Default photo", "標準画像"), enabled = !busy) {
                                    draft = draft.copy(photo = "", live = null, playLive = true)
                                }
                            }
                            if (busy) UiText(tr("正在读取…", "Reading…", "読み込み中…"), color = ui.note)
                            else if (draft.photo.isNotBlank()) {
                                if (draft.live != null) {
                                    Toggle(tr("播放实况", "Play motion", "モーションを再生"), draft.playLive) {
                                        draft = draft.copy(playLive = !draft.playLive)
                                    }
                                    Choice(tr("取消配对", "Unpair video", "動画を解除")) { draft = draft.copy(live = null) }
                                } else {
                                    UiText(tr("当前为静态照片。如实况视频单独保存，可手动配对。", "Still photo. You can pair a separate motion clip.", "静止画です。別の動画をペアにできます。"), color = ui.note, fontSize = 13.sp)
                                    Choice(tr("配对实况视频", "Pair video", "動画をペアにする"), click = companion)
                                }
                            }
                            UiText(tr("字体", "Font", "フォント"), color = ui.accent)
                            Letter.entries.forEach { font ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(if (font == draft.font) ui.selected else ui.surface)
                                    .clickable { draft = draft.copy(font = font) }.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    ChoiceMark(draft.font == font)
                                    UiText(font.title, color = ui.ink)
                                    CompositionLocalProvider(LocalStyle provides LocalStyle.current.copy(font = font)) {
                                        Digits("9:41", ui.ink, Modifier.size(84.dp, 36.dp))
                                    }
                                }
                            }
                            UiText(tr("颜色", "Color", "色"), color = ui.accent)
                            ColorRow(tr("时钟颜色", "Clock color", "時計の色"), Color(draft.color), draft.color != 0xFFFFFFFF.toInt()) { colorEdit = true }
                            UiText(tr("位置", "Position", "位置"), color = ui.accent)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AlbumPosition.entries.forEach { pos ->
                                    Choice(pos.title, pos == draft.position) { draft = draft.copy(position = pos) }
                                }
                            }
                            Choice(tr("恢复默认样式", "Restore default style", "デフォルトに戻す")) { draft = AlbumStyle() }
                        }
                    }
                    if (wide) Row(Modifier.fillMaxSize()) {
                        preview(Modifier.weight(1.6f).fillMaxHeight().padding(insets).navigationBottom())
                        controls(Modifier.weight(1f).fillMaxHeight())
                    } else Column(Modifier.fillMaxSize().padding(insets)) {
                        preview(Modifier.fillMaxWidth().heightIn(max = 210.dp))
                        controls(Modifier.fillMaxWidth().weight(1f))
                    }
                }
                if (colorEdit) ColorPickerDialog(tr("时钟颜色", "Clock color", "時計の色"), Color(draft.color),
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
    var busy by remember { mutableStateOf(false) }
    val chooseVideo = rememberMediaPicker(ImportKind.Video, busy, { busy = it }) { _, clip ->
        update(style.copy(clip = clip, animateBackground = true))
    }
    var colorEdit by remember { mutableStateOf<Pair<String, Color>?>(null) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                update(style.copy(photo = uri.toString()))
            } catch (_: SecurityException) {
                Toast.makeText(context, tr("无法保存图片访问权限，请换一张本地图片", "Cannot keep access to this image; try a local picture", "画像のアクセス権を保持できません。端末内の画像を選んでください"), Toast.LENGTH_SHORT).show()
            }
        }
    }
    EdgePage(Modifier.fillMaxSize(), header = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            ChoiceIcon(false, cancel) { SubIcon(Icons.Rounded.Close, tr("取消修改", "Cancel changes", "変更をキャンセル")) }
            Tabs(listOf(tr("样式", "Style", "スタイル"), tr("颜色", "Color", "色"), tr("字体", "Font", "フォント"), tr("控件", "Widgets", "表示項目")),
                tab, Modifier.weight(1f).padding(horizontal = 8.dp)) { tab = it }
            ChoiceIcon(true, save, enabled = !busy) { SubIcon(Icons.Rounded.Check, tr("保存并使用", "Save and apply", "保存して適用")) }
        }
    }) { insets ->
        @Composable fun preview(modifier: Modifier) {
            Box(modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.aspectRatio(2.12f).clip(RoundedCornerShape(18.dp))
                    .border(1.dp, ui.ink.copy(.75f), RoundedCornerShape(18.dp))) {
                    ClockFace(now, style)
                }
            }
        }
        @Composable fun choices(modifier: Modifier) {
            Column(modifier.padding(horizontal = 12.dp).graphicsLayer().verticalScroll(rememberScrollState())
                .then(if (wide) Modifier.padding(insets) else Modifier).navigationBottom().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when(tab) {
                    0 -> {
                        UiText(style.face.title, color = ui.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        if (style.face == Face.Video) {
                            UiText(if (busy) tr("正在检查视频…", "Checking clip…", "確認中…")
                                else tr("小于 15 秒，静音循环播放", "Under 15 seconds, loops silently", "15秒未満・消音ループ"),
                                color = ui.note, fontSize = 13.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Choice(if (style.clip == null) tr("导入视频", "Import video", "動画を読み込む") else
                                    tr("更换视频", "Replace clip", "動画を変更"), true, enabled = !busy, click = chooseVideo)
                                if (style.clip != null) Choice(tr("移除", "Remove", "削除"), enabled = !busy) { update(style.copy(clip = null)) }
                            }
                        }
                        if (style.face.motion != null || style.face == Face.Video) {
                            Toggle(tr("动态背景", "Animate background", "背景アニメーション"), style.animateBackground) {
                                update(style.copy(animateBackground = !style.animateBackground))
                            }
                            if (style.face.motion != null && style.date && appLang != AppLang.En)
                                Toggle(tr("英文日期", "English date", "英語の日付"), style.englishDate) {
                                    update(style.copy(englishDate = !style.englishDate))
                                }
                        }
                        if (style.face != Face.Prism)
                            Toggle(tr("12 小时制", "12-hour clock", "12時間制"), style.twelve) { update(style.copy(twelve = !style.twelve)) }
                        Toggle(tr("显示秒数 / 秒针", "Show seconds", "秒を表示"), style.seconds) { update(style.copy(seconds = !style.seconds)) }
                        if (style.left == null || Panel.Tile in listOf(style.left, style.right)) {
                            Toggle(tr("日期信息", "Date info", "日付情報"), style.date) { update(style.copy(date = !style.date)) }
                        }
                        Choice(tr("重置为默认样式", "Reset to default style", "デフォルトに戻す")) { update(Style(style.face)) }
                    }
                    1 -> {
                        UiText(tr("配色", "Palette", "配色"), color = ui.ink)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            style.face.palettes.forEachIndexed { i, scheme ->
                                Box(Modifier.size(43.dp).clip(CircleShape).background(scheme.bg).border(
                                    if (style.palette == i) 2.dp else 1.dp,
                                    if (style.palette == i) ui.ink else ui.note, CircleShape)
                                    .clickable { update(style.copy(palette = i, customBg = null, customInk = null, customAccent = null)) },
                                    contentAlignment = Alignment.Center) {
                                    UiText("12", color = scheme.fg, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                        UiText(tr("自定义颜色", "Custom colors", "カスタムカラー"), color = ui.note, fontSize = 13.sp)
                        ColorRow(tr("背景", "Background", "背景"), style.colors.bg, style.customBg != null) { colorEdit = "bg" to style.colors.bg }
                        ColorRow(tr("文字", "Text", "文字"), style.colors.fg, style.customInk != null) { colorEdit = "fg" to style.colors.fg }
                        ColorRow(tr("强调色", "Accent", "アクセント"), style.colors.accent, style.customAccent != null) { colorEdit = "accent" to style.colors.accent }
                        if (style.customBg != null || style.customInk != null || style.customAccent != null)
                            Choice(tr("恢复默认配色", "Restore default colors", "デフォルトの配色に戻す")) { update(style.copy(customBg = null, customInk = null, customAccent = null)) }
                    }
                    2 -> Letter.entries.forEach { font ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (font == style.font) ui.selected else ui.surface)
                            .clickable { update(style.copy(font = font)) }.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            val ink = ui.ink
                            ChoiceMark(style.font == font)
                            UiText(font.title, color = ink)
                            CompositionLocalProvider(LocalStyle provides style.copy(font = font)) {
                                Digits("9:41", ink, Modifier.size(84.dp, 36.dp))
                            }
                        }
                    }
                    3 -> {
                        val panels = listOf(style.left, style.right)
                        if (style.left != null) {
                            var right by rememberSaveable { mutableStateOf(false) }
                            Tabs(listOf(tr("左 / 上", "Left / Top", "左 / 上"), tr("右 / 下", "Right / Bottom", "右 / 下")), if (right) 1 else 0, Modifier.fillMaxWidth()) { right = it == 1 }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Panel.entries.forEach { panel ->
                                    Choice(panel.title, panel == if (right) style.right else style.left) {
                                        update(if (right) style.copy(right = panel) else style.copy(left = panel))
                                    }
                                }
                            }
                        } else {
                            Toggle(tr("日期信息", "Date info", "日付情報"), style.date) { update(style.copy(date = !style.date)) }
                            Toggle(tr("显示秒数 / 秒针", "Show seconds", "秒を表示"), style.seconds) { update(style.copy(seconds = !style.seconds)) }
                        }
                        if (Panel.Tile in panels || style.face in listOf(Face.Digital, Face.Ocean, Face.Night))
                            Toggle(tr("本机电量", "Phone battery", "本体バッテリー"), style.battery) { update(style.copy(battery = !style.battery)) }
                        if (Panel.Avatar in panels) {
                            Field(tr("名字", "Name", "名前"), style.name, 16) { update(style.copy(name = it)) }
                            Choice(tr("选择头像", "Choose avatar", "アバターを選択")) { picker.launch(arrayOf("image/*")) }
                        }
                        if (Panel.Agenda in panels) Field(tr("今日安排", "Today's plan", "今日の予定"), style.memo, 80) { update(style.copy(memo = it)) }
                        if (Panel.Sign in panels) {
                            Field(tr("欢迎语", "Greeting", "ウェルカムメッセージ"), style.greeting, 36) { update(style.copy(greeting = it)) }
                            Field(tr("三个站号，用空格分隔", "Three stop codes, space-separated", "3つの行き先番号（スペース区切り）"), style.codes, 12) { update(style.copy(codes = it)) }
                        }
                        if (Panel.Arrow in panels) FlowRow {
                            symbols.forEachIndexed { i, icon ->
                                IconButton({ update(style.copy(symbol = i)) }) {
                                    SubIcon(icon, tr("方向图标 ${i+1}", "Direction icon ${i+1}", "方向アイコン ${i+1}"), tint = if (style.symbol == i) ui.accent else ui.note)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (wide) Row(Modifier.fillMaxSize()) {
            preview(Modifier.weight(1.6f).fillMaxHeight().padding(insets).navigationBottom())
            key(tab) { choices(Modifier.weight(1f).fillMaxHeight()) }
        } else Column(Modifier.fillMaxSize().padding(insets)) {
            preview(Modifier.fillMaxWidth().heightIn(max = 210.dp))
            key(tab) { choices(Modifier.fillMaxWidth().weight(1f)) }
        }
        val editing = colorEdit
        if (editing != null) ColorPickerDialog(when (editing.first) {
            "bg" -> tr("背景颜色", "Background color", "背景色")
            "fg" -> tr("文字颜色", "Text color", "文字色")
            else -> tr("强调色", "Accent color", "アクセントカラー")
        }, editing.second,
            onDismiss = { colorEdit = null },
            onConfirm = { picked ->
                val argb = picked.toArgb()
                update(when (editing.first) {
                    "bg" -> style.copy(customBg = argb)
                    "fg" -> style.copy(customInk = argb)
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
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ui.surface)
        .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            UiText(label, color = ui.ink, fontSize = 16.sp)
            if (custom) UiText(tr("已自定义", "Customized", "カスタム済み"), color = ui.accent, fontSize = 12.sp)
        }
        Box(Modifier.size(34.dp).clip(CircleShape).background(color)
            .border(1.dp, ui.ink.copy(.35f), CircleShape))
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
    SubDialog(visible = true, title = title, confirmLabel = tr("应用", "Apply", "適用"), dismissLabel = tr("取消", "Cancel", "キャンセル"), confirmPrimary = true,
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
        .border(1.dp, ui.ink.copy(.22f), RoundedCornerShape(15.dp)))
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
                .border(if (active) 2.dp else 1.dp, ui.ink.copy(if (active) 1f else .28f), CircleShape)
                .clickable { onPick(swatch) })
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, change: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ui.surface)
        .clickable(onClick = change).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        UiText(label, Modifier.weight(1f), color = ui.ink)
        ChoiceSwitch(on, change)
    }
}
