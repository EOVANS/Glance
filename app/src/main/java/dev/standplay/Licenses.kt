package dev.standplay

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlin.math.PI
import kotlin.math.sin

internal enum class ProjectGroup(val icon: ImageVector) {
    All(Icons.Rounded.Apps), App(Icons.Rounded.PhoneAndroid), Libraries(Icons.Rounded.Code), Fonts(Icons.Rounded.TextFields), Data(Icons.Rounded.Cloud);
    val title: String get() = when (this) {
        All -> tr("全部", "All", "すべて")
        App -> tr("应用", "App", "アプリ")
        Libraries -> tr("库", "Libraries", "ライブラリ")
        Fonts -> tr("字体", "Fonts", "フォント")
        Data -> tr("数据", "Data", "データ")
    }
}

internal data class LicenseProject(
    val group: ProjectGroup,
    val name: String,
    val owner: String,
    val license: String,
    val summary: String,
    val icon: ImageVector,
    val asset: String? = null,
    val link: String? = null,
)

internal val licenseSearchHint: String
    get() = tr("搜索库或许可证…", "Search libraries or licenses…", "ライブラリやライセンスを検索…")

// 列出 Glenten 自身的开源许可，以及实际随包使用或展示的第三方库、字体与数据来源。
internal fun licenseCatalog(): List<LicenseProject> = listOf(
    LicenseProject(ProjectGroup.App, "Glenten", "EOVANS", "MIT License",
        tr("Glenten 待机时钟应用本身，采用 MIT 许可证开源。",
            "The Glenten standby clock app itself, open-sourced under the MIT License.",
            "Glenten アプリ本体。MIT ライセンスで公開しています。"),
        Icons.Rounded.Schedule, asset = "mit.txt", link = PROJECT_URL),
    LicenseProject(ProjectGroup.Libraries, "COUI-Kit", "ItosEO", "MPL 2.0",
        tr("Glenten 的设置、编辑器与小组件所使用的一体化界面组件库。",
            "Unified UI component kit used across Glenten settings, editors and widgets.",
            "設定・編集画面・ウィジェットで使う統合 UI コンポーネント集。"),
        Icons.Rounded.Widgets, asset = "mpl2.txt", link = "https://github.com/ItosEO/COUI-Kit"),
    LicenseProject(ProjectGroup.Libraries, "AndroidLiquidGlass", "Kyant", "Apache 2.0",
        tr("为相册数字、霞光胶囊、霓虹流体数字卡、点阵光影面板与棱镜表盘提供液态玻璃折射与模糊材质。",
            "Liquid-glass refraction and blur for album digits, Afterglow capsules, Liquid Neon cards, Halftone panels and Prism Dial.",
            "アルバム数字・夕映えカプセル・リキッドネオン・光のドット・プリズム時計に液体ガラスの屈折とぼかしを提供。"),
        Icons.Rounded.BlurOn, asset = "android-liquid-glass.txt", link = "https://github.com/Kyant0/AndroidLiquidGlass"),
    LicenseProject(ProjectGroup.Libraries, "AndroidX / Jetpack Compose", "Google · AOSP", "Apache 2.0",
        tr("界面基础、生命周期、Compose、Material 3 及 Core 等 AndroidX 运行库。",
            "AndroidX runtime libraries including Compose, Material 3, Activity, Lifecycle and Core.",
            "Compose・Material 3・Activity・Lifecycle・Core などの AndroidX ランタイム。"),
        Icons.Rounded.DeveloperBoard, asset = "apache2.txt", link = "https://developer.android.com/jetpack/androidx"),
    LicenseProject(ProjectGroup.Libraries, "Material Icons Extended", "Google", "Apache 2.0",
        tr("设置、编辑器与小组件中使用的 Material 图标。",
            "Material icons used in settings, editors and widgets.",
            "設定・編集画面・ウィジェットで使用する Material アイコン。"),
        Icons.Rounded.Category, asset = "apache2.txt", link = "https://fonts.google.com/icons"),
    LicenseProject(ProjectGroup.Libraries, "Kotlin & Coroutines", "JetBrains", "Apache 2.0",
        tr("Kotlin 标准库与 kotlinx.coroutines 协程运行时。",
            "Kotlin standard library and the kotlinx.coroutines runtime.",
            "Kotlin 標準ライブラリと kotlinx.coroutines ランタイム。"),
        Icons.Rounded.Terminal, asset = "apache2.txt", link = "https://kotlinlang.org/"),
    LicenseProject(ProjectGroup.Libraries, "INTENT Developer Screen", "Cynosure/Atelier", "MIT License",
        tr("开发人员页面的布局与签名视觉参考自 INTENT。",
            "Glenten developer page layout and signature styling are adapted from INTENT.",
            "Glenten 開発者ページのレイアウトと署名表現は INTENT を参考にしています。"),
        Icons.Rounded.Person, asset = "intent.txt"),
    LicenseProject(ProjectGroup.Fonts, "Google Sans Flex", "The Google Sans Flex Authors", "OFL 1.1",
        tr("Glenten 界面英文与数字的默认字体，覆盖设置、按钮、弹窗与小组件。",
            "Default interface font for Latin text and numerals across settings, buttons, dialogs and widgets.",
            "設定・ボタン・ダイアログ・ウィジェットの英数字に使う標準 UI フォント。"),
        Icons.Rounded.FontDownload, asset = "googlesansflex.txt", link = "https://fonts.google.com/specimen/Google+Sans+Flex"),
    LicenseProject(ProjectGroup.Fonts, "Archivo Black", "Omnibus-Type", "OFL 1.1",
        tr("内置粗黑表盘字体。", "Built-in Black clock face font.", "内蔵の極太文字盤フォント。"),
        Icons.Rounded.TextFields, asset = "archivoblack.txt", link = "https://fonts.google.com/specimen/Archivo+Black"),
    LicenseProject(ProjectGroup.Fonts, "DM Serif Display", "Adobe · Google", "OFL 1.1",
        tr("内置衬线表盘字体。", "Built-in Serif clock face font.", "内蔵のセリフ文字盤フォント。"),
        Icons.Rounded.TextFields, asset = "dmserifdisplay.txt", link = "https://fonts.google.com/specimen/DM+Serif+Display"),
    LicenseProject(ProjectGroup.Fonts, "Barlow Condensed", "The Barlow Project Authors", "OFL 1.1",
        tr("内置窄体表盘字体。", "Built-in Narrow clock face font.", "内蔵のコンデンス文字盤フォント。"),
        Icons.Rounded.TextFields, asset = "barlowcondensed.txt", link = "https://fonts.google.com/specimen/Barlow+Condensed"),
    LicenseProject(ProjectGroup.Data, "Open-Meteo", "Open-Meteo.com", "CC BY 4.0",
        tr("天气小组件的当前气温与五日预报数据，使用其免费非商业接口。",
            "Current conditions and five-day forecast for the weather widget from its free non-commercial API.",
            "天気ウィジェットの現在気温と5日予報を無料の非商用 API から取得。"),
        Icons.Rounded.Cloud, link = "https://open-meteo.com/"),
    LicenseProject(ProjectGroup.Data, tr("腾讯证券", "Tencent Quotes", "Tencent 証券"), "Tencent",
        tr("数据来源", "Data source", "データ提供"),
        tr("股市小组件的分钟行情数据来源；接口未经稳定性保证。",
            "Minute market data for the stocks widget; the interface comes without any stability guarantee.",
            "株価ウィジェットの分足データ提供元。API の安定性は保証されません。"),
        Icons.AutoMirrored.Rounded.ShowChart, link = "https://gu.qq.com/"),
)

