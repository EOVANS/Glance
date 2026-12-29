package dev.standplay

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal fun Screen.homeIndex(faces: List<Face>): Int =
    if (page == Page.Album) faces.size else faces.indexOf(face).coerceAtLeast(0)

internal fun Screen.homeAt(index: Int, faces: List<Face>): Screen =
    if (index == faces.size) copy(page = Page.Album) else copy(page = Page.Clock, face = faces[index])

// The first and last dot centres are the two ends. Never wrap while scrubbing.
internal fun scrubPage(x: Float, width: Float, inset: Float, last: Int): Float {
    if (last <= 0 || width <= inset * 2) return 0f
    return ((x - inset) / (width - 2 * inset)).coerceIn(0f, 1f) * last
}

@Composable
internal fun StyleScrubber(
    faces: List<Face>,
    position: Float,
    pressed: Boolean,
    enabled: Boolean,
    onMove: (Float) -> Unit,
    onRelease: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    spacious: Boolean = false
) {
    val last = faces.size // The album follows the visible styles.
    val inset = 14.dp
    val index = position.roundToInt().coerceIn(0, last)
    val emphasis by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = .82f, stiffness = 480f), label = "指示条按压")
    val move by rememberUpdatedState(onMove)
    val release by rememberUpdatedState(onRelease)
    val cancel by rememberUpdatedState(onCancel)
    val interval = if (spacious) 34.dp else 10.dp
    Canvas(modifier.width(maxOf(48.dp, interval * last) + inset * 2).height(48.dp)
        .systemGestureExclusion()
        .semantics {
            contentDescription = tr("快速切换样式", "Browse styles", "スタイルを切り替え")
            stateDescription = faces.getOrNull(index)?.title ?: tr("相册", "Photos", "アルバム")
            progressBarRangeInfo = ProgressBarRangeInfo(position, 0f..last.toFloat(), last - 1)
            setProgress { value ->
                val target = value.roundToInt().coerceIn(0, last)
                if (enabled && target != index) { release(target); true } else false
            }
        }
        .pointerInput(faces, enabled) {
            if (!enabled) return@pointerInput
            val edge = inset.toPx()
            fun page(x: Float) = scrubPage(x, size.width.toFloat(), edge, last)
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                move(page(down.position.x))
                var released = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) break
                        val up = change.changedToUp()
                        change.consume()
                        val positionAtFinger = page(change.position.x)
                        move(positionAtFinger)
                        if (up) {
                            released = true
                            release(positionAtFinger.roundToInt())
                            break
                        }
                    }
                } finally {
                    if (!released) cancel()
                }
            }
        }) {
        // Only the background and thumb grow. The dot centres stay under the finger.
        val edge = inset.toPx()
        val spacing = (size.width - edge * 2) / last
        val halfHeight = ((if (spacious) 15f else 8.5f) + 3f * emphasis).dp.toPx()
        val margin = (2f - 2f * emphasis).dp.toPx()
        drawRoundRect(Color.Black.copy(alpha = .32f + .2f * emphasis),
            Offset(margin, center.y - halfHeight), Size(size.width - margin * 2, halfHeight * 2),
            CornerRadius(halfHeight))
        for (i in 0..last) {
            drawCircle(Color.White.copy(.42f), (if (spacious) 4.dp else 2.5.dp).toPx(), Offset(edge + i * spacing, center.y))
        }
        drawCircle(Color.White, ((if (spacious) 5f else 2.5f) + 1.45f * emphasis).dp.toPx(),
            Offset(edge + position * spacing, center.y))
    }
}
