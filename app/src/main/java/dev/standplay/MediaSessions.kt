package dev.standplay

import android.app.NotificationManager
import android.content.*
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadata
import android.media.session.*
import android.media.session.PlaybackState.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.util.LruCache
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun requestMedia(context: Context) {
    val name = ComponentName(context, MediaAccessService::class.java)
    val intents = buildList {
        if (Build.VERSION.SDK_INT >= 30) add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, name.flattenToString()))
        add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
    for (intent in intents) {
        try { context.startActivity(intent); return }
        catch (_: ActivityNotFoundException) { }
        catch (_: SecurityException) { }
    }
    Toast.makeText(context, tr("请在系统设置中为 Glenten 开启通知使用权", "Enable Notification access for Glenten in system settings", "システム設定で Glenten の通知アクセスを有効にしてください"), Toast.LENGTH_LONG).show()
}

internal data class Media(
    val allowed: Boolean = false,
    val controller: MediaController? = null,
    val state: PlaybackState? = null,
    val metadata: MediaMetadata? = null,
    val artwork: Bitmap? = null
) {
    val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
        ?: metadata?.description?.title?.toString().orEmpty().ifBlank { tr("未提供曲名", "Unknown title", "タイトル不明") }
    val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
        ?: metadata?.description?.subtitle?.toString().orEmpty().ifBlank { controller?.packageName.orEmpty() }
    val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    val id = listOf(controller?.packageName, metadata?.description?.mediaId, title, artist)
    val playing = priority(state?.state ?: STATE_NONE) >= 4
    val waiting = priority(state?.state ?: STATE_NONE) == 3
    val active = playing || waiting
    val accessTitle get() = if (!allowed) tr("连接音乐播放器", "Connect a music player", "音楽プレーヤーに接続") else tr("暂无播放", "Nothing playing", "再生なし")
    val accessHint get() = if (!allowed) {
        tr("通知使用权用于控制播放和显示前台通知。可在设置中关闭消息预览或系统静音请求。",
            "Notification access is used to control playback and show foreground notifications. You can turn off message previews or the system banner suppression request in Settings.",
            "通知アクセスは再生の操作とフロント通知の表示に使われます。設定でメッセージのプレビューやシステムバナーの抑制要求をオフにできます。")
    } else {
        tr("请先在音乐应用中播放一首歌", "Start playing a song in a music app first", "先に音楽アプリで曲を再生してください")
    }
    fun supports(action: Long) = (state?.actions ?: 0L) and action != 0L
    val canToggle get() = supports(ACTION_PLAY_PAUSE) || supports(if (active) ACTION_PAUSE else ACTION_PLAY)
    val canSeek get() = duration > 0 && supports(ACTION_SEEK_TO) && (state?.position ?: -1) >= 0
    fun position() = state?.let {
        playhead(it.position, it.lastPositionUpdateTime, it.playbackSpeed, playing, duration, SystemClock.elapsedRealtime())
    } ?: -1L
    private fun send(enabled: Boolean, call: MediaController.TransportControls.() -> Unit) {
        if (enabled) try { controller?.transportControls?.call() } catch (_: SecurityException) { }
    }
    fun toggle() = send(canToggle) { if (active) pause() else play() }
    fun skip(next: Boolean) = send(supports(if (next) ACTION_SKIP_TO_NEXT else ACTION_SKIP_TO_PREVIOUS)) {
        if (next) skipToNext() else skipToPrevious()
    }
    fun seek(ms: Long) = send(canSeek) { seekTo(ms.coerceIn(0, duration)) }
}

internal fun notificationAccess(context: Context): Boolean {
    val component = ComponentName(context, MediaAccessService::class.java)
    val permissions = context.getSystemService(NotificationManager::class.java)
    return if (Build.VERSION.SDK_INT >= 27) permissions.isNotificationListenerAccessGranted(component)
    else Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?.split(':')?.any { ComponentName.unflattenFromString(it) == component } == true
}

