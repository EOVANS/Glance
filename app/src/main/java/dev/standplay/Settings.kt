package dev.standplay

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import java.io.File

private enum class Section(val icon: ImageVector?) {
    Screen(Icons.Rounded.LightMode), Notices(Icons.Rounded.Notifications), Widgets(Icons.Rounded.Widgets),
    Styles(Icons.Rounded.Palette), About(Icons.Rounded.Info), Developers(null), Licenses(null);
    val title get() = when (this) {
        Screen -> tr("显示与外观", "Display", "画面と外観")
        Notices -> tr("音乐与通知", "Music & alerts", "音楽と通知")
        Widgets -> tr("小组件", "Widgets", "ウィジェット")
        Styles -> tr("表盘与背景", "Clock faces", "文字盤と背景")
        About -> tr("关于 Glenten", "About Glenten", "Glenten について")
        Developers -> tr("开发人员", "Developers", "開発者")
        Licenses -> tr("开源项目与许可", "Licenses & attribution", "オープンソースとライセンス")
    }
}

@Composable
private fun AboutIcon(onOpen: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val label = Section.Developers.title
    Image(painterResource(R.drawable.launcher_mark), "Glenten", Modifier.size(76.dp)
        .clip(RoundedCornerShape(21.dp)).background(Color(0xFF102C22))
        .semantics { onLongClick(label) { onOpen(); true } }
        .pointerInput(haptics, onOpen) {
            detectTapGestures(onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onOpen()
            })
        })
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(ui.surface), content = content)
}

@Composable
private fun SettingRow(title: String, icon: ImageVector? = null, note: String? = null,
                       checked: Boolean? = null, selected: Boolean = false,
                       arrow: Boolean = checked == null, error: Boolean = false, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(if (selected) ui.selected else Color.Transparent)
        .clickable(role = if (checked == null) Role.Button else Role.Switch, onClick = action)
        .padding(horizontal = 16.dp, vertical = 11.dp).heightIn(min = 30.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) SubIcon(icon, null, Modifier.size(22.dp), tint = if (selected) ui.accent else ui.note)
        Column(Modifier.weight(1f)) {
            SubText(title, color = if (selected) ui.accent else ui.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (note != null) SubText(note, kind = SubTextKind.Summary, color = if (error) ui.error else ui.note)
        }
        if (checked != null) ChoiceSwitch(checked, action)
        else if (error) SubIcon(Icons.Rounded.ErrorOutline, tr("无法访问", "Unreachable", "接続できません"), Modifier.size(20.dp), tint = ui.error)
        else if (arrow) SubIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(20.dp), tint = ui.note)
    }
}

private fun widgetIcon(page: Page): ImageVector = when (page) {
    Page.Weather -> Icons.Rounded.Cloud
    Page.Stocks -> Icons.AutoMirrored.Rounded.ShowChart
    Page.Water -> Icons.Rounded.WaterDrop
    Page.Phone -> BatteryBolt
    Page.Devices -> Icons.Rounded.Headphones
    else -> Icons.Rounded.Mic
}

@Composable
internal fun Options(prefs: Preferences, close: () -> Unit, navigate: (Page) -> Unit) {
    var current by rememberSaveable { mutableStateOf<Section?>(null) }
    var scenes by rememberSaveable { mutableStateOf(false) }
    val gallery = pageTransition(scenes, false, scenes, prefs.predictiveBack, "天气预览") { scenes = false }
    gallery.AnimatedContent(transitionSpec = {
        if (!targetState) returnLayers() else fadeIn(tween(260)) togetherWith fadeOut(tween(240))
    }) { showGallery ->
        PageLayer {
            if (showGallery) WeatherGallery { scenes = false }
            else SettingsPanels(prefs, current, { current = it }, { scenes = true }, close, navigate)
        }
    }
}

