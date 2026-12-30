package dev.standplay

import android.graphics.Bitmap
import androidx.core.graphics.scale
import androidx.core.graphics.get
import android.media.session.PlaybackState.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.LocalDateTime

@Composable
private fun albumTone(bitmap: Bitmap?): Color = remember(bitmap) {
    if (bitmap == null || bitmap.isRecycled) Color(0xFF254447)
    else {
        val small = bitmap.scale(1, 1)
        val rgb = if (small.config == Bitmap.Config.HARDWARE) small.copy(Bitmap.Config.ARGB_8888, false) else small
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(rgb[0, 0], hsv)
        Color.hsv(hsv[0], hsv[1].coerceIn(.18f, .76f), .49f)
    }
}

internal fun coverRotation(turn: Float, spin: Float): Float =
    spin * (if (turn < .5f) -180f * turn else 180f * (1f - turn))

@Composable
internal fun Cover(media: Media, size: Dp, reverse: Boolean = false, onFlip: () -> Unit = {}) {
    val playing = media.active
    val scale by animateFloatAsState(if (playing) 1f else .91f, spring(.72f), label = "播放封面")
    val turn = remember { Animatable(1f) }
    var shownId by remember { mutableStateOf(media.id) }
    var image by remember { mutableStateOf(media.artwork) }
    var spin by remember { mutableFloatStateOf(1f) }
    val latest by rememberUpdatedState(media.artwork)
    val latestReverse by rememberUpdatedState(reverse)
    val latestOnFlip by rememberUpdatedState(onFlip)
    LaunchedEffect(media.id) {
        if (shownId != media.id) {
            spin = if (latestReverse) -1f else 1f
            latestOnFlip()
            turn.snapTo(0f)
            turn.animateTo(.5f, tween(155, easing = FastOutLinearInEasing))
            shownId = media.id
            image = latest
            turn.animateTo(1f, tween(260, easing = LinearOutSlowInEasing))
        } else turn.snapTo(1f)
    }
    LaunchedEffect(media.artwork) { if (shownId == media.id) image = media.artwork }
    Box(Modifier.size(size).graphicsLayer {
        val t = turn.value
        cameraDistance = 12f * density
        rotationY = coverRotation(t, spin)
        scaleX = scale
        scaleY = scale
        shape = RoundedCornerShape(9)
        clip = true
        shadowElevation = 12.dp.toPx()
    }.background(Brush.linearGradient(listOf(Color(0xFF456B71), Color(0xFF15242A)))),
        contentAlignment = Alignment.Center) {
        val art = image
        if (art != null && !art.isRecycled) {
            Image(art.asImageBitmap(), tr("专辑封面", "Album cover", "アルバムカバー"), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else SubIcon(Icons.Rounded.MusicNote, null, Modifier.size(size * .45f), tint = Sage)
    }
}

@Composable
internal fun MediaText(text: String, size: Dp, tint: Color, bold: Boolean = true) {
    val density = LocalDensity.current
    val styled = LocalFaceText.current
    val family = if (styled) LocalStyle.current.font.textFamily() else FontFamily.Default
    val title = remember(text, styled) { if (styled) AnnotatedString(text) else interfaceText(text) }
    BasicText(text = title, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1100),
        style = TextStyle(color = tint, fontFamily = family, fontWeight = if (bold) FontWeight.Normal else FontWeight.Light,
            fontSize = with(density) { size.toSp() }),
        maxLines = 1)
}

@Composable
internal fun Player(now: LocalDateTime, media: Media = Media()) {
    val context = LocalContext.current
    val tone by animateColorAsState(albumTone(media.artwork), tween(550), label = "封面取色")
    var reverse by remember { mutableStateOf(false) }
    LaunchedEffect(media.id, reverse) {
        if (reverse) {
            delay(2000L)
            reverse = false
        }
    }
    SecondaryTheme {
        BoxWithConstraints(Modifier.fillMaxSize().background(Brush.radialGradient(
            listOf(tone, lerp(tone, Color.Black, .7f))))) {
            val wide = maxWidth > maxHeight
            val s = if (wide) minOf(maxHeight, maxWidth * .5f) else minOf(maxWidth, maxHeight * .58f)
            Box(Modifier.align(Alignment.TopEnd).padding(horizontal = s * .1f, vertical = s * .04f)) {
                Label(now.time(), s * .063f, Color.White)
            }
            Split(wide, Modifier.fillMaxSize().windowInsetsPadding(navigationSafeArea)
                .padding(horizontal = maxWidth * .05f, vertical = maxHeight * .08f), {
                Cover(media, s * .76f, reverse = reverse, onFlip = { reverse = false })
            }, {
                Column(Modifier.fillMaxWidth(.92f).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (media.controller == null) {
                        SubText(media.accessTitle, kind = SubTextKind.Title, color = Color.White, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        SubText(media.accessHint, kind = SubTextKind.Summary, color = Color.White.copy(.8f), textAlign = TextAlign.Center)
                        if (!media.allowed) {
                            Spacer(Modifier.height(16.dp))
                            Choice(tr("前往授权", "Grant access", "権限を付与"), primary = true) { requestMedia(context) }
                        }
                    } else {
                        AnimatedContent(media.title, label = "曲名") { MediaText(it, s * .091f, Color.White) }
                        MediaText(media.artist, s * .055f, Color.White.copy(.76f), false)
                        key(media.controller.sessionToken, media.id) { Timeline(media) }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                            val previous = media.supports(ACTION_SKIP_TO_PREVIOUS)
                            val next = media.supports(ACTION_SKIP_TO_NEXT)
                            SubButton(
                                onClick = { reverse = true; media.skip(false) },
                                enabled = previous,
                                style = SubButtonStyle.Transparent,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(maxOf(48.dp, s * .15f)),
                            ) {
                                SubIcon(Icons.Rounded.SkipPrevious, tr("上一首", "Previous", "前へ"), Modifier.size(s * .12f),
                                    tint = Color.White.copy(alpha = if (previous) 1f else .38f))
                            }
                            TogglePlayback(media, s * .17f)
                            SubButton(
                                onClick = { reverse = false; media.skip(true) },
                                enabled = next,
                                style = SubButtonStyle.Transparent,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(maxOf(48.dp, s * .15f)),
                            ) {
                                SubIcon(Icons.Rounded.SkipNext, tr("下一首", "Next", "次へ"), Modifier.size(s * .12f),
                                    tint = Color.White.copy(alpha = if (next) 1f else .38f))
                            }
                        }
                    }
                }
            })
        }
    }
}

@Composable
internal fun TogglePlayback(media: Media, size: Dp) {
    val tint = Color.White.copy(alpha = if (media.canToggle) 1f else .38f)
    SubButton(
        onClick = { media.toggle() },
        enabled = media.canToggle,
        style = SubButtonStyle.Transparent,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(maxOf(48.dp, size * 1.25f)),
    ) {
        AnimatedContent(media.active, transitionSpec = {
            (scaleIn(initialScale = .65f) + fadeIn()) togetherWith (scaleOut(targetScale = .65f) + fadeOut())
        }, label = "播放状态") { active ->
            SubIcon(if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (active) tr("暂停", "Pause", "一時停止") else tr("播放", "Play", "再生"), Modifier.size(size), tint = tint)
        }
    }
}

@Composable
private fun Timeline(media: Media) {
    var elapsed by remember { mutableLongStateOf(media.position()) }
    val duration = media.duration
    val seekable = media.canSeek
    LaunchedEffect(media.state, duration) {
        do {
            elapsed = media.position()
            if (media.playing) delay(180L)
        } while (media.playing)
    }
    if (duration > 0 && elapsed >= 0) {
        SubProgress(
            progress = (elapsed.toFloat() / duration).coerceIn(0f, 1f),
            playing = media.playing,
            seekable = seekable,
            elapsed = { fraction -> if (media.waiting) tr("缓冲中", "Buffering", "バッファ中") else timestamp((fraction * duration).toLong()) },
            duration = timestamp(duration),
            onSeek = { fraction ->
                elapsed = (fraction * duration).toLong()
                media.seek(elapsed)
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).semantics { contentDescription = tr("播放进度", "Playback progress", "再生の進捗") },
        )
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SubText(if (media.waiting) tr("缓冲中", "Buffering", "バッファ中") else timestamp(elapsed), kind = SubTextKind.Value, color = Color.White)
            SubText(if (duration > 0) timestamp(duration) else tr("时长未知", "Unknown length", "長さ不明"), kind = SubTextKind.Value, color = Color.White)
        }
    }
}
