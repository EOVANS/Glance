package dev.standplay

import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import java.io.Serializable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class Panel {
    Dial, Music, Date, Avatar, Tile, Agenda, Month, Sign, Arrow, Power;
    val title: String get() = when (this) {
        Dial -> tr("圆形表盘", "Analog Dial", "アナログ文字盤")
        Music -> tr("音乐", "Music", "音楽")
        Date -> tr("日期", "Date", "日付")
        Avatar -> tr("头像", "Avatar", "アバター")
        Tile -> tr("时钟卡片", "Clock Card", "時計カード")
        Agenda -> tr("今日安排", "Today", "今日の予定")
        Month -> tr("月历", "Calendar", "カレンダー")
        Sign -> tr("欢迎语", "Greeting", "ウェルカム")
        Arrow -> tr("方向时钟", "Direction", "方向時計")
        Power -> tr("电量", "Battery", "バッテリー")
    }
}

internal enum class Face(val left: Panel? = null, val right: Panel? = null, val motion: Scheme? = null) {
    Digital, Music(Panel.Dial, Panel.Music),
    Profile(Panel.Date, Panel.Avatar), Agenda(Panel.Tile, Panel.Agenda),
    Poster, Dial, Transit(Panel.Sign, Panel.Arrow),
    Calendar(Panel.Date, Panel.Month), Ocean, Night,
    Brush(motion = Scheme(Color(0xFFFAFAFA), Color.White, Color.White)),
    Aurora(motion = Scheme(Color(0xFF293D19), Color.White, Color.White)),
    Ribbon(motion = Scheme(Color(0xFFE9E5DF), Color(0xFF827E79), Color(0xFF827E79))),
    Lava(motion = Scheme(Color(0xFFFF407E), Color.Black, Color.White)),
    Halftone(motion = Scheme(Color.Black, Color.White, Color(0xFFBFBFBF))),
    Reel(motion = Scheme(Color(0xFF14126E), Color.White, Color(0xFFC0BFE9))),
    Dusk(motion = Scheme(Color(0xFF183C62), Color.White, Color.White)),
    Prism(motion = Scheme(Color(0xFF406CD4), Color.White, Color.White)),
    Video;

    // Only new faces have a native motion palette. Keep all existing saved indices intact.
    val palettes: List<Scheme> get() = if (motion == null) schemes else listOf(motion) + schemes
    val title: String get() = when (this) {
        Digital -> tr("数字时钟", "Digital Clock", "デジタル時計")
        Music -> tr("指针个性", "Analog Style", "アナログ個性")
        Profile -> tr("日期头像", "Date & Avatar", "日付とアバター")
        Agenda -> tr("今日日程", "Daily Agenda", "今日の日程")
        Poster -> tr("叠印月历", "Overlay Calendar", "重ねカレンダー")
        Dial -> tr("全屏表盘", "Full Dial", "フル文字盤")
        Transit -> tr("城市路牌", "City Sign", "街の案内板")
        Calendar -> tr("双栏月历", "Dual Calendar", "2列カレンダー")
        Ocean -> tr("深海蓝", "Deep Ocean", "ディープブルー")
        Night -> tr("暗夜红", "Night Red", "ナイトレッド")
        Brush -> tr("流彩笔触", "Brushstrokes", "色の筆跡")
        Aurora -> tr("霞光", "Afterglow", "夕映え")
        Ribbon -> tr("彩虹飘带", "Ribbon", "虹のリボン")
        Lava -> tr("霓虹流体", "Liquid Neon", "リキッドネオン")
        Halftone -> tr("点阵光影", "Halftone", "光のドット")
        Reel -> tr("光晕翻分", "Minute Reel", "分のリール")
        Dusk -> tr("暮色寄语", "Dusk", "夕暮れの言葉")
        Video -> tr("视频时钟", "Video clock", "ビデオ時計")
        Prism -> tr("棱镜表盘", "Prism Dial", "プリズム時計")
    }
}

