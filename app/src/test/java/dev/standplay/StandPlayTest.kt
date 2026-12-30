package dev.standplay

import android.media.session.PlaybackState.*
import android.os.BatteryManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class StandPlayTest {
    @Test fun ordinaryTextLeavesCjkToTheSystem() {
        val value = "设置 Glenten 1.5・かな カナ 한국어 𠀀"
        val text = interfaceText(value)
        assertEquals(value, text.text)
        assertEquals(listOf("Glenten 1.5"), text.spanStyles.map {
            assertEquals(LatinUiFont, it.item.fontFamily)
            value.substring(it.start, it.end).trim()
        }.filter { it.isNotEmpty() })
        assertEquals(FontFamily.Default, inputFont("Welcome 欢迎"))
        assertEquals(FontFamily.Default, inputFont("한글"))
        assertEquals(LatinUiFont, inputFont("Brooklyn 777"))
    }

    @Test fun primaryActionsUseContrastingInk() {
        assertEquals(Color.White, Color(0xFF007851).contrastingInk())
        assertEquals(Color.Black, Color(0xFF86E4BD).contrastingInk())
    }

    @Test fun gallerySweepStartsBelowScreenAndClearsBothTopCorners() {
        val positions = (0..100).map { galleryFront(it / 100f) }
        assertTrue(positions.first() > 1f)
        assertTrue(positions.last() + .22f * .6f * .6f < -.1f)
        assertTrue(positions.zipWithNext().all { (a, b) -> a > b })
    }

    @Test fun dialKeepsSecondsOnFirstFrame() {
        val now = LocalDateTime.of(2026, 12, 29, 15, 25, 54, 500_000_000)
        val hands = dialHands(now)
        assertEquals(54.5f, hands.second, .0001f)
        assertEquals(25.90833f, hands.minute, .0001f)
        assertEquals(17.15903f, hands.hour, .0001f)
        val next = dialHands(now.plusNanos(16_000_000))
        assertTrue(next.minute - hands.minute in 0f..0.001f)
    }

    @Test fun dialRollsAllHandsOverTogether() {
        val time = LocalDateTime.of(2026, 12, 29, 23, 59, 59, 990_000_000)
        val before = dialHands(time)
        val after = dialHands(time.plusNanos(20_000_000))
        assertEquals(.02f, 60f - before.second + after.second, .0001f)
        assertEquals(.02f / 60f, 60f - before.minute + after.minute, .00001f)
        assertEquals(.02f / 720f, 60f - before.hour + after.hour, .00001f)
    }

    @Test fun motionFacesAreIndividuallySelectableBeforeAlbum() {
        val faces = Face.entries.filter { it.motion != null }
        assertEquals(listOf(Face.Brush, Face.Aurora, Face.Ribbon, Face.Lava, Face.Halftone, Face.Reel,
            Face.Dusk, Face.Prism), faces)
        assertEquals(faces, Face.entries.dropLast(1).takeLast(8))
        assertEquals(8, faces.map { motionShader(it) }.distinct().size)
        for (face in faces) {
            val style = Style(face)
            assertEquals(face.motion, style.colors)
            assertTrue(style.animateBackground)
            assertEquals(schemes.first(), style.copy(palette = 1).colors)
        }
        assertEquals(schemes[6], Style(Face.Night).colors)
        assertEquals(Face.Video, swipeNeighbor(Screen(Page.Clock, Face.Prism), true, false)?.face)
        assertEquals(Page.Album, swipeNeighbor(Screen(Page.Clock, Face.Video), true, false)?.page)
    }

    @Test fun durationBoundaryIsExclusive() {
        assertFalse(shortVideo(-1))
        assertFalse(shortVideo(0))
        assertTrue(shortVideo(14_999_999))
        assertFalse(shortVideo(15_000_000))
        assertFalse(shortVideo(15_000_001))
        assertFalse(shortVideo(Long.MAX_VALUE))
    }

    @Test fun movieSearchWorksThroughReadBoundariesAndSkipsPhotoHeader() {
        fun box(brand: String) = byteArrayOf(0, 0, 0, 24) + "ftyp$brand".toByteArray() + ByteArray(12)
        val still = box("heic") + "ftyp".toByteArray() + ByteArray(15)
        assertTrue(videoOffsets(still.inputStream()).none())
        assertTrue(videoOffsets(box("isom").inputStream()).none())
        for (length in 65530..65555) {
            val image = still + ByteArray(length - still.size)
            val source = image + box("isom") + ByteArray(1024)
            assertEquals(listOf(length.toLong()), videoOffsets(source.inputStream()).toList())
        }
        assertEquals(listOf(43L), videoOffsets((still + box("qt  ")).inputStream()).toList())
    }

    @Test fun videoSettingsKeepMotionSeparateFromPhoto() {
        val clip = MotionClip("content://media/example", 128, 1000, 14500, 1280, 720)
        assertTrue(clip.valid)
        assertFalse(clip.copy(offset = -1).valid)
        assertFalse(clip.copy(height = 0).valid)
        assertFalse(clip.copy(uri = "https://example.com/clip.mp4").valid)
        assertNull(Style(Face.Video).clip)
        assertNull(AlbumStyle().live)
        assertEquals(clip, AlbumStyle(live = clip).copy(playLive = false).live)
    }

    @Test fun reelAndEnglishDateBoundaries() {
        assertEquals("59", reelMinute(0, -1))
        assertEquals("00", reelMinute(59, 1))
        assertEquals("58", reelMinute(0, -2))
        assertEquals("09", reelMinute(9, 0))
        assertEquals(listOf("1st", "2nd", "3rd", "11th", "12th", "13th", "21st", "22nd", "23rd", "31st"),
            listOf(1, 2, 3, 11, 12, 13, 21, 22, 23, 31).map(::ordinal))
    }

    @Test fun playerOrder() {
        assertTrue(priority(STATE_PLAYING) > priority(STATE_PAUSED))
        assertTrue(priority(STATE_BUFFERING) > priority(STATE_PAUSED))
        assertTrue(priority(STATE_PAUSED) > priority(STATE_STOPPED))
        assertEquals(0, priority(STATE_ERROR))
    }

    @Test fun transportTime() {
        assertEquals(2500L, playhead(1000, 500, 1.5f, true, 5000, 1500))
        assertEquals(1000L, playhead(1000, 500, 1f, false, 5000, 1500))
        assertEquals(3000L, playhead(1000, 500, 2f, true, 3000, 5000))
        assertEquals(0L, playhead(1000, 500, -2f, true, 3000, 5000))
        assertEquals(-1L, playhead(-1, 500, 1f, true, 3000, 5000))
        assertEquals(1000L, playhead(1000, 0, 1f, true, 0, 5000))
        assertEquals("1:02:03", timestamp(3723000))
    }

    @Test fun skyCodes() {
        for (code in listOf(0,1)) assertEquals(Sky.Clear, skyOf(code))
        for (code in listOf(2,3)) assertEquals(Sky.Cloud, skyOf(code))
        for (code in listOf(45,48)) assertEquals(Sky.Fog, skyOf(code))
        for (code in listOf(51,55,57,61,65,67,80,82,95,99)) assertEquals(Sky.Rain, skyOf(code))
        for (code in listOf(71,75,77,85,86)) assertEquals(Sky.Snow, skyOf(code))
        assertEquals(Sky.Unknown, skyOf(-1))
    }

    @Test fun approximateCoordinatesOnly() {
        val url = forecastUrl(31.232124, 121.473701)
        assertTrue(url.startsWith("https://api.open-meteo.com/v1/forecast?latitude=31.23&longitude=121.47&"))
        assertTrue(url.contains("weather_code,is_day"))
        assertTrue(url.endsWith("timezone=auto&forecast_days=5"))
    }

    @Test fun datesAndBoundaries() {
        val month = calendarCells(LocalDate.of(2026, 12, 27))
        assertEquals(42, month.size)
        assertEquals(LocalDate.of(2026,11,29),month.first())
        assertEquals(LocalDate.of(2026,12,27),month[28])
        assertEquals(LocalDate.of(2027,1,9),month.last())
        assertTrue(calendarCells(LocalDate.of(2024,2,1)).contains(LocalDate.of(2024,2,29)))
    }

    @Test fun timeFormats() {
        val style = Style(Face.Digital)
        val now = LocalDateTime.of(2026,12,27,0,7,8)
        assertEquals("00:07",style.clock(now,true))
        assertEquals("12:07:08",style.copy(twelve = true, seconds = true).clock(now))
        assertEquals("1:07",style.copy(twelve = true).clock(now.withHour(13)))
    }

    @Test fun locationCacheAge() {
        val minute = 60_000_000_000L
        assertEquals(CacheAge.Fresh, cacheAge(0))
        assertEquals(CacheAge.Fresh, cacheAge(10 * minute))
        assertEquals(CacheAge.Stale, cacheAge(10 * minute + 1))
        assertEquals(CacheAge.Stale, cacheAge(6 * 60 * minute))
        assertEquals(CacheAge.Expired, cacheAge(6 * 60 * minute + 1))
        assertEquals(CacheAge.Expired, cacheAge(-1))
    }

    @Test fun batteryStates() {
        val full = batteryInfo(100, 100, BatteryManager.BATTERY_STATUS_FULL, BatteryManager.BATTERY_PLUGGED_AC)
        assertEquals(100, full.percent)
        assertEquals(BatteryStatus.Full, full.status)
        assertEquals("充电完成", full.statusText)
        val charging = batteryInfo(36, 100, BatteryManager.BATTERY_STATUS_CHARGING, BatteryManager.BATTERY_PLUGGED_USB)
        assertEquals(36, charging.percent)
        assertEquals(BatteryStatus.Charging, charging.status)
        assertEquals("正在充电", charging.statusText)
        assertTrue(charging.plugged)
        val discharging = batteryInfo(74, 100, BatteryManager.BATTERY_STATUS_DISCHARGING, 0)
        assertEquals(BatteryStatus.Discharging, discharging.status)
        assertEquals("未在充电", discharging.statusText)
        val idle = batteryInfo(80, 100, BatteryManager.BATTERY_STATUS_NOT_CHARGING, BatteryManager.BATTERY_PLUGGED_WIRELESS)
        assertEquals(BatteryStatus.NotCharging, idle.status)
        assertEquals("未在充电", idle.statusText)
        val pluggedOff = batteryInfo(80, 100, BatteryManager.BATTERY_STATUS_DISCHARGING, BatteryManager.BATTERY_PLUGGED_AC)
        assertEquals(BatteryStatus.NotCharging, pluggedOff.status)
        val unknown = batteryInfo(-1, 0, BatteryManager.BATTERY_STATUS_UNKNOWN, 0)
        assertEquals(-1, unknown.percent)
        assertEquals(BatteryStatus.Unknown, unknown.status)
        assertEquals("电量未知", unknown.statusText)
        assertEquals(19, batteryInfo(37, 200, BatteryManager.BATTERY_STATUS_DISCHARGING, 0).percent)
    }

    @Test fun coverFlipDirection() {
        assertEquals(-45f, coverRotation(.25f, 1f), .001f)
        assertEquals(45f, coverRotation(.25f, -1f), .001f)
        assertEquals(45f, coverRotation(.75f, 1f), .001f)
        assertEquals(-45f, coverRotation(.75f, -1f), .001f)
        assertEquals(0f, coverRotation(0f, -1f), .001f)
        assertEquals(0f, coverRotation(1f, 1f), .001f)
    }

    @Test fun scrubFollowsFingerAcrossMultiplePagesInEitherDirection() {
        // Pixel coordinates for eleven dots, including the final album.
        fun at(x: Float) = scrubPage(x, width = 448f, inset = 49f, last = 10)
        assertEquals(0f, at(49f), .001f)
        assertEquals(4.4f, at(203f), .001f)
        assertEquals(9f, at(364f), .001f)
        assertEquals(10f, at(399f), .001f)
        assertEquals(10f, at(700f), .001f)
        assertEquals(2.5f, at(136.5f), .001f)
        assertEquals(0f, at(-50f), .001f)
    }

    @Test fun scrubUsesVisibleOrderAndKeepsAlbumAtTheEnd() {
        val screen = Screen(Page.Clock, Face.Digital)
        val faces = listOf(Face.Digital, Face.Dial, Face.Night)
        assertEquals(Face.Dial, screen.homeAt(1, faces).face)
        assertEquals(Face.Night, screen.homeAt(2, faces).face)
        assertEquals(Page.Album, screen.homeAt(3, faces).page)
        for (i in 0..faces.size) assertEquals(i, screen.homeAt(i, faces).homeIndex(faces))
        val single = listOf(Face.Digital)
        val album = screen.homeAt(1, single)
        assertEquals(screen, album.homeAt(0, single))
        assertEquals(.5f, scrubPage(38f, 76f, 14f, 1), .001f)
    }

    @Test fun swipeSkipsDeletedStyles() {
        val faces = Face.entries - Face.Music
        val digital = Screen(Page.Clock, Face.Digital)
        assertEquals(Screen(Page.Clock, Face.Profile), swipeNeighbor(digital, true, false, faces))
        assertEquals(Screen(Page.Album, Face.Digital), swipeNeighbor(digital, true, true, faces))
        val album = Screen(Page.Album, Face.Digital)
        assertEquals(Screen(Page.Clock, Face.Digital), swipeNeighbor(album, true, false, faces))
        val last = Screen(Page.Clock, Face.entries.last())
        assertEquals(Screen(Page.Clock, faces[faces.lastIndex - 1]), swipeNeighbor(last, true, true, faces))
        val single = listOf(Face.Digital)
        assertEquals(Screen(Page.Album, Face.Digital), swipeNeighbor(digital, true, false, single))
        assertEquals(Screen(Page.Clock, Face.Digital), swipeNeighbor(album, true, false, single))
    }

    @Test fun licenseCatalogGroupsAndSearch() {
        val catalog = licenseCatalog()
        assertEquals(catalog.size, catalog.map { it.name }.distinct().size)
        assertTrue(catalog.all { it.group != ProjectGroup.All })
        for (group in ProjectGroup.entries - ProjectGroup.All) {
            assertTrue("No entries for $group", catalog.any { it.group == group })
        }
        assertEquals(catalog, filterLicenses(catalog, ProjectGroup.All, "  "))
        val fonts = filterLicenses(catalog, ProjectGroup.Fonts, "")
        assertTrue(fonts.isNotEmpty() && fonts.all { it.group == ProjectGroup.Fonts })
        assertTrue(fonts.any { it.name == "Google Sans Flex" })
        val own = filterLicenses(catalog, ProjectGroup.App, "")
        assertTrue(own.any { it.name == "Glenten" && it.license == "MIT License" })
        assertEquals("https://github.com/EOVANS/Glenten", own.single().link)
        assertEquals("https://api.github.com/repos/EOVANS/Glenten/releases/latest", LATEST_RELEASE_URL)
        val compose = filterLicenses(catalog, ProjectGroup.All, "  COMPOSE ")
        assertTrue(compose.any { it.name == "AndroidX / Jetpack Compose" })
        val apache = filterLicenses(catalog, ProjectGroup.Libraries, "apache 2.0")
        assertTrue(apache.isNotEmpty() && apache.all { it.license == "Apache 2.0" })
        assertTrue(filterLicenses(catalog, ProjectGroup.All, "zzz-not-found").isEmpty())
        assertEquals(catalog.count { it.group == ProjectGroup.Data },
            filterLicenses(catalog, ProjectGroup.Data, "").size)
    }

    @Test fun swipeUpOpensSelectedWidget() {
        val clock = Screen(Page.Clock, Face.Digital)
        val album = Screen(Page.Album, Face.Digital)
        assertEquals(Screen(Page.Stocks, Face.Digital, Page.Clock), swipeNeighbor(clock, false, false, upWidget = Page.Stocks))
        assertEquals(Screen(Page.Recorder, Face.Digital, Page.Album), swipeNeighbor(album, false, false, upWidget = Page.Recorder))
        assertEquals(clock, swipeNeighbor(Screen(Page.Stocks, Face.Digital, Page.Clock), false, true))
        val backFromWidget = swipeNeighbor(Screen(Page.Recorder, Face.Digital, Page.Album), false, true)
        assertEquals(Page.Album, backFromWidget?.page)
        assertEquals(Face.Digital, backFromWidget?.face)
        assertEquals(Page.Weather, swipeNeighbor(clock, false, false)?.page)
        assertEquals(Page.Music, swipeNeighbor(clock, false, true)?.page)
    }

    @Test fun updateVersionComparison() {
        assertTrue(isNewerVersion("v1.5", "1.4.1"))
        assertTrue(isNewerVersion("v1.4.1", "1.4"))
        assertFalse(isNewerVersion("1.4.1", "1.4.1"))
        assertFalse(isNewerVersion("1.4", "1.4.1"))
        assertTrue(isNewerVersion("1.10", "1.9.9"))
        assertFalse(isNewerVersion("bad", "1.4"))
    }

    @Test fun swipeNavigation() {
        val clock = Screen(Page.Clock, Face.Digital)
        assertEquals(Screen(Page.Clock, Face.Music), swipeNeighbor(clock, true, false))
        assertEquals(Screen(Page.Album, Face.Digital), swipeNeighbor(clock, true, true))
        val last = Screen(Page.Clock, Face.entries.last())
        assertEquals(Screen(Page.Album, Face.entries.last()), swipeNeighbor(last, true, false))
        val album = Screen(Page.Album, Face.entries.last())
        assertEquals(Screen(Page.Clock, Face.Digital), swipeNeighbor(album, true, false))
        assertEquals(Screen(Page.Clock, Face.entries.last()), swipeNeighbor(album, true, true))

        val weather = swipeNeighbor(clock, false, false)!!
        assertEquals(Page.Weather, weather.page)
        assertEquals(Page.Clock, weather.origin)
        assertEquals(clock, swipeNeighbor(weather, false, true))
        assertNull(swipeNeighbor(weather, false, false))
        assertNull(swipeNeighbor(weather, true, false))
        assertNull(swipeNeighbor(weather, true, true))

        val music = swipeNeighbor(clock, false, true)!!
        assertEquals(Page.Music, music.page)
        assertEquals(clock, swipeNeighbor(music, false, false))
        assertNull(swipeNeighbor(music, false, true))
        assertNull(swipeNeighbor(music, true, false))
        assertNull(swipeNeighbor(music, true, true))

        assertEquals(Page.Album, swipeNeighbor(swipeNeighbor(album, false, false)!!, false, true)!!.page)
        val stocks = Screen(Page.Stocks, Face.Digital)
        assertNull(swipeNeighbor(stocks, true, false))
        assertEquals(Page.Clock, swipeNeighbor(stocks, false, true)!!.page)
        assertEquals(Page.Clock, swipeNeighbor(stocks, false, false)!!.page)
    }
}