internal fun filterLicenses(projects: List<LicenseProject>, group: ProjectGroup, query: String): List<LicenseProject> {
    val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return projects.filter { project ->
        (group == ProjectGroup.All || project.group == group) && tokens.all { token ->
            listOf(project.name, project.owner, project.license, project.summary, project.group.title)
                .any { it.lowercase().contains(token) }
        }
    }
}

@Composable
private fun LicenseWave() {
    val accent = ui.accent
    val phase = rememberInfiniteTransition(label = "许可页波浪").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2100, easing = LinearEasing)), label = "波浪相位"
    )
    Spacer(Modifier.fillMaxWidth().padding(vertical = 14.dp).height(16.dp).drawWithCache {
        val wavelength = 46.dp.toPx()
        val amplitude = size.height * .28f
        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        // Cache one extra wavelength so the ends stay filled across the loop boundary.
        val wave = Path()
        val steps = 48
        for (i in 0..((size.width / wavelength).toInt() + 2) * steps) {
            val x = wavelength * i / steps
            val y = size.height / 2 + sin(2 * PI * i / steps).toFloat() * amplitude
            if (i == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
        }
        onDrawBehind {
            clipRect {
                translate(left = -phase.value * wavelength) {
                    drawPath(wave, accent, style = stroke)
                }
            }
        }
    })
}

