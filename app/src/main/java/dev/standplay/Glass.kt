package dev.standplay

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.effect
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import kotlin.math.roundToInt

@Composable
internal fun rememberGlassLayer(): LayerBackdrop? =
    if (Build.VERSION.SDK_INT >= 31 && !LocalInspectionMode.current && LocalView.current.isHardwareAccelerated)
        rememberLayerBackdrop() else null

internal fun Modifier.glassSource(layer: LayerBackdrop?) = if (layer == null) this else layerBackdrop(layer)

internal fun Modifier.glassPanel(
    layer: LayerBackdrop?, radius: Dp, tint: Color, softness: Float = .045f
): Modifier {
    val corners = RoundedCornerShape(radius)
    if (layer == null) return clip(corners).background(tint.copy(alpha = (tint.alpha + .12f).coerceAtMost(1f)))
        .border(.6.dp, Color.White.copy(.32f), corners)
    return drawBackdrop(
        backdrop = layer,
        shape = { corners },
        effects = {
            val edge = minOf(size.minDimension * .19f, 18.dp.toPx())
            colorControls(saturation = 1.2f)
            blur(minOf(size.minDimension * softness, 9.dp.toPx()))
            lens(edge, edge * .83f, depthEffect = true, chromaticAberration = true)
        },
        highlight = { Highlight(width = .75.dp, alpha = .76f) },
        shadow = null,
        onDrawSurface = { drawRect(tint) }
    )
}

// Rounded-rectangle refraction cannot follow the counters of a 0 or an 8. Use the
// same vector outline for Backdrop's clip, its highlight and a soft height map.
private class TimeShape(val value: String, val font: Typeface, val segmented: Boolean) : Shape {
    private var measured = Size.Unspecified
    private lateinit var path: android.graphics.Path
    private var relief: BitmapShader? = null

    private fun glyphs(size: Size): android.graphics.Path {
        if (measured == size) return path
        measured = size
        relief = null
        val outline = android.graphics.Path()
        if (segmented) {
            val pen = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 13f
                strokeCap = Paint.Cap.ROUND
            }
            val lines = android.graphics.Path()
            val bits = intArrayOf(63, 6, 91, 79, 102, 109, 125, 7, 127, 111)
            var x = 0f
            for (c in value) {
                if (c == ':') {
                    lines.moveTo(x + 9, 28f); lines.lineTo(x + 9, 29f)
                    lines.moveTo(x + 9, 72f); lines.lineTo(x + 9, 73f)
                    x += 35
                } else {
                    val xs = floatArrayOf(x, x+46, x+46, x+46, x, x)
                    val ys = floatArrayOf(0f, 0f, 50f, 100f, 100f, 50f)
                    repeat(7) { i ->
                        if (bits[c.digitToInt()] and (1 shl i) != 0) {
                            val a = if (i == 6) 5 else i
                            val b = if (i == 6) 2 else (i+1)%6
                            lines.moveTo(xs[a], ys[a]); lines.lineTo(xs[b], ys[b])
                        }
                    }
                    x += 64
                }
            }
            pen.getFillPath(lines, outline)
        } else {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = font
                textSize = 300f
                getTextPath(value, 0, value.length, 0f, 0f, outline)
            }
        }
        val bounds = RectF()
        outline.computeBounds(bounds, true)
        val pad = size.height * .05f
        outline.transform(Matrix().apply {
            setRectToRect(bounds, RectF(pad, pad, size.width - pad, size.height - pad), Matrix.ScaleToFit.CENTER)
        })
        path = outline
        return outline
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Generic(glyphs(size).asComposePath())

    fun mask(size: Size): BitmapShader {
        val outline = glyphs(size)
        relief?.let { return it }
        val map = createBitmap(size.width.roundToInt(), size.height.roundToInt(), Bitmap.Config.ALPHA_8)
        android.graphics.Canvas(map).drawPath(outline, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            maskFilter = BlurMaskFilter(maxOf(1f, size.height * .047f), BlurMaskFilter.Blur.NORMAL)
        })
        return BitmapShader(map, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { relief = it }
    }
}

@RequiresApi(33)
private fun BackdropEffectScope.timeLens(shape: TimeShape) {
    val shader = obtainRuntimeShader("TimeGlass", """
        uniform shader content;
        uniform shader relief;
        uniform float stepPx;
        half4 main(float2 p) {
            float2 d = float2(stepPx, 0.0);
            float2 g = float2(relief.eval(p+d.xy).a - relief.eval(p-d.xy).a,
                              relief.eval(p+d.yx).a - relief.eval(p-d.yx).a);
            float2 delta = g * stepPx * 11.0;
            half3 rgb = content.eval(p + delta).rgb;
            rgb.r = content.eval(p + delta * 1.09).r;
            rgb.b = content.eval(p + delta * .91).b;
            float lit = dot(g, float2(.48, .8));
            return half4(clamp(rgb + lit, 0.0, 1.0), 1.0);
        }
    """)
    shader.setInputShader("relief", shape.mask(size))
    shader.setFloatUniform("stepPx", maxOf(1f, size.height * .018f))
    effect(RenderEffect.createRuntimeShaderEffect(shader, "content"))
}

@Composable
internal fun GlassTime(value: String, ink: Color, layer: LayerBackdrop?, modifier: Modifier) {
    val letter = LocalStyle.current.font
    if (layer == null) {
        Digits(value, ink, modifier, glass = ink == Color.White && letter != Letter.Segment)
        return
    }
    val font = letter.resolve()
    val wash = remember(ink) {
        Brush.verticalGradient(listOf(ink.copy(.79f), ink.copy(.27f), ink.copy(.6f)))
    }
    // Backdrop's layout node retains its clip when the measured size is unchanged.
    // Replace that node together with its lens and highlight on a glyph change.
    // There must never be a crossfade between two readings of the clock.
    key(value, letter, font) {
        val glyphs = remember { TimeShape(value, font, letter == Letter.Segment) }
        Spacer(modifier.semantics { contentDescription = value }.drawBackdrop(
            backdrop = layer,
            shape = { glyphs },
            effects = {
                blur(size.height * .009f)
                colorControls(contrast = 1.12f, saturation = 1.3f)
                if (Build.VERSION.SDK_INT >= 33) timeLens(glyphs)
            },
            shadow = null,
            highlight = { Highlight(.8.dp, style = HighlightStyle.Plain(Color.White.copy(.66f))) },
            onDrawSurface = { drawRect(wash) }
        ))
    }
}
