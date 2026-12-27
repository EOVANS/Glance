package dev.standplay

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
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
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Sage)) {
                StandPlay { dim ->
                    window.attributes = window.attributes.apply {
                        screenBrightness = if (dim) .09f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                }
            }
        }
    }
}

internal enum class Page { Clock, Album, Music, Weather, Stocks, Water, Phone, Devices, Recorder }
internal val widgets = listOf(Page.Weather, Page.Stocks, Page.Water, Page.Phone, Page.Devices, Page.Recorder)
internal val Sage = Color(0xFFB4C9AA)

internal data class Screen(val page: Page, val face: Face, val origin: Page = Page.Clock)

internal fun swipeNeighbor(screen: Screen, horizontal: Boolean, positive: Boolean, faces: List<Face> = Face.entries): Screen? {
    val page = screen.page
    val onHome = page == Page.Clock || page == Page.Album
    if (!onHome) {
        if (horizontal) return null
        return when (page) {
            Page.Weather -> if (positive) screen.copy(page = screen.origin) else null
            Page.Music -> if (!positive) screen.copy(page = screen.origin) else null
            else -> screen.copy(page = Page.Clock)
        }
    }
    if (!horizontal) return screen.copy(page = if (positive) Page.Music else Page.Weather, origin = page)
    val count = faces.size + 1
    val index = screen.homeIndex(faces)
    val next = (index + (if (positive) -1 else 1) + count) % count
    return screen.homeAt(next, faces)
}

@Composable
private fun StandPlay(setDim: (Boolean) -> Unit) {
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
    var edit by rememberSaveable { mutableStateOf(false) }
    var albumEdit by rememberSaveable { mutableStateOf(false) }
    val editing = edit || albumEdit
    val dim = night && !editing
    DisposableEffect(dim) {
        setDim(dim)
        onDispose { setDim(false) }
    }
    BackHandler(editing || page != Page.Clock) {
        when {
            albumEdit -> albumEdit = false
            edit -> edit = false
            else -> {
                page = if (page == Page.Weather || page == Page.Music) origin else Page.Clock
                origin = Page.Clock
            }
        }
    }
    val notice = Notices.current
    val weather = rememberWeather(resumed)
    val levels = rememberLevels(resumed)
    CompositionLocalProvider(LocalPlayback provides media, LocalCharge provides battery.percent, LocalBattery provides battery, LocalStatic provides !resumed, LocalWeather provides weather, LocalLevels provides levels) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(Modifier.fillMaxSize().then(if (notice != null) Modifier.blur(23.dp) else Modifier)) {
                val zoom by animateFloatAsState(if (editing) .61f else 1f, tween(360), label = "缩放")
                Box(Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    alpha = if (editing) .12f else 1f
                }) {
                    CompositionLocalProvider(LocalStatic provides (!resumed || editing)) {
                        SwipeDeck(Screen(page, face, origin), prefs, now, onSelect = {
                            page = it.page
                            origin = it.origin
                            if (it.page == Page.Clock && it.face != face) prefs.select(it.face, night)
                        }, openPlayer = { origin = Page.Clock; page = Page.Music }, openEditor = { target ->
                            if (target == Page.Album) albumEdit = true
                            else { page = Page.Clock; origin = Page.Clock; edit = true }
                        })
                    }
                }
                androidx.compose.animation.AnimatedVisibility(edit,
                    enter = fadeIn(tween(290)) + scaleIn(tween(320), .92f),
                    exit = fadeOut(tween(230)) + scaleOut(tween(300), 1.12f)) {
                    Editor(prefs, face, now, onClose = { edit = false },
                        apply = { prefs.select(it, night); edit = false }, navigate = { page = it; origin = Page.Clock; edit = false })
                }
                androidx.compose.animation.AnimatedVisibility(albumEdit,
                    enter = fadeIn(tween(290)) + scaleIn(tween(320), .92f),
                    exit = fadeOut(tween(230)) + scaleOut(tween(300), 1.12f)) {
                    AlbumEditor(prefs, now, onClose = { albumEdit = false })
                }
            }
            AnimatedContent(notice, modifier = Modifier.fillMaxSize(), transitionSpec = {
                fadeIn(tween(120)) togetherWith fadeOut(tween(220))
            }, label = "通知") { item ->
                if (item != null) key(item.time) {
                    NoticeOverlay(item) { if (Notices.current == item) Notices.current = null }
                }
            }
            androidx.compose.animation.AnimatedVisibility(!prefs.onboarded,
                enter = fadeIn(tween(260)), exit = fadeOut(tween(260))) {
                Onboarding { prefs.completeOnboarding() }
            }
        }
    }
}