internal enum class Letter(val family: String, val style: Int, val weight: Int, val fallback: String = "sans-serif") {
    Bold("sans-serif-black", 0, 900), Serif("serif", 1, 700, "serif"),
    Narrow("sans-serif-condensed", 1, 600), Mono("monospace", 1, 700),
    Light("sans-serif-light", 0, 300), Segment("sans-serif", 1, 700),
    Sans("sans-serif-medium", 0, 550);
    val title: String get() = when (this) {
        Bold -> tr("粗黑", "Black", "極太")
        Serif -> tr("衬线", "Serif", "セリフ")
        Narrow -> tr("窄体", "Narrow", "コンデンス")
        Mono -> tr("等宽", "Mono", "等幅")
        Light -> tr("细体", "Light", "細字")
        Segment -> tr("数码", "Segment", "デジタル")
        Sans -> tr("无衬线", "Sans", "ゴシック")
    }
    @Composable
    fun resolve(): Typeface {
        val res = LocalResources.current
        return remember(this, res) {
            synchronized(typefaces) { typefaces[this] }?.let { return@remember it }
            val resource = when (this) {
                Bold -> R.font.archivoblack
                Serif -> R.font.dmserifdisplay
                Narrow -> R.font.barlowcondensed
                else -> 0
            }
            when {
                // 内置拉丁字库缺少汉字时，按对应字重回退到系统中文字体，避免中英文字重不一致
                resource != 0 && Build.VERSION.SDK_INT >= 29 -> runCatching {
                    val base = android.graphics.fonts.FontFamily.Builder(
                        android.graphics.fonts.Font.Builder(res, resource).setWeight(weight).build()
                    ).build()
                    Typeface.CustomFallbackBuilder(base)
                        .setStyle(android.graphics.fonts.FontStyle(weight, android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT))
                        .setSystemFallback(fallback)
                        .build()
                }.getOrNull() ?: res.getFont(resource)
                resource != 0 -> res.getFont(resource)
                Build.VERSION.SDK_INT >= 28 -> Typeface.create(Typeface.create(family, Typeface.NORMAL), weight, false)
                else -> Typeface.create(family, style)
            }.also { face -> synchronized(typefaces) { typefaces[this] = face } }
        }
    }
    companion object {
        private val typefaces = mutableMapOf<Letter, Typeface>()
    }
    @Composable
    fun textFamily(): FontFamily {
        val face = resolve()
        return remember(face) { FontFamily(face) }
    }
}

internal data class Scheme(val bg: Color, val fg: Color, val accent: Color)
internal val schemes = listOf(
    Scheme(Sage, Color(0xFF0E160F), Color(0xFF285032)),
    Scheme(Color.Black, Color.White, Color(0xFFFF4D51)),
    Scheme(Color(0xFFF0EFED), Color(0xFF0058C4), Color(0xFFFF5656)),
    Scheme(Color(0xFF033F40), Color(0xFFD8C3DC), Color(0xFFFF602D)),
    Scheme(Color(0xFF361719), Color(0xFFFFC299), Color(0xFFC96568)),
    Scheme(Color(0xFF101D32), Color(0xFFC1DDFF), Color(0xFF91AEEF)),
    Scheme(Color(0xFF230C0D), Color(0xFFC7685E), Color(0xFFAC5047)),
    Scheme(Color(0xFFFFDE93), Color(0xFF322315), Color(0xFF8B3E21)),
    Scheme(Color(0xFF71618D), Color(0xFFFFF0FD), Color(0xFFFFCC94)),
    Scheme(Color(0xFFB8ACA1), Color.Black, Color(0xFF37312F))
)

internal data class Style(
    val face: Face, val font: Letter = when (face) {
        Face.Aurora -> Letter.Light
        Face.Ribbon -> Letter.Mono
        Face.Lava -> Letter.Narrow
        Face.Brush, Face.Halftone, Face.Dusk, Face.Reel -> Letter.Sans
        else -> Letter.Bold
    },
    val palette: Int = when (face) {
        Face.Digital -> 0
        Face.Poster -> 2
        Face.Dial -> 3
        Face.Calendar -> 4
        Face.Ocean -> 5
        Face.Night -> 6
        else -> if (face.motion != null) 0 else 1
    },
    val left: Panel? = face.left, val right: Panel? = face.right,
    val date: Boolean = face != Face.Lava && face != Face.Prism,
    val battery: Boolean = true, val seconds: Boolean = face == Face.Dial || face == Face.Music,
    val twelve: Boolean = face == Face.Transit || face.motion != null,
    val clip: MotionClip? = null, val animateBackground: Boolean = true, val englishDate: Boolean = true,
    val name: String = "我", val photo: String = "", val memo: String = "",
    val greeting: String = "Welcome\n& Brooklyn", val codes: String = "7 7 7", val symbol: Int = 1,
    val customBg: Int? = null, val customInk: Int? = null, val customAccent: Int? = null
) : Serializable {
    val colors: Scheme get() {
        val original = face.palettes[palette]
        return Scheme(customBg?.let { Color(it) } ?: original.bg, customInk?.let { Color(it) } ?: original.fg,
            customAccent?.let { Color(it) } ?: original.accent)
    }
    fun clock(now: LocalDateTime, zero: Boolean = false): String {
        val pattern = (if (twelve) "h" else "H").repeat(if (zero) 2 else 1) + ":mm" + if (seconds) ":ss" else ""
        return now.format(DateTimeFormatter.ofPattern(pattern, Locale.ROOT))
    }
}