@Composable
private fun SettingsPanels(prefs: Preferences, current: Section?, select: (Section?) -> Unit,
                           showGallery: () -> Unit, close: () -> Unit, navigate: (Page) -> Unit) {
    val context = LocalContext.current
    val allowed = LocalPlayback.current.allowed
    val scope = rememberCoroutineScope()
    var upWidgetPicker by remember { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var pendingInstall by remember { mutableStateOf<File?>(null) }
    var webChecking by remember { mutableStateOf(false) }
    var webFailed by remember { mutableStateOf(false) }
    fun startUpdateCheck() {
        if (updateState == UpdateState.Checking) return
        scope.launch {
            updateState = UpdateState.Checking
            updateState = runCatching { fetchLatestRelease() }.fold(
                onSuccess = { info ->
                    if (isNewerVersion(info.version, BuildConfig.VERSION_NAME)) UpdateState.Available(info)
                    else UpdateState.Latest(info.version)
                },
                onFailure = {
                    UpdateState.Error(tr("无法连接 GitHub 检查更新，请检查网络后重试。",
                        "Couldn't reach GitHub to check for updates. Check your connection and try again.",
                        "GitHub に接続して更新を確認できません。ネットワークを確認して再試行してください。"))
                }
            )
        }
    }
    fun startDownload(info: UpdateInfo) {
        scope.launch {
            updateState = UpdateState.Downloading(info, 0)
            runCatching {
                downloadUpdate(context, info) { progress ->
                    updateState = UpdateState.Downloading(info, progress)
                }
            }.onSuccess { file ->
                updateState = UpdateState.Ready(info, file)
                when (installApk(context, file)) {
                    InstallOutcome.Launched -> updateState = UpdateState.Idle
                    InstallOutcome.Permission -> pendingInstall = file
                    InstallOutcome.Failed -> updateState = UpdateState.Error(
                        tr("无法启动安装程序，请稍后重试。", "Couldn't start the installer. Try again later.",
                            "インストーラーを起動できません。しばらくしてから再試行してください。"))
                }
            }.onFailure {
                updateState = UpdateState.Error(tr("下载失败，请检查网络后重试。",
                    "Download failed. Check your connection and try again.", "ダウンロードに失敗しました。ネットワークを確認して再試行してください。"))
            }
        }
    }
    LifecycleResumeEffect(pendingInstall) {
        val file = pendingInstall
        if (file != null && file.exists() && canRequestPackageInstalls(context)) {
            when (installApk(context, file)) {
                InstallOutcome.Launched -> { pendingInstall = null; updateState = UpdateState.Idle }
                InstallOutcome.Permission -> Unit
                InstallOutcome.Failed -> { pendingInstall = null; updateState = UpdateState.Error(
                    tr("无法启动安装程序，请稍后重试。", "Couldn't start the installer. Try again later.",
                        "インストーラーを起動できません。しばらくしてから再試行してください。")) }
            }
        }
        onPauseOrDispose { }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(ui.background)) {
        val wide = maxWidth >= 540.dp && maxWidth > maxHeight
        val section = current ?: Section.Screen
        val aboutChild = section == Section.Developers || section == Section.Licenses
        val selected = if (aboutChild) Section.About else section
        val railWidth = (maxWidth*.31f).coerceIn(184.dp, 252.dp)
        val nested = aboutChild || (!wide && current != null)
        val parent = if (aboutChild) Section.About else null
        val back: () -> Unit = { if (nested) select(parent) else close() }
        val panels = pageTransition(if (wide) section else current, parent, nested, prefs.predictiveBack,
            "设置分栏", back)
        @Composable fun header(title: String, back: (() -> Unit)?) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (back != null) ChoiceIcon(false, back) {
                    SubIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, tr("返回", "Back", "戻る"), tint = ui.ink)
                }
                UiText(title, color = ui.ink, fontSize = if (wide) 21.sp else 25.sp, fontWeight = FontWeight.Bold)
            }
        }
        @Composable fun menu(modifier: Modifier) {
            EdgePage(modifier, header = { header(tr("设置", "Settings", "設定"), close) }) { insets ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).navigationBottom()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SettingsGroup {
                        for (item in Section.entries) {
                            val icon = item.icon ?: continue
                            SettingRow(item.title, icon, selected = wide && item == selected, arrow = !wide) {
                                select(item)
                            }
                        }
                    }
                }
            }
        }
        @Composable fun details(item: Section, modifier: Modifier) {
            EdgePage(modifier, header = {
                header(item.title, if (!wide || item.icon == null) back else null)
            }) { insets ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).navigationBottom()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (item) {
                        Section.Screen -> {
                            SettingsGroup {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SubText(tr("界面模式", "Appearance", "表示モード"), color = ui.ink)
                                    Tabs(Appearance.entries.map { it.title }, prefs.appearance.ordinal, Modifier.fillMaxWidth()) {
                                        prefs.setMode(Appearance.entries[it])
                                    }
                                    SubText(tr("用于设置、引导和编辑器。表盘保留各自的配色。", "Applies to settings, tutorial and editors. Clock faces keep their colors.",
                                        "設定・ガイド・編集画面に適用。文字盤の配色は維持されます。"), kind = SubTextKind.Summary, color = ui.note)
                                }
                            }
                            SettingsGroup {
                                SettingRow(tr("屏幕常亮", "Keep screen on", "画面を常時点灯"), Icons.Rounded.WbSunny,
                                    checked = prefs.keep, action = prefs::toggleKeep)
                                SettingRow(tr("预测返回", "Predictive back", "予測型「戻る」"), Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    tr("从屏幕边缘滑动，预览上一页", "Swipe from the edge to preview the previous page",
                                        "画面の端からスワイプして前の画面をプレビュー"),
                                    checked = prefs.predictiveBack, action = prefs::togglePredictiveBack)
                                SettingRow(tr("夜间调暗", "Dim at night", "夜間に暗くする"), Icons.Rounded.Bedtime,
                                    "22:00 – 07:00  ·  9%", prefs.dim, action = prefs::toggleDim)
                            }
                        }
                        Section.Notices -> {
                            SettingsGroup {
                                SettingRow(tr("通知使用权", "Notification access", "通知アクセス"), Icons.Rounded.Notifications,
                                    if (allowed) tr("已授权", "Granted", "許可済み") else tr("用于连接播放器和显示通知", "Connect your player and show alerts", "音楽と通知に使用")) {
                                    requestMedia(context)
                                }
                                SettingRow(tr("全屏通知", "Full-screen alerts", "全画面通知"), checked = prefs.notices, action = prefs::toggleNotices)
                                if (prefs.notices) {
                                    SettingRow(tr("显示发送者与正文", "Show sender and message", "送信者と本文を表示"),
                                        checked = prefs.details, action = prefs::toggleDetails)
                                    SettingRow(tr("隐藏系统横幅", "Hide system banners", "バナーを非表示"),
                                        note = tr("仅在前台请求。系统可能同时静音或关闭振动。", "Only while open. May also silence sounds or vibration.",
                                            "前面時のみ。消音・振動オフになる場合があります。"), checked = prefs.hush, action = prefs::toggleHush)
                                }
                                SettingRow(tr("预览通知动画", "Preview an alert", "通知をプレビュー"), Icons.Rounded.PlayCircle) {
                                    Notices.current = Notice("standplay-preview", "Glenten",
                                        context.applicationInfo.loadIcon(context.packageManager).toBitmap(240, 240),
                                        "Glenten", tr("这是一条通知动效预览", "Notification preview", "通知のプレビューです"))
                                }
                            }
                        }
                        Section.Widgets -> {
                            SettingsGroup {
                                SettingRow(tr("上滑组件", "Swipe-up widget", "上スワイプのウィジェット"),
                                    widgetIcon(prefs.upWidget),
                                    "${pageTitle(prefs.upWidget)} · " + tr("首页向上滑动时打开", "Opens when swiping up on home", "ホームで上にスワイプすると開きます")) {
                                    upWidgetPicker = true
                                }
                            }
                            SettingsGroup {
                                widgets.forEach { page ->
                                    SettingRow(pageTitle(page), widgetIcon(page)) { navigate(page) }
                                }
                            }
                            SettingsGroup {
                                SettingRow(tr("预览天气动效", "Weather effects", "天気エフェクト"), Icons.Rounded.WbSunny, action = showGallery)
                            }
                        }
                        Section.Styles -> {
                            SettingsGroup {
                                SettingRow(tr("选择或编辑表盘", "Edit clock faces", "文字盤を編集"), Icons.Rounded.Palette,
                                    tr("已启用 ${prefs.faces.size} 款", "${prefs.faces.size} enabled", "${prefs.faces.size} 個使用中"), action = close)
                                if (prefs.deleted.isNotEmpty()) {
                                    SettingRow(tr("恢复已删除的表盘", "Restore hidden faces", "削除した文字盤を復元"),
                                        Icons.Rounded.Restore, "${prefs.deleted.size}", action = prefs::restoreFaces)
                                }
                                SettingRow(tr("图片与实况", "Photos & motion", "写真とモーション"), Icons.Rounded.PhotoLibrary,
                                    tr("打开相册后长按编辑", "Long-press the album to edit", "アルバムを長押しして編集")) { navigate(Page.Album) }
                            }
                            SubText(tr("在「视频时钟」的自定义页面选择短于 15 秒的视频。", "Customize Video clock to choose a clip under 15 seconds.",
                                "ビデオ時計のカスタマイズで15秒未満の動画を選べます。"), kind = SubTextKind.Summary, color = ui.note)
                        }
                        Section.Developers -> DeveloperContent()
                        Section.Licenses -> LicenseContent()
                        Section.About -> {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                AboutIcon { select(Section.Developers) }
                                UiText("Glenten", color = ui.ink, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                                SubText("v${BuildConfig.VERSION_NAME}  ·  ${BuildConfig.VERSION_CODE}", kind = SubTextKind.Value, color = ui.note)
                            }
                            SettingsGroup {
                                SettingRow(tr("重新体验引导", "Replay tutorial", "ガイドを再表示"), Icons.Rounded.TouchApp) {
                                    navigate(Page.Clock)
                                    prefs.showGuide()
                                }
                                SettingRow(tr("检查更新", "Check for updates", "更新を確認"), Icons.Rounded.SystemUpdate,
                                    tr("当前版本 v${BuildConfig.VERSION_NAME}", "Current version v${BuildConfig.VERSION_NAME}",
                                        "現在のバージョン v${BuildConfig.VERSION_NAME}")) { startUpdateCheck() }
                                SettingRow(tr("查看官网", "Visit website", "公式サイトを見る"), Icons.Rounded.Language,
                                    note = when {
                                        webChecking -> tr("正在检查…", "Checking…", "確認中…")
                                        webFailed -> tr("无法访问 glenten.pages.dev", "Can't reach glenten.pages.dev", "glenten.pages.dev に接続できません")
                                        else -> "glenten.pages.dev"
                                    }, error = webFailed, arrow = !webFailed) {
                                    if (!webChecking) scope.launch {
                                        webChecking = true
                                        webFailed = false
                                        val reachable = websiteReachable(WEBSITE_URL)
                                        webChecking = false
                                        if (reachable) {
                                            val opened = runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, WEBSITE_URL.toUri())
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }.isSuccess
                                            if (!opened) webFailed = true
                                        } else webFailed = true
                                        if (webFailed) Toast.makeText(context,
                                            tr("无法访问 glenten.pages.dev", "Can't reach glenten.pages.dev", "glenten.pages.dev に接続できません"),
                                            Toast.LENGTH_SHORT).show()
                                    }
                                }
                                SettingRow(tr("项目主页", "Project on GitHub", "プロジェクト"), Icons.AutoMirrored.Rounded.OpenInNew, "EOVANS / Glenten") {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, PROJECT_URL.toUri())) }
                                }
                                SettingRow(Section.Licenses.title, Icons.Rounded.Code) { select(Section.Licenses) }
                            }
                            SubText(tr("视频与实况照片从本机读取。通知仅在前台显示，不保存、不上传。", "Media stays on this device. Alerts are displayed in the foreground and never stored or uploaded.",
                                "メディアは端末内で処理されます。通知は前面時のみ表示され、保存・送信されません。"), color = ui.note, kind = SubTextKind.Summary)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxSize()) {
            if (wide) menu(Modifier.width(railWidth))
            panels.AnimatedContent(Modifier.weight(1f).fillMaxHeight(),
                transitionSpec = {
                    val child = initialState == Section.Developers || initialState == Section.Licenses
                    if (targetState == null || (targetState == Section.About && child)) {
                        returnLayers()
                    } else {
                        (fadeIn(tween(155)) + slideInHorizontally(spring(.91f, 440f)) { it/12 }) togetherWith fadeOut(tween(95))
                    }
                }) { page ->
                PageLayer {
                    if (page == null) menu(Modifier.fillMaxSize()) else details(page, Modifier.fillMaxSize())
                }
            }
        }
        if (upWidgetPicker) {
            SubDialog(visible = true, title = tr("上滑组件", "Swipe-up widget", "上スワイプのウィジェット"),
                confirmLabel = tr("关闭", "Close", "閉じる"),
                onConfirm = { upWidgetPicker = false }, onDismiss = { upWidgetPicker = false }) {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    widgets.forEach { page ->
                        val active = prefs.upWidget == page
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (active) ui.selected else Color.Transparent)
                            .clickable { prefs.selectUpWidget(page); upWidgetPicker = false }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ChoiceMark(active)
                            SubIcon(widgetIcon(page), null, Modifier.size(20.dp), tint = if (active) ui.accent else ui.note)
                            SubText(pageTitle(page), color = if (active) ui.accent else ui.ink)
                        }
                    }
                }
            }
        }
        val state = updateState
        if (state != UpdateState.Idle) {
            val busy = state is UpdateState.Checking || state is UpdateState.Downloading
            SubDialog(
                visible = true,
                title = tr("检查更新", "Check for updates", "更新を確認"),
                confirmLabel = when (state) {
                    is UpdateState.Available -> tr("下载并安装", "Download & install", "ダウンロードしてインストール")
                    is UpdateState.Ready -> tr("安装", "Install", "インストール")
                    is UpdateState.Checking, is UpdateState.Downloading -> tr("请稍候…", "Please wait…", "お待ちください…")
                    else -> tr("关闭", "Close", "閉じる")
                },
                dismissLabel = when (state) {
                    is UpdateState.Available -> tr("稍后", "Later", "後で")
                    is UpdateState.Ready -> tr("取消", "Cancel", "キャンセル")
                    else -> null
                },
                confirmEnabled = when (state) {
                    is UpdateState.Checking, is UpdateState.Downloading -> false
                    is UpdateState.Available -> state.info.apkUrl != null
                    else -> true
                },
                confirmPrimary = state is UpdateState.Available || state is UpdateState.Ready,
                onConfirm = {
                    when (state) {
                        is UpdateState.Available -> startDownload(state.info)
                        is UpdateState.Ready -> {
                            val file = state.file
                            when (installApk(context, file)) {
                                InstallOutcome.Launched -> { pendingInstall = null; updateState = UpdateState.Idle }
                                InstallOutcome.Permission -> pendingInstall = file
                                InstallOutcome.Failed -> updateState = UpdateState.Error(
                                    tr("无法启动安装程序，请稍后重试。", "Couldn't start the installer. Try again later.",
                                        "インストーラーを起動できません。しばらくしてから再試行してください。"))
                            }
                        }
                        else -> updateState = UpdateState.Idle
                    }
                },
                onDismiss = {
                    if (busy) Unit else { pendingInstall = null; updateState = UpdateState.Idle }
                },
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (state) {
                        UpdateState.Checking -> SubText(tr("正在检查更新…", "Checking for updates…", "更新を確認中…"),
                            kind = SubTextKind.Summary, color = ui.note)
                        is UpdateState.Latest -> SubText(
                            tr("当前已是最新版本 v${BuildConfig.VERSION_NAME}。", "You're on the latest version v${BuildConfig.VERSION_NAME}.",
                                "最新バージョン v${BuildConfig.VERSION_NAME} を使用中です。"),
                            kind = SubTextKind.Summary, color = ui.note)
                        is UpdateState.Error -> SubText(state.message, kind = SubTextKind.Summary, color = ui.ink)
                        is UpdateState.Available -> {
                            SubText(tr("发现新版本 v${state.info.version}", "New version v${state.info.version} is available",
                                "新しいバージョン v${state.info.version} があります"), color = ui.accent)
                            SubText(tr("当前版本 v${BuildConfig.VERSION_NAME}", "Current version v${BuildConfig.VERSION_NAME}",
                                "現在のバージョン v${BuildConfig.VERSION_NAME}"), kind = SubTextKind.Summary, color = ui.note)
                            if (state.info.notes.isNotBlank()) SubText(state.info.notes.trim(), kind = SubTextKind.Summary, color = ui.note)
                            if (state.info.apkUrl == null) SubText(
                                tr("该版本未提供可下载的安装包。", "This release has no downloadable APK.",
                                    "このリリースにはダウンロード可能な APK がありません。"),
                                kind = SubTextKind.Summary, color = ui.error)
                        }
                        is UpdateState.Downloading -> {
                            SubText(tr("正在下载 v${state.info.version}… ${state.progress}%",
                                "Downloading v${state.info.version}… ${state.progress}%",
                                "v${state.info.version} をダウンロード中… ${state.progress}%"),
                                kind = SubTextKind.Summary, color = ui.ink)
                        }
                        is UpdateState.Ready -> {
                            SubText(tr("已下载 v${state.info.version}。", "Downloaded v${state.info.version}.",
                                "v${state.info.version} をダウンロードしました。"), kind = SubTextKind.Summary, color = ui.ink)
                            SubText(tr("如果系统要求，请允许 Glenten 安装未知应用，返回后将自动继续安装。",
                                "If prompted, allow Glenten to install unknown apps; installation continues when you return.",
                                "求められた場合は Glenten に不明なアプリのインストールを許可してください。戻ると自動的に続行します。"),
                                kind = SubTextKind.Summary, color = ui.note)
                        }
                        UpdateState.Idle -> Unit
                    }
                }
            }
        }
    }
}
