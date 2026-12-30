package dev.standplay

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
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
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.topappbar.TopAppBarSurface
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.chip.ChipTabRow
import com.itos.coui.chip.CouiChipTabItem
import com.itos.coui.segmentbutton.CouiSegmentedControlDefaults
import com.itos.coui.theme.CouiTypography

@Composable
internal fun LicenseFilters(selected: ProjectGroup, select: (ProjectGroup) -> Unit, query: String, edit: (String) -> Unit) {
    val backdrop = rememberCouiBackdrop()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth()) {
            Spacer(Modifier.matchParentSize().couiBackdrop(backdrop).background(ui.background))
            if (Build.VERSION.SDK_INT >= 34) {
                ChipTabRow(modifier = Modifier.fillMaxWidth(), backdrop = backdrop, selectedKey = selected,
                    onSelectedKeyChange = { select(it as ProjectGroup) },
                    items = ProjectGroup.entries.map { group ->
                        CouiChipTabItem(group, group.title, icon = { SubIcon(group.icon, null, Modifier.size(16.dp)) })
                    })
            } else {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProjectGroup.entries.forEach { group ->
                        Choice(group.title, primary = selected == group) { select(group) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ui.surface)
            .padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SubIcon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = ui.note)
            CouiTextField(modifier = Modifier.weight(1f), value = query, onValueChange = edit,
                placeholder = licenseSearchHint,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 13.dp),
                textStyle = TextStyle(fontFamily = inputFont(query.ifEmpty { licenseSearchHint }), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal))
            if (query.isNotEmpty()) {
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { edit("") }, contentAlignment = Alignment.Center) {
                    SubIcon(Icons.Rounded.Close, tr("清空", "Clear", "クリア"), Modifier.size(18.dp), tint = ui.note)
                }
            }
        }
    }
}

internal const val usesCoui = true

@Composable
internal fun EdgePage(
    modifier: Modifier, header: @Composable () -> Unit, content: @Composable (PaddingValues) -> Unit
) {
    CouiScaffold(modifier = modifier, containerColor = ui.background, windowInsets = WindowInsets(0),
        topBar = {
            TopAppBarSurface(modifier = Modifier.fillMaxWidth(), useCouiBlur = true) {
                Box(Modifier.fillMaxWidth().windowInsetsPadding(topSafeArea).padding(vertical = 6.dp)) { header() }
            }
        }, content = content)
}

private val defaultCouiTypography = CouiTypography()
private fun controlTypography(font: FontFamily) = defaultCouiTypography.copy(
    body = defaultCouiTypography.body.copy(fontFamily = font),
    label = defaultCouiTypography.label.copy(fontFamily = font),
    menuItem = defaultCouiTypography.menuItem.copy(fontFamily = font),
    chipLabelFontFamily = font,
    dialogTitleFontFamily = font,
    dialogMessageFontFamily = font,
    dialogButtonFontFamily = font,
    dialogInputFontFamily = FontFamily.Default,
    dialogCounterFontFamily = LatinUiFont,
)

@Composable internal fun SecondaryTheme(dark: Boolean = true, accent: Color? = null, content: @Composable () -> Unit) {
    val preset = if (dark) CouiPresets.Dark else CouiPresets.Light
    val scheme = if (accent == null) preset else preset.copy(accent = accent, accentOnSurface = accent)
    val font = if (appLang == AppLang.En) LatinUiFont else FontFamily.Default
    CouiTheme(darkTheme = dark, colorScheme = scheme, typography = remember(font) { controlTypography(font) }) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    }
}
@Composable internal fun Tabs(labels: List<String>, selected: Int, modifier: Modifier, change: (Int) -> Unit) {
    val style = CouiSegmentedControlDefaults.textStyle().copy(fontFamily = CouiTheme.typography.label.fontFamily)
    SegmentedControl(modifier = modifier, labels = labels, selectedIndex = selected, onSelected = change,
        small = true, textStyle = style)
}
@Composable
private fun primaryColors() = CouiButtonDefaults.primaryColors().let { colors ->
    colors.copy(content = colors.surface.contrastingInk())
}

