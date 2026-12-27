package dev.standplay

import android.media.session.PlaybackState.*
import android.os.BatteryManager
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class StandPlayTest {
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