@Composable
private fun SwipeDeck(screen: Screen, prefs: Preferences, now: LocalDateTime,
                      onSelect: (Screen) -> Unit, openPlayer: () -> Unit, openEditor: (Page) -> Unit) {
    val scope = rememberCoroutineScope()
    val media = LocalPlayback.current
    var progress by remember(screen) { mutableFloatStateOf(0f) }
    var horizontal by remember(screen) { mutableStateOf(true) }
    var settling by remember(screen) { mutableStateOf(false) }
    val onHome = screen.page == Page.Clock || screen.page == Page.Album
    val density = LocalDensity.current
    val lockSlop = with(density) { 2.dp.toPx() }
    val commitSlop = with(density) { 42.dp.toPx() }
    var raw by remember(screen) { mutableStateOf(Offset.Zero) }
    var locked by remember(screen) { mutableStateOf(false) }
    val faces = prefs.faces
    var scrub by remember(screen, faces) { mutableStateOf<Float?>(null) }
    var snapTo by remember(screen, faces) { mutableStateOf<Int?>(null) }
    fun neighbor(positive: Boolean): Screen? = swipeNeighbor(screen, horizontal, positive, faces)
    val latestSelect by rememberUpdatedState(onSelect)
    // The selected screen stays fixed for the entire gesture. Only save the final page.
    LaunchedEffect(screen, faces, snapTo) {
        val target = snapTo ?: return@LaunchedEffect
        val from = scrub
        if (from != null && from != target.toFloat()) {
            animate(from, target.toFloat(), animationSpec = tween(105, easing = LinearOutSlowInEasing)) { v, _ ->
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
            animate(progress, target, animationSpec = tween(if (commit) 280 else 195, easing = FastOutSlowInEasing)) { v, _ ->
                progress = v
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
    val pageGestures = Modifier.pointerInput(screen) {
        detectTapGestures(onLongPress = { if (scrub == null) openEditor(screen.page) })
    }.pointerInput(screen, faces) {
        detectDragGestures(onDragStart = {
            raw = Offset.Zero
            locked = false
        }, onDragEnd = { settle(false) }, onDragCancel = { settle(true) }) { change, amount ->
            if (scrub == null) drag(change, amount, size.width.toFloat(), size.height.toFloat())
        }
    }
    Box(Modifier.fillMaxSize()) {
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
                    Page.Clock -> ClockFace(now, prefs[item.face], openPlayer)
                    Page.Album -> Album(now, prefs.album)
                    Page.Music -> Player(now, media)
                    else -> Widget(item.page, now, item == screen && !LocalStatic.current)
                }
            }
        }
        val position = scrub
        Box(Modifier.fillMaxSize().then(pageGestures)) {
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
        if (onHome) {
            StyleScrubber(
                faces = faces,
                position = position ?: screen.homeIndex(faces).toFloat(),
                pressed = position != null && snapTo == null,
                enabled = !settling && progress == 0f,
                onMove = { snapTo = null; scrub = it },
                onRelease = { snapTo = it },
                onCancel = { snapTo = null; scrub = null },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
            )
        }
    }
}