@Composable internal fun Choice(label: String, primary: Boolean = false, modifier: Modifier = Modifier,
                               enabled: Boolean = true, click: () -> Unit) {
    CouiButton(modifier = modifier, onClick = click, enabled = enabled,
        colors = if (primary) primaryColors() else CouiButtonDefaults.secondaryColors(),
        style = if (primary) CouiButtonStyle.Primary else CouiButtonStyle.Secondary) {
        CouiText(text = label, kind = CouiTextKind.Button, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
@Composable internal fun ChoiceIcon(confirm: Boolean, click: () -> Unit, modifier: Modifier = Modifier,
                                    enabled: Boolean = true, content: @Composable () -> Unit) {
    CouiButton(modifier = modifier.size(42.dp), onClick = click, enabled = enabled, contentPadding = PaddingValues(0.dp),
        colors = if (confirm) primaryColors() else CouiButtonDefaults.secondaryColors(),
        style = if (confirm) CouiButtonStyle.Primary else CouiButtonStyle.Secondary) { content() }
}
@Composable internal fun ChoiceSwitch(on: Boolean, click: () -> Unit) {
    CouiSwitch(checked = on, onCheckedChange = { if (it != on) click() })
}
@Composable internal fun ChoiceMark(on: Boolean) { RadioButton(selected = on) }
@Composable internal fun ChoiceInput(title: String, text: String, lines: Int = 1,
                                      end: (@Composable () -> Unit)? = null, change: (String) -> Unit) {
    CouiTextField(modifier = Modifier.fillMaxWidth().background(CouiTheme.colorScheme.surface, RoundedCornerShape(18.dp)),
        textStyle = TextStyle(fontFamily = inputFont(text)),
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
        colors = when (style) {
            SubButtonStyle.Primary -> primaryColors()
            SubButtonStyle.Secondary -> CouiButtonDefaults.secondaryColors()
            SubButtonStyle.Transparent -> CouiButtonDefaults.transparentColors()
        },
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

// COUI 的条目文字未开放字体族覆盖，这里沿用其字号、字重与行距规则并统一使用界面字体。
@Composable internal fun SubText(
    text: String,
    modifier: Modifier = Modifier,
    kind: SubTextKind = SubTextKind.Title,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
) {
    val ink = color.takeOrElse { CouiTheme.contentColor }
    val size = when (kind) {
        SubTextKind.Title, SubTextKind.Button -> 16.sp
        SubTextKind.Summary -> 13.sp
        SubTextKind.Value -> 14.sp
        SubTextKind.GroupTitle -> 12.sp
    }
    val weight = when (kind) {
        SubTextKind.Title, SubTextKind.Button, SubTextKind.GroupTitle -> FontWeight.Medium
        else -> FontWeight.Normal
    }
    val line = when (kind) {
        SubTextKind.Title, SubTextKind.Button -> 21.sp
        SubTextKind.Summary -> 18.sp
        SubTextKind.Value -> 20.sp
        SubTextKind.GroupTitle -> 16.sp
    }
    val align = textAlign ?: when (kind) {
        SubTextKind.Title, SubTextKind.Summary -> TextAlign.Start
        else -> TextAlign.Center
    }
    BasicText(text = remember(text) { interfaceText(text) }, modifier = modifier, maxLines = maxLines, overflow = overflow,
        style = TextStyle(color = ink, fontFamily = FontFamily.Default, fontSize = size, fontWeight = weight,
            lineHeight = line, textAlign = align,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
            lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Top,
                trim = LineHeightStyle.Trim.LastLineBottom, mode = LineHeightStyle.Mode.Minimum)))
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
            colors = if (confirmPrimary) primaryColors() else null,
            style = if (confirmPrimary) CouiButtonStyle.Primary else CouiButtonStyle.Secondary,
        ),
        dismissAction = dismissLabel?.let { CouiDialogAction(text = it, onClick = onDismiss) },
        // COUI insets its built-in message only. Match it for custom content, once.
        content = {
            Column(Modifier.fillMaxWidth().padding(horizontal = CouiDialogDefaults.contentPadding), content = content)
        },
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
                drawArc(colors.onSurface.copy(alpha = .22f), 0f, 360f, false, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(colors.onSurface, 0f, 110f, false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            CouiText(text = message.ifBlank { "正在加载" }, kind = CouiTextKind.ItemTitle,
                color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}
