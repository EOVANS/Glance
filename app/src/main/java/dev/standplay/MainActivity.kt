package dev.standplay

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appLang = langOf(resources.configuration.locales[0])
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Sage)) {
                Glenten { dim ->
                    window.attributes = window.attributes.apply {
                        screenBrightness = if (dim) .09f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                }
            }
        }
    }
}

internal enum class Page { Clock, Album, Music, Weather, Stocks, Water, Phone, Devices, Recorder }
private enum class EditTarget { Clock, Album }
internal val widgets = listOf(Page.Weather, Page.Stocks, Page.Water, Page.Phone, Page.Devices, Page.Recorder)
internal val Sage = Color(0xFFB4C9AA)

internal data class Screen(val page: Page, val face: Face, val origin: Page = Page.Clock)

// 在图层阶段读取动画值，模糊与缩放逐帧更新而不触发整页重组。
private fun Modifier.homeMotion(drive: () -> Float): Modifier = graphicsLayer {
    val v = drive().coerceIn(0f, 1f)
    scaleX = 1f + v * .10f
    scaleY = scaleX
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val radius = v * 30f * density
        renderEffect = if (radius > .5f) BlurEffect(radius, radius, TileMode.Clamp) else null
    }
}

private fun Modifier.focusBlur(radius: () -> Dp): Modifier = graphicsLayer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val px = radius().toPx()
        renderEffect = if (px > .5f) BlurEffect(px, px, TileMode.Clamp) else null
    }
}

internal fun swipeNeighbor(screen: Screen, horizontal: Boolean, positive: Boolean, faces: List<Face> = Face.entries,
                            upWidget: Page = Page.Weather): Screen? {
    val page = screen.page
    val onHome = page == Page.Clock || page == Page.Album
    if (!onHome) {
        if (horizontal) return null
        return when (page) {
            Page.Weather -> if (positive) screen.copy(page = screen.origin) else null
            Page.Music -> if (!positive) screen.copy(page = screen.origin) else null
            else -> screen.copy(page = screen.origin)
        }
    }
    if (!horizontal) return screen.copy(page = if (positive) Page.Music else upWidget, origin = page)
    val count = faces.size + 1
    val index = screen.homeIndex(faces)
    val next = (index + (if (positive) -1 else 1) + count) % count
    return screen.homeAt(next, faces)
}

