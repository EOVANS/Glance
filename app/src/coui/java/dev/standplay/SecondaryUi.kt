package dev.standplay

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.dialog.InputDialog as CouiInputDialog
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.progressbar.CouiProgressBarDefaults
import com.itos.coui.progressbar.ProgressBar as CouiProgressBar
import com.itos.coui.radiobutton.RadioButton
import com.itos.coui.segmentbutton.SegmentedControl
import com.itos.coui.slider.CouiSliderDefaults
import com.itos.coui.slider.Slider as CouiSlider
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.textfield.TextField as CouiTextField
import com.itos.coui.theme.CouiPresets
import com.itos.coui.theme.CouiTheme

@Composable internal fun SecondaryTheme(dark: Boolean = true, accent: Color? = null, content: @Composable () -> Unit) {
    val preset = if (dark) CouiPresets.Dark else CouiPresets.Light
    val scheme = if (accent == null) preset else preset.copy(accent = accent, accentOnSurface = accent)
    CouiTheme(darkTheme = dark, colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    }
}
@Composable internal fun Tabs(labels: List<String>, selected: Int, modifier: Modifier, change: (Int) -> Unit) {
    SegmentedControl(modifier = modifier, labels = labels, selectedIndex = selected, onSelected = change, small = true)
}
@Composable internal fun Choice(label: String, primary: Boolean = false, modifier: Modifier = Modifier,
                               enabled: Boolean = true, click: () -> Unit) {
    CouiButton(modifier = modifier, onClick = click, enabled = enabled,
        style = if (primary) CouiButtonStyle.Primary else CouiButtonStyle.Secondary) {
        CouiText(text = label, kind = CouiTextKind.Button, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
@Composable internal fun ChoiceIcon(confirm: Boolean, click: () -> Unit, modifier: Modifier = Modifier,
                                    enabled: Boolean = true, content: @Composable () -> Unit) {
    CouiButton(modifier = modifier.size(42.dp), onClick = click, enabled = enabled, contentPadding = PaddingValues(0.dp),
        style = if (confirm) CouiButtonStyle.Primary else CouiButtonStyle.Secondary) { content() }
}
@Composable internal fun ChoiceSwitch(on: Boolean, click: () -> Unit) {
    CouiSwitch(checked = on, onCheckedChange = { if (it != on) click() })
}
@Composable internal fun ChoiceMark(on: Boolean) { RadioButton(selected = on) }
@Composable internal fun ChoiceInput(title: String, text: String, lines: Int = 1,
                                      end: (@Composable () -> Unit)? = null, change: (String) -> Unit) {
    CouiTextField(modifier = Modifier.fillMaxWidth().background(Color(0xFF202024), RoundedCornerShape(18.dp)),
        title = title, value = text, onValueChange = change, maxLines = lines, trailing = end)
}

internal enum class SubButtonStyle { Primary, Secondary, Transparent }

@Composable internal fun SubButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    style: SubButtonStyle = SubButtonStyle.Secondary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
    content: @Composable RowScope.() -> Unit,
) {
    CouiButton(modifier = modifier, onClick = onClick, enabled = enabled,
        style = when (style) {
            SubButtonStyle.Primary -> CouiButtonStyle.Primary
            SubButtonStyle.Secondary -> CouiButtonStyle.Secondary
            SubButtonStyle.Transparent -> CouiButtonStyle.Transparent
        }, contentPadding = contentPadding, content = content)
}

@Composable internal fun SubIcon(icon: ImageVector, description: String?, modifier: Modifier = Modifier,
                                 tint: Color = Color.Unspecified) {
    if (tint == Color.Unspecified) CouiIcon(modifier = modifier, imageVector = icon, contentDescription = description)
    else CouiIcon(modifier = modifier, imageVector = icon, contentDescription = description, tint = tint)
}

internal enum class SubTextKind { Title, Summary, Value, GroupTitle, Button }

@Composable internal fun SubText(
    text: String,
    modifier: Modifier = Modifier,
    kind: SubTextKind = SubTextKind.Title,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
) {
    val mapped = when (kind) {
        SubTextKind.Title -> CouiTextKind.ItemTitle
        SubTextKind.Summary -> CouiTextKind.ItemSummary
        SubTextKind.Value -> CouiTextKind.ItemValue
        SubTextKind.GroupTitle -> CouiTextKind.GroupTitle
        SubTextKind.Button -> CouiTextKind.Button
    }
    CouiText(modifier = modifier, text = text, kind = mapped, color = color,
        textAlign = textAlign, maxLines = maxLines, overflow = overflow)
}

@Composable internal fun SubDialog(
    visible: Boolean,
    title: String,
    confirmLabel: String = "确定",
    dismissLabel: String? = null,
    confirmEnabled: Boolean = true,
    confirmPrimary: Boolean = false,
    message: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    if (!visible) return
    CouiDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        confirmAction = CouiDialogAction(
            text = confirmLabel,
            onClick = onConfirm,
            enabled = confirmEnabled,
            style = if (confirmPrimary) CouiButtonStyle.Primary else CouiButtonStyle.Secondary,
        ),
        dismissAction = dismissLabel?.let { CouiDialogAction(text = it, onClick = onDismiss) },
        content = content,
    )
}

@Composable internal fun SubInputDialog(
    visible: Boolean,
    title: String,
    initial: String = "",
    placeholder: String = "",
    confirmLabel: String = "确定",
    dismissLabel: String = "取消",
    numeric: Boolean = false,
    maxLength: Int = 8,
    confirmEnabled: (String) -> Boolean = { it.isNotBlank() },
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val state = rememberTextFieldState(initialText = initial)
    val text = state.text.toString()
    val filter = remember(numeric, maxLength) {
        InputTransformation {
            val value = asCharSequence()
            if (value.length > maxLength || (numeric && value.any { !it.isDigit() })) revertAllChanges()
        }
    }
    CouiInputDialog(
        state = state,
        onDismissRequest = onDismiss,
        title = title,
        placeholder = placeholder.ifBlank { null },
        confirmAction = CouiDialogAction(
            text = confirmLabel,
            onClick = { onConfirm(state.text.toString()) },
            enabled = confirmEnabled(text),
        ),
        dismissAction = CouiDialogAction(text = dismissLabel, onClick = onDismiss),
        inputTransformation = filter,
    )
}

@Composable internal fun SubProgress(
    progress: Float,
    playing: Boolean,
    seekable: Boolean,
    elapsed: (Float) -> String,
    duration: String,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = .3f),
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        CouiProgressBar(
            modifier = modifier,
            progress = progress,
            playing = playing,
            onSeek = if (seekable) onSeek else null,
            showConicLight = true,
            dark = true,
            color = color,
            trackColor = trackColor,
            textStyle = CouiProgressBarDefaults.textStyle(color.copy(alpha = .82f)),
            elapsedText = elapsed,
            durationText = duration,
        )
    } else {
        var draft by remember { mutableStateOf<Float?>(null) }
        val value = draft ?: progress
        Column(modifier, verticalArrangement = Arrangement.Center) {
            CouiSlider(
                modifier = Modifier.fillMaxWidth().height(28.dp),
                value = value,
                onValueChange = { draft = it },
                onValueChangeFinished = {
                    draft?.let(onSeek)
                    draft = null
                },
                enabled = seekable,
                dark = true,
                colors = CouiSliderDefaults.colors(primary = color, dark = true, enabled = seekable),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CouiText(text = elapsed(value), kind = CouiTextKind.ItemValue, color = color.copy(alpha = .82f))
                CouiText(text = duration, kind = CouiTextKind.ItemValue, color = color.copy(alpha = .82f))
            }
        }
    }
}

@Composable internal fun SubLoading(visible: Boolean, message: String) {
    if (!visible) return
    val colors = CouiTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "加载")
    val angle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "加载旋转")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(min = 180.dp, max = 280.dp)
            .background(colors.surface.copy(alpha = .94f), RoundedCornerShape(36.dp))
            .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Canvas(Modifier.size(32.dp).graphicsLayer { rotationZ = angle }) {
                val stroke = 3.dp.toPx()
                drawArc(Color.White.copy(alpha = .22f), 0f, 360f, false, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(Color.White, 0f, 110f, false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            CouiText(text = message.ifBlank { "正在加载" }, kind = CouiTextKind.ItemTitle,
                color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}
