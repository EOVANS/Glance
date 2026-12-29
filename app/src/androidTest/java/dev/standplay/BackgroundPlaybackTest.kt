package dev.standplay

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

// Run with -PisolatedTest. Never touch the installed user's preferences or photos.
class BackgroundPlaybackTest {
    private val runner = InstrumentationRegistry.getInstrumentation()

    private fun movie(output: File, intervalUs: Long) {
        val type = MediaFormat.MIMETYPE_VIDEO_AVC
        val encoder = MediaCodec.createEncoderByType(type)
        val muxer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val format = MediaFormat.createVideoFormat(type, 160, 96).apply {
                setInteger(MediaFormat.KEY_FRAME_RATE, 8)
                setInteger(MediaFormat.KEY_BIT_RATE, 128000)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            }
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            val info = MediaCodec.BufferInfo()
            var track = -1
            var frame = 0
            val stop = SystemClock.elapsedRealtime() + 12_000
            while (true) {
                check(SystemClock.elapsedRealtime() < stop)
                if (frame <= 8) {
                    val index = encoder.dequeueInputBuffer(10000)
                    if (index >= 0) {
                        val eos = frame == 8
                        val data = ByteArray(160*96*3/2) { if (it >= 160*96) 128.toByte() else (30+frame*27).toByte() }
                        if (!eos) encoder.getInputBuffer(index)!!.put(data)
                        encoder.queueInputBuffer(index, 0, if (eos) 0 else data.size, intervalUs * frame,
                            if (eos) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                        frame++
                    }
                }
                val index = encoder.dequeueOutputBuffer(info, 10000)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                } else if (index >= 0) {
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0)
                        muxer.writeSampleData(track, encoder.getOutputBuffer(index)!!, info)
                    encoder.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            muxer.stop()
        } finally {
            encoder.release()
            muxer.release()
        }
    }

    private fun View.video(): TextureView? {
        if (this is TextureView) return this
        if (this is ViewGroup) for (i in 0 until childCount) {
            getChildAt(i).video()?.let { return it }
        }
        return null
    }

    private fun verifyMovingFrames(context: Context, album: Boolean = false) {
        val activity = runner.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        try {
            if (album) {
                runner.waitForIdleSync()
                SystemClock.sleep(750)
                val v = activity.window.decorView
                val start = SystemClock.uptimeMillis()
                for (i in 0..10) {
                    val action = when (i) { 0 -> 0; 10 -> 1; else -> 2 }
                    val event = android.view.MotionEvent.obtain(start, SystemClock.uptimeMillis(), action,
                        v.width*(.22f+.055f*i), v.height*.5f, 0)
                    runner.sendPointerSync(event)
                    event.recycle()
                    SystemClock.sleep(20)
                }
            }
            val samples = mutableSetOf<Int>()
            val stop = SystemClock.elapsedRealtime()+8000
            while (SystemClock.elapsedRealtime() < stop && samples.size < 3) {
                SystemClock.sleep(140)
                runner.runOnMainSync {
                    val surface = activity.window.decorView.video()
                    if (surface != null && surface.isAvailable && surface.alpha > .8f) {
                        surface.getBitmap(8,8)?.let { samples.add(Color.red(it.getPixel(4,4)) / 15) }
                    }
                }
            }
            assertTrue("Expected changing frames on the clock, saw $samples", samples.size >= 3)
        } finally {
            runner.runOnMainSync { activity.finish() }
            runner.waitForIdleSync()
        }
    }

    @Test fun videoAndEmbeddedPhoto() {
        val context = runner.targetContext
        assumeTrue(Build.VERSION.SDK_INT >= 29 && context.packageName.endsWith(".uitest"))
        val store = context.getSharedPreferences("standplay", Context.MODE_PRIVATE)
        val resolver = context.contentResolver
        val owned = mutableListOf<android.net.Uri>()
        val temp = File.createTempFile("clock", ".mp4", context.cacheDir)
        try {
            fun clip(photo: Boolean): android.net.Uri {
                val type = if (photo) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                val uri = requireNotNull(resolver.insert(type, ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "glance-${System.nanoTime()}." + if (photo) "jpg" else "mp4")
                    put(MediaStore.MediaColumns.MIME_TYPE, if (photo) "image/jpeg" else "video/mp4")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }))
                owned.add(uri)
                resolver.openOutputStream(uri)!!.use { out ->
                    if (photo) Bitmap.createBitmap(160,96,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG,95,out)
                    temp.inputStream().use { it.copyTo(out) }
                }
                return uri
            }
            movie(temp, 125_000L)
            val video = context.probe(clip(false), 0, true)
            val photo = clip(true)
            val embedded = requireNotNull(context.inspectPhoto(photo))
            assertTrue(embedded.offset > 0)
            assertEquals(video.duration, embedded.duration)
            val prefs = Preferences(store)
            prefs.save(Style(Face.Video, clip = video))
            prefs.saveAlbum(AlbumStyle(photo = photo.toString(), live = embedded))
            val after = Preferences(store)
            assertEquals(embedded, after.album.live)
            assertEquals(video, after[Face.Video].clip)
            after.completeOnboarding()
            after.select(Face.Video, true)
            after.select(Face.Video, false)
            verifyMovingFrames(context)
            // Start on the first face, then swipe right to test the real album page.
            after.select(Face.Digital, true)
            after.select(Face.Digital, false)
            verifyMovingFrames(context, album = true)
            movie(temp, 2_500_000L)
            val tooLong = clip(false)
            assertThrows(TooLong::class.java) { context.probe(tooLong, 0, true) }
        } finally {
            owned.forEach { resolver.delete(it, null, null) }
            temp.delete()
            store.edit().clear().commit()
        }
    }
}
