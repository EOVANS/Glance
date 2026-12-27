package dev.standplay

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

internal data class Notice(val key: String, val app: String, val icon: Bitmap?,
                           val title: String, val message: String, val time: Long = SystemClock.elapsedRealtime())

// Main-thread, foreground-only delivery. Never cancel, persist, or replay the user's notifications.
internal object Notices {
    var current by mutableStateOf<Notice?>(null)
    var enabled = false
        private set
    var details = false
        private set
    var suppress = false
        private set
    var service: MediaAccessService? = null
    fun configure(on: Boolean, hush: Boolean = false, show: Boolean = false) {
        enabled = on
        details = on && show
        suppress = on && hush
        current = null
        service?.applyHints()
    }
}

class MediaAccessService : NotificationListenerService() {
    private var requested = false
    internal fun applyHints() {
        if (requested == Notices.suppress) return
        try {
            requestListenerHints(if (Notices.suppress) HINT_HOST_DISABLE_EFFECTS else 0)
            requested = Notices.suppress
        } catch (_: SecurityException) { requested = false }
    }
    override fun onListenerConnected() {
        Notices.service = this
        requested = false
        applyHints()
    }
    override fun onListenerDisconnected() {
        if (Notices.service === this) {
            Notices.service = null
            Notices.current = null
        }
        requested = false
    }
    override fun onDestroy() {
        onListenerDisconnected()
        super.onDestroy()
    }
    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (Notices.current?.key == sbn.key) Notices.current = null
    }
    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        if (!Notices.enabled || sbn.packageName == packageName || sbn.isOngoing ||
            sbn.user != android.os.Process.myUserHandle() ||
            getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
        val n = sbn.notification
        if (n.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_FOREGROUND_SERVICE) != 0 ||
            n.category in listOf(Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_PROGRESS,
                Notification.CATEGORY_ALARM, Notification.CATEGORY_CALL, Notification.CATEGORY_SERVICE) ||
            n.visibility == Notification.VISIBILITY_SECRET) return
        val rank = Ranking()
        if (rankingMap.getRanking(sbn.key, rank) &&
            (!rank.matchesInterruptionFilter() || rank.importance < NotificationManager.IMPORTANCE_DEFAULT)) return
        val old = Notices.current
        if (old?.key == sbn.key && n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0) return
        val pm = packageManager
        val info = runCatching { pm.getApplicationInfo(sbn.packageName, 0) }.getOrNull()
        val label = runCatching { info?.loadLabel(pm)?.toString() }.getOrNull() ?: sbn.packageName
        val icon = runCatching { (info?.loadIcon(pm) ?: n.smallIcon?.loadDrawable(this))?.toBitmap(240,240) }.getOrNull()
        fun extra(key: String): String = if (!Notices.details) "" else
            runCatching { n.extras?.getCharSequence(key)?.toString()?.take(200).orEmpty() }.getOrDefault("")
        val title = extra(Notification.EXTRA_TITLE).ifBlank { label }
        val body = extra(Notification.EXTRA_TEXT).ifBlank { extra(Notification.EXTRA_BIG_TEXT) }
        if (old?.key == sbn.key && old.title == title && old.message == body) return
        Notices.current = Notice(sbn.key, label, icon, title, body)
    }
}

@Composable
internal fun ObserveNotices(prefs: Preferences) {
    val context = LocalContext.current
    val enabled = prefs.notices
    val suppress = prefs.hush
    val details = prefs.details
    LifecycleResumeEffect(enabled, suppress, details) {
        Notices.configure(enabled, suppress, details)
        // 覆盖安装或系统强制停止后，系统可能不会重新绑定通知监听服务；在前台时主动请求重绑
        if (Notices.service == null && notificationAccess(context)) runCatching {
            NotificationListenerService.requestRebind(ComponentName(context, MediaAccessService::class.java))
        }
        onPauseOrDispose { Notices.configure(false) }
    }
}

@Composable
internal fun NoticeOverlay(item: Notice, dismiss: () -> Unit) {
    BackHandler(onBack = dismiss)
    val enter = remember { Animatable(0f) }
    val move = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(item) {
        enter.animateTo(1f, spring(.78f, 240f))
        delay(1440)
        move.animateTo(1f, tween(470, easing = FastOutSlowInEasing))
        reveal.animateTo(1f, tween(280))
        delay(3500)
        dismiss()
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF121212).copy(.78f))
        .background(Color.Black.copy(move.value * .92f))
        .clickable(interactionSource = null, indication = null, onClick = dismiss)) {
        val w = maxWidth
        val h = maxHeight
        val s = minOf(w, h)
        val wide = w > h
        val t = move.value
        val a = enter.value
        val size = s * (.45f - .24f * t)
        val logoX = (w - size) * (.5f * (1 - t)) + w * (.065f * t)
        val logoY = (h - size) / 2 - s * (.105f * (1 - t)) + h * (.61f * (1 - a))
        Box(Modifier.offset(logoX, logoY).size(size).graphicsLayer {
            alpha = a.coerceIn(0f,1f)
            scaleX = .72f + a * .28f
            scaleY = scaleX
        }) {
            if (item.icon != null) Image(item.icon.asImageBitmap(), null, Modifier.fillMaxSize())
            else Icon(Icons.Rounded.Notifications, null, Modifier.fillMaxSize(), tint = Color.White)
        }
        Column(Modifier.align(Alignment.Center).offset(y = s * .24f + h * (.72f * (1 - a)))
            .graphicsLayer { alpha = (a - t * 3).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally) {
            Label(item.app, s * .082f, Color.White)
            Label(tr("通知", "Notification", "通知"), s * .051f, Color.Gray)
        }
        val left = w * .065f + s * .26f
        Column(Modifier.align(Alignment.CenterStart).padding(start = left, end = w * .06f)
            .graphicsLayer { alpha = reveal.value; translationX = (1 - reveal.value) * 32.dp.toPx() }) {
            Label(tr("刚刚", "Just now", "たった今"), s * .065f, Color.LightGray)
            Text(item.title, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                fontSize = ((s.value * .11f).coerceIn(20f, 58f)).sp, overflow = TextOverflow.Ellipsis)
            Text(item.message.ifBlank { tr("新通知", "New notification", "新しい通知") }, color = Color.White.copy(.8f),
                fontSize = (s.value * .082f).coerceIn(16f, 42f).sp, maxLines = if (wide) 2 else 5,
                overflow = TextOverflow.Ellipsis)
        }
    }
}
