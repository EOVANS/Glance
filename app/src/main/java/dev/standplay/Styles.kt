package dev.standplay

import android.content.SharedPreferences
import android.graphics.Typeface
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import java.io.Serializable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class Panel(val title: String) {
    Dial("圆形表盘"), Music("音乐"), Date("日期"), Avatar("头像"), Tile("时钟卡片"),
    Agenda("今日安排"), Month("月历"), Sign("欢迎语"), Arrow("方向时钟"), Power("电量")
}

internal enum class Face(val title: String, val left: Panel? = null, val right: Panel? = null) {
    Digital("数字时钟"), Music("指针音乐", Panel.Dial, Panel.Music),
    Profile("日期头像", Panel.Date, Panel.Avatar), Agenda("今日日程", Panel.Tile, Panel.Agenda),
    Poster("叠印月历"), Dial("全屏表盘"), Transit("城市路牌", Panel.Sign, Panel.Arrow),
    Calendar("双栏月历", Panel.Date, Panel.Month), Ocean("深海蓝"), Night("暗夜红")
}

internal enum class Letter(val title: String, val family: String, val style: Int) {
    Bold("粗黑", "sans-serif-black", 0), Serif("衬线", "serif", 1),
    Narrow("窄体", "sans-serif-condensed", 1), Mono("等宽", "monospace", 1),
    Light("细体", "sans-serif-light", 0), Segment("数码", "sans-serif", 1);
    @Composable
    fun resolve(): Typeface {
        val res = LocalContext.current.resources
        return remember(this, res) {
            when (this) {
                Bold -> res.getFont(R.font.archivoblack)
                Serif -> res.getFont(R.font.dmserifdisplay)
                Narrow -> res.getFont(R.font.barlowcondensed)
                else -> Typeface.create(family, style)
            }
        }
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
    val face: Face, val font: Letter = Letter.Bold,
    val palette: Int = when (face) {
        Face.Digital -> 0
        Face.Poster -> 2
        Face.Dial -> 3
        Face.Calendar -> 4
        Face.Ocean -> 5
        Face.Night -> 6
        else -> 1
    },
    val left: Panel? = face.left, val right: Panel? = face.right,
    val date: Boolean = true, val battery: Boolean = true, val seconds: Boolean = face == Face.Dial || face == Face.Music,
    val twelve: Boolean = face == Face.Transit,
    val name: String = "我", val photo: String = "", val memo: String = "",
    val greeting: String = "Welcome\n& Brooklyn", val codes: String = "7 7 7", val symbol: Int = 1,
    val customBg: Int? = null, val customInk: Int? = null, val customAccent: Int? = null
) : Serializable {
    val colors: Scheme get() {
        val original = schemes[palette]
        return Scheme(customBg?.let { Color(it) } ?: original.bg, customInk?.let { Color(it) } ?: original.fg,
            customAccent?.let { Color(it) } ?: original.accent)
    }
    fun clock(now: LocalDateTime, zero: Boolean = false): String {
        val pattern = (if (twelve) "h" else "H").repeat(if (zero) 2 else 1) + ":mm" + if (seconds) ":ss" else ""
        return now.format(DateTimeFormatter.ofPattern(pattern, Locale.ROOT))
    }
}

internal enum class AlbumPosition(val title: String) {
    BottomEnd("右下"), BottomStart("左下"), TopEnd("右上"), TopStart("左上"), Center("居中")
}

internal data class AlbumStyle(
    val photo: String = "",
    val font: Letter = Letter.Bold,
    val color: Int = 0xFFFFFFFF.toInt(),
    val position: AlbumPosition = AlbumPosition.BottomEnd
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
    var keep by mutableStateOf(store.getBoolean("keep", true))
        private set
    var dim by mutableStateOf(store.getBoolean("dim", true))
        private set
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

    private val initialDeleted = store.getStringSet("deleted", emptySet()).orEmpty()
        .mapNotNull { n -> Face.entries.firstOrNull { it.name == n } }.toSet()
    var deleted by mutableStateOf(if (initialDeleted.size >= Face.entries.size) emptySet() else initialDeleted)
        private set
    val faces: List<Face> get() = Face.entries.filter { it !in deleted }.ifEmpty { Face.entries }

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
    private val styles = mutableStateMapOf<Face, Style>()
    init {
        for (f in Face.entries) {
            val s = Style(f)
            val p = f.name + "."
            fun str(key: String, value: String) = store.getString(p + key, value) ?: value
            fun flag(key: String, value: Boolean) = store.getBoolean(p + key, value)
            fun rgb(key: String) = if (store.contains(p + key)) store.getInt(p + key, 0) else null
            styles[f] = s.copy(
                font = choice(p + "font", s.font), palette = store.getInt(p + "palette", s.palette).coerceIn(schemes.indices),
                left = f.left?.let { choice(p + "left", it) }, right = f.right?.let { choice(p + "right", it) },
                date = flag("date", s.date), battery = flag("power", s.battery), seconds = flag("seconds", s.seconds),
                twelve = flag("twelve", s.twelve), name = str("name", s.name), photo = str("photo", ""),
                memo = str("memo", ""), greeting = str("greeting", s.greeting), codes = str("codes", s.codes),
                symbol = store.getInt(p + "symbol", 1), customBg = rgb("bg"), customInk = rgb("ink"), customAccent = rgb("accent")
            )
        }
    }
    operator fun get(face: Face) = styles.getValue(face)
    private fun loadAlbum(): AlbumStyle {
        val font = Letter.entries.firstOrNull { it.name == store.getString("Album.font", null) } ?: Letter.Bold
        val position = AlbumPosition.entries.firstOrNull { it.name == store.getString("Album.position", null) } ?: AlbumPosition.BottomEnd
        val color = if (store.contains("Album.color")) store.getInt("Album.color", -1) else -1
        return AlbumStyle(store.getString("Album.photo", "") ?: "", font, color, position)
    }
    var album by mutableStateOf(loadAlbum())
        private set
    fun saveAlbum(a: AlbumStyle) {
        album = a
        store.edit {
            putString("Album.photo", a.photo)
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