private class SessionObserver(val context: Context, val publish: (Media) -> Unit) {
    private val component = ComponentName(context, MediaAccessService::class.java)
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val watched = mutableMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private val listener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        if (running) update(list.orEmpty())
    }
    private var running = false

    fun start() {
        if (!notificationAccess(context)) { publish(Media()); return }
        running = true
        try {
            manager.addOnActiveSessionsChangedListener(listener, component, handler)
            update(manager.getActiveSessions(component))
        } catch (_: SecurityException) { revoke() }
    }

    private fun update(controllers: List<MediaController>) {
        try {
            // Follow every session so a previously paused player can take over immediately.
            clearCallbacks()
            controllers.distinctBy { it.sessionToken }.forEach { controller ->
                val callback = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) = choose()
                    override fun onMetadataChanged(metadata: MediaMetadata?) = choose()
                    override fun onSessionDestroyed() {
                        if (watched[controller.sessionToken]?.second !== this) return
                        watched.remove(controller.sessionToken)
                        controller.unregisterCallback(this)
                        choose()
                    }
                }
                controller.registerCallback(callback, handler)
                watched[controller.sessionToken] = controller to callback
            }
            choose()
        } catch (_: SecurityException) { revoke() }
    }

    private fun choose() {
        if (!running) return
        try {
            val selected = watched.values.map { it.first to it.first.playbackState }
                .filter { priority(it.second?.state ?: STATE_NONE) > 0 }
                .maxWithOrNull(compareBy({ priority(it.second?.state ?: STATE_NONE) }, { it.second?.lastPositionUpdateTime ?: 0 }))
            val controller = selected?.first
            val meta = controller?.metadata
            publish(Media(true, controller, selected?.second, meta, meta?.description?.iconBitmap))
        } catch (_: SecurityException) { revoke() }
    }

    private fun revoke() { stop(); publish(Media()) }
    private fun clearCallbacks() {
        watched.values.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        watched.clear()
    }
    fun stop() {
        if (!running) return
        running = false
        manager.removeOnActiveSessionsChangedListener(listener)
        clearCallbacks()
    }
}

// 封面 / 头像解码缓存：切换样式时同步取到已解码图片，避免头像重新异步加载导致闪屏
private val covers = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
}
private fun coverKey(uri: Uri, maxEdge: Int) = "$uri#$maxEdge"

internal fun cachedCover(uri: Uri, maxEdge: Int): Bitmap? =
    covers.get(coverKey(uri, maxEdge))?.takeIf { !it.isRecycled }

internal fun readCover(context: Context, uri: Uri, maxEdge: Int = 1024): Bitmap? {
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
    cachedCover(uri, maxEdge)?.let { return it }
    // ImageDecoder applies EXIF orientation. An embedded video is also displayed
    // in rotation-corrected coordinates, so its poster must use the same axes.
    if (Build.VERSION.SDK_INT >= 28) {
        val oriented = runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val edge = maxOf(info.size.width, info.size.height)
                if (edge > maxEdge) {
                    val factor = maxEdge.toFloat() / edge
                    decoder.setTargetSize(maxOf(1, (info.size.width * factor).toInt()), maxOf(1, (info.size.height * factor).toInt()))
                }
            }
        }.getOrNull()
        if (oriented != null) {
            covers.put(coverKey(uri, maxEdge), oriented)
            return oriented
        }
    }
    val bitmap = try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        opts.inJustDecodeBounds = false
        opts.inSampleSize = 1
        while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > maxEdge) opts.inSampleSize *= 2
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (_: Exception) { null }
    if (bitmap != null) covers.put(coverKey(uri, maxEdge), bitmap)
    return bitmap
}

@Composable
internal fun rememberCover(photo: String, maxEdge: Int = 1024): Bitmap? {
    val context = LocalContext.current
    val uri = remember(photo) { photo.takeIf { it.isNotBlank() }?.toUri() }
    val initial = remember(photo, maxEdge) { uri?.let { cachedCover(it, maxEdge) } }
    val state = produceState<Bitmap?>(initial, photo, maxEdge) {
        value = initial
        if (uri == null) return@produceState
        if (initial == null) value = withContext(Dispatchers.IO) { readCover(context, uri, maxEdge) }
    }
    return state.value
}

@Composable
internal fun rememberMedia(): Media {
    val context = LocalContext.current
    var current by remember { mutableStateOf(Media()) }
    LifecycleResumeEffect(context) {
        val observer = SessionObserver(context) { current = it }
        observer.start()
        onPauseOrDispose {
            observer.stop()
            current = Media()
        }
    }
    val uri = current.metadata?.description?.iconUri
    if (current.artwork != null || uri == null) return current
    val cover = key(current.id, uri) {
        produceState<Bitmap?>(null) { value = withContext(Dispatchers.IO) { readCover(context, uri) } }
    }
    return current.copy(artwork = cover.value)
}