@Composable
private fun Glenten(setDim: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Preferences(context.getSharedPreferences("standplay", 0)) }
    // 提前解码头像与相册图片到缓存，切换样式时直接同步显示，避免头像闪屏
    val photos = prefs.faces.map { prefs[it].photo }
    LaunchedEffect(photos, prefs.album.photo) {
        withContext(Dispatchers.IO) {
            photos.forEach { photo -> if (photo.isNotBlank()) runCatching { readCover(context, photo.toUri()) } }
            val album = prefs.album.photo
            if (album.isNotBlank()) runCatching { readCover(context, album.toUri(), maxEdge = 2048) }
        }
    }
    val media = rememberMedia()
    ObserveNotices(prefs)
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    val now by produceState(LocalDateTime.now(), resumed) {
        while (resumed) {
            value = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val battery = rememberBattery(resumed)
    val night = prefs.dim && (now.hour >= 22 || now.hour < 7)
    val face = if (night) prefs.nightFace else prefs.selected
    val view = LocalView.current
    DisposableEffect(prefs.keep, view) {
        view.keepScreenOn = prefs.keep
        onDispose { view.keepScreenOn = false }
    }
    var page by rememberSaveable { mutableStateOf(Page.Clock) }
    var origin by rememberSaveable { mutableStateOf(Page.Clock) }
    var editor by rememberSaveable { mutableStateOf<EditTarget?>(null) }
    // Start feedback only after a short delay, so a tap or a swipe leaves the clock untouched.
    var holding by remember { mutableStateOf(false) }
    val hold = remember { Animatable(0f) }
    val longPress = LocalViewConfiguration.current.longPressTimeoutMillis
    LaunchedEffect(holding, editor) {
        when {
            editor != null -> hold.animateTo(1f, tween(140))
            holding -> if (hold.value < 1f) {
                val timeout = longPress.coerceAtLeast(240L).toInt()
                val wait = (timeout * .28f).toInt()
                delay(wait.toLong())
                hold.animateTo(1f, tween((timeout - wait).coerceAtLeast(120), easing = FastOutSlowInEasing))
            }
            else -> hold.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
        }
    }
    // Keep the window's backlight stable through both sides of the transition.
    val dim = night && prefs.onboarded
    LaunchedEffect(dim) { setDim(dim) }
    val notice = Notices.current
    val alerts = updateTransition(notice, label = "通知")
    val weather = rememberWeather(resumed)
    val levels = rememberLevels(resumed)
    CompositionLocalProvider(LocalPlayback provides media, LocalCharge provides battery.percent, LocalBattery provides battery, LocalStatic provides !resumed, LocalWeather provides weather, LocalLevels provides levels) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(Modifier.fillMaxSize().then(if (notice != null || alerts.currentState != null) Modifier.blur(23.dp) else Modifier)) {
                val transition = pageTransition(editor, null, editor != null, prefs.predictiveBack, "编辑器") {
                    editor = null
                }
                val sweep = transition.animateFloat(
                    transitionSpec = { tween(if (targetState == null) 440 else 680, easing = LinearEasing) },
                    label = "编辑廊光带"
                ) { if (it == EditTarget.Clock) 1f else 0f }
                val revealing = editor == EditTarget.Clock && transition.currentState == null
                val glow = animateFloatAsState(if (revealing) 1f else 0f,
                    tween(if (revealing) 180 else if (editor == null) 180 else 1050, easing = LinearEasing),
                    label = "编辑廊余光")
                val focus = transition.animateDp(
                    transitionSpec = {
                        if (targetState == null) tween(300, easing = FastOutSlowInEasing)
                        else tween(440, easing = FastOutSlowInEasing)
                    }, label = "相册编辑器聚焦"
                ) { if (it == EditTarget.Album) 0.dp else 30.dp }
                // The outgoing surface must stay opaque and live until the editor fully covers it.
                // In particular, switching LocalStatic early replaces playing video with a poster.
                val covered = editor != null && transition.currentState == editor && !transition.isRunning
                val showGallery by remember(sweep) { derivedStateOf { sweep.value > 0f } }
                val albumMotion = page == Page.Album && !showGallery
                val motion = if (albumMotion) Modifier.homeMotion { hold.value }
                    else Modifier.gallerySweep(sweep, hold.asState())
                CompositionLocalProvider(LocalStatic provides (!resumed || covered || !prefs.onboarded)) {
                    Box(Modifier.fillMaxSize().then(motion)) {
                        SwipeDeck(Screen(page, face, origin), prefs, now, allowBack = editor == null, onSelect = {
                            page = it.page
                            origin = it.origin
                            if (it.page == Page.Clock && it.face != face) prefs.select(it.face, night)
                        }, openPlayer = { origin = Page.Clock; page = Page.Music }, openEditor = { target ->
                            editor = if (target == Page.Album) EditTarget.Album else EditTarget.Clock
                        }, onHold = { holding = it })
                    }
                }
                if (albumMotion) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = hold.value * UnderlayDim }.background(Color.Black))
                }
                val enter = fadeIn(tween(190)) + scaleIn(spring(.92f, 300f), .88f)
                val exit = fadeOut(tween(220)) + scaleOut(tween(300, easing = FastOutSlowInEasing), .90f)
                // Keep editor state alive through a cancelled predictive back gesture.
                if (editor == EditTarget.Clock || showGallery) {
                    Box(Modifier.fillMaxSize().galleryGlow(sweep, glow).gallerySweep(sweep)) {
                        Editor(prefs, face, now, onClose = { editor = null },
                            apply = { prefs.select(it, night); page = Page.Clock; origin = Page.Clock; editor = null },
                            navigate = { page = it; origin = Page.Clock; editor = null })
                    }
                }
                transition.AnimatedVisibility({ it == EditTarget.Album }, enter = enter, exit = exit) {
                    Box(Modifier.fillMaxSize().focusBlur { focus.value }) {
                        AlbumEditor(prefs, now, onClose = { editor = null })
                    }
                }
            }
            alerts.AnimatedContent(modifier = Modifier.fillMaxSize(), contentKey = { it != null }, transitionSpec = {
                fadeIn(tween(120)) togetherWith fadeOut(tween(220))
            }) { item ->
                if (item != null) key(item) {
                    NoticeOverlay(item) { if (Notices.current == item) Notices.current = null }
                }
            }
            androidx.compose.animation.AnimatedVisibility(!prefs.onboarded,
                enter = fadeIn(tween(260)), exit = fadeOut(tween(260))) {
                Onboarding(prefs, now) { prefs.completeOnboarding() }
            }
        }
    }
}

