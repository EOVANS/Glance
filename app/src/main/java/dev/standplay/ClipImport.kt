package dev.standplay

import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import java.io.FileDescriptor
import java.io.InputStream
import java.io.Serializable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class MotionClip(
    val uri: String, val offset: Long, val length: Long, val duration: Long, val width: Int, val height: Int
) : Serializable {
    val valid get() = uri.startsWith("content://") && offset >= 0 && length > 0 &&
        duration > 0 && width > 0 && height > 0
}

internal fun shortVideo(durationUs: Long) = durationUs in 1L until 15_000_000L

// Search in chunks, retaining the box header across read boundaries. A HEIC/AVIF
// primary ftyp at byte zero belongs to the photo. Verify the embedded track with
// the platform extractor before treating a candidate as a motion clip.
internal fun videoOffsets(input: InputStream): Sequence<Long> = sequence {
    val block = ByteArray(64 * 1024 + 11)
    var base = 0L
    var keep = 0
    while (true) {
        val count = input.read(block, keep, block.size - keep)
        if (count <= 0) break
        val end = keep + count
        for (i in 4..end-8) {
            if (block[i] != 102.toByte() || block[i+1] != 116.toByte() ||
                block[i+2] != 121.toByte() || block[i+3] != 112.toByte()) continue
            val offset = base + i - 4
            if (offset <= 0) continue
            val size = (i-4 until i).fold(0) { acc, j -> acc * 256 + (block[j].toInt() and 255) }
            if (size !in 16..65536 && size != 1) continue
            val brand = String(block, i+4, 4, Charsets.US_ASCII)
            if (brand !in listOf("heic","heix","mif1","avif","hevc","msf1")) yield(offset)
        }
        keep = minOf(11, end)
        block.copyInto(block, 0, end - keep, end)
        base += end - keep
    }
}

internal inline fun <T> Context.withClip(clip: MotionClip, block: (FileDescriptor, Long, Long) -> T): T {
    val afd = requireNotNull(contentResolver.openAssetFileDescriptor(clip.uri.toUri(), "r"))
    return afd.use {
        require(it.length < 0 || clip.offset < it.length)
        block(it.fileDescriptor, it.startOffset + clip.offset, clip.length)
    }
}

internal class TooLong : Exception()

internal fun Context.probe(uri: Uri, offset: Long, limit: Boolean): MotionClip {
    val afd = requireNotNull(contentResolver.openAssetFileDescriptor(uri, "r"))
    return afd.use {
        val start = it.startOffset + offset
        val length = if (it.length < 0) 0x7ffffffffffffffL else it.length - offset
        require(length > 0)
        val extractor = MediaExtractor()
        var trackUs = 0L
        try {
            extractor.setDataSource(it.fileDescriptor, start, length)
            var hasVideo = false
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                if (format.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) hasVideo = true
                if (format.containsKey(MediaFormat.KEY_DURATION)) trackUs = maxOf(trackUs, format.getLong(MediaFormat.KEY_DURATION))
            }
            require(hasVideo)
        } finally { extractor.release() }
        val meta = MediaMetadataRetriever()
        try {
            meta.setDataSource(it.fileDescriptor, start, length)
            fun field(key: Int) = meta.extractMetadata(key)?.toLongOrNull() ?: 0L
            val ms = field(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationUs = maxOf(ms * 1000L, trackUs)
            require(durationUs > 0)
            if (limit && !shortVideo(durationUs)) throw TooLong()
            val w = field(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val h = field(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            val rotated = field(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0L
            MotionClip(uri.toString(), offset, length, maxOf(1L, durationUs / 1000),
                if (rotated) h else w, if (rotated) w else h).also { clip -> require(clip.valid) }
        } finally { meta.release() }
    }
}

internal fun Context.inspectPhoto(uri: Uri): MotionClip? {
    requireNotNull(readCover(this, uri, 2048))
    return contentResolver.openInputStream(uri)?.use { stream ->
        videoOffsets(stream).firstNotNullOfOrNull { offset ->
            runCatching { probe(uri, offset, false) }.getOrNull()
        }
    }
}

internal enum class ImportKind { Photo, Video, Companion }

@Composable
internal fun rememberMediaPicker(
    kind: ImportKind, busy: Boolean, onBusy: (Boolean) -> Unit, done: (String, MotionClip?) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(done)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onBusy(true)
            scope.launch {
                try {
                    val clip = withContext(Dispatchers.IO) {
                        val result = if (kind == ImportKind.Photo) context.inspectPhoto(uri)
                            else context.probe(uri, 0, true)
                        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        result
                    }
                    callback(uri.toString(), clip)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val message = when (e) {
                        is TooLong -> tr("视频必须短于 15 秒", "Choose a video shorter than 15 seconds", "15秒未満の動画を選んでください")
                        is SecurityException -> tr("无法保留访问权限，请选择本地文件", "Choose a local file with lasting access", "端末のファイルを選んでください")
                        else -> tr("无法读取，请换一个文件", "Couldn’t read this file. Try another.", "別のファイルを選択してください")
                    }
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                } finally { onBusy(false) }
            }
        }
    }
    return { if (!busy) picker.launch(arrayOf(if (kind == ImportKind.Photo) "image/*" else "video/*")) }
}