internal enum class AlbumPosition {
    BottomEnd, BottomStart, TopEnd, TopStart, Center;
    val title: String get() = when (this) {
        BottomEnd -> tr("右下", "Bottom right", "右下")
        BottomStart -> tr("左下", "Bottom left", "左下")
        TopEnd -> tr("右上", "Top right", "右上")
        TopStart -> tr("左上", "Top left", "左上")
        Center -> tr("居中", "Center", "中央")
    }
}

internal data class AlbumStyle(
    val photo: String = "",
    val font: Letter = Letter.Bold,
    val color: Int = 0xFFFFFFFF.toInt(),
    val position: AlbumPosition = AlbumPosition.BottomEnd,
    val live: MotionClip? = null, val playLive: Boolean = true
) : Serializable

internal val LocalStyle = staticCompositionLocalOf { Style(Face.Digital) }
internal val LocalCharge = compositionLocalOf { -1 }
internal val LocalBattery = compositionLocalOf { BatteryInfo() }
internal val LocalPlayback = compositionLocalOf { Media() }

internal class Preferences(private val store: SharedPreferences) {
    private inline fun <reified T : Enum<T>> choice(key: String, default: T) =
        enumValues<T>().firstOrNull { it.name == store.getString(key, null) } ?: default
    var selected by mutableStateOf(choice("face", Face.Digital))
        private set
    var nightFace by mutableStateOf(choice("nightFace", Face.Night))
        private set
    var appearance by mutableStateOf(choice("appearance", Appearance.Dark))
        private set
    fun setMode(mode: Appearance) {
        appearance = mode
        store.edit { putString("appearance", mode.name) }
    }
    var keep by mutableStateOf(store.getBoolean("keep", true))
        private set
    var dim by mutableStateOf(store.getBoolean("dim", true))
        private set
    var predictiveBack by mutableStateOf(store.getBoolean("predictiveBack", true))
        private set
    fun togglePredictiveBack() {
        predictiveBack = !predictiveBack
        store.edit { putBoolean("predictiveBack", predictiveBack) }
    }
    var upWidget by mutableStateOf(
        store.getString("upWidget", null)?.let { name -> Page.entries.firstOrNull { it.name == name } }
            ?.takeIf { it in widgets } ?: Page.Weather
    )
        private set
    fun selectUpWidget(page: Page) {
        if (page !in widgets) return
        upWidget = page
        store.edit { putString("upWidget", page.name) }
    }
    fun toggleKeep() { keep = !keep; store.edit { putBoolean("keep", keep) } }
    fun toggleDim() { dim = !dim; store.edit { putBoolean("dim", dim) } }
    var notices by mutableStateOf(store.getBoolean("notices", true))
        private set
    var hush by mutableStateOf(store.getBoolean("hush", true))
        private set
    var details by mutableStateOf(store.getBoolean("details", true))
        private set
    fun toggleNotices() { notices = !notices; store.edit { putBoolean("notices", notices) } }
    fun toggleHush() { hush = !hush; store.edit { putBoolean("hush", hush) } }
    fun toggleDetails() { details = !details; store.edit { putBoolean("details", details) } }
    var onboarded by mutableStateOf(store.getBoolean("onboarded", false))
        private set
    fun showGuide() { onboarded = false }
    fun completeOnboarding() {
        onboarded = true
        store.edit { putBoolean("onboarded", true) }
    }

    private val initialDeleted = store.getStringSet("deleted", emptySet()).orEmpty()
        .mapNotNull { n -> Face.entries.firstOrNull { it.name == n } }.toSet()
    var deleted by mutableStateOf(if (initialDeleted.size >= Face.entries.size) emptySet() else initialDeleted)
        private set
    val faces: List<Face> by derivedStateOf { Face.entries.filter { it !in deleted }.ifEmpty { Face.entries } }

