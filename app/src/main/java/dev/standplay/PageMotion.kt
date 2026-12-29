package dev.standplay

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.BackEventCompat
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs

private val backCorner = 24.dp
private val backShape = RoundedCornerShape(backCorner)
internal const val BackMillis = 340
internal const val UnderlayDim = .55f
internal val LocalBackEnabled = compositionLocalOf { true }

// The departing layer keeps rounded corners and a soft shadow; the layer below is dimmed instead of outlined.
internal fun Modifier.backEdge(amount: () -> Float): Modifier =
    graphicsLayer {
        val strength = (amount() * 8f).coerceIn(0f, 1f)
        if (strength > 0f) {
            shape = backShape
            clip = true
            shadowElevation = 18.dp.toPx() * strength
        }
    }

@Composable
internal fun AnimatedVisibilityScope.PageLayer(dim: Boolean = false, content: @Composable () -> Unit) {
    val phase = transition.animateFloat(transitionSpec = { tween(BackMillis) }, label = "返回圆角") {
        if (it == EnterExitState.PostExit) 1f else 0f
    }
    val shade = transition.animateFloat(transitionSpec = { tween(BackMillis) }, label = "下层压暗") {
        if (dim && it == EnterExitState.PreEnter) 1f else 0f
    }
    Box(Modifier.fillMaxSize().backEdge { phase.value }) {
        content()
        if (shade.value > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = shade.value * UnderlayDim)))
        }
    }
}

// Keep the outgoing page opaque above the previous one; the previous page settles from a dimmed,
// slightly smaller layer instead of cross-fading two sets of labels.
internal fun returnLayers(): ContentTransform =
    (scaleIn(tween(BackMillis), .96f) togetherWith returnExit()).apply { targetContentZIndex = -1f }

internal fun returnExit(): ExitTransition =
    slideOutHorizontally(tween(BackMillis)) { it } + scaleOut(tween(BackMillis), .94f)

@Composable
internal fun rememberBackGesture(
    screen: Screen, enabled: Boolean, predictive: Boolean, back: () -> Unit
): State<Float> {
    val progress = remember(screen) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled && !predictive, onBack = back)
    PredictiveBackHandler(enabled && predictive) { events ->
        try {
            events.collect {
                val side = if (it.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                progress.snapTo(side * it.progress.coerceIn(0f, 1f) * .38f)
            }
            val remaining = (BackMillis * (1f - abs(progress.value))).toInt()
            progress.animateTo(if (progress.value < 0f) -1f else 1f, tween(remaining))
            back()
        } catch (cancelled: CancellationException) {
            scope.launch { progress.animateTo(0f, spring(.94f, 500f)) }
            throw cancelled
        }
    }
    return progress.asState()
}

// Bars remain transient in standby. Their visibility must not change the measured viewport.
internal val topSafeArea: WindowInsets
    @Composable get() = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top)

internal val navigationSafeArea: WindowInsets
    @Composable get() = WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)

@Composable
internal fun Modifier.secondaryInsets() = windowInsetsPadding(navigationSafeArea).imePadding()

// Seek the same transition that buttons use. Only commit navigation when Android
// completes the gesture, so cancellation keeps scroll positions and unsaved edits.
@Composable
internal fun <T> pageTransition(
    page: T, previous: T, canGoBack: Boolean, predictive: Boolean, label: String, back: () -> Unit
): Transition<T> {
    val state = remember { SeekableTransitionState(page) }
    val transition = rememberTransition(state, label)
    val scope = rememberCoroutineScope()
    LaunchedEffect(page) { state.animateTo(page) }
    val enabled = canGoBack && LocalBackEnabled.current
    BackHandler(enabled = enabled && !predictive, onBack = back)
    PredictiveBackHandler(enabled = enabled && predictive) { events ->
        try {
            events.collect { event ->
                // Reserve the end for release, keeping the outgoing page composed if cancelled.
                state.seekTo(event.progress.coerceIn(0f, 1f) * .38f, previous)
            }
            back()
        } catch (cancelled: CancellationException) {
            scope.launch { state.animateTo(page) }
            throw cancelled
        }
    }
    return transition
}
