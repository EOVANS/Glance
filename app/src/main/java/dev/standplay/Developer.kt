// Adapted from INTENT's DeveloperScreen, © 2026 Cynosure/Atelier (MIT, assets/licenses/intent.txt).
package dev.standplay

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun DeveloperContent() {
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ui.surface).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.developer_avatar), null,
                Modifier.size(80.dp).clip(CircleShape).background(ui.background), contentScale = ContentScale.Crop)
            Spacer(Modifier.height(12.dp))
            JaydenSignature()
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(tr("主理人", "Founder", "主宰"), tr("开发大王", "Development Lead", "開発リーダー"), "PRESIDENT").forEach {
                    Text(it, Modifier.background(ui.background, CircleShape).padding(horizontal = 10.dp, vertical = 6.dp),
                        fontSize = 12.sp, lineHeight = 16.sp, color = ui.ink)
                }
            }
        }
        Text(tr("开发团队", "Development team", "開発チーム"), Modifier.padding(top = 24.dp, bottom = 8.dp),
            fontSize = 12.sp, color = ui.note)
        DeveloperTeam()
        Text(tr("上述 AI 大模型名称及相关标识的权利归各自所属公司所有。",
            "Names and associated marks of the AI models belong to their respective owners.",
            "AI モデルの名称および関連する標章の権利は、それぞれの権利者に帰属します。"),
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 20.dp),
            color = ui.note, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun JaydenSignature() {
    val ink = ui.ink
    Canvas(Modifier.width(200.dp).height(72.dp).semantics { contentDescription = "Jayden" }) {
        val w = size.width
        val h = size.height
        val signature = Path().apply {
            // Flowing capital J followed by connected lowercase a, y, d, e and n.
            moveTo(w * .10f, h * .25f)
            cubicTo(w * .20f, h * .13f, w * .35f, h * .14f, w * .40f, h * .20f)
            cubicTo(w * .35f, h * .16f, w * .31f, h * .20f, w * .29f, h * .34f)
            cubicTo(w * .27f, h * .51f, w * .25f, h * .76f, w * .17f, h * .78f)
            cubicTo(w * .11f, h * .80f, w * .10f, h * .69f, w * .16f, h * .64f)
            moveTo(w * .28f, h * .63f)
            cubicTo(w * .31f, h * .45f, w * .39f, h * .45f, w * .38f, h * .56f)
            cubicTo(w * .37f, h * .68f, w * .30f, h * .70f, w * .30f, h * .63f)
            cubicTo(w * .30f, h * .53f, w * .37f, h * .48f, w * .39f, h * .49f)
            cubicTo(w * .37f, h * .68f, w * .42f, h * .67f, w * .45f, h * .54f)
            cubicTo(w * .44f, h * .70f, w * .48f, h * .70f, w * .52f, h * .51f)
            cubicTo(w * .49f, h * .70f, w * .47f, h * .89f, w * .40f, h * .94f)
            cubicTo(w * .36f, h * .97f, w * .37f, h * .89f, w * .42f, h * .85f)
            cubicTo(w * .49f, h * .77f, w * .54f, h * .69f, w * .57f, h * .57f)
            cubicTo(w * .60f, h * .45f, w * .66f, h * .47f, w * .65f, h * .56f)
            cubicTo(w * .64f, h * .68f, w * .57f, h * .70f, w * .57f, h * .62f)
            cubicTo(w * .57f, h * .55f, w * .63f, h * .49f, w * .65f, h * .50f)
            cubicTo(w * .67f, h * .39f, w * .69f, h * .23f, w * .70f, h * .20f)
            cubicTo(w * .68f, h * .37f, w * .64f, h * .65f, w * .67f, h * .66f)
            cubicTo(w * .70f, h * .67f, w * .73f, h * .60f, w * .75f, h * .56f)
            cubicTo(w * .80f, h * .47f, w * .81f, h * .52f, w * .77f, h * .58f)
            cubicTo(w * .74f, h * .63f, w * .74f, h * .68f, w * .79f, h * .65f)
            cubicTo(w * .83f, h * .62f, w * .84f, h * .55f, w * .85f, h * .52f)
            cubicTo(w * .83f, h * .66f, w * .83f, h * .69f, w * .86f, h * .59f)
            cubicTo(w * .90f, h * .47f, w * .94f, h * .46f, w * .92f, h * .57f)
            cubicTo(w * .90f, h * .67f, w * .94f, h * .65f, w * .98f, h * .58f)
        }
        drawPath(signature, color = ink, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@Composable
private fun DeveloperTeam() {
    val sweep = if (ValueAnimator.areAnimatorsEnabled()) {
        rememberInfiniteTransition(label = "developer names").animateFloat(
            initialValue = -.5f, targetValue = 1.5f,
            animationSpec = infiniteRepeatable(tween(2600, delayMillis = 900, easing = LinearEasing)),
            label = "light sweep"
        )
    } else null
    val architect = tr("软件架构工程师", "Software Architect", "ソフトウェアアーキテクト")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ui.surface)
        .padding(horizontal = 16.dp, vertical = 8.dp)) {
        Member("Terra", "OpenAI", R.drawable.brand_openai,
            tr("高级软件开发师", "Senior Software Developer", "シニアソフトウェア開発者"), sweep)
        Member("Astra", "OpenAI", R.drawable.brand_openai, architect, sweep)
        Member("Deepseek 4.1 Flash", "DeepSeek", R.drawable.brand_deepseek, architect, sweep)
        Member("Fable", "Anthropic", R.drawable.brand_anthropic,
            tr("高级软件工程师", "Senior Software Engineer", "シニアソフトウェアエンジニア"), sweep)
        Member("Seedcode", "ByteDance", R.drawable.brand_bytedance,
            tr("开发助理", "Development Assistant", "開発アシスタント"), sweep)
        Member("Qwen 3.8 Max", "Alibaba", R.drawable.brand_alibabacloud,
            tr("软件营销执行官", "Software Marketing Executive", "ソフトウェアマーケティング責任者"), sweep)
    }
}

@Composable
private fun Member(name: String, company: String, logo: Int, role: String, sweep: State<Float>?) {
    val ink = ui.ink
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(ui.background, CircleShape)
            .border(1.dp, ink.copy(alpha = .10f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(logo), null, Modifier.size(27.dp), tint = ink)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(name, if (sweep == null) Modifier else Modifier.nameShimmer(ink, sweep),
                color = ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp)
            Text(tr("来自 $company", "From $company", "提供元：$company"),
                color = ui.note, fontSize = 13.sp, lineHeight = 18.sp)
            Text(role, color = ui.note, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

// A single clock drives all six names. Reading the phase at draw time keeps text layout stable.
private fun Modifier.nameShimmer(ink: Color, sweep: State<Float>) =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithCache {
        val band = Size(size.width * .56f, size.height)
        val brush = Brush.horizontalGradient(listOf(ink, Color(0xFF438BFF), ink), endX = band.width)
        onDrawWithContent {
            drawContent()
            val x = size.width * sweep.value - band.width / 2
            if (x < size.width && x + band.width > 0) {
                translate(left = x) { drawRect(brush, size = band, blendMode = BlendMode.SrcIn) }
            }
        }
    }
