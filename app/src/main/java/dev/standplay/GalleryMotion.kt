package dev.standplay

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import kotlin.random.Random

// The crest starts below the viewport, crosses the middle quickly and slows above
// the top edge. Both layers and the software clip use the same screen coordinates.
internal fun galleryFront(progress: Float): Float =
    1.13f - progress * (2.22f - .84f * progress)

// The clock stays opaque underneath. Only pixels near the moving lens need extra
// samples. The gallery is revealed in place, with a translucent, warm leading edge.
private const val sweepShader = """
    uniform shader content;
    uniform float2 res;
    uniform float front;
    uniform float press;
    uniform float gallery;

    half4 main(float2 p) {
        float d = min(res.x, res.y);
        float x = p.x / res.x - 0.40;
        float y = (p.y - res.y * front) / d - 0.22 * x * x;
        if (gallery < 0.5) {
            float lower = smoothstep(0.32, 1.0, p.y / res.y);
            float lens = (1.0 - smoothstep(0.0, 0.32, abs(y + 0.055)))
                       * max(press, 1.0 - smoothstep(0.9, 1.13, front));
            float strength = press * (1.0 - smoothstep(0.0, 0.55, y));
            float2 axis = float2(x * 0.42, 1.0);
            float2 q = p + strength * (p - res * 0.5) * (0.012 + 0.026 * lower)
                       - d * axis * (0.085 * lens * lens + 0.012 * lower * strength);
            float2 lo = float2(0.5), hi = res - lo;
            float2 split = d * axis * (0.011 * lens + strength * lower * 0.003);
            half3 c = content.eval(clamp(q, lo, hi)).rgb;
            c.r = content.eval(clamp(q + split, lo, hi)).r;
            c.b = content.eval(clamp(q - split, lo, hi)).b;
            if (lens > 0.01) {
                float2 trail = axis * (0.031 * d * lens);
                half3 blur = content.eval(clamp(q + trail, lo, hi)).rgb
                           + content.eval(clamp(q - trail, lo, hi)).rgb
                           + content.eval(clamp(q + 0.45 * trail, lo, hi)).rgb
                           + content.eval(clamp(q - 0.45 * trail, lo, hi)).rgb;
                c = mix(c, blur * 0.25, 0.82 * lens);
            }
            float haze = smoothstep(0.77, 1.0, p.y / res.y) * strength;
            return half4(mix(c, half3(0.29, 0.26, 0.28), 0.48 * haze), 1.0);
        }
        if (y < -0.19) return half4(0.0);
        half4 page = content.eval(p);
        if (y > 0.48) return page;
        float arc = exp(-95.0 * y * y);
        float falloff = exp(-17.0 * y * y);
        float rim = (1.0 - smoothstep(0.0, 0.13, min(p.x, res.x - p.x) / d));
        float opacity = smoothstep(-0.19, 0.085, y);
        float light = (0.53 * arc + 0.23 * falloff + 0.17 * rim * arc)
                    * smoothstep(-0.19, -0.055, y) * smoothstep(-0.25, -0.10, front);
        half3 tint = mix(half3(0.79, 0.54, 0.48), half3(1.0, 0.91, 0.96), arc);
        return half4(mix(page.rgb * opacity, tint, light), mix(opacity, 1.0, light));
    }
"""

@RequiresApi(33)
private fun sweepEffect(gallery: Boolean): ((Size, Float, Float) -> RenderEffect)? {
    val shader = try {
        RuntimeShader(sweepShader)
    } catch (_: IllegalArgumentException) {
        return null
    }
    shader.setFloatUniform("gallery", if (gallery) 1f else 0f)
    return { size, front, press ->
        shader.setFloatUniform("res", size.width, size.height)
        shader.setFloatUniform("front", front)
        shader.setFloatUniform("press", press)
        android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}

@Composable
internal fun Modifier.gallerySweep(progress: State<Float>, press: State<Float>? = null): Modifier {
    val gallery = press == null
    val hardware = LocalView.current.isHardwareAccelerated && !LocalInspectionMode.current
    val effect = remember(gallery, hardware) {
        if (Build.VERSION.SDK_INT >= 33 && hardware) sweepEffect(gallery) else null
    }
    if (effect != null) return graphicsLayer {
        val p = progress.value
        val held = press?.value ?: 0f
        alpha = if (gallery && p <= 0f) 0f else 1f
        renderEffect = if (p < 1f && (p > 0f || held > 0f) && size.minDimension > 0f) {
            effect(size, galleryFront(p), held)
        } else null
    }
    if (!gallery) return graphicsLayer {
        scaleX = 1f - .018f * press.value
        scaleY = scaleX
    }
    return drawWithCache {
        val arc = Path()
        val mask = Path()
        val band = size.minDimension * .22f
        onDrawWithContent {
            val p = progress.value
            if (p <= 0f) return@onDrawWithContent
            if (p >= 1f) {
                drawContent()
                return@onDrawWithContent
            }
            val y = size.height * galleryFront(p)
            arc.reset()
            arc.moveTo(0f, y + band * .16f)
            arc.quadraticTo(size.width * .5f, y - band * .24f, size.width, y + band * .36f)
            mask.apply {
                reset()
                addPath(arc)
                lineTo(size.width, size.height + band)
                lineTo(0f, size.height + band)
                close()
            }
            clipPath(mask) { this@onDrawWithContent.drawContent() }
            for (i in 12 downTo 1) {
                drawPath(arc, Color(0xFFFFE4EB), alpha = .105f, style = Stroke(band * i / 10f))
            }
        }
    }
}

// The afterglow is independent of the reveal, so the underlying video can stop
// and the full-screen shader can be released as soon as the gallery covers it.
internal fun Modifier.galleryGlow(progress: State<Float>, glow: State<Float>) = drawWithCache {
    val d = size.minDimension
    val width = d * .046f
    val tint = Color(0xFFFFD5CB)
    val stops = listOf(tint.copy(.56f), Color(0x55FFC2D8), tint.copy(0f))
    val left = Brush.horizontalGradient(stops, endX = width)
    val right = Brush.horizontalGradient(stops.reversed(), startX = size.width - width, endX = size.width)
    val top = Brush.verticalGradient(stops, endY = width)
    val bottom = Brush.verticalGradient(stops.reversed(), startY = size.height - width, endY = size.height)
    val random = Random(43)
    val specks = List(84) { Offset(random.nextFloat() * size.width, random.nextFloat() * size.height) }
    onDrawWithContent {
        drawContent()
        val intensity = glow.value
        if (intensity <= 0f || d <= 0f) return@onDrawWithContent
        val y = (size.height * galleryFront(progress.value)).coerceIn(0f, size.height)
        val fade = intensity * ((size.height - y) / (d * .3f)).coerceIn(0f, 1f)
        clipRect(top = y) {
            drawRect(left, size = Size(width, size.height), alpha = fade)
            drawRect(right, Offset(size.width - width, 0f), Size(width, size.height), fade)
            drawRect(top, size = Size(size.width, width), alpha = fade)
            drawRect(bottom, Offset(0f, size.height - width), Size(size.width, width), fade)
            specks.forEachIndexed { i, point ->
                drawCircle(Color.White, d * (.00065f + (i % 4) * .00026f),
                    point.copy(y = point.y - d * .065f * (progress.value - intensity)), alpha = fade * .55f)
            }
        }
    }
}
