package dev.standplay

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlinx.coroutines.delay
import kotlin.math.*

@Composable
internal fun MotionBackground(style: Style, backdrop: LayerBackdrop?) {
    val face = style.face
    val hardware = LocalView.current.isHardwareAccelerated && !LocalInspectionMode.current
    val renderer = remember(face, hardware) {
        if (Build.VERSION.SDK_INT >= 33 && hardware) shaderRenderer(face) else null
    }
    val running = style.animateBackground && !LocalStatic.current && !LocalInspectionMode.current
    val seconds = remember(face) { mutableFloatStateOf(0f) }
    // This state is read in draw only. Clock text and the glass layout stay cached.
    LaunchedEffect(running, face) {
        if (!running) return@LaunchedEffect
        val initial = seconds.floatValue
        val start = withFrameMillis { it }
        while (true) {
            delay(25)
            withFrameMillis { seconds.floatValue = initial + (it - start) / 1000f }
        }
    }
    val wash = if (style.palette != 0 || style.customBg != null) style.colors.bg.copy(.66f) else null
    Canvas(Modifier.fillMaxSize().glassSource(backdrop).motionResolution(face)) {
        if (size.minDimension <= 0f) return@Canvas
        if (renderer != null) renderer(this, seconds.floatValue)
        else drawCompatibleBackground(face, seconds.floatValue)
        if (wash != null) drawRect(wash)
    }
}

// A soft field does not need a full phone-sized render target. Keep type, lens
// edges and the dot grid at native resolution. Reuse the rendered field when
// Backdrop records the same content for the glass layer.
private fun Modifier.motionResolution(face: Face) = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val detail = when (face) {
        Face.Halftone -> 1256
        Face.Brush, Face.Prism, Face.Ribbon -> 800
        else -> 520
    }
    val ratio = minOf(1f, detail.toFloat() / minOf(width, height).coerceAtLeast(1))
    if (ratio == 1f) {
        val item = measurable.measure(constraints)
        layout(width, height) { item.place(0, 0) }
    } else {
        val w = (width * ratio).roundToInt().coerceAtLeast(1)
        val h = (height * ratio).roundToInt().coerceAtLeast(1)
        val item = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
        layout(width, height) {
            item.placeWithLayer(0, 0) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = width.toFloat() / w
                scaleY = height.toFloat() / h
                compositingStrategy = CompositingStrategy.Offscreen
            }
        }
    }
}

@RequiresApi(33)
private fun shaderRenderer(face: Face): (DrawScope.(Float) -> Unit)? {
    val shader = try {
        RuntimeShader(motionShader(face))
    } catch (e: IllegalArgumentException) {
        android.util.Log.w("MotionClock", "Shader compilation failed for $face", e)
        return null
    }
    val paint = android.graphics.Paint()
    return { time ->
        shader.setFloatUniform("res", size.width, size.height)
        shader.setFloatUniform("time", time)
        paint.shader = shader
        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
    }
}

// Canvas path for Android 8–12 and software previews. No video decoder, timers
// in the style library or per-pixel CPU rasterization are required.
private val spectrum = listOf(0xFF116CCF, 0xFFF598BB, 0xFFFFBF24, 0xFFFF430C,
    0xFF073B2A, 0xFF116CCF).map { Color(it) }

private fun DrawScope.drawCompatibleBackground(face: Face, t: Float) {
    val w = size.width
    val h = size.height
    val d = size.minDimension
    fun light(color: Color, x: Float, y: Float, radius: Float) {
        drawRect(Brush.radialGradient(listOf(color, color.copy(0f)), Offset(w*x, h*y), radius))
    }
    when (face) {
        Face.Halftone -> {
            val step = d/32
            for (y in 0..(h/step).toInt()) for (x in 0..(w/step).toInt()) {
                val a = .5f+.25f*sin(.12f*x+t)+.25f*cos(.32f*y-.78f*t+sin(.16f*x))
                drawCircle(Color.White.copy(.12f+.56f*a), step*(.08f+.2f*a), Offset(step*x,step*y))
            }
        }
        Face.Ribbon -> {
            val path = Path()
            for (i in 0..100) {
                val along = i / 100f
                val bend = .5f+.19f*sin(8.64f*along+.32f*t-.88f)
                val x = w * if (w>h) along else bend
                val y = h * if (w>h) bend else along
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val axis = if (w>h) Offset(w,0f) else Offset(0f,h)
            val start = axis * (-(t*.103f % 1f))
            drawPath(path, Brush.linearGradient(spectrum, start, start+axis, TileMode.Repeated), style = Stroke(d*.37f))
        }
        Face.Brush -> for (i in 0..4) {
            val x = (.8f-i*.14f)*w
            val y = (.55f+.44f*sin(t*.77f+i*1.04f))*h
            val color = spectrum[(i+1)%5]
            repeat(9) { k ->
                drawOval(color.copy(.83f), Offset(x-w*(.17f-.013f*k),y-h*(.81f-.07f*sin(k*3f))), Size(w*.23f,h*1.55f))
            }
        }
        Face.Prism -> {
            val n = if (w > h) 12 else 7
            val colors = listOf(Color(0xFFBDBEFF),Color(0xFF3565C4),Color(0xFF191739),Color(0xFFFF5104),Color(0xFFE7D6FF))
            repeat(n) { i ->
                val x = w*i/n
                val y = .16f*h*cos(6.283f*i/n+t*.59f+1.9f)
                clipRect(x,0f,x+w/n,h) {
                    drawRect(Brush.linearGradient(colors, Offset(x,y), Offset(x+w/n*3.2f,y+h*.69f)))
                }
            }
        }
        Face.Reel -> {
            light(Color(0xFF6157F6),.46f,.5f+.34f*sin(t),d*.8f)
            light(Color(0xFFC47768),.5f+.12f*cos(.83f*t),.5f+.44f*cos(.84f*t),d*.44f)
        }
        Face.Dusk -> {
            light(Color(0xFFB25DA2),.07f,.35f+.38f*sin(t*.6f),d*.91f)
            light(Color(0xFFFFD0A6),.7f+.18f*sin(t*.48f),0f,d*.82f)
            light(Color(0xFF114269),.6f,.64f+.4f*sin(t*.76f),d*1.2f)
        }
        Face.Lava -> {
            rotate(sin(.31f*t)*50f) {
                light(Color(0xFF51CCFE),.6f+.24f*cos(t*.43f),.32f,d*.95f)
                light(Color(0xFF913CFD),.35f,.6f+.24f*cos(t*.71f),d*.61f)
                light(Color(0xFFFF4507),.75f,.14f+.28f*sin(t*.62f),d*.69f)
            }
        }
        Face.Aurora -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF6379AD), Color(0xFFEBAB95), Color(0xFF293D19)),
                endY = h*(.83f+.16f*cos(.6f*t))))
            light(Color(0xFFFC3715),.83f+.15f*sin(t*.61f),0f,d*1.24f)
            light(Color(0xFF215651),.72f,.73f+.18f*cos(.7f*t),d*.69f)
        }
        else -> Unit
    }
}
