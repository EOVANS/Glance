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
    var message by remember { mutableStateOf(tr("点击麦克风开始录音", "Tap the mic to start recording", "マイクをタップして録音開始")) }
    var bars by remember { mutableStateOf(emptyList<Float>()) }
    var library by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    fun stop() {
        val r = recorder ?: return
        recorder = null
        val saved = runCatching { r.stop() }.isSuccess
        runCatching { r.release() }
        val output = file
        if (saved && output != null && output.length() > 0) message = tr("录音已保存", "Recording saved", "録音を保存しました")
        else {
            output?.delete()
            message = tr("录音过短或录制失败，未保存", "Too short or failed, not saved", "短すぎるか失敗したため保存されませんでした")
        }
        paused = false
        file = null
    }
    fun record() {
        if (recorder != null || !active) return
        try {
            directory.mkdirs()
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"))
            val output = File(directory, "Glenten-$stamp.m4a")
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
            message = tr("录音失败，请检查麦克风和可用空间", "Recording failed. Check the microphone and free space.", "録音に失敗しました。マイクと空き容量を確認してください")
        }
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) record() else message = tr("请允许使用麦克风", "Please allow microphone access", "マイクの使用を許可してください")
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
                SubText(if (recorder == null) message else if (paused) tr("已暂停", "Paused", "一時停止中") else tr("正在录音", "Recording", "録音中"),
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
                            if (running) tr("暂停", "Pause", "一時停止") else if (paused) tr("继续", "Resume", "再開") else tr("录音", "Record", "録音"), Modifier.size(s * .1f))
                    }
                    SubButton(
                        onClick = { stop() },
                        enabled = recorder != null,
                        modifier = Modifier.size(s * .21f),
                        style = SubButtonStyle.Secondary,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        SubIcon(Icons.Rounded.Stop, tr("停止并保存", "Stop and save", "停止して保存"), Modifier.size(s * .1f))
                    }
                }
                SubButton(onClick = { library = true }, enabled = recorder == null, style = SubButtonStyle.Transparent) {
                    SubText(tr("我的录音", "My recordings", "マイ録音"), kind = SubTextKind.Button)
                }
                SubText(if (denied) tr("请在应用设置中允许麦克风", "Allow microphone access in app settings", "アプリ設定でマイクを許可してください") else tr("离开录音页或退到后台时自动保存", "Saved automatically when you leave or go to background", "ページを離れるかバックグラウンドに移ると自動保存されます"),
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
            Toast.makeText(context, if (ok) tr("已导出", "Exported", "エクスポートしました") else tr("导出失败", "Export failed", "エクスポートに失敗しました"), Toast.LENGTH_SHORT).show()
        }
    }
    SubDialog(
        visible = true,
        title = tr("我的录音", "My recordings", "マイ録音"),
        confirmLabel = tr("完成", "Done", "完了"),
        onConfirm = close,
        onDismiss = close,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (files.isEmpty()) SubText(tr("还没有录音", "No recordings yet", "録音はまだありません"), kind = SubTextKind.Summary)
            for (audio in files) {
                SubText(audio.name.removePrefix("Glenten-").removePrefix("Glance-").removePrefix("StandPlay-"), kind = SubTextKind.Title)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice(if (current == audio) tr("停止", "Stop", "停止") else tr("播放", "Play", "再生"), primary = current == audio) {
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
                            Toast.makeText(context, tr("无法播放该录音", "Unable to play this recording", "この録音を再生できません"), Toast.LENGTH_SHORT).show()
                        }
                    }
                    Choice(tr("导出", "Export", "エクスポート")) { release(); export = audio.name; save.launch(audio.name) }
                }
            }
        }
    }
}
