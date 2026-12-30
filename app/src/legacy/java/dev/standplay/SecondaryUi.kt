package dev.standplay

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal const val usesCoui = false

@Composable
internal fun LicenseFilters(selected: ProjectGroup, select: (ProjectGroup) -> Unit, query: String, edit: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProjectGroup.entries.forEach { group ->
                FilterChip(selected == group, { select(group) }, { UiText(group.title) },
                    leadingIcon = { Icon(group.icon, null, Modifier.size(16.dp)) })
            }
        }
        OutlinedTextField(query, edit, Modifier.fillMaxWidth(), textStyle = LocalTextStyle.current.copy(fontFamily = inputFont(query)), placeholder = { UiText(licenseSearchHint) }, singleLine = true)
    }
}

@Composable
internal fun EdgePage(
    modifier: Modifier, header: @Composable () -> Unit, content: @Composable (PaddingValues) -> Unit
) {
    Column(modifier.background(ui.background).windowInsetsPadding(topSafeArea)) {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { header() }
        Box(Modifier.fillMaxWidth().weight(1f)) { content(PaddingValues(0.dp)) }
    }
}

@Composable internal fun SecondaryTheme(dark: Boolean = true, accent: Color? = null, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides if (dark) Color(0xFFE6E0E9) else Color(0xFF1B1B1B), content = content)
}
@Composable internal fun Tabs(labels: List<String>, selected: Int, modifier: Modifier, change: (Int) -> Unit) {
    Row(modifier) {
        labels.forEachIndexed { i, s ->
            TextButton({ change(i) }, Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
                UiText(s, color = if (selected == i) ui.accent else ui.note)
            }
        }
    }
}
@Composable internal fun Choice(label: String, primary: Boolean = false, modifier: Modifier = Modifier,
                               enabled: Boolean = true, click: () -> Unit) {
    if (primary) Button(onClick = click, modifier = modifier, enabled = enabled) { UiText(label) }
    else FilledTonalButton(onClick = click, modifier = modifier, enabled = enabled) { UiText(label) }
}
@Composable internal fun ChoiceIcon(confirm: Boolean, click: () -> Unit, modifier: Modifier = Modifier,
                                    enabled: Boolean = true, content: @Composable () -> Unit) {
    IconButton(onClick = click, modifier = modifier, enabled = enabled) { content() }
}
@Composable internal fun ChoiceSwitch(on: Boolean, click: () -> Unit) { Switch(on, { click() }) }
@Composable internal fun ChoiceMark(on: Boolean) { RadioButton(on, null) }
@Composable internal fun ChoiceInput(title: String, text: String, lines: Int = 1,
                                      end: (@Composable () -> Unit)? = null, change: (String) -> Unit) {
    OutlinedTextField(text, change, Modifier.fillMaxWidth(), textStyle = LocalTextStyle.current.copy(fontFamily = inputFont(text)), label = { UiText(title) }, maxLines = lines, trailingIcon = end)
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
    when (style) {
        SubButtonStyle.Primary -> Button(onClick = onClick, modifier = modifier, enabled = enabled,
            contentPadding = contentPadding, content = content)
        SubButtonStyle.Secondary -> FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled,
            contentPadding = contentPadding, content = content)
        SubButtonStyle.Transparent -> TextButton(onClick = onClick, modifier = modifier, enabled = enabled,
            contentPadding = contentPadding, content = content)
    }
}

@Composable internal fun SubIcon(icon: ImageVector, description: String?, modifier: Modifier = Modifier,
                                 tint: Color = Color.Unspecified) {
    if (tint == Color.Unspecified) Icon(icon, description, modifier) else Icon(icon, description, modifier, tint = tint)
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
    val ink = if (color == Color.Unspecified) LocalContentColor.current else color
    val align = textAlign ?: when (kind) {
        SubTextKind.Title, SubTextKind.Summary -> TextAlign.Start
        else -> TextAlign.Center
    }
    UiText(text = text, modifier = modifier, color = ink, fontSize = size, fontWeight = weight,
        maxLines = maxLines, overflow = overflow, textAlign = align)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { UiText(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!message.isNullOrEmpty()) UiText(message)
                content()
            }
        },
        confirmButton = { TextButton(onClick = onConfirm, enabled = confirmEnabled) { UiText(confirmLabel) } },
        dismissButton = dismissLabel?.let { { TextButton(onClick = onDismiss) { UiText(it) } } },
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
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { UiText(title) },
        text = {
            OutlinedTextField(
                value = text,
                textStyle = LocalTextStyle.current.copy(fontFamily = inputFont(text)),
                onValueChange = { input ->
                    val value = if (numeric) input.filter(Char::isDigit).take(maxLength) else input.take(maxLength)
                    text = value
                },
                singleLine = true,
                label = { if (placeholder.isNotBlank()) UiText(placeholder) },
                keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }, enabled = confirmEnabled(text)) { UiText(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { UiText(dismissLabel) } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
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
    val slider = rememberSliderState()
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(progress, dragging) {
        if (!dragging) slider.value = progress
    }
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Slider(
            state = slider,
            enabled = seekable,
            onValueChange = {
                dragging = true
                slider.value = it
            },
            onValueChangeFinished = {
                dragging = false
                onSeek(slider.value)
            },
            modifier = Modifier.fillMaxWidth(),
            thumb = { if (seekable) Spacer(Modifier.size(16.dp).background(color, CircleShape)) },
            track = {
                LinearWavyProgressIndicator(
                    progress = { slider.value },
                    modifier = Modifier.fillMaxWidth(),
                    color = color,
                    trackColor = trackColor,
                    gapSize = 0.dp,
                    stopSize = 0.dp,
                    amplitude = { if (playing) 1f else 0f },
                    wavelength = 22.dp,
                    waveSpeed = if (playing) 18.dp else 0.dp,
                )
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            UiText(elapsed(slider.value), color = color.copy(alpha = .82f), fontSize = 11.sp)
            UiText(duration, color = color.copy(alpha = .82f), fontSize = 11.sp)
        }
    }
}

@Composable internal fun SubLoading(visible: Boolean, message: String) {
    if (!visible) return
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(color = Color.White)
            UiText(message.ifBlank { "正在加载" }, color = Color.White)
        }
    }
}