@Composable
private fun LicenseHero() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(ui.surface).padding(22.dp)) {
        UiText(tr("开源项目与许可", "Licenses & attribution", "オープンソースとライセンス"),
            color = ui.ink, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold)
        LicenseWave()
        SubText(tr("Glenten 自身采用 MIT 许可证开源，以下还包括随应用一同分发的第三方软件、字体与数据。",
            "Glenten itself is open-sourced under the MIT License, alongside the third-party software, fonts and data bundled with this app.",
            "Glenten 本体は MIT ライセンスで公開しています。以下に同梱のサードパーティ製ソフトウェア・フォント・データも掲載しています。"),
            kind = SubTextKind.Summary, color = ui.note)
    }
}

@Composable
private fun LicenseCard(project: LicenseProject, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(ui.surface)
        .clickable(onClick = open).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(50)).background(ui.background),
            contentAlignment = Alignment.Center) {
            SubIcon(project.icon, null, Modifier.size(21.dp), tint = ui.ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            UiText(project.name, color = ui.ink, fontSize = 16.sp, lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SubText(project.owner, kind = SubTextKind.Summary, color = ui.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        UiText(project.license, color = ui.accent, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(ui.selected).padding(horizontal = 9.dp, vertical = 5.dp))
        SubIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = ui.note)
    }
}

@Composable
private fun LicenseDetail(project: LicenseProject, dismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember(project.asset) {
        project.asset?.let { name ->
            runCatching { context.assets.open("licenses/$name").bufferedReader().use { it.readText() } }.getOrNull()
        }
    }
    SubDialog(visible = true, title = project.name, confirmLabel = tr("关闭", "Close", "閉じる"),
        onConfirm = dismiss, onDismiss = dismiss) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SubText("${project.owner} · ${project.license}", kind = SubTextKind.Summary, color = ui.accent)
            SubText(project.summary, kind = SubTextKind.Summary, color = ui.ink)
            project.link?.let { link ->
                SubText(link, kind = SubTextKind.Summary, color = ui.accent,
                    modifier = Modifier.clickable {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri())) }
                    })
            }
            if (!text.isNullOrBlank()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(ui.note.copy(alpha = .18f)))
                SubText(text.trim(), kind = SubTextKind.Summary, color = ui.note)
            }
        }
    }
}

@Composable
internal fun LicenseContent() {
    var group by rememberSaveable { mutableStateOf(ProjectGroup.All) }
    var query by rememberSaveable { mutableStateOf("") }
    var opened by remember { mutableStateOf<LicenseProject?>(null) }
    val projects = remember(appLang) { licenseCatalog() }
    val visible = remember(projects, group, query) { filterLicenses(projects, group, query) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LicenseHero()
        LicenseFilters(group, { group = it }, query, { query = it })
        if (visible.isEmpty()) {
            SubText(tr("没有匹配的开源项目", "No projects match your search", "一致するプロジェクトがありません"),
                kind = SubTextKind.Summary, color = ui.note, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp))
        } else {
            visible.forEach { project ->
                LicenseCard(project) { opened = project }
            }
        }
        SubText(tr("Glenten 以 MIT 许可证开源。仅列出随应用分发或用于功能展示的第三方库、字体与数据来源。",
            "Glenten is released under the MIT License. Only libraries, fonts and data sources bundled with or credited by the app are listed.",
            "Glenten は MIT ライセンスで公開しています。同梱またはクレジット表示しているライブラリ・フォント・データ提供元のみを掲載しています。"),
            kind = SubTextKind.Summary, color = ui.note, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
    }
    opened?.let { project -> LicenseDetail(project) { opened = null } }
}
