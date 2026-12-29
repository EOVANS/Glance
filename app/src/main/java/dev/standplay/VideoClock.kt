package dev.standplay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.time.LocalDateTime
import kotlinx.coroutines.*

private val posters = android.util.LruCache<MotionClip, Bitmap>(2)

private fun Context.posterFrame(clip: MotionClip): Bitmap? = posters.get(clip) ?: withClip(clip) { fd, start, length ->
    val meta = MediaMetadataRetriever()
    try {
        meta.setDataSource(fd, start, length)
        val scale = minOf(1f, 1024f / maxOf(clip.width, clip.height))
        val first = if (Build.VERSION.SDK_INT >= 27) {
            meta.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                maxOf(1, (clip.width*scale).toInt()), maxOf(1, (clip.height*scale).toInt()))
        } else meta.getFrameAtTime(0)
        first?.also { posters.put(clip, it) }
    } finally { meta.release() }
}

// TextureView participates in the same Compose transforms as the page and the
// glass backdrop. Only the foreground page owns a decoder. No audio focus request.
private class MovieView(context: Context, private val clip: MotionClip, val fail: () -> Unit) :
    TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var job: Job? = null
    init {
        alpha = 0f
        surfaceTextureListener = this
    }

    private fun fit(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val ratio = clip.width.toFloat() * h / (clip.height.toFloat() * w)
        setTransform(Matrix().apply { setScale(maxOf(1f, ratio), maxOf(1f, 1f/ratio), w*.5f, h*.5f) })
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        fit(width, height)
        job = CoroutineScope(Dispatchers.Main.immediate).launch {
            val movie = MediaPlayer()
            try {
                withContext(Dispatchers.IO) {
                    context.withClip(clip) { fd, start, length -> movie.setDataSource(fd, start, length) }
                }
                ensureActive()
                val surface = Surface(texture)
                try { movie.setSurface(surface) } finally { surface.release() }
                movie.setVolume(0f, 0f)
                movie.isLooping = true
                movie.setOnPreparedListener { if (player === it) it.start() }
                movie.setOnInfoListener { current, what, _ ->
                    if (current === player && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START)
                        animate().alpha(1f).setDuration(180).start()
                    false
                }
                movie.setOnErrorListener { current, _, _ ->
                    if (current === player) fail()
                    true
                }
                player = movie
                movie.prepareAsync()
            } catch (e: Exception) {
                if (player === movie) player = null
                movie.release()
                if (e !is CancellationException) fail()
            }
        }
    }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = fit(width, height)
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean { stopMovie(); return true }
    fun stopMovie() {
        job?.cancel()
        job = null
        val movie = player
        player = null
        movie?.release()
        animate().cancel()
        alpha = 0f
    }
}

@Composable
internal fun MovieBackground(clip: MotionClip, playing: Boolean, poster: Boolean) {
    val context = LocalContext.current
    if (LocalInspectionMode.current) return
    key(clip) {
        var failed by remember { mutableStateOf(false) }
        if (poster) {
            val cover by produceState(posters.get(clip)) {
                if (value == null) value = withContext(Dispatchers.IO) { runCatching { context.posterFrame(clip) }.getOrNull() }
            }
            cover?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        if (playing && !LocalStatic.current && !failed) {
            AndroidView(factory = { MovieView(it, clip) { failed = true } },
                modifier = Modifier.fillMaxSize().clipToBounds().graphicsLayer(),
                onRelease = { it.stopMovie() }, update = {})
        }
        if (failed) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Text(tr("无法播放，请重新选择文件", "Can’t play this file. Choose another.", "ファイルを選び直してください"),
                Modifier.padding(16.dp).background(Color.Black.copy(.65f), RoundedCornerShape(20.dp)).padding(12.dp),
                color = Color.White, fontSize = 13.sp)
        }
    }
}

@Composable
internal fun VideoClock(now: LocalDateTime, style: Style) {
    val clip = style.clip
    val layer = rememberGlassLayer()
    val colors = style.colors
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val d = minOf(maxHeight, maxWidth)
        Box(Modifier.fillMaxSize().glassSource(layer)) {
            if (clip == null) {
                MotionBackground(style.copy(face = Face.Dusk, palette = 0), null)
            } else {
                MovieBackground(clip, style.animateBackground, poster = true)
            }
            if (style.customBg != null || style.palette != 1)
                Spacer(Modifier.fillMaxSize().background(colors.bg.copy(.38f)))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (style.date) Label("${now.weekday()}   ${dateShort(now.monthValue, now.dayOfMonth)}", d*.054f, colors.fg)
            GlassTime(style.clock(now, true), colors.fg, layer,
                Modifier.width(minOf(this@BoxWithConstraints.maxWidth*.88f, d*1.36f)).height(d*.36f))
            if (clip == null) {
                Text(tr("长按表盘，在「自定义」中导入视频", "Long-press, then choose Customize to import a video", "長押ししてカスタマイズから動画を選択"),
                    Modifier.padding(top = 8.dp).background(Color.Black.copy(.36f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp), color = Color.White, fontSize = 13.sp)
            }
        }
    }
}
