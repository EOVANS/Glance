<p align="center">
  <img src="design/Glance-Launcher.png" width="128" height="128" alt="Glance app icon">
</p>

<h1 align="center">Glance</h1>

<p align="center">
  <b>v1.1 Release</b> · A minimal Android standby clock · Jetpack Compose
</p>

<p align="center">
  <a href="README.md">简体中文</a> · <b>English</b>
</p>

<p align="center">
  <img src="design/Glance-Landscape.png" width="760" alt="Glance preview">
</p>

## Overview

Glance is an Android standby clock: open it and a full-screen clock face appears, in landscape or portrait. It speaks Simplified Chinese, English and Japanese (following the system language, or set per app in system settings). The default build uses [COUI-Kit](https://github.com/ItosEO/COUI-Kit) (Android 12 / API 31+); the `-PlegacyUi` build supports Android 8.0 (API 26+). The package name stays `dev.standplay.preview`, so it upgrades over older versions and keeps your data and preferences.

## Quick start

| Gesture | Result |
| --- | --- |
| First launch | Shows a guided tour of gestures and key features; skip or tap "Get started" to enter the clock |
| Swipe left / right on home | Cycle through clock faces and the album; remembers your choice |
| Swipe up on home | Open weather; swipe down to return |
| Swipe down on home | Open music playback; swipe up to return |
| Long-press a clock face | Open the style picker: swipe to browse, tap to use, gear for settings, swipe up to delete the current style |
| Long-press the album | Open the dedicated photo background editor |
| Settings → Widgets | Open Stocks, Hydration, Battery, Device Battery and Recorder pages; swipe vertically to go back |

## Clock faces

Ten built-in faces: Digital Clock, Analog Style, Date & Avatar, Daily Agenda, Overlay Calendar, Full Dial, City Sign, Dual Calendar, Deep Ocean and Night Red, plus a full-screen photo album page. All adapt to landscape and portrait; dual-panel layouts let you assign content to Left/Top and Right/Bottom separately (analog dial, music, date, avatar, clock card, today's plan, calendar, greeting, direction clock, battery). The screen stays on by default; between 22:00 and 07:00 the window brightness is lowered to 9%, day and night remember separate faces, and system brightness is restored while editing.

## Style editor

Four tabs: Style / Color / Font / Widgets. Tap the check to save or the cross to discard; every style is saved separately.

- Fonts: Black (Archivo Black), Serif (DM Serif Display), Narrow (Barlow Condensed), Mono, Light and Segment, with bundled OFL licenses. Chinese text falls back to a matching weight (Black → extra-bold Chinese, Serif → Chinese serif, Light → light weight), so mixed Chinese and Latin text stays consistent.
- Colors: ten built-in palettes; background, text and accent can be customized with a color picker (swatches, hue bar and preset chips) — no hex typing needed.
- Widgets: 12/24-hour clock, seconds, date, phone battery, name, avatar (system picker with persistable permission), today's plan, greeting, stop codes, direction icons and more, shown according to the layout.
- Add style: next to "Use this style" at the bottom of the style picker, "Add style" opens the style library: styles not yet added are added and located on tap; styles already added are located directly.
- Delete and restore: swipe up on the current style to delete it (at least one remains); add it back anytime via "Add style", or restore all deleted styles from Settings.

## Photo background (album)

Long-press the album to open a dedicated editor with a live preview on the left and scrollable controls on the right.

- Picture: choose via the system file picker with persistable URI permission; switch back to the built-in glacier photo anytime.
- Font: live preview of the six fonts.
- Color: color picker for the clock color; the default white keeps the glass look.
- Position: bottom right, bottom left, top right, top left or center.
- Restore default style, save or cancel; cancelling writes nothing.

## Settings

The settings screen is split into two panes: an icon rail on the left switches categories, the right pane shows the corresponding options.

- General: keep screen on, night dimming (22:00 – 07:00).
- Music & Notifications: notification access, full-screen notifications, preview animation, sender and message, foreground system banner suppression request.
- Widgets: preview weather effects, jump to Weather, Stocks, Hydration, Battery, Device Battery and Recorder pages.
- Styles: restore deleted styles and version information.

## Music & notifications

After granting notification access on the player page or in Settings, Glance uses Android media sessions to show artwork, track info and playback controls. While playing, the progress bar is a Material wavy line that settles when paused; when the track changes, next flips right-to-left and previous left-to-right, and the background takes its color from the artwork. Playback stays in the original app; sessions that cannot seek disable dragging.

Foreground notifications use a two-stage animation: the source app icon appears centered on a blurred background, then shrinks and moves left to reveal the message; after about 3.5 seconds it can be tapped away while the original notification stays in the notification shade. Lock-screen, ongoing, media, group summary, call, alarm and low-importance notifications are excluded. No message history is recorded and no notification or media data is uploaded. Settings can turn off full-screen notifications, sender/message details and the foreground system banner suppression request, and can preview the notification animation.

## Weather

The first visit to Weather asks for approximate location (foreground only). Once granted it refreshes every 15 minutes, and can be refreshed manually at the bottom right. Location uses a tiered cache (fresh within 10 minutes, up to 6 hours old) and queries fused and network providers in parallel. Data comes from [Open-Meteo](https://open-meteo.com/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), non-commercial free API): current temperature, ten weather effects mapped from weather codes, day/night flag and a five-day forecast. Weather effects can be previewed offline in Settings.

## Widgets

- Battery: a ring progress style shared with the other widgets, using the current face palette and font for the status, large percentage and caption; data comes from the system battery broadcast.
- Stocks: Tencent minute quotes, switchable by code, refreshed every minute (API stability not guaranteed).
- Hydration: local daily log with +250, custom amount, daily goal, undo and a seven-day history.
- Device Battery: reads connected device battery over Bluetooth Classic / GATT / BLE; shows unknown when not reported, never fakes a value.
- Recorder: AAC / M4A recording with pause, resume, stop and save, playback list and export; foreground only, saved automatically when leaving the page or going to background, stored on device.

## Permissions & privacy

- `INTERNET`: weather and stock data.
- `ACCESS_COARSE_LOCATION`: approximate location in foreground only, for local weather.
- `RECORD_AUDIO`: recorder only.
- `BLUETOOTH` / `BLUETOOTH_CONNECT`: read Bluetooth device battery.
- Notification access (Notification Listener): connect to system media sessions and show new notification animations.

Messages and notifications are shown in the foreground only and are never saved or uploaded; hydration logs and recordings stay on this device.

## Build

Environment: Android SDK 37.1, Gradle 9.6.0, Android Studio JBR.

```powershell
# Default build (COUI, API 31+): APK, unit tests, lint
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug

# R8 optimized release (shrinking and resource shrinking; debug signing is used for local verification, replace with your release signing for distribution)
.\gradlew.bat :app:assembleRelease

# Android 8.0+ compatibility build (legacy UI)
.\gradlew.bat -PlegacyUi :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`, and the R8 release APK to `app/build/outputs/apk/release/app-release.apk`. Both builds share the debug output path; rebuild the variant you need after switching.

[Compose previews](app/src/main/java/dev/standplay/StandPlayPreviews.kt) · [Launcher icon](design/Glance-Launcher.png) · [Themed icon](design/Glance-Themed.png) · [Play Store icon](design/Glance-PlayStore.png) · [Preview](design/Glance-Landscape.png) · [Player design](design/Glance-Player.png)

The launcher icon uses a 108 dp canvas with the key artwork inside the central 66 dp safe zone; foreground, background and monochrome layers are native vector resources, and the launcher mask is provided by the system. Run [render-icon.ps1](design/render-icon.ps1) on Windows to re-export the previews and store icons. [Adaptive icon guidelines](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive) · [Google Play icon guidelines](https://developer.android.com/distribute/google-play/resources/icon-design-specifications)
