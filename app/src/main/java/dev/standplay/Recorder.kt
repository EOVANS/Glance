package dev.standplay

import android.Manifest
import android.content.pm.PackageManager
import android.media.*
import android.os.*
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.*
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.sqrt

@Suppress("DEPRECATION")
@Composable
internal fun Recorder(wide: Boolean, s: Dp, ink: Color, active: Boolean) {
    val context = LocalContext.current
    val directory = remember { File(context.filesDir, "recordings") }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    var start by remember { mutableLongStateOf(0L) }
    var sum by remember { mutableLongStateOf(0L) }
    var paused by remember { mutableStateOf(false) }
    var duration by remember { mutableLongStateOf(0L) }
    var message by remember { mutableStateOf("点击麦克风开始录音") }
    var bars by remember { mutableStateOf(emptyList<Float>()) }
    var library by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    fun stop() {
        val r = recorder ?: return
        recorder = null
        val saved = runCatching { r.stop() }.isSuccess
        runCatching { r.release() }
        val output = file
        if (saved && output != null && output.length() > 0) message = "录音已保存"
        else {
            output?.delete()
            message = "录音过短或录制失败，未保存"
        }
        paused = false
        file = null
    }
    fun record() {
        if (recorder != null || !active) return
        try {
            directory.mkdirs()
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"))
            val output = File(directory, "Glance-$stamp.m4a")
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
            recorder = r
            file = output
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(128000)
            r.setAudioSamplingRate(44100)
            r.setOutputFile(output)
            r.setOnErrorListener { current, _, _ -> if (current === recorder) stop() }
            r.prepare()
            r.start()
            sum = 0L
            duration = 0L
            bars = emptyList()
            start = SystemClock.elapsedRealtime()
        } catch (_: Exception) {
            stop()
            message = "录音失败，请检查麦克风和可用空间"
        }
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) record() else message = "请允许使用麦克风"
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stop() }
    DisposableEffect(Unit) { onDispose { stop() } }
    LaunchedEffect(recorder, paused) {
        val r = recorder ?: return@LaunchedEffect
        while (!paused && recorder === r) {
            duration = sum + (SystemClock.elapsedRealtime() - start)
            val peak = runCatching { r.maxAmplitude }.getOrDefault(0)
            bars = bars.takeLast(49) + sqrt(peak.coerceIn(0,32767) / 32767f)
            delay(75)
        }
    }
    SecondaryTheme(accent = ink) {
        Split(wide, Modifier.fillMaxSize(), {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SubText(if (recorder == null) message else if (paused) "已暂停" else "正在录音",
                    kind = SubTextKind.Title, color = ink)
                Digits(timestamp(duration), Color.White, Modifier.size(s * .68f, s * .21f))
                Canvas(Modifier.size(s * .67f, s * .12f)) {
                    bars.forEachIndexed { index, height ->
                        val x = size.width * (50 - bars.size + index) / 50f
                        val h = height * center.y
                        drawLine(ink, Offset(x, center.y - h), Offset(x, center.y + h), size.width / 92, StrokeCap.Round)
                    }
                }
            }
        }, {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    SubButton(
                        onClick = {
                            val r = recorder
                            if (r == null) {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) record()
                                else mic.launch(Manifest.permission.RECORD_AUDIO)
                            } else try {
                                if (paused) { r.resume(); start = SystemClock.elapsedRealtime() }
                                else { r.pause(); sum += SystemClock.elapsedRealtime() - start; duration = sum }
                                paused = !paused
                            } catch (_: Exception) { stop() }
                        },
                        modifier = Modifier.size(s * .21f),
                        style = SubButtonStyle.Primary,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        val running = recorder != null && !paused
                        SubIcon(if (running) Icons.Rounded.Pause else Icons.Rounded.Mic,
                            if (running) "暂停" else if (paused) "继续" else "录音", Modifier.size(s * .1f))
                    }
                    SubButton(
                        onClick = { stop() },
                        enabled = recorder != null,
                        modifier = Modifier.size(s * .21f),
                        style = SubButtonStyle.Secondary,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        SubIcon(Icons.Rounded.Stop, "停止并保存", Modifier.size(s * .1f))
                    }
                }
                SubButton(onClick = { library = true }, enabled = recorder == null, style = SubButtonStyle.Transparent) {
                    SubText("我的录音", kind = SubTextKind.Button)
                }
                SubText(if (denied) "请在应用设置中允许麦克风" else "离开录音页或退到后台时自动保存",
                    kind = SubTextKind.Summary, color = Color.LightGray, textAlign = TextAlign.Center)
            }
        })
        if (library) RecordingLibrary(directory) { library = false }
    }
}

@Composable
private fun RecordingLibrary(folder: File, close: () -> Unit) {
    val context = LocalContext.current
    val files = remember { folder.listFiles()?.filter { it.extension == "m4a" }?.sortedByDescending { it.name }.orEmpty() }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var current by remember { mutableStateOf<File?>(null) }
    var export by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun release() { player?.release(); player = null; current = null }
    DisposableEffect(Unit) { onDispose { release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { release() }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)!!.use { out ->
                        File(folder, export).inputStream().use { it.copyTo(out) }
                    }
                }.isSuccess
            }
            Toast.makeText(context, if (ok) "已导出" else "导出失败", Toast.LENGTH_SHORT).show()
        }
    }
    SubDialog(
        visible = true,
        title = "我的录音",
        confirmLabel = "完成",
        onConfirm = close,
        onDismiss = close,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (files.isEmpty()) SubText("还没有录音", kind = SubTextKind.Summary)
            for (audio in files) {
                SubText(audio.name.removePrefix("Glance-").removePrefix("StandPlay-"), kind = SubTextKind.Title)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice(if (current == audio) "停止" else "播放", primary = current == audio) {
                        val playing = current == audio
                        release()
                        if (!playing) try {
                            current = audio
                            player = MediaPlayer()
                            player?.apply {
                                setDataSource(audio.absolutePath)
                                setOnCompletionListener { releasePlayer -> if (player === releasePlayer) { player = null; current = null; releasePlayer.release() } }
                                setOnErrorListener { p, _, _ -> p.release(); player = null; current = null; true }
                                prepare()
                                start()
                            }
                        } catch (_: Exception) {
                            release()
                            Toast.makeText(context, "无法播放该录音", Toast.LENGTH_SHORT).show()
                        }
                    }
                    Choice("导出") { release(); export = audio.name; save.launch(audio.name) }
                }
            }
        }
    }
}