@Composable
private fun SwipeDeck(screen: Screen, prefs: Preferences, now: LocalDateTime, allowBack: Boolean,
                      onSelect: (Screen) -> Unit, openPlayer: () -> Unit, openEditor: (Page) -> Unit,
                      onHold: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val media = LocalPlayback.current
    var progress by remember(screen) { mutableFloatStateOf(0f) }
    var horizontal by remember(screen) { mutableStateOf(true) }
    var settling by remember(screen) { mutableStateOf(false) }
    val onHome = screen.page == Page.Clock || screen.page == Page.Album
    var interactions by remember { mutableIntStateOf(0) }
    var stripVisible by remember { mutableStateOf(true) }
    val density = LocalDensity.current
    val lockSlop = with(density) { 2.dp.toPx() }
    val commitSlop = with(density) { 42.dp.toPx() }
    var raw by remember(screen) { mutableStateOf(Offset.Zero) }
    var locked by remember(screen) { mutableStateOf(false) }
    val faces = prefs.faces
    var scrub by remember(screen, faces) { mutableStateOf<Float?>(null) }
    var snapTo by remember(screen, faces) { mutableStateOf<Int?>(null) }
    val idle = onHome && !LocalStatic.current && progress == 0f && scrub == null && !settling
    LaunchedEffect(idle, interactions, screen) {
        stripVisible = true
        if (idle) {
            delay(3000)
            stripVisible = false
        }
    }
    fun neighbor(positive: Boolean): Screen? = swipeNeighbor(screen, horizontal, positive, faces, prefs.upWidget)
    val latestSelect by rememberUpdatedState(onSelect)
    val backPage = if (screen.page == Page.Music || screen.page in widgets) screen.origin else Page.Clock
    val destination = Screen(backPage, screen.face)
    val backProgress = rememberBackGesture(screen, allowBack && screen.page != Page.Clock, prefs.predictiveBack) {
        latestSelect(destination)
    }
    // The selected screen stays fixed for the entire gesture. Only save the final page.
    LaunchedEffect(screen, faces, snapTo) {
        val target = snapTo ?: return@LaunchedEffect
        val from = scrub
        if (from != null && from != target.toFloat()) {
            animate(from, target.toFloat(), animationSpec = spring(dampingRatio = 1f, stiffness = 780f, visibilityThreshold = .001f)) { v, _ ->
                scrub = v
            }
        }
        latestSelect(screen.homeAt(target, faces))
        snapTo = null
        scrub = null
    }
    fun settle(cancelled: Boolean) {
        if (settling || progress == 0f) return
        val next = neighbor(progress > 0)
        val commit = !cancelled && raw.getDistance() >= commitSlop
        val target = when {
            !commit || next == null -> 0f
            progress > 0 -> 1f
            else -> -1f
        }
        settling = true
        scope.launch {
            animate(progress, target, animationSpec = spring(dampingRatio = .98f, stiffness = if (commit) 420f else 550f, visibilityThreshold = .0006f)) { v, _ ->
                progress = v.coerceIn(-1f, 1f)
            }
            if (commit && next != null) latestSelect(next)
            progress = 0f
            settling = false
        }
    }
    fun drag(change: PointerInputChange, drag: Offset, width: Float, height: Float) {
        change.consume()
        if (!settling) {
            raw += drag
            if (!locked && raw.getDistance() > lockSlop) {
                horizontal = abs(raw.x) > abs(raw.y)
                locked = true
            }
            if (locked) {
                val p = if (horizontal) raw.x / width else raw.y / height
                progress = if (neighbor(p > 0) == null) p.coerceIn(-.09f, .09f) else p.coerceIn(-1f, 1f)
            }
        }
    }
    // The strip and the page are siblings. A drag on the strip cannot start a
    // page swipe, open the editor on long press, or switch to music/weather.
    val latestHold by rememberUpdatedState(onHold)
    val canHold by rememberUpdatedState(onHome && scrub == null && !settling && progress == 0f && allowBack)
    val pageGestures = Modifier.pointerInput(screen) {
        detectTapGestures(onPress = {
            if (canHold) {
                latestHold(true)
                try { tryAwaitRelease() } finally { latestHold(false) }
            }
        }, onLongPress = { if (canHold) openEditor(screen.page) })
    }.pointerInput(screen, faces) {
        detectDragGestures(onDragStart = {
            raw = Offset.Zero
            locked = false
        }, onDragEnd = { settle(false) }, onDragCancel = { settle(true) }) { change, amount ->
            if (scrub == null) drag(change, amount, size.width.toFloat(), size.height.toFloat())
        }
    }
    Box(Modifier.fillMaxSize().pointerInput(onHome) {
        if (onHome) awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            interactions++
        }
    }) {
        @Composable fun card(item: Screen, shift: Float) {
            val shrink = (minOf(abs(progress), 1f - abs(progress)) * 5).coerceIn(0f, 1f)
            Box(Modifier.fillMaxSize().graphicsLayer {
                val displacement = shift * (1 + .018f * shrink)
                if (scrub != null || horizontal) translationX = size.width * displacement else translationY = size.height * displacement
                scaleX = 1f - .042f * shrink
                scaleY = scaleX
                shape = RoundedCornerShape((28 * shrink).dp)
                clip = true
            }) {
                when (item.page) {
                    Page.Clock -> CompositionLocalProvider(LocalStatic provides
                        (LocalStatic.current || scrub != null || item != screen)) {
                        ClockFace(now, prefs[item.face], openPlayer)
                    }
                    Page.Album -> CompositionLocalProvider(LocalStatic provides
                        (LocalStatic.current || scrub != null || item != screen)) { Album(now, prefs.album) }
                    Page.Music -> Player(now, media)
                    else -> Widget(item.page, now, item == screen && !LocalStatic.current)
                }
            }
        }
        val position = scrub
        val previewBack by remember(backProgress) { derivedStateOf { backProgress.value != 0f } }
        if (previewBack) {
            Box(Modifier.fillMaxSize()) {
                card(destination, 0f)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(
                    alpha = (abs(backProgress.value) / .38f).coerceIn(0f, 1f) * UnderlayDim)))
            }
        }
        Box(Modifier.fillMaxSize().then(pageGestures).graphicsLayer {
            val fraction = abs(backProgress.value)
            translationX = size.width * backProgress.value
            scaleX = 1f - fraction * .06f
            scaleY = scaleX
        }.backEdge { abs(backProgress.value) }) {
            if (position == null) {
                card(screen, progress)
                if (progress != 0f) neighbor(progress > 0)?.let { card(it, progress + if (progress > 0) -1f else 1f) }
            } else {
                // Render just the two pages touching the viewport, even for a full-length swipe.
                val left = position.toInt()
                val right = if (position > left) left + 1 else left
                for (index in left..right) {
                    key(index) { card(screen.homeAt(index, faces), index - position) }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(onHome && stripVisible,
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(navigationSafeArea),
            enter = fadeIn(tween(135)) + slideInVertically(spring(.85f, 580f)) { it / 4 },
            exit = fadeOut(tween(260)) + slideOutVertically(tween(240)) { it / 5 }) {
            StyleScrubber(
                faces = faces,
                position = position ?: screen.homeIndex(faces).toFloat(),
                pressed = position != null && snapTo == null,
                enabled = !settling && progress == 0f,
                onMove = { snapTo = null; scrub = it },
                onRelease = { snapTo = it },
                onCancel = { snapTo = null; scrub = null },
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
    }
}