    fun select(face: Face, night: Boolean) {
        if (face in deleted) return
        if (night) nightFace = face else selected = face
        store.edit { putString(if (night) "nightFace" else "face", face.name) }
    }
    fun delete(face: Face): Boolean {
        val remain = faces.filter { it != face }
        if (remain.isEmpty() || face !in faces) return false
        deleted = deleted + face
        store.edit { putStringSet("deleted", deleted.map { it.name }.toSet()) }
        val next = remain[minOf(Face.entries.indexOf(face), remain.lastIndex)]
        if (selected == face) select(next, false)
        if (nightFace == face) select(next, true)
        return true
    }
    fun restoreFaces() {
        if (deleted.isEmpty()) return
        deleted = emptySet()
        store.edit { remove("deleted") }
    }
    fun add(face: Face): Boolean {
        if (face !in deleted) return false
        deleted = deleted - face
        store.edit {
            if (deleted.isEmpty()) remove("deleted") else putStringSet("deleted", deleted.map { it.name }.toSet())
        }
        return true
    }
    private val styles = mutableStateMapOf<Face, Style>()
    init {
        for (f in Face.entries) {
            val s = Style(f)
            val p = f.name + "."
            fun str(key: String, value: String) = store.getString(p + key, value) ?: value
            fun flag(key: String, value: Boolean) = store.getBoolean(p + key, value)
            fun rgb(key: String) = if (store.contains(p + key)) store.getInt(p + key, 0) else null
            styles[f] = s.copy(
                font = choice(p + "font", s.font), palette = store.getInt(p + "palette", s.palette).coerceIn(f.palettes.indices),
                clip = if (f == Face.Video) loadClip("Video.clip") else null,
                animateBackground = flag("animateBackground", true), englishDate = flag("englishDate", true),
                left = f.left?.let { choice(p + "left", it) }, right = f.right?.let { choice(p + "right", it) },
                date = flag("date", s.date), battery = flag("power", s.battery), seconds = flag("seconds", s.seconds),
                twelve = flag("twelve", s.twelve), name = str("name", s.name), photo = str("photo", ""),
                memo = str("memo", ""), greeting = str("greeting", s.greeting), codes = str("codes", s.codes),
                symbol = store.getInt(p + "symbol", 1), customBg = rgb("bg"), customInk = rgb("ink"), customAccent = rgb("accent")
            )
        }
    }
    operator fun get(face: Face) = styles.getValue(face)
    private fun loadClip(key: String): MotionClip? {
        val uri = store.getString(key, null) ?: return null
        return MotionClip(uri, store.getLong("$key.offset", 0), store.getLong("$key.length", 0),
            store.getLong("$key.duration", 0), store.getInt("$key.width", 0), store.getInt("$key.height", 0))
            .takeIf { it.valid }
    }
    private fun SharedPreferences.Editor.putClip(key: String, clip: MotionClip?) {
        putString(key, clip?.uri)
        putLong("$key.offset", clip?.offset ?: 0)
        putLong("$key.length", clip?.length ?: 0)
        putLong("$key.duration", clip?.duration ?: 0)
        putInt("$key.width", clip?.width ?: 0)
        putInt("$key.height", clip?.height ?: 0)
    }
    private fun loadAlbum(): AlbumStyle {
        val font = Letter.entries.firstOrNull { it.name == store.getString("Album.font", null) } ?: Letter.Bold
        val position = AlbumPosition.entries.firstOrNull { it.name == store.getString("Album.position", null) } ?: AlbumPosition.BottomEnd
        val color = if (store.contains("Album.color")) store.getInt("Album.color", -1) else -1
        return AlbumStyle(store.getString("Album.photo", "") ?: "", font, color, position,
            loadClip("Album.live"), store.getBoolean("Album.playLive", true))
    }
    var album by mutableStateOf(loadAlbum())
        private set
    fun saveAlbum(a: AlbumStyle) {
        album = a
        store.edit {
            putString("Album.photo", a.photo)
            putClip("Album.live", a.live)
            putBoolean("Album.playLive", a.playLive)
            putString("Album.font", a.font.name)
            putInt("Album.color", a.color)
            putString("Album.position", a.position.name)
        }
    }

    fun save(s: Style) {
        styles[s.face] = s
        val p = s.face.name + "."
        store.edit {
            putString(p+"font", s.font.name)
            putInt(p+"palette", s.palette)
            putString(p+"left", s.left?.name)
            putString(p+"right", s.right?.name)
            putBoolean(p+"date", s.date)
            putBoolean(p+"power", s.battery)
            putBoolean(p+"seconds", s.seconds)
            putBoolean(p+"twelve", s.twelve)
            if (s.face == Face.Video) putClip("Video.clip", s.clip)
            if (s.face.motion != null || s.face == Face.Video) {
                putBoolean(p+"animateBackground", s.animateBackground)
                putBoolean(p+"englishDate", s.englishDate)
            }
            putString(p+"name", s.name)
            putString(p+"photo", s.photo)
            putString(p+"memo", s.memo)
            putString(p+"greeting", s.greeting)
            putString(p+"codes", s.codes)
            putInt(p+"symbol", s.symbol)
            for ((k, v) in listOf("bg" to s.customBg, "ink" to s.customInk, "accent" to s.customAccent)) {
                if (v != null) putInt(p+k, v) else remove(p+k)
            }
        }
    }
}
