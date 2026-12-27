package dev.standplay

import android.media.session.PlaybackState

internal fun playhead(position: Long, updatedAt: Long, speed: Float, moving: Boolean,
                      duration: Long, now: Long): Long {
    if (position < 0) return -1
    val elapsed = if (moving && updatedAt in 1..now && speed.isFinite()) now - updatedAt else 0
    val result = position + if (elapsed == 0L) 0 else (elapsed * speed.toDouble()).toLong()
    return result.coerceIn(0L, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
}

internal fun priority(state: Int) = when (state) {
    PlaybackState.STATE_PLAYING, PlaybackState.STATE_FAST_FORWARDING, PlaybackState.STATE_REWINDING -> 4
    PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING,
    PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
    PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM -> 3
    PlaybackState.STATE_PAUSED -> 2
    PlaybackState.STATE_STOPPED -> 1
    else -> 0
}

internal fun timestamp(ms: Long): String {
    if (ms < 0) return "–:––"
    val seconds = ms / 1000
    val mins = seconds / 60
    val prefix = if (mins < 60) "$mins" else "${mins / 60}:${(mins % 60).toString().padStart(2, '0')}"
    return "$prefix:${(seconds % 60).toString().padStart(2, '0')}"
}
