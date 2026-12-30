package dev.standplay

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.ViewConfiguration
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class EditorTransitionTest {
    // Sample the actual window, including the background behind the editor. Use a mid-tone
    // face so a black frame is measurable regardless of the system theme or time.
    @Test fun longPressDoesNotExposeBlackFrames() {
        val runner = InstrumentationRegistry.getInstrumentation()
        val context = runner.targetContext
        assumeTrue(context.packageName.endsWith(".uitest"))
        val store = context.getSharedPreferences("standplay", Context.MODE_PRIVATE)
        val overrides = mapOf("onboarded" to true, "dim" to false, "appearance" to "Dark",
            "face" to Face.Digital.name, "Digital.bg" to Color.rgb(85, 100, 100))
        val saved = store.all
        fun configure(values: Map<String, *>) {
            val editor = store.edit()
            for (key in overrides.keys) when (val value = values[key]) {
                is Boolean -> editor.putBoolean(key, value)
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                null -> editor.remove(key)
            }
            editor.commit()
        }
        configure(overrides)
        val activity = runner.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val window = activity.window
        val view = window.decorView
        val main = Handler(Looper.getMainLooper())
        val samples = mutableListOf<Int>()
        var sampling = false
        fun sample() {
            if (!sampling) return
            val frame = Bitmap.createBitmap(48, 72, Bitmap.Config.ARGB_8888)
            PixelCopy.request(window, frame, { result ->
                if (result == PixelCopy.SUCCESS && sampling) {
                    val pixels = IntArray(frame.width * frame.height)
                    frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
                    samples += pixels.sumOf { Color.green(it) } / pixels.size
                }
                frame.recycle()
                if (sampling) view.postOnAnimation { sample() }
            }, main)
        }
        try {
            runner.waitForIdleSync()
            SystemClock.sleep(800)
            val start = SystemClock.uptimeMillis()
            fun touch(action: Int) {
                val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, view.width/2f, view.height/2f, 0)
                runner.sendPointerSync(event)
                event.recycle()
            }
            touch(MotionEvent.ACTION_DOWN)
            SystemClock.sleep((ViewConfiguration.getLongPressTimeout() - 180L).coerceAtLeast(0))
            runner.runOnMainSync { sampling = true; sample() }
            SystemClock.sleep(450)
            touch(MotionEvent.ACTION_UP)
            SystemClock.sleep(550)
            runner.runOnMainSync { sampling = false }
            val trace = samples.distinctByConsecutive()
            android.util.Log.i("GlentenTransition", "Green channel levels: $trace")
            assertTrue("No editor transition: $trace", samples.size >= 5 && samples.first() - samples.last() > 10)
            assertTrue("Black flash: $trace", samples.min() >= samples.last() * .75f)
        } finally {
            runner.runOnMainSync { sampling = false; activity.finish() }
            configure(saved)
        }
    }

    private fun List<Int>.distinctByConsecutive() = filterIndexed { i, v -> i == 0 || v != get(i-1) }
}
